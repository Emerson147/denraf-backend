# Documentación Técnica y Guía de Estudio — Fase 4 (Clean Code, Validación de Borde, DTOs Java 21 y Endurecimiento Docker)

> **Proyecto**: `denraf-backend` (Spring Boot `3.5.11` · Java `21` · Hibernate `6.6` · Flyway `11.7.2` · PostgreSQL `16`)  
> **Alcance**: Protección anti-DoS y allowlist de ordenamiento en todos los endpoints paginados (`PaginationUtils`), corrección de `NullPointerException` en `Gasto.getCategoryLabel()` mediante enums de dominio (`CategoriaGasto`, `RolUsuario`), cierre de brechas `@Valid` en `ConfiguracionController` y DTOs de entrada, migración de 22 DTOs HTTP a `record` inmutables de Java 21 (reducción neta de 267 líneas de código repetitivo en archivos existentes) y endurecimiento de `Dockerfile` / `.dockerignore`.  
> **Compatibilidad**: Se conservaron el 100% de las rutas HTTP y nombres de propiedades JSON existentes para el frontend en producción.  
> **Verificación**: `./mvnw -o clean test` — **65 pruebas ejecutadas, 0 fallos, 0 errores, 0 omitidas**.

---

## 1. Mapa de Estudio e Ingeniería Inversa

Sigue este orden de lectura para reconstruir cada decisión técnica de la Fase 4:

| Objetivo de estudio | Orden de archivos a inspeccionar | Qué observar |
|---|---|---|
| **Defensa en paginación y `sortBy`** | `PaginationUtils.java` → `ProductoController.java` → `VentaController.java` → `ClienteController.java` → `MovimientoController.java` | Límites `page >= 0`, `1 <= size <= 100`, allowlist explícita por entidad JPA y mapeo de alias `category → categoria`. |
| **Enums de dominio y corrección de NPE** | `CategoriaGasto.java` → `Gasto.java` → `RegistrarGastoUseCase.java` → `RolUsuario.java` → `AuthController.java` → `VentaController.java` | Reemplazo de `switch` vulnerable a `null` por enum con `fromCode()`, y eliminación de strings mágicos de roles (`ADMIN`, `VENDOR`, `ROLE_ADMIN`). |
| **Validación completa en borde HTTP** | `ConfiguracionRequest.java` → `ConfiguracionController.java` → `ClienteRequest.java` → `GastoRequest.java` → `ProductoRequest.java` → `VentaRequest.java` → `MovimientoRequest.java` | Separación de DTO de entrada frente a modelo de dominio (`Configuracion`), `@Valid`, rangos numéricos (`taxPercent`, `exchangeRateUSD`), `@Email`, `@Pattern` y `@Size`. |
| **DTOs inmutables con `record` (Java 21)** | `dto/request/*.java` → `dto/response/*.java` → `UserSummaryResponse.java` → `mapper/*.java` | Eliminación de getters/setters manuales y `Map<String, String>` genéricos sin alterar un solo campo JSON. |
| **Contenedor productivo endurecido** | `Dockerfile` → `.dockerignore` → `docker-compose.yml` | Caché de capas Maven (`dependency:go-offline`), usuario no-root (`denraf`), `-XX:MaxRAMPercentage=75.0`, `exec` para propagar `SIGTERM`, `HEALTHCHECK` y limpieza del archivo duplicado `dockerignore`. |

---

## 2. Diagramas de Flujo y Despliegue

### 2.1 Pipeline Defensivo de Paginación (`PaginationUtils`)

Ilustra cómo se neutralizan solicitudes maliciosas o mal formadas antes de construir el `Pageable` que recibe Spring Data JPA:

```mermaid
flowchart TD
    REQ["HTTP GET ?page=P&size=S&sortBy=F&sortDir=D"] --> PCHK{"P < 0?"}
    PCHK -->|"Si"| P0["safePage = 0"]
    PCHK -->|"No"| PKEEP["safePage = P"]

    P0 --> SCHK{"S <= 0 o S > 100?"}
    PKEEP --> SCHK
    SCHK -->|"S <= 0"| SDEF["safeSize = 10 (DEFAULT_SIZE)"]
    SCHK -->|"S > 100"| SMAX["safeSize = 100 (MAX_SIZE anti-OOM)"]
    SCHK -->|"1..100"| SKEEP["safeSize = S"]

    SDEF --> ALIAS["Aplicar fieldAliases (ej: category -> categoria)"]
    SMAX --> ALIAS
    SKEEP --> ALIAS

    ALIAS --> ALLOW{"candidate en allowedSortFields?"}
    ALLOW -->|"Si"| SOK["safeSort = candidate"]
    ALLOW -->|"No"| SFB["safeSort = defaultSortField (createdAt)"]

    SOK --> DIR["Sort.by(safeSort) ASC solo si sortDir == 'asc', sino DESC"]
    SFB --> DIR
    DIR --> OUT["PageRequest.of(safePage, safeSize, sort)"]
```

---

### 2.2 Secuencia de Validación en Borde HTTP (`PUT /api/settings` y `POST /api/gastos`)

Muestra cómo Jakarta Bean Validation intercepta entradas inválidas antes de tocar los casos de uso y cómo el dominio garantiza seguridad ante nulos:

```mermaid
sequenceDiagram
    autonumber
    participant Client as Frontend / Cliente HTTP
    participant MVC as Spring MVC + Jackson
    participant Val as Jakarta Validator (@Valid)
    participant Ctrl as Controller (Configuracion / Gasto)
    participant UC as Use Case
    participant Advice as GlobalExceptionHandler

    Client->>MVC: PUT /api/settings (JSON con taxPercent=150, currency="BTC")
    MVC->>Val: Deserializar a ConfiguracionRequest (record) y validar restricciones
    alt Restricciones violadas
        Val-->>Advice: MethodArgumentNotValidException
        Advice-->>Client: HTTP 400 JSON {status: 400, errores: {taxPercent: ..., currency: ...}}
    else DTO valido
        Val->>Ctrl: Invocar metodo con ConfiguracionRequest inmutable (sin campo id)
        Ctrl->>UC: ejecutar(Configuracion mapeada)
        UC-->>Client: HTTP 200 OK
    end
```

---

### 2.3 Pipeline de Construcción Multi-Etapa y Ejecución Endurecida (`Dockerfile`)

Muestra la separación entre compilación con caché de dependencias y ejecución mínima con privilegios reducidos:

```mermaid
flowchart LR
    subgraph BUILD["Etapa 1: maven:3.9.9-eclipse-temurin-21"]
        B1["COPY pom.xml"] --> B2["RUN mvn -B dependency:go-offline (capa cacheable)"]
        B2 --> B3["COPY src ./src"]
        B3 --> B4["RUN mvn -B clean package -DskipTests"]
    end

    subgraph RUNTIME["Etapa 2: eclipse-temurin:21-jre-alpine"]
        R1["Crear grupo y usuario no-root (denraf)"] --> R2["COPY --chown=denraf:denraf app.jar"]
        R2 --> R3["USER denraf:denraf"]
        R3 --> R4["JAVA_OPTS (-XX:MaxRAMPercentage=75.0, G1GC, America/Lima)"]
        R4 --> R5["HEALTHCHECK (nc -z localhost 8080)"]
        R5 --> R6["ENTRYPOINT exec java $JAVA_OPTS -jar /app/app.jar"]
    end

    B4 -->|"Solo el JAR final"| R2
```

---

## 3. Casos de Estudio (Antes vs. Después)

### Caso 1 — DoS por paginación ilimitada y error `500` en `sortBy=category`

- **Problema (Antes)**:
  - Los 4 endpoints paginados (`GET /api/productos`, `GET /api/ventas`, `GET /api/clientes`, `GET /api/movimientos`) construían `PageRequest.of(page, size, Sort.by(sortBy))` directamente con los parámetros crudos del query string.
  - Un cliente podía enviar `?size=1000000` (agotando memoria heap y conexiones), `?page=-1` o `?sortBy=campoInexistente` (disparando excepciones internas o enumerando propiedades JPA).
  - Además, existía un bug silencioso en productos: el JSON expuesto al frontend usa el nombre **`category`**, pero el campo JPA en `ProductoEntity` se llama **`categoria`**. Si la tabla del frontend ordenaba por `category`, Hibernate lanzaba `PropertyReferenceException`.
- **Solución (Después)**:
  - `PaginationUtils.buildPageable(...)` centraliza la normalización: `page >= 0`, `1 <= size <= 100` (defecto `10`), allowlist estricta de propiedades válidas por entidad y mapa de aliases (`"category" → "categoria"` en `ProductoController`).
- **Lección de ingeniería**: Todo parámetro de paginación y ordenamiento que viene por query string es entrada no confiable; acotarlo en un utilitario único elimina DoS y desacopla los nombres de API de los nombres internos de entidades JPA.

---

### Caso 2 — `NullPointerException` en `Gasto.getCategoryLabel()` y strings mágicos de roles

- **Problema (Antes)**:
  - `Gasto.getCategoryLabel()` hacía `return switch (this.category) { ... };`. En Java, un `switch` sin rama `case null` lanza `NullPointerException` inmediatamente si `this.category` es `null`. Como `category` es opcional en `GastoRequest`, bastaba una ruta que construyera `Gasto` con categoría nula para tumbar la serialización del response.
  - `RegistrarGastoUseCase` usaba `LocalDateTime.now()` sin zona horaria explícita y no normalizaba cadenas en blanco (`"   "`).
  - Los roles `"ADMIN"`, `"VENDOR"` y `"ROLE_ADMIN"` estaban escritos como literales en `AuthController` y `VentaController` (en Fase 1 ya se había corregido el bug `"VENDEDOR"` vs `"VENDOR"`).
- **Solución (Después)**:
  - `CategoriaGasto` encapsula código, etiqueta legible y `fromCode(String)` resistente a nulos, espacios y mayúsculas; `Gasto.getCategoryLabel()` delega en él y nunca falla.
  - `RolUsuario` centraliza `ADMIN`, `VENDOR`, `authority()` y `fromString(String)`.

---

### Caso 3 — Brecha de validación en `PUT /api/settings` y límites faltantes en DTOs

- **Problema (Antes)**:
  - `ConfiguracionController.actualizarConfiguracion(@RequestBody Configuracion configuracion)` recibía directamente el modelo de dominio **sin `@Valid`**, permitiendo guardar `taxPercent = -50` o `taxPercent = 999`, `currency = "XYZ"`, `exchangeRateUSD = 0` o `lowStockThreshold = -10`.
  - `ClienteRequest` no validaba formato `@Email` ni longitudes `@Size`; `GastoRequest` no restringía `category`; `ProductoRequest`, `VentaRequest` y `MovimientoRequest` carecían de límites `@Size` y mantenían campos de suplantación (`userId`, `vendedorId`, `createdBy`) que el servidor ya ignoraba desde Fase 1.
- **Solución (Después)**:
  - Se creó `ConfiguracionRequest` (record con validación completa y sin campo `id`) validado con `@Valid` en `ConfiguracionController`.
  - Se completaron `@Email`, `@Pattern` y `@Size` en todos los Request DTOs y se retiraron los campos de suplantación ignorados (Jackson mantiene `FAIL_ON_UNKNOWN_PROPERTIES = false`, por lo que clientes antiguos que aún envíen esos campos siguen funcionando sin error).

---

### Caso 4 — Migración de 22 DTOs a Java 21 `record`

- **Problema (Antes)**:
  - Los DTOs de `infrastructure/web/dto` mezclaban clases manuales con 40–80 líneas de getters/setters (`AuthResponse`, `ClienteResponse`, `GastoResponse`, `MovimientoResponse`, `LiquidacionItemResponse`, `LiquidacionResumenResponse`, `VarianteResponse`), clases con `@Getter/@Setter` mutables y mapas sin tipo (`Map<String, String>` en `GET /api/auth/users`).
  - `GamificationController.GoalRequestDTO` exponía campos `public` mutables.
- **Solución (Después)**:
  - Todos los DTOs de entrada y salida planos (más el nuevo `UserSummaryResponse` y `GamificationController.GoalRequest`) pasaron a ser `record` inmutables de Java 21.
  - Resultado medido en `git diff --stat`: **reducción neta de 267 líneas** de código repetitivo con 100% de paridad en el JSON serializado.

---

### Caso 5 — Endurecimiento de `Dockerfile` y limpieza de `.dockerignore`

- **Problema (Antes)**:
  - Existía un archivo muerto vacío `dockerignore` (sin punto inicial) que Docker nunca leía, mientras `.dockerignore` no excluía `docs/`, `.env*` ni `docker-compose*.yml`.
  - `Dockerfile` copiaba `src/` antes de resolver dependencias (invalidando la caché de Maven en cada cambio de código), ejecutaba la aplicación como **`root`**, no definía límites de memoria para contenedores (`-XX:MaxRAMPercentage`) ni `HEALTHCHECK`.
- **Solución (Después)**:
  - Se eliminó `dockerignore` y se completó `.dockerignore` para evitar filtrar archivos `.env` o documentación al contexto de build.
  - `Dockerfile` ejecuta `mvn -B dependency:go-offline` antes de copiar `src/`, corre bajo el usuario no-root `denraf:denraf`, configura `JAVA_OPTS` con `-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Duser.timezone=America/Lima`, usa `exec java ...` para que el proceso Java reciba `SIGTERM` (PID 1) con apagado limpio, e incluye `HEALTHCHECK` TCP sobre el puerto `8080`.

---

## 4. Evolución Completa del Proyecto (Fases 0 a 4)

| Fase | Commit | Enfoque principal | Pruebas en verde |
|---|---|---|---:|
| **Fase 0 + 1** | `89d6374` | Toolchain Java 21/Lombok/Surefire, aislamiento `application-test`, JWT, RBAC, anti-IDOR, `GlobalExceptionHandler`, perfiles/secretos | 37 |
| **Fase 2** | `1f8f195` | Flyway `V1`/`V2`, secuencias atómicas, fix `@Version`, stock producto/variante, eventos `AFTER_COMMIT`, precisión `BigDecimal`, `JpaSpecificationExecutor` | 52 |
| **Fase 3** | `ea60685` | Ruptura de ciclo `domain → application`, puerto `ReporteExporter` + `CWE-1236`, `domain/service` puro, `LAZY` + `@BatchSize`/`@EntityGraph`, fin de N+1, `HexagonalArchitectureTest` | 60 |
| **Fase 4** | *(pendiente de commit)* | `PaginationUtils` (anti-DoS + allowlist + aliases), `CategoriaGasto`/`RolUsuario`, `@Valid` en `ConfiguracionRequest` y DTOs, 22 DTOs a Java 21 `record`, `Dockerfile` no-root | **65** |

### Inventario de suites activas (`./mvnw -o clean test`)

| Suite | Pruebas |
|---|---:|
| `SecurityAndExceptionHandlingWebMvcTest` | 14 |
| `RegistrarVentaUseCaseTest` | 10 |
| `LiquidacionServiceTest` | 6 |
| `ProductoLifecycleUseCaseTest` | 5 |
| `JwtServiceTest` | 5 |
| `PaginationAndValidationPhase4Test` *(nueva)* | 5 |
| `FinanzasYReportesPrecisionTest` | 4 |
| `CancelarVentaUseCaseTest` | 3 |
| `RegistrarMovimientoUseCaseTest` | 3 |
| `GamificationAndExportPhase3Test` | 3 |
| `HexagonalArchitectureTest` | 3 |
| `UserDetailsServiceImplTest` | 3 |
| `ReporteExporterAdapterTest` | 1 |
| **Total suite offline** *(+ `ApplicationTests` `@Tag("integration")`)* | **65** |

---

## 5. Preguntas de Autoevaluación para Estudio

1. **¿Por qué `PaginationUtils` aplica una allowlist explícita por controlador en lugar de confiar únicamente en capturar `PropertyReferenceException` en `GlobalExceptionHandler`?**  
   *Pista*: Distingue entre evitar un HTTP `500` y evitar que un cliente ordene por campos internos, relaciones no indexadas o columnas sensibles de la entidad JPA.

2. **¿Por qué el alias `"category" → "categoria"` vive en `ProductoController` y no dentro de `ProductoEntity`?**  
   *Pista*: Revisa cómo el contrato JSON externo (`category`) difiere del nombre de columna/campo JPA (`categoria`), y por qué el adaptador web es el único lugar responsable de traducir el lenguaje HTTP al modelo interno.

3. **¿Por qué eliminar campos como `userId` o `vendedorId` de `VentaRequest` y `GastoRequest` NO rompe clientes antiguos del frontend que todavía los envían en el JSON?**  
   *Pista*: Revisa el comportamiento por defecto de Jackson (`DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES = false`) en Spring Boot y compáralo con la claridad de tu contrato OpenAPI.

4. **¿Qué diferencia práctica existe entre `ENTRYPOINT ["sh", "-c", "java ..."]` y `ENTRYPOINT ["sh", "-c", "exec java ..."]` dentro de un contenedor Docker?**  
   *Pista*: Investiga cómo recibe el PID 1 la señal `SIGTERM` durante `docker stop` o un rolling deploy, y por qué sin `exec` el shell `sh` absorbe la señal y Spring Boot no ejecuta su cierre ordenado (`graceful shutdown`).

5. **¿Por qué en `Dockerfile` se copia `pom.xml` y se ejecuta `mvn dependency:go-offline` ANTES de copiar `src/`?**  
   *Pista*: Analiza cómo funciona la invalidación de capas en Docker BuildKit cuando cambia un archivo `.java` frente a cuando cambia `pom.xml`.

6. **¿Qué ventaja concreta tienen los `record` de Java 21 frente a clases DTO con `@Getter/@Setter` en la capa web?**  
   *Pista*: Considera inmutabilidad tras la deserialización, igualdad estructural automática (`equals`/`hashCode`), concisión de lectura y ausencia de dependencias de generación de bytecode en DTOs de transporte.
