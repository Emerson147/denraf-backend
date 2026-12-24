# Documentación Técnica y Guía de Estudio — Paso 0 y Fase 1

> **Proyecto**: `denraf-backend` (Spring Boot `3.5.11` · Java `21` · Spring Security `6.5.8` · PostgreSQL `16`)  
> **Alcance**: Red de seguridad de compilación/pruebas (Paso 0) y endurecimiento de seguridad, autenticación JWT, control de acceso (RBAC), anti-IDOR, manejo global de errores y perfiles de entorno (Fase 1).  
> **Compatibilidad**: Se conservaron todas las rutas HTTP y el contrato JSON consumido por el frontend Angular.  
> **Verificación**: `./mvnw -o clean test` — **37 pruebas ejecutadas, 0 fallos, 0 errores**.

---

## 1. Mapa de Estudio e Ingeniería Inversa

Si deseas recorrer el código paso a paso para reconstruir cómo funciona la seguridad y el manejo de errores en esta aplicación, sigue este orden de lectura:

| Objetivo de estudio | Orden de archivos a inspeccionar | Qué observar |
|---|---|---|
| **Cadena de filtros y RBAC** | `config/SecurityConfig.java` → `config/JwtAuthenticationFilter.java` | Orden de matchers (específico antes de genérico), `STATELESS`, `AuthenticationEntryPoint` y `AccessDeniedHandler`. |
| **Autenticación y estado activo** | `security/UserDetailsServiceImpl.java` → `security/JwtService.java` → `infrastructure/web/controller/AuthController.java` | Normalización de email, `.disabled(!activo)`, parseo único de `Claims` con `HS256` y control de roles en registro. |
| **Inversión de dependencias (DIP)** | `domain/repository/UsuarioRepository.java` → `infrastructure/persistence/repository/UsuarioRepositoryAdapter.java` | Cómo el dominio define el contrato y la infraestructura lo implementa sin acoplar controladores a JPA. |
| **Prevención de IDOR / Suplantación** | `VentaController.java` → `GastoController.java` → `MovimientoController.java` → `GamificationController.java` | Cómo derivar identidad desde `@AuthenticationPrincipal` en lugar de confiar en el JSON del cliente. |
| **Contrato de errores HTTP** | `infrastructure/web/controller/GlobalExceptionHandler.java` → `SecurityAndExceptionHandlingWebMvcTest.java` | Diferencia entre excepciones capturadas en el filtro servlet (`401`) y excepciones capturadas en Spring MVC (`400`/`401`/`403`/`404`/`409`/`500`). |
| **Perfiles y secretos** | `application.properties` → `application-dev.properties` → `application-prod.properties` → `docker-compose.yml` → `.env.example` | Cómo separar `default=dev` de `prod` para fallar rápido si faltan secretos en producción. |

---

## 2. Diagramas UML y Flujos del Sistema

### 2.1 UML de Clases — Inversión de Dependencias en Usuarios y Seguridad

Antes de la Fase 1, `AuthController`, `VentaController`, `GamificationController` y `UserDetailsServiceImpl` inyectaban directamente la clase concreta `UsuarioRepositoryAdapter` (capa de infraestructura). Ahora todos dependen de la interfaz `UsuarioRepository` definida en el dominio:

```mermaid
classDiagram
    direction TB

    class AuthController {
        -AuthenticationManager authenticationManager
        -UsuarioRepository usuarioRepository
        -JwtService jwtService
        -PasswordEncoder passwordEncoder
        +login(LoginRequest) AuthResponse
        +register(RegisterRequest, Authentication) AuthResponse
        +getLoginUsers() List
        +updateUser(UUID, UpdateUserRequest) Map
        +deleteUser(UUID, UserDetails) Map
    }

    class VentaController {
        -UsuarioRepository usuarioRepository
        +registrar(VentaRequest, UserDetails) VentaResponse
        +cancelar(UUID, UserDetails) VentaResponse
    }

    class UserDetailsServiceImpl {
        -UsuarioRepository usuarioRepository
        +loadUserByUsername(String email) UserDetails
    }

    class UsuarioRepository {
        <<interface - domain>>
        +save(Usuario) Usuario
        +findByEmail(String) Optional~Usuario~
        +existsByEmail(String) boolean
        +findAll() List~Usuario~
        +findAllActivos() List~Usuario~
        +findById(UUID) Optional~Usuario~
        +existsById(UUID) boolean
    }

    class UsuarioRepositoryAdapter {
        <<infrastructure adapter>>
        -UsuarioJpaRepository jpaRepository
        -UsuarioMapper mapper
    }

    class UsuarioJpaRepository {
        <<interface - Spring Data JPA>>
        +findByEmail(String) Optional~UsuarioEntity~
        +existsByEmail(String) boolean
        +findByActivoTrue() List~UsuarioEntity~
    }

    class JwtService {
        -SecretKey signingKey
        -long expiration
        +generateToken(UserDetails, String rol) String
        +parseClaims(String token) Claims
        +isTokenValid(Claims, UserDetails) boolean
        +getExpiration() long
    }

    AuthController --> UsuarioRepository : usa puerto
    AuthController --> JwtService : emite JWT
    VentaController --> UsuarioRepository : resuelve identidad
    UserDetailsServiceImpl --> UsuarioRepository : carga credenciales
    UsuarioRepositoryAdapter ..|> UsuarioRepository : implementa
    UsuarioRepositoryAdapter --> UsuarioJpaRepository : delega SQL
```

---

### 2.2 Diagrama de Secuencia — Login y Request Protegido con JWT

Muestra el recorrido exacto desde que el cliente envía credenciales hasta que consume un recurso protegido (incluyendo el caso de cuenta inhabilitada o token expirado):

```mermaid
sequenceDiagram
    autonumber
    actor Cliente as Frontend Angular
    participant Filter as JwtAuthenticationFilter
    participant Sec as SecurityFilterChain
    participant AuthCtrl as AuthController
    participant AuthMgr as AuthenticationManager
    participant UDS as UserDetailsServiceImpl
    participant Repo as UsuarioRepository
    participant JWT as JwtService

    rect rgb(235, 245, 255)
        note over Cliente,JWT: Flujo A — Inicio de sesion (POST /api/auth/login)
        Cliente->>Filter: POST /api/auth/login (posible Bearer viejo)
        alt Header Bearer presente pero expirado/corrupto
            Filter->>JWT: parseClaims(jwt)
            JWT-->>Filter: JwtException
            Filter->>Filter: SecurityContextHolder.clearContext()
        end
        Filter->>Sec: continua cadena sin bloquear ruta publica
        Sec->>AuthCtrl: permite POST /api/auth/login
        AuthCtrl->>AuthMgr: authenticate(email normalizado, password)
        AuthMgr->>UDS: loadUserByUsername(email)
        UDS->>Repo: findByEmail(email)
        Repo-->>UDS: Usuario(activo, rol, passwordHash)
        UDS-->>AuthMgr: UserDetails(disabled = !activo)
        alt Password invalido o activo = false
            AuthMgr-->>AuthCtrl: BadCredentialsException / DisabledException
            AuthCtrl-->>Cliente: GlobalExceptionHandler -> 401 JSON
        else Credenciales validas y cuenta activa
            AuthMgr-->>AuthCtrl: Authentication(principal = UserDetails)
            AuthCtrl->>Repo: findByEmail(username)
            AuthCtrl->>JWT: generateToken(userDetails, rol) [HS256]
            JWT-->>AuthCtrl: token JWT
            AuthCtrl-->>Cliente: 200 OK AuthResponse(token, expiresIn real)
        end
    end

    rect rgb(240, 252, 240)
        note over Cliente,JWT: Flujo B — Consumo de ruta protegida (ej. PUT /api/settings)
        Cliente->>Filter: PUT /api/settings + Authorization Bearer JWT
        Filter->>JWT: parseClaims(jwt) [parseo unico]
        alt Token valido
            Filter->>UDS: loadUserByUsername(claims.subject)
            UDS-->>Filter: UserDetails(enabled, authorities)
            Filter->>JWT: isTokenValid(claims, userDetails)
            alt userDetails.isEnabled() == true
                Filter->>Filter: guarda Authentication en SecurityContext
            else Usuario deshabilitado tras emitir el token
                Filter->>Filter: no autentica (rechazo inmediato)
            end
        else Token expirado / firma alterada / malformado
            Filter->>Filter: clearContext() y log DEBUG
        end
        Filter->>Sec: evalua reglas RBAC
        alt Sin Authentication en contexto
            Sec-->>Cliente: AuthenticationEntryPoint -> 401 JSON
        else Rol insuficiente (ej. VENDOR en PUT /api/settings)
            Sec-->>Cliente: AccessDeniedHandler -> 403 JSON
        else Rol autorizado (ADMIN)
            Sec-->>Cliente: ejecuta controlador -> 200 OK
        end
    end
```

---

### 2.3 Flujo de Resolución de Excepciones (Servlet Filter vs Spring MVC)

Una confusión frecuente al estudiar Spring Boot es asumir que `@RestControllerAdvice` atrapa **todas** las excepciones. No es así: `@RestControllerAdvice` solo opera **dentro** de `DispatcherServlet`. Todo lo que falla antes (en los filtros de Spring Security) debe manejarse en el filtro y en los handlers de `SecurityConfig`:

```mermaid
flowchart TD
    Req["HTTP Request entrante"] --> JwtF["JwtAuthenticationFilter (OncePerRequestFilter)"]
    JwtF -->|"JwtException / Usuario inexistente"| Clear["clearContext() + continua anonimo"]
    JwtF -->|"Token valido y usuario activo"| AuthOK["SecurityContext poblado"]
    Clear --> RBAC["AuthorizationFilter (SecurityConfig)"]
    AuthOK --> RBAC

    RBAC -->|"Sin sesion en ruta protegida"| Entry["AuthenticationEntryPoint -> 401 JSON"]
    RBAC -->|"Rol insuficiente"| Denied["AccessDeniedHandler -> 403 JSON"]
    RBAC -->|"Autorizado"| MVC["DispatcherServlet -> Controller / UseCase"]

    MVC -->|"Exito"| Resp2xx["200 / 201 / 204"]
    MVC -->|"Excepcion en Controller / Service"| GEH["GlobalExceptionHandler (@RestControllerAdvice)"]

    GEH -->|"Validacion / JSON invalido / Stock"| E400["400 Bad Request + mapa errores"]
    GEH -->|"BadCredentials / Disabled"| E401["401 Unauthorized"]
    GEH -->|"AccessDenied / @PreAuthorize"| E403["403 Forbidden"]
    GEH -->|"NotFound / NoResourceFound"| E404["404 Not Found"]
    GEH -->|"HttpRequestMethodNotSupported"| E405["405 Method Not Allowed"]
    GEH -->|"Email duplicado / @Version / IllegalState"| E409["409 Conflict"]
    GEH -->|"Error inesperado no controlado"| E500["500 Internal Server Error (log ERROR)"]
```

---

### 2.4 Diagrama de Estados — Ciclo de Vida de una Cuenta `Usuario`

```mermaid
stateDiagram-v2
    [*] --> Anonimo : Visitante sin token

    Anonimo --> ActivoVendor : POST /api/auth/register (siempre fuerza VENDOR)
    ActivoAdmin --> ActivoVendor : POST /api/auth/register con rol=VENDOR
    ActivoAdmin --> ActivoAdmin : POST /api/auth/register con rol=ADMIN

    state "Cuenta Activa (activo = true)" as Activas {
        ActivoVendor : Rol VENDOR (POS, ventas propias, clientes)
        ActivoAdmin : Rol ADMIN (gestion total, usuarios, settings)
        ActivoVendor --> ActivoAdmin : PUT /api/auth/users/{id} por ADMIN
        ActivoAdmin --> ActivoVendor : PUT /api/auth/users/{id} por ADMIN
    }

    ActivoVendor --> Inhabilitado : DELETE /api/auth/users/{id} por ADMIN
    ActivoAdmin --> Inhabilitado : DELETE /api/auth/users/{id} por otro ADMIN (bloqueado auto-borrado -> 409)

    state "Inhabilitado (activo = false)" as Inhabilitado {
        note right of Inhabilitado
            Login bloqueado -> 401 DisabledException
            JWT previos rechazados -> 401 en JwtAuthenticationFilter
            Excluido de findAllActivos() y leaderboard
        end note
    }
```

---

## 3. Casos de Estudio (Ingeniería Inversa: Antes vs Después)

Cada caso documenta la vulnerabilidad o fallo real encontrado en el código original, cómo reproducirlo/entenderlo, y la solución arquitectónica aplicada.

### Caso de Estudio 1 — Toma total de cuentas y escalada de privilegios sin autenticación

- **Síntoma / Riesgo**: Cualquier persona en Internet, sin tener cuenta ni token, podía convertirse en `ADMIN` y secuestrar el sistema completo.
- **Causa raíz en el código original**:
  1. `SecurityConfig.java:46` declaraba `.requestMatchers("/api/auth/**").permitAll()`. Cuando luego se agregaron `GET/PUT/DELETE /api/auth/users/{id}` en `AuthController`, heredaron automáticamente acceso público.
  2. `AuthController.register()` confiaba en `request.getRol()` enviado por un cliente anónimo.
  3. `AuthController.updateUser()` recibía `@RequestBody Map<String, String>` sin validación y permitía sobrescribir `password`, `email` y `rol`.
- **Cadena de ataque (antes)**:
  1. `GET /api/auth/users` → obtenía los `UUID` y correos de todos los `ADMIN`.
  2. `PUT /api/auth/users/{adminId}` con `{"password": "nuevaClave"}` → cambiaba la contraseña del administrador.
  3. `POST /api/auth/login` → acceso total como `ADMIN` (o directamente `POST /api/auth/register` enviando `"rol": "ADMIN"`).
- **Defensa aplicada (después)**:
  - Principio de **mínimo privilegio y matchers explícitos**: `permitAll()` aplica únicamente a `POST /api/auth/login` y `POST /api/auth/register`; `/api/auth/users/**` exige `hasRole("ADMIN")`.
  - En `register()`, el servidor verifica si el invocador ya está autenticado como `ROLE_ADMIN`; en caso contrario ignora `request.getRol()` y asigna `"VENDOR"`.
  - `updateUser()` usa el record validado `UpdateUserRequest` (permite `password=""` cuando el formulario no cambia la clave, pero exige 8–72 caracteres si se ingresa una nueva).
- **Verificación automatizada**: `SecurityAndExceptionHandlingWebMvcTest.authUsersEndpoints_requireAuthentication`, `anonymousRegister_forcesVendorRoleAndUsesConfiguredExpiration` y `adminRegister_canAssignAdminRole`.

---

### Caso de Estudio 2 — El usuario fantasma (`VENDEDOR` vs `VENDOR`) y el soft-delete que no bloqueaba nada

- **Síntoma / Bugs reales**:
  1. Un usuario registrado sin especificar rol obtenía un token válido, pero recibía `403 Forbidden` al intentar usar cualquier endpoint de vendedor (`/api/productos`, `/api/ventas`, `/api/clientes`).
  2. Un usuario inhabilitado (`DELETE /api/auth/users/{id}` → `activo = false`) podía seguir haciendo login y operando indefinidamente.
- **Causa raíz en el código original**:
  1. **Desalineación de strings mágicos**: `AuthController.java:92` asignaba `"VENDEDOR"`, generando la autoridad `ROLE_VENDEDOR`, mientras `SecurityConfig` y `Usuario.esVendedor()` esperaban `"VENDOR"` (`ROLE_VENDOR`).
  2. **Constructor engañoso de Spring Security**: `UserDetailsServiceImpl` invocaba `new User(email, password, authorities)`, cuya sobrecarga de 3 argumentos fija internamente `enabled = true`, ignorando por completo `usuario.isActivo()`.
  3. `JwtAuthenticationFilter` nunca verificaba `userDetails.isEnabled()` antes de autenticar un token emitido antes del borrado lógico.
- **Solución aplicada (después)**:
  - Rol por defecto unificado a `"VENDOR"` y validado con `@Pattern(regexp = "ADMIN|VENDOR")` en los DTOs (en Fase 4 pasará a `enum Rol`).
  - `UserDetailsServiceImpl` construye el usuario con `.disabled(!usuario.isActivo())`.
  - `JwtService.isTokenValid(Claims, UserDetails)` exige `userDetails.isEnabled() && isAccountNonLocked() && isAccountNonExpired() && isCredentialsNonExpired()`.
- **Verificación automatizada**: `UserDetailsServiceImplTest.loadUserByUsername_inactiveUserIsDisabled`, `SecurityAndExceptionHandlingWebMvcTest.login_withDisabledUser_returns401` y `validJwt_ofDisabledUser_isRejectedWith401`.

---

### Caso de Estudio 3 — El "agujero negro" del HTTP 500 en `JwtAuthenticationFilter` y `GlobalExceptionHandler`

- **Síntoma / Bug real**:
  - Escribir mal una contraseña en `POST /api/auth/login` devolvía `500 Internal Server Error` en vez de `401`.
  - Si Angular enviaba un token vencido en el header `Authorization` al intentar volver a loguearse, el filtro lanzaba `ExpiredJwtException` sin capturar y devolvía `500`, bloqueando el re-login del usuario.
  - Conflictos de `@Version` (`OptimisticLockingFailureException`), JSON malformado o parámetros inválidos terminaban en `500`.
- **Causa raíz técnica**:
  1. `GlobalExceptionHandler` tenía `@ExceptionHandler(Exception.class)` como red general pero no tenía handlers específicos para `AuthenticationException`, `AccessDeniedException`, `OptimisticLockingFailureException`, `DataIntegrityViolationException` ni errores estándar de MVC.
  2. `JwtAuthenticationFilter` ejecutaba `jwtService.extractEmail(jwt)` (3 parseos por request en total) fuera de cualquier `try/catch`. Como los filtros servlet corren **antes** de `DispatcherServlet`, `@RestControllerAdvice` nunca podía interceptar esas excepciones.
  3. `SecurityConfig` no configuraba `AuthenticationEntryPoint` ni `AccessDeniedHandler`, por lo que Spring Security devolvía `403` con cuerpo vacío cuando faltaba token.
- **Solución aplicada (después)**:
  - `JwtAuthenticationFilter` parsea los `Claims` **una sola vez** dentro de `try/catch (JwtException | IllegalArgumentException | UsernameNotFoundException)`, limpia el `SecurityContextHolder` y deja continuar la cadena.
  - `SecurityConfig` registra `AuthenticationEntryPoint` (`401` JSON) y `AccessDeniedHandler` (`403` JSON).
  - `GlobalExceptionHandler` mapea explícitamente `400`, `401`, `403`, `404`, `405` y `409` (logueados como `WARN`), reservando `500` + `log.error` solo para fallos inesperados del servidor.
  - En `MethodArgumentNotValidException` se usa `Map.merge(...)` para concatenar múltiples errores de un mismo campo en lugar de sobrescribirlos.
- **Verificación automatizada**: `SecurityAndExceptionHandlingWebMvcTest.login_withBadCredentials_returns401`, `malformedJwt_doesNotCause500` y `adminSelfDelete_andOptimisticLock_return409`.

---

### Caso de Estudio 4 — Prevención de IDOR, suplantación de identidad y escalada vertical

- **Síntoma / Riesgos**:
  1. Cualquier `VENDOR` podía llamar `PUT /api/settings` y reemplazar los códigos QR de Yape/Plin de la tienda o habilitar stock negativo.
  2. Cualquier `VENDOR` podía llamar `POST /api/gamification/admin/goals` (caía bajo `/api/gamification/**` sin `@PreAuthorize`) y crear metas para otros usuarios.
  3. En `POST /api/ventas`, un vendedor podía mandar `userId` y `createdBy` de otro compañero en el JSON, acreditándole logros en `GamificationDomainService` (que evalúa `vendedorId || userId`) y falseando el reporte por vendedor. En `POST /api/ventas/{id}/cancelar`, podía cancelar ventas de otro vendedor o del administrador.
  4. En `POST /api/gastos` y `POST /api/movimientos`, el servidor aceptaba `userId` y `createdBy` del body en vez del usuario autenticado.
  5. En `GET /api/reportes/exportar/*`, el query param `periodo` se concatenaba crudo en el header `Content-Disposition` (inyección de headers HTTP).
- **Principio aplicado (después)**:
  - **Regla de frontera de confianza**: la identidad del actor (`userId`, `vendedorId`, `createdBy`) **jamás** se acepta desde el payload JSON; siempre se resuelve en el servidor desde `@AuthenticationPrincipal`.
  - **Defensa en profundidad**: las rutas administrativas se protegen por orden de especificidad en `SecurityConfig` (`/api/gamification/admin/**` antes de `/api/gamification/**`, `GET /api/settings` separado de mutaciones `PUT/POST/DELETE`) y se refuerzan con `@PreAuthorize` y validación de propiedad en `VentaController.cancelar()`.
  - `ReporteController` restringe `periodo` a una lista blanca (`hoy`, `semana`, `mes`, `anio`) y construye `Content-Disposition` con `ContentDisposition.attachment().filename(...)`.
- **Verificación automatizada**: `SecurityAndExceptionHandlingWebMvcTest.vendorRole_isForbiddenOnAdminEndpoints`, `ventas_preventsIdentitySpoofingAndCrossVendorCancellation`, `gastos_forcesAuthenticatedUserId` y `exportReport_sanitizesContentDispositionHeader`.

---

### Caso de Estudio 5 — Compilación en JDK 27, incompatibilidad `springdoc 2.5.0` y tests engañosos

- **Hallazgos técnicos**:
  1. **Lombok vs JDK 27**: OpenJDK 27 eliminó la clase interna `com.sun.tools.javac.tree.EndPosTable`. Lombok `1.18.42`/`1.18.46` fallaba al compilar aunque el objetivo fuera `--release 21`. Subir a **Lombok `1.18.48`** resolvió la compilación local manteniendo compatibilidad total con Java 21 en Docker.
  2. **`springdoc 2.5.0` vs Spring Boot `3.5.11` (Spring Framework `6.2.16`)**: `GenericResponseService` en `springdoc 2.5.0` invocaba el constructor `ControllerAdviceBean(Object)` eliminado en Spring `6.2`, causando `NoSuchMethodError` al acceder a `/v3/api-docs`. Actualizar a **`springdoc 2.8.17`** eliminó el fallo y permitió agregar el esquema `bearerAuth` en Swagger UI.
  3. **Falsa confianza en tests**: en `RegistrarVentaUseCaseTest`, un test titulado `"Cancelar venta → devuelve stock a la variante"` nunca llamaba a `CancelarVentaUseCase` sino a `variante.descontarStock(1)` y comprobaba `0`. Eso ocultó durante meses que `CancelarVentaUseCase` realmente nunca devolvía stock a las variantes.
- **Lección arquitectónica**: un test que no invoca el caso de uso real ni verifica sus efectos secundarios es peor que no tener test, porque da una sensación falsa de seguridad. Separar tests unitarios rápidos de tests `@Tag("integration")` con perfil `test` aislado (`denraf_test`) permite ejecutar `./mvnw clean test` en segundos en cualquier máquina sin tocar datos de desarrollo.

---

## 4. Configuración por Entornos y Secretos

| Archivo | Propósito | Comportamiento clave |
|---|---|---|
| `application.properties` | Base compartida | `spring.profiles.default=dev`, sin contraseñas ni `jwt.secret` hardcodeados, Swagger deshabilitado, `hibernate.jdbc.time_zone=America/Lima`. |
| `application-dev.properties` | Desarrollo local | Activo solo si no se define `SPRING_PROFILES_ACTIVE`; provee respaldos locales, logs `DEBUG` y Swagger público. |
| `application-prod.properties` | Producción | Exige `JWT_SECRET` y `SPRING_DATASOURCE_PASSWORD` por entorno (falla al arrancar si faltan), `ddl-auto=validate`, logs `INFO`, Swagger apagado. |
| `src/test/resources/application-test.properties` | Pruebas | Apunta a `denraf_test`, secreto solo de prueba, Swagger y logs SQL desactivados. |
| `docker-compose.yml` + `.env.example` | Contenedores | Sin credenciales en Git; requiere archivo `.env` (ignorado en `.gitignore`). |

**Cómo generar un `JWT_SECRET` seguro para producción**:
```bash
echo "JWT_SECRET=base64:$(openssl rand -base64 32)"
```

> **Acción operativa obligatoria**: rotar en producción tanto la contraseña de PostgreSQL como `JWT_SECRET`, dado que sus valores anteriores quedaron registrados en commits previos del historial de Git.

---

## 5. Matriz de Autorización (RBAC) y Contrato de Errores

### 5.1 Matriz de rutas (`SecurityConfig.java`)

| Ruta | Método(s) | Acceso | Regla adicional |
|---|---|---|---|
| `/api/auth/login` | `POST` | Público | Tolera headers `Bearer` vencidos sin lanzar 500. |
| `/api/auth/register` | `POST` | Público / `ADMIN` | Anónimo → siempre `VENDOR`; `ADMIN` → `ADMIN` o `VENDOR`. |
| `/api/auth/users/**` | `GET`, `PUT`, `DELETE` | `ADMIN` | Bloqueado auto-borrado (`409`). |
| `/api/settings/**` | `GET` / `PUT, POST, PATCH, DELETE` | `ADMIN, VENDOR` / `ADMIN` | Lectura para POS; escritura exclusiva de `ADMIN`. |
| `/api/gamification/admin/**` | Todos | `ADMIN` | Doble control: `SecurityConfig` + `@PreAuthorize`. |
| `/api/gamification/**` | Todos | `ADMIN, VENDOR` | Leaderboard filtra solo usuarios activos. |
| `/api/productos/**` | `GET` / `POST, PUT, DELETE` | `ADMIN, VENDOR` / `ADMIN` | Sin cambios de ruta. |
| `/api/ventas/**` | `GET`, `POST` | `ADMIN, VENDOR` | En `POST /{id}/cancelar`, `VENDOR` solo cancela ventas propias. |
| `/api/clientes/**` | Todos | `ADMIN, VENDOR` | Sin cambios de ruta. |
| `/api/movimientos/**` | `GET` / `POST` | `ADMIN, VENDOR` / `ADMIN` | `createdBy` forzado desde `@AuthenticationPrincipal`. |
| `/api/dashboard/**`, `/api/liquidacion/**`, `/api/gastos/**`, `/api/reportes/**` | Todos | `ADMIN` | `GastoController` fuerza `userId` autenticado; `ReporteController` sanitiza filename. |

### 5.2 Contrato de errores HTTP (`GlobalExceptionHandler.java` y `SecurityConfig.java`)

Formato uniforme JSON (compatible con Angular):
```json
{
  "status": 400,
  "message": "Error de validacion",
  "timestamp": "2026-12-24T16:45:00Z",
  "errores": {
    "campo": "Mensaje descriptivo"
  }
}
```

| Código | Cuándo se devuelve | Nivel de log |
|---|---|---|
| `400` | Validación `@Valid`, `ConstraintViolation`, JSON inválido, tipo de parámetro incorrecto, `sortBy` inválido, `StockInsuficienteException`, `IllegalArgumentException`. | `WARN` |
| `401` | Sin token, token vencido/alterado, usuario deshabilitado, credenciales incorrectas (`BadCredentialsException`, `DisabledException`). | `WARN` / `DEBUG` |
| `403` | Rol insuficiente (`SecurityConfig` / `@PreAuthorize`) o intento de cancelar venta ajena. | `WARN` |
| `404` | Recurso no encontrado (`Producto`, `Venta`, `Cliente`, `Gasto`, `Usuario`) o ruta inexistente (`NoResourceFoundException`). | `WARN` |
| `405` | Método HTTP no soportado en la ruta. | `WARN` |
| `409` | Email duplicado, conflicto `@Version` (`OptimisticLockingFailureException`), violación de integridad BD (`DataIntegrityViolationException`), estado inválido (`IllegalStateException`). | `WARN` |
| `500` | Solo fallos no controlados del servidor (nunca filtra stack traces al cliente). | `ERROR` |

---

## 6. Inventario de Pruebas Automatizadas (37 tests en verde)

| Archivo de prueba | Tipo | Tests | Qué valida |
|---|---|---|---|
| `RegistrarVentaUseCaseTest` | Unitario | 9 | Ventas con/sin variante, stock, descuentos/IGV, LTV y gamificación. |
| `LiquidacionServiceTest` | Unitario | 6 | Clasificación `ACTIVO`/`LENTO`/`CONGELADO`, conteo de ferias, precios y resumen mixto. |
| `JwtServiceTest` | Unitario | 5 | Secretos UTF-8 y `base64:`, longitud mínima 256 bits, usuario deshabilitado, expiración y firma inválida. |
| `UserDetailsServiceImplTest` | Unitario | 3 | Normalización de email, roles y bloqueo de cuentas con `activo=false`. |
| `SecurityAndExceptionHandlingWebMvcTest` | `@WebMvcTest` + Spring Security | 14 | Matriz RBAC (`401`/`403`), escalada bloqueada en registro, login fallido/deshabilitado, JWT corrupto sin 500, auto-borrado `409`, concurrencia optimista `409`, validación de metas, sanitización de `Content-Disposition` y anti-IDOR en ventas y gastos. |
| `ApplicationTests` | `@Tag("integration")` | 1 (excluido por defecto) | Arranque completo de contexto contra `denraf_test` (se migrará a Testcontainers en Fase 2). |

---

## 7. Guía de Autocomprobación (Preguntas para Estudiar el Código)

Usa estas preguntas para poner a prueba tu comprensión recorriendo los archivos del repositorio:

1. **Orden de matchers**: En `SecurityConfig.java`, ¿qué ocurriría si `.requestMatchers("/api/gamification/**").hasAnyRole("ADMIN", "VENDOR")` apareciera *antes* de `.requestMatchers("/api/gamification/admin/**").hasRole("ADMIN")`?
2. **Frontera Servlet vs MVC**: Si un cliente envía un JWT expirado a `GET /api/productos`, ¿por qué el `401` lo genera `AuthenticationEntryPoint` en `SecurityConfig` y NO `GlobalExceptionHandler`?
3. **Revocación inmediata con soft-delete**: Si un `ADMIN` inhabilita a un vendedor que acaba de iniciar sesión hace 5 minutos, ¿en qué línea exacta del filtro se corta su acceso en el siguiente request?
4. **Inversión de dependencias (DIP)**: ¿Por qué crear la interfaz `domain/repository/UsuarioRepository` mejora tanto los tests (`@WebMvcTest`) como el acoplamiento de `UserDetailsServiceImpl` y los controladores?
5. **Seguridad vs usabilidad en formularios**: ¿Por qué `UpdateUserRequest` usa `@Pattern(regexp = "^$|.{8,72}")` en `password` en lugar de `@Size(min = 8, max = 72)`?
6. **Perfiles Spring**: ¿Cuál es la diferencia práctica entre definir `spring.profiles.default=dev` y `spring.profiles.active=dev` en `application.properties` cuando despliegas con `SPRING_PROFILES_ACTIVE=prod` o ejecutas `@ActiveProfiles("test")`?
