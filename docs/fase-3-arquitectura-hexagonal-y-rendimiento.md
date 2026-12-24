# Documentación Técnica y Guía de Estudio — Fase 3 (Arquitectura Hexagonal Real y Eliminación de Cuellos de Botella N+1)

> **Proyecto**: `denraf-backend` (Spring Boot `3.5.11` · Java `21` · Hibernate `6.6` · PostgreSQL `16`)  
> **Alcance**: Ruptura del ciclo `domain → application`, extracción de Apache POI / OpenPDF / OpenCSV a adaptadores en `infrastructure/export` detrás del puerto `ReporteExporter`, purificación de `domain/service` sin anotaciones de Spring, casos de uso dedicados para Liquidación y Gamificación, eliminación de consultas N+1 y escaneos completos de tablas (`LiquidacionService`, `Leaderboard`, `ObtenerProductosUseCase`, `GamificationDomainService`, `ObtenerDashboardUseCase`), migración `FetchType.EAGER → LAZY` con `@BatchSize(size = 50)` y `@EntityGraph`, seeder idempotente por clave y pruebas automatizadas de arquitectura hexagonal.  
> **Compatibilidad**: Se conservaron el 100% de las rutas HTTP y contratos JSON existentes para el frontend en producción.  
> **Verificación**: `./mvnw -o clean test` — **60 pruebas ejecutadas, 0 fallos, 0 errores, 0 omitidas**.

---

## 1. Mapa de Estudio e Ingeniería Inversa

Sigue este orden de lectura para reconstruir cada decisión arquitectónica y de rendimiento de la Fase 3:

| Objetivo de estudio | Orden de archivos a inspeccionar | Qué observar |
|---|---|---|
| **Fronteras hexagonales verificables** | `HexagonalArchitectureTest.java` → `Dashboard.java` → `DomainServiceConfig.java` | Cómo se impide por compilación/test que `domain` importe Spring/JPA/`application`, que `application` importe POI/PDF/CSV o `infrastructure`, y que `web` saltee casos de uso. |
| **Puerto y adaptadores de exportación** | `ReporteExporter.java` → `ExportarReporteUseCase.java` → `ReporteExporterAdapter.java` → `ExcelReporteExporter.java` / `PdfReporteExporter.java` / `CsvReporteExporter.java` | Inversión de dependencias (DIP), encapsulación package-private de librerías de terceros, lectura dinámica de `Configuracion` y mitigación de CSV/Excel Formula Injection (`CWE-1236`). |
| **Liquidación de `O(2P)` escaneos a 2 consultas** | `EstadoLiquidacion.java` → `ProductoVentaResumen.java` → `VentaJpaRepository.java` → `LiquidacionService.java` → `ObtenerLiquidacionUseCase.java` → `LiquidacionController.java` | Eliminación de 4 clases `Estrategia*` sobre-diseñadas, agregación JPQL con `GROUP BY`, `Clock` inyectable para pruebas deterministas y separación de capas. |
| **Hibernate `LAZY`, `@BatchSize` y `@EntityGraph`** | `VentaEntity.java` → `VentaJpaRepository.java` → `VentaRepositoryAdapter.java` → `UserAchievementEntity.java` → `UserAchievementJpaRepository.java` | Cuándo usar `@EntityGraph` (consultas no paginadas) y cuándo usar `@BatchSize(size = 50)` (consultas `Pageable` / `LIMIT`) para evitar la trampa `HHH90003004`. |
| **Eliminación de N+1 en catálogo, dashboard y gamificación** | `ObtenerProductosUseCase.java` → `VarianteJpaRepository.java` → `ObtenerDashboardUseCase.java` → `GamificationDomainService.java` → `GestionarGamificacionUseCase.java` | Carga batch `IN (...)`, borrado bulk `@Modifying`, ventana temporal acotada en Dashboard, leaderboard en 3 consultas fijas y escrituras diferenciales en logros/stats. |
| **Determinismo e idempotencia operativa** | `ConfiguracionJpaRepository.java` → `ConfiguracionRepositoryAdapter.java` → `AchievementSeeder.java` | Singleton determinista (`ORDER BY id ASC`), perfil `!test` y siembra idempotente por clave individual. |

---

## 2. Diagramas UML y de Flujo Arquitectónico

### 2.1 Grafo de Dependencias Hexagonal (Antes vs. Después)

Muestra cómo se eliminaron el ciclo `domain → application`, el acoplamiento de `application` a librerías de exportación, el uso de `@Service`/`@Transactional` dentro de `domain/service`, y los accesos directos desde controladores HTTP:

```mermaid
flowchart TD
    subgraph ANTES["Antes de Fase 3 (Fronteras Rotas)"]
        direction TB
        A_CTRL["Liquidacion / Gamification Controllers"] --> A_DS["domain.service (con @Service/@Transactional)"]
        A_CTRL --> A_REPO["domain.repository (4 repos en controller)"]
        A_DOM["Dashboard (domain.model)"] -->|"CICLO INVERTIDO"| A_APP["ObtenerDashboardUseCase (application)"]
        A_EXP["ExportarReporteUseCase (582 lineas)"] --> A_LIBS["Apache POI + OpenPDF + OpenCSV + java.awt"]
    end

    subgraph DESPUES["Despues de Fase 3 (Hexagonal Verificada)"]
        direction TB
        D_WEB["infrastructure.web (Controllers + Mappers)"] --> D_APP["application.usecase (@Transactional)"]
        D_APP --> D_DOM["domain.model + domain.service (Java puro)"]
        D_APP --> D_PORTS["domain.port + domain.repository"]
        D_INFRA_P["infrastructure.persistence (JPA Adapters)"] -.->|"implements"| D_PORTS
        D_INFRA_E["infrastructure.export (POI/PDF/CSV Adapters)"] -.->|"implements"| D_PORTS
        D_CFG["config.DomainServiceConfig (@Bean)"] --> D_DOM
    end
```

---

### 2.2 Diagrama de Clases — Puerto `ReporteExporter` y Adaptadores

Ilustra la inversión de dependencias aplicada a la generación de archivos binarios (`XLSX`, `PDF`, `CSV`), manteniendo a `ExportarReporteUseCase` con 56 líneas puras de orquestación y a los exportadores concretos ocultos a nivel de paquete (`package-private`):

```mermaid
classDiagram
    class ExportarReporteUseCase {
        -ReporteExporter reporteExporter
        -ConfiguracionRepository configuracionRepository
        +exportarExcel(ReporteVentas) byte[]
        +exportarPDF(ReporteVentas) byte[]
        +exportarCSV(ReporteVentas) byte[]
        -resolverContexto() ExportContext
    }

    class ReporteExporter {
        <<interface - domain.port>>
        +exportarExcel(ReporteVentas, String, String) byte[]
        +exportarPdf(ReporteVentas, String, String) byte[]
        +exportarCsv(ReporteVentas, String, String) byte[]
    }

    class ReporteExporterAdapter {
        <<infrastructure.export - public>>
        -ExcelReporteExporter excelExporter
        -PdfReporteExporter pdfExporter
        -CsvReporteExporter csvExporter
        +exportarExcel(...) byte[]
        +exportarPdf(...) byte[]
        +exportarCsv(...) byte[]
    }

    class ExcelReporteExporter {
        <<package-private>>
        ~export(ReporteVentas, String, String) byte[]
        ~safeExcelText(String) String
    }

    class PdfReporteExporter {
        <<package-private>>
        ~export(ReporteVentas, String, String) byte[]
    }

    class CsvReporteExporter {
        <<package-private>>
        ~export(ReporteVentas, String, String) byte[]
        ~safe(String) String
    }

    ExportarReporteUseCase --> ReporteExporter : depende del puerto
    ReporteExporter <|.. ReporteExporterAdapter : implementa
    ReporteExporterAdapter --> ExcelReporteExporter
    ReporteExporterAdapter --> PdfReporteExporter
    ReporteExporterAdapter --> CsvReporteExporter
```

---

### 2.3 Diagrama de Secuencia — `LiquidacionService` (Explosión `2 × P` vs. Agregación SQL)

Contrasta el comportamiento anterior con la agregación JPQL implementada en `VentaJpaRepository.findResumenVentasPorProducto`:

```mermaid
sequenceDiagram
    autonumber
    participant Ctrl as LiquidacionController
    participant UC as ObtenerLiquidacionUseCase
    participant Dom as LiquidacionService
    participant PRepo as ProductoRepository
    participant VRepo as VentaRepository (PostgreSQL)

    Note over Ctrl,VRepo: ANTES: Con P=200 productos y 1000 ventas -> 401 queries (400 findAll + 1 findByStatus)
    Note over Ctrl,VRepo: DESPUES: Siempre exactamente 2 queries, independiente de P o del volumen de ventas

    Ctrl->>UC: obtenerCompleta()
    UC->>Dom: calcularLiquidacion()
    Dom->>PRepo: findByStatus("active")
    PRepo-->>Dom: List<Producto> (P activos)
    alt productos vacio
        Dom-->>UC: List.of() (0 consultas a ventas)
    else productos activos presentes
        Dom->>VRepo: findResumenVentasPorProducto(hace30Dias)
        Note right of VRepo: SELECT productId, MAX(createdAt), SUM(CASE WHEN >= hace30Dias THEN qty ELSE 0 END) GROUP BY productId
        VRepo-->>Dom: List<ProductoVentaResumen>
        Dom->>Dom: Indexar en Map<UUID, ProductoVentaResumen> en memoria O(P)
        Dom->>Dom: Calcular dias, ferias (Jue/Dom), precios y EstadoLiquidacion.desdeFerias()
        Dom-->>UC: List<LiquidacionProducto> ordenada por urgencia
    end
    UC->>Dom: calcularResumen(items)
    UC-->>Ctrl: LiquidacionCompleta(resumen, items)
```

---

### 2.4 Flujo de Estrategia de Carga en Hibernate — Evitando `EAGER` y `HHH90003004`

Explica por qué se combinan `FetchType.LAZY`, `@EntityGraph` y `@BatchSize(size = 50)` según el tipo de consulta:

```mermaid
flowchart TD
    Q["Consulta sobre VentaEntity (items = FetchType.LAZY + @BatchSize 50)"] --> T{"¿La consulta usa Pageable o LIMIT?"}
    T -->|"No (findById, findByStatus, findByFecha, findCompletedByVendedorOrUserId)"| EG["Usa @EntityGraph(attributePaths = items)"]
    EG --> SQL1["1 sola consulta SQL con LEFT JOIN"]
    T -->|"Si (findAll Paginado, findByFiltros, findTop10)"| BS["Sin @EntityGraph (evita HHH90003004)"]
    BS --> SQL2["Query 1: SELECT ... LIMIT N OFFSET M en PostgreSQL"]
    SQL2 --> SQL3["Query 2: SELECT * FROM venta_items WHERE sale_id IN (?, ?, ... hasta 50)"]
    SQL3 --> OK["Paginacion real en BD + cero N+1 + cero paginacion en memoria"]
```

---

## 3. Casos de Estudio (Antes vs. Después)

### Caso 1 — Ruptura del ciclo `domain → application`, purificación de `domain/service` y Fitness Test

- **Problema (Antes)**:
  1. `Dashboard.java` (en `domain.model`) importaba `ObtenerDashboardUseCase.ProductoRentable` y `ObtenerDashboardUseCase.ProyeccionSemana` (en `application.usecase.dashboard`), creando un ciclo de paquetes entre núcleo de negocio y capa de aplicación.
  2. `LiquidacionService` y `GamificationDomainService` usaban `@Service` y `@Transactional` directamente en `domain/service`, acoplando el dominio al contenedor de Spring.
  3. `LiquidacionController` y `GamificationController` llamaban directamente a `domain/service` y a 4 repositorios, mezclando reglas de filtrado (`"CONGELADO".equals(...)`) y orquestación transaccional dentro del controlador HTTP.
- **Solución (Después)**:
  1. `ProductoRentable` y `ProyeccionSemana` se movieron como records públicos dentro de `Dashboard.java`, y `ResumenLiquidacion` pasó a `domain.model.ResumenLiquidacion`.
  2. `LiquidacionService` y `GamificationDomainService` pasaron a ser clases Java puras con `Clock` inyectable, registradas como beans desde `config/DomainServiceConfig.java`.
  3. Se crearon `ObtenerLiquidacionUseCase` y `GestionarGamificacionUseCase` para concentrar las fronteras `@Transactional` y la orquestación de aplicación.
  4. `HexagonalArchitectureTest` escanea `src/main/java/com/emersondev` con `java.nio.file.Files.walk` (sin dependencias externas) y falla el build si alguien vuelve a introducir una importación prohibida entre capas.
- **Lección de ingeniería**: La arquitectura hexagonal solo sobrevive al paso del tiempo cuando las fronteras son verificadas automáticamente en cada ejecución de pruebas (Architectural Fitness Functions).

---

### Caso 2 — Extracción de exportadores (`POI` / `OpenPDF` / `OpenCSV`) y mitigación de `CWE-1236`

- **Problema (Antes)**:
  - `ExportarReporteUseCase` tenía **582 líneas** con `org.apache.poi.*`, `com.lowagie.text.*`, `com.opencsv.*` y `java.awt.Color` dentro de `application`.
  - Contenía 4 defectos latentes:
    1. **Fuente sobreescrita en Excel**: `headerFont.setFontHeightInPoints((short) 11)` se pisaba al reutilizar o declarar encabezados, y hardcodeaba `"DENRAF"` y `"S/"` ignorando `Configuracion`.
    2. **Fuga de recurso en PDF**: `doc.close()` no estaba dentro de `finally`; ante una excepción durante el llenado, el documento quedaba abierto.
    3. **BOM UTF-8 fuera de orden en CSV**: escribir el BOM al `ByteArrayOutputStream` después de crear el `OutputStreamWriter` con buffer podía corromper el encabezado UTF-8 en Excel.
    4. **CSV / Excel Formula Injection (`CWE-1236`)**: si un nombre de producto, categoría o vendedor comenzaba con `=`, `+`, `-`, `@`, `\t` o `\r` (por ejemplo, `=CMD|' /C calc'!A0`), Excel lo interpretaba como fórmula ejecutable al abrir el reporte.
- **Solución (Después)**:
  - Se creó el puerto `domain/port/ReporteExporter` y los adaptadores `ExcelReporteExporter`, `PdfReporteExporter`, `CsvReporteExporter` (encapsulados como `package-private`) coordinados por `ReporteExporterAdapter`.
  - `ExportarReporteUseCase` quedó en **56 líneas**: lee `businessName` y `currency` desde `ConfiguracionRepository` y delega al puerto.
  - Se corrigió el cierre seguro `try/finally` en PDF, se escribe el BOM `0xEF 0xBB 0xBF` antes de instanciar `OutputStreamWriter`, y `safeExcelText()` prefija con `'` toda celda textual potencialmente peligrosa tanto en Excel como en CSV.

---

### Caso 3 — De `2 × P` escaneos completos en `LiquidacionService` a 2 consultas fijas

- **Problema (Antes)**:
  - `LiquidacionService.calcularLiquidacion()` cargaba `P` productos activos y, **para cada producto**, llamaba dos veces a `ventaRepository.findAll()` (`calcularDiasSinVender` y `calcularRotacionPorFeria`). Con 200 productos y 2,000 ventas, una sola petición `GET /api/liquidacion` ejecutaba **400 escaneos completos de la tabla `ventas` + sus ítems `EAGER`** y transfiría 800,000 filas de venta por red.
  - Además, existían 4 clases (`EstrategiaLiquidacion`, `EstrategiaActivo`, `EstrategiaLento`, `EstrategiaCongelado`) registradas como `@Component` únicamente para asignar una cadena (`"ACTIVO"`, `"LENTO"`, `"CONGELADO"`) según un rango entero, duplicando además constantes muertas (`DIAS_POR_FERIA`, `FERIAS_UMBRAL_*`).
- **Solución (Después)**:
  - Se eliminaron las 4 clases `Estrategia*` y se reemplazaron por el enum `EstadoLiquidacion.desdeFerias(int)` (una función pura de 8 líneas, sin estado ni acoplamiento a Spring).
  - Se creó la consulta agregada `VentaJpaRepository.findResumenVentasPorProducto(LocalDateTime hace30Dias)` que devuelve `ProductoVentaResumen(productId, ultimaVenta, unidadesUltimos30Dias)` agrupado por `productId` en PostgreSQL.
  - Resultado: **2 consultas SQL totales** (`productos activos` + `agregación por producto`), sin importar cuántos productos o ventas históricas existan.

---

### Caso 4 — `FetchType.LAZY` + `@BatchSize` + `@EntityGraph`, variantes batch y Dashboard acotado

- **Problema (Antes)**:
  1. `VentaEntity.items` y `UserAchievementEntity.achievement` usaban `FetchType.EAGER`, forzando joins/queries extra incluso cuando no eran necesarios y disparando `N` subconsultas al listar ventas paginadas.
  2. `ObtenerProductosUseCase.cargarVariantes()` ejecutaba `varianteRepository.findByProductId(p.getId())` dentro de un `forEach` (**1 + N queries por página**). Además, `ProductoController.crear` y `actualizar` volvían a consultar `obtenerPorId(...)` innecesariamente, y `VarianteJpaRepository.deleteByProductId` ejecutaba un `SELECT` previo + `N` `DELETE` individuales.
  3. `ObtenerDashboardUseCase` descargaba **todo el historial de ventas completadas de la base de datos** (`findByStatus("completed")`) en cada carga del dashboard.
- **Solución (Después)**:
  1. `VentaEntity.items` pasó a `FetchType.LAZY` + `@BatchSize(size = 50)`. Las consultas no paginadas usan `@EntityGraph(attributePaths = "items")`; las paginadas (`findAll`, `findByFiltros`, `findTop10`) omiten `@EntityGraph` para evitar `HHH90003004` y cargan todos los ítems de la página en 1 sola sentencia `WHERE sale_id IN (...)`.
  2. `UserAchievementEntity.achievement` pasó a `FetchType.LAZY` con `@EntityGraph(attributePaths = "achievement")` en los métodos de lectura.
  3. `ObtenerProductosUseCase` carga todas las variantes de la página en **1 sola consulta** `findByProductIds(Collection<UUID>)`; `VarianteJpaRepository.deleteByProductId` usa `@Modifying @Query("DELETE ...")` (1 sola sentencia SQL); `ProductoController` reutiliza el agregado ya sincronizado por `CrearProductoUseCase` y `ActualizarProductoUseCase`.
  4. `ObtenerDashboardUseCase` consulta únicamente la ventana acotada `findByStatusAndFecha("completed", fechaMinima, ahora)` y los últimos 10 registros con `findTopByStatusOrderByCreatedAtDesc("completed", 10)`.

---

### Caso 5 — Gamificación sin N+1, escrituras diferenciales, `AchievementSeeder` y `Configuracion` determinista

- **Problema (Antes)**:
  1. `GET /api/gamification/leaderboard` hacía `1` query de usuarios + por cada usuario `1` query a `user_stats` + `1` query a `user_achievements` (con `achievement` `EAGER`): `1 + U × (2 + A)` consultas SQL.
  2. `GamificationDomainService.verificarLogros` cargaba **todas las ventas completadas del negocio** (`findByStatus("completed")`) para filtrar en memoria las de un solo vendedor, guardaba todos los logros en cada venta (aunque su progreso no hubiera cambiado) y leía + guardaba `UserStats` una vez por cada logro desbloqueado más otra vez al final.
  3. `inicializarLogrosUsuario` consultaba `findByUserIdAndKey` en un bucle por cada logro global, y `metaMensual.endDate` quedaba a las `00:00:00` del último día del mes (marcando fallida cualquier meta si se vendía durante el último día del mes).
  4. `AchievementSeeder` solo corría si la tabla estaba vacía (no agregaba logros nuevos a despliegues existentes) y se ejecutaba también bajo el perfil `test`.
  5. `ConfiguracionRepositoryAdapter` usaba `findAll().stream().findFirst()`, orden no determinista bajo PostgreSQL MVCC si existiera más de una fila.
- **Solución (Después)**:
  1. `GestionarGamificacionUseCase.obtenerLeaderboard()` ejecuta exactamente **3 consultas fijas**: `usuarioRepository.findAllActivos()`, `userStatsRepository.findAll()` y `achievementRepository.countUnlockedByUser()` (`GROUP BY user_id`).
  2. `GamificationDomainService.verificarLogros` usa `ventaRepository.findCompletedByVendedorOrUserId(userId)`, persiste únicamente los logros cuyo progreso o desbloqueo cambió, acumula `puntosGanados` y guarda `UserStats` **una sola vez**.
  3. `inicializarLogrosUsuario` carga las claves existentes del usuario en 1 consulta y `metaMensual.endDate` se fija a las `23:59:59` del último día del mes.
  4. `AchievementSeeder` ahora lleva `@Profile("!test")`, `@Transactional` e inserta idempotentemente cada logro ausente (`!existsByKey(...)`).
  5. `ConfiguracionRepositoryAdapter` usa `findFirstByOrderByIdAsc()`.

---

## 4. Inventario de Pruebas Automatizadas (60 pruebas en verde)

| Suite de prueba | Pruebas | Cobertura principal |
|---|---:|---|
| `HexagonalArchitectureTest` *(nueva)* | 3 | Reglas de aislamiento de `domain`, `application` e `infrastructure/web`. |
| `GamificationAndExportPhase3Test` *(nueva)* | 3 | Consulta acotada por vendedor, escrituras diferenciales de logros/stats, inicialización batch, fin de mes `23:59:59` y leaderboard en 3 queries. |
| `ReporteExporterAdapterTest` *(nueva)* | 1 | Generación válida de XLSX (4 hojas), PDF (`%PDF-`) y CSV (BOM UTF-8), uso de `Configuracion` y neutralización `CWE-1236`. |
| `LiquidacionServiceTest` *(actualizada)* | 6 | Clasificación con `Clock` fijo y 1 sola consulta agregada (`never().findAll()`), cálculo de ferias, null-safety de precios y resumen financiero. |
| `ProductoLifecycleUseCaseTest` *(ampliada)* | 5 | Integridad de variantes en PUT, borrado seguro, `@Version = null` y carga batch de variantes en `ObtenerProductosUseCase` (1 sola consulta `IN`). |
| `FinanzasYReportesPrecisionTest` *(actualizada)* | 4 | Precisión `BigDecimal`, promedio móvil por `LocalDate`, `VentaMapper` mutable y consulta acotada en Dashboard (`never().findByStatus`). |
| `RegistrarVentaUseCaseTest` | 10 | Stock, variantes, descuentos, impuestos, secuencias y publicación de evento post-commit. |
| `CancelarVentaUseCaseTest` | 3 | Restauración de variante + producto y reversión de LTV/tier. |
| `RegistrarMovimientoUseCaseTest` | 3 | Sincronización de stock al padre, costo por delta en ajustes y validaciones. |
| `SecurityAndExceptionHandlingWebMvcTest` *(actualizada)* | 14 | RBAC, JWT, anti-IDOR, anti-spoofing, sanitización de `Content-Disposition` y respuestas JSON de error. |
| `JwtServiceTest` | 5 | Firma HMAC, claims, expiración y manipulación de tokens. |
| `UserDetailsServiceImplTest` | 3 | Carga de usuarios activos e inhabilitados. |
| **Total suite offline (`./mvnw -o clean test`)** | **60** | **0 fallos · 0 errores · 0 omitidas** *(+ `ApplicationTests` etiquetada `@Tag("integration")`)* |

---

## 5. Preguntas de Autoevaluación para Estudio

1. **¿Por qué `VentaJpaRepository` usa `@EntityGraph(attributePaths = "items")` en `findById` y `findByStatus`, pero NO en `findByFiltros(..., Pageable)`?**  
   *Pista*: Revisa qué ocurre en Hibernate (`HHH90003004`) cuando combinas un `JOIN FETCH` de una colección `@OneToMany` con `LIMIT/OFFSET`, y cómo `@BatchSize(size = 50)` lo resuelve en 2 consultas SQL sin paginar en memoria.

2. **¿Por qué `VentaRepositoryAdapter` lleva `@Transactional(readOnly = true)` a nivel de clase tras cambiar `items` a `FetchType.LAZY`?**  
   *Pista*: Piensa qué sucede si un caller ejecuta un método de lectura del repositorio fuera de un caso de uso transaccional y `VentaMapper.toDomain()` intenta iterar `entity.getItems()`.

3. **¿Cuál es el riesgo de seguridad mitigado por `ExcelReporteExporter.safeExcelText()` y por qué debe aplicarse tanto en CSV como en XLSX?**  
   *Pista*: Investiga **CWE-1236 (Improper Neutralization of Formula Elements)** cuando una hoja de cálculo abre celdas que comienzan con `=`, `+`, `-` o `@`.

4. **¿Por qué reemplazamos `EstrategiaLiquidacion` y sus 3 beans `@Component` por `EstadoLiquidacion.desdeFerias(int)`?**  
   *Pista*: Evalúa el patrón Strategy frente a un enum con lógica pura cuando el comportamiento solo mapea rangos de un entero a un valor fijo y no requiere polimorfismo extensible ni estado externo.

5. **¿Por qué `LiquidacionService` y `GamificationDomainService` aceptan un `Clock` en su constructor?**  
   *Pista*: Analiza cómo cambia la confiabilidad de las pruebas de fechas (conteo de jueves/domingos, rachas diarias, fin de mes a las `23:59:59`) cuando se elimina la dependencia oculta a `LocalDateTime.now()`.

6. **¿Qué ventaja práctica ofrece `HexagonalArchitectureTest` usando `Files.walk` en lugar de confiar en revisiones manuales de Pull Requests?**  
   *Pista*: Considera cómo un test de 80 líneas sin dependencias externas convierte las reglas arquitectónicas en un contrato ejecutable que falla en milisegundos durante `./mvnw test`.
