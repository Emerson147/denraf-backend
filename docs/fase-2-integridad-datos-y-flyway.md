# Documentación Técnica y Guía de Estudio — Fase 2 (Integridad de Datos, Inventario, Finanzas y Flyway)

> **Proyecto**: `denraf-backend` (Spring Boot `3.5.11` · Java `21` · Hibernate `6.6` · Flyway `11.7.2` · PostgreSQL `16`)  
> **Alcance**: Migraciones versionadas con Flyway, secuencias atómicas, corrección de `@Version`, sincronización de stock producto/variante en ventas, cancelaciones, edición de productos y movimientos, desacoplamiento transaccional post-commit, precisión financiera `BigDecimal` y paginación dinámica con `JpaSpecificationExecutor`.  
> **Compatibilidad**: Se conservaron todas las rutas y contratos JSON existentes (`VarianteRequest.id` y `VentaItemResponse.varianteId` son campos opcionales/aditivos).  
> **Verificación**: `./mvnw -o clean test` — **52 pruebas ejecutadas, 0 fallos, 0 errores, 0 warnings de APIs deprecadas**.

---

## 1. Mapa de Estudio e Ingeniería Inversa

Sigue este orden de lectura para reconstruir cada decisión técnica de la Fase 2:

| Objetivo de estudio | Orden de archivos a inspeccionar | Qué observar |
|---|---|---|
| **Migraciones seguras en BD existente** | `src/main/resources/db/migration/V1__baseline_schema.sql` → `V2__integrity_indexes_sequences_and_audit.sql` → `application.properties` | Uso de `baseline-on-migrate=true`, `ddl-auto=validate`, backfill de `version`, secuencias `setval` e índices en FKs. |
| **Invariantes del dominio** | `Producto.java` → `Variante.java` → `Cliente.java` → `Venta.java` → `MovimientoInventario.java` | Validación de cantidades, descuentos `0 <= discount <= subtotal`, excepciones de dominio (`StockInsuficienteException`) y `revertirCompra()`. |
| **Checkout sin sobreventa ni `UnexpectedRollback`** | `RegistrarVentaUseCase.java` → `VentaRegistradaEvent.java` → `GamificationVentaEventListener.java` | Agregación de cantidades para ítems duplicados, validación `variante.productId == producto.id`, costo histórico `unitCost` y evento `AFTER_COMMIT`. |
| **Reversión íntegra de ventas** | `VentaItemEntity.java` → `VentaMapper.java` → `CancelarVentaUseCase.java` | Persistencia de `variante_id`, lista mutable `ArrayList` para `@OneToMany`, restauración de variante + producto y reversión de LTV/tier. |
| **Edición segura de productos y movimientos** | `VarianteRequest.java` → `ProductoDtoMapper.java` → `ActualizarProductoUseCase.java` → `EliminarProductoUseCase.java` → `RegistrarMovimientoUseCase.java` | Diferencia entre `variants = null` (no tocar) y `variants = [...]` (sincronizar preservando `id` y `@Version`), delta de stock al padre y borrado protegido. |
| **Precisión financiera y paginación real** | `ObtenerDashboardUseCase.java` → `ObtenerReporteUseCase.java` → `VentaRepositoryAdapter.java` → `MovimientoRepositoryAdapter.java` | Eliminación de `.intValue()`, promedio móvil ordenado por `LocalDate`, `BigDecimal` exacto y `JpaSpecificationExecutor` sin nulos sin tipo en PostgreSQL. |

---

## 2. Diagramas UML, ERD y Flujos del Sistema

### 2.1 Modelo Entidad-Relación (ERD) — Integridad, `@Version`, Costo Histórico e Índices

Muestra las entidades centrales modificadas en Fase 2 y las columnas clave añadidas en la migración `V2`:

```mermaid
erDiagram
    PRODUCTOS ||--o{ VARIANTES : "tiene (product_id indexado)"
    VENTAS ||--|{ VENTA_ITEMS : "contiene (sale_id indexado)"
    CLIENTES ||--o{ VENTAS : "realiza (customer_id indexado)"
    PRODUCTOS ||--o{ MOVIMIENTOS_INVENTARIO : "registra"

    PRODUCTOS {
        uuid id PK
        string name
        numeric price
        numeric cost
        int stock
        string status
        bigint version "Optimistic Lock (null en alta)"
    }

    VARIANTES {
        uuid id PK
        uuid product_id "IDX"
        string size
        string color
        int stock
        bigint version "Optimistic Lock (null en alta)"
    }

    VENTAS {
        uuid id PK
        string sale_number UK "venta_number_seq"
        uuid vendedor_id "IDX"
        uuid customer_id "IDX"
        numeric subtotal
        numeric discount
        numeric tax
        numeric total
        string status "IDX (status, created_at)"
        bigint version "Evita doble cancelacion"
    }

    VENTA_ITEMS {
        uuid id PK
        uuid sale_id FK "IDX"
        uuid product_id "IDX"
        uuid variante_id "NUEVO + IDX"
        int quantity
        numeric unit_price
        numeric unit_cost "NUEVO (costo historico)"
        numeric subtotal
    }

    CLIENTES {
        uuid id PK
        string phone "IDX"
        numeric total_purchases "precision 12,2"
        string tier "IDX"
        bigint version "Evita lost update LTV"
    }

    MOVIMIENTOS_INVENTARIO {
        uuid id PK
        string movement_number UK "entrada/ajuste seq"
        string type "IDX"
        uuid product_id "IDX"
        uuid variante_id
        int quantity_before
        int quantity_after
        numeric unit_cost "precision 12,2"
        numeric total_cost "delta en ajuste"
    }
```

---

### 2.2 Diagrama de Secuencia — Registro de Venta y Evento Post-Commit

Ilustra cómo se garantiza atomicidad del stock y la venta, eliminando consultas duplicadas y aislando gamificación para evitar `UnexpectedRollbackException`:

```mermaid
sequenceDiagram
    autonumber
    participant Ctrl as VentaController
    participant UC as RegistrarVentaUseCase (@Transactional)
    participant Inv as Producto / Variante Repo
    participant Cfg as ConfiguracionRepository
    participant VRepo as VentaRepository
    participant CRepo as ClienteRepository
    participant Bus as ApplicationEventPublisher
    participant Gam as GamificationVentaEventListener (AFTER_COMMIT + REQUIRES_NEW)

    Ctrl->>UC: ejecutar(venta)
    UC->>Inv: Carga cada Producto y Variante UNA sola vez en Map
    UC->>UC: Valida activo, propiedad variante-producto y suma cantidades duplicadas
    UC->>UC: Valida stock agregado (variante y producto)
    alt Stock insuficiente o variante ajena o descuento invalido
        UC-->>Ctrl: StockInsuficienteException (400) / IllegalArgumentException (400)
    else Todo valido
        UC->>Cfg: obtenerConfiguracionGlobal() -> taxPercent (default 18%)
        UC->>UC: calcularSubtotal() + calcularTotal(taxPercent) + snapshot unitCost
        UC->>VRepo: nextSaleSequence() -> nextval('venta_number_seq')
        UC->>Inv: descontarStock() y save() sobre entidades ya cargadas
        UC->>VRepo: save(venta) [persiste variante_id y unit_cost]
        opt customerId != null
            UC->>CRepo: registrarCompra(total) y save(cliente) [@Version]
        end
        UC->>Bus: publishEvent(VentaRegistradaEvent)
        Note over UC: COMMIT de transaccion principal (venta + stock + LTV)
        UC-->>Ctrl: 201 Created VentaResponse
        Bus->>Gam: onVentaRegistrada(event) [nueva transaccion REQUIRES_NEW]
        Note over Gam: Si gamificacion falla, la venta YA esta confirmada
    end
```

---

### 2.3 Diagrama de Secuencia — Cancelación Íntegra de Venta

```mermaid
sequenceDiagram
    autonumber
    participant Ctrl as VentaController
    participant UC as CancelarVentaUseCase (@Transactional)
    participant VRepo as VentaRepository
    participant PRepo as ProductoRepository
    participant VarRepo as VarianteRepository
    participant CRepo as ClienteRepository

    Ctrl->>UC: ejecutar(ventaId)
    UC->>VRepo: findById(ventaId) [carga items con varianteId]
    alt Venta ya cancelada
        UC-->>Ctrl: IllegalStateException -> 409 Conflict
    else Estado pending o completed
        loop Para cada VentaItem
            UC->>PRepo: producto.restaurarStock(qty) + save()
            opt item.varianteId != null
                UC->>VarRepo: variante.restaurarStock(qty) + save()
            end
        end
        opt venta.customerId != null
            UC->>CRepo: cliente.revertirCompra(total) + actualizarTier() + save()
        end
        UC->>VRepo: status = "cancelled" + save(venta) [verificado con @Version]
        Note over VRepo: Si otra peticion cancelo en paralelo -> OptimisticLockingFailureException (409)
        UC-->>Ctrl: 200 OK VentaResponse
    end
```

---

### 2.4 Flujo Interno de Spring Data JPA — Por Qué `@Version Long = 0L` Rompía `save()`

Este diagrama resume la regla verificada en el bytecode de `JpaMetamodelEntityInformation.isNew(T)` (Spring Data JPA `3.5.9`):

```mermaid
flowchart TD
    Save["jpaRepository.save(entity)"] --> CheckVer{"Entidad tiene @Version de tipo wrapper Long?"}
    CheckVer -->|"Si (Producto, Variante, Venta, Cliente)"| IsNull{"entity.getVersion() == null?"}
    CheckVer -->|"No"| CheckId{"entity.getId() == null?"}

    IsNull -->|"SI (Correcto en alta nueva)"| Persist["em.persist(entity) -> INSERT directo, Hibernate fija version = 0"]
    IsNull -->|"NO (Bug anterior: version = 0L)"| Merge["em.merge(entity) -> SELECT previo + riesgo StaleObjectStateException"]

    CheckId -->|"SI"| Persist
    CheckId -->|"NO"| Merge
```

---

## 3. Casos de Estudio (Ingeniería Inversa: Antes vs Después)

### Caso de Estudio 1 — Fuga permanente de stock en variantes (3 puntos de fallo encadenados)

- **Síntoma**: Con el uso diario, el stock de las variantes dejaba de sumar igual al stock del producto padre, bloqueando ventas válidas o dejando unidades "desaparecidas" tras cancelaciones.
- **Tres causas raíz encontradas**:
  1. `VentaItemEntity` **no tenía columna `variante_id`** y `VentaMapper` ignoraba `VentaItem.varianteId`: al guardar una venta, el dato se perdía para siempre.
  2. `CancelarVentaUseCase` ni siquiera inyectaba `VarianteRepository`: devolvía stock al producto padre, dejando la variante descontada para siempre, y tampoco revertía el LTV/tier del cliente.
  3. `RegistrarMovimientoUseCase` al registrar una `"entrada"` o `"ajuste"` sobre una variante solo actualizaba `variante.stock` sin aplicar el delta a `producto.stock`. Como `RegistrarVentaUseCase` descuenta de **ambos**, reponer una variante dejaba el stock del producto desfasado.
- **Solución aplicada**:
  - Migración `V2` agrega `variante_id` (indexado) y `unit_cost` a `venta_items`; `VentaMapper` mapea ambos y entrega `ArrayList` mutable a Hibernate.
  - `CancelarVentaUseCase` restaura stock en `Producto` y `Variante`, revierte `Cliente.revertirCompra(total)` (recalculando `gold`/`silver`/`nuevo`) y queda protegido por `@Version` en `VentaEntity`.
  - `RegistrarMovimientoUseCase` calcula `delta = stockDespues - stockAntes`, sincroniza `producto.stock`, valida tipos permitidos (`entrada`, `ajuste`) y calcula `totalCost` sobre el delta absoluto en ajustes.
- **Pruebas que lo demuestran**: `CancelarVentaUseCaseTest` (3 tests), `RegistrarMovimientoUseCaseTest` (3 tests) y `FinanzasYReportesPrecisionTest.ventaMapper_preservaVarianteIdUnitCostYListaMutable`.

---

### Caso de Estudio 2 — `PUT /api/productos/{id}` destruyendo o regenerando todas las variantes

- **Síntoma**: Editar el nombre o precio de un producto sin reenviar `variants` borraba todas sus variantes; y si se reenviaban, todas recibían nuevos UUIDs rompiendo el historial en ventas y movimientos.
- **Causa raíz**:
  1. `VarianteRequest` no declaraba campo `UUID id`.
  2. `ProductoDtoMapper.toVariantesDomain(null)` devolvía `List.of()` (no nulo) en vez de `null`.
  3. `ActualizarProductoUseCase` entraba siempre en `if (variantesActualizadas != null)` con `idsNuevos` vacío y ejecutaba `varianteRepository.deleteById(...)` sobre cada variante existente.
  4. Además, si alguien enviaba el `id` de una variante perteneciente a otro producto, `variante.setProductId(id)` se la robaba silenciosamente.
- **Solución aplicada**:
  - Se agregó `UUID id` opcional a `VarianteRequest` y `ProductoDtoMapper.toVariantesDomain(null)` ahora retorna `null`.
  - En `ActualizarProductoUseCase`: si `variantesActualizadas == null`, conserva intactas las variantes y mantiene el stock consistente con su suma; si viene lista, actualiza las variantes existentes **in-place** (preservando UUID y `@Version`), rechaza cualquier `id` ajeno al producto (`IllegalArgumentException`) y solo elimina las omitidas explícitamente.
  - En `EliminarProductoUseCase`: verifica `ventaRepository.existsByProductId(id)` para impedir borrar productos con historial de ventas (`409 Conflict`), y cuando se permite borrar, limpia antes las variantes dentro de `@Transactional`.
- **Pruebas que lo demuestran**: `ProductoLifecycleUseCaseTest` (4 tests).

---

### Caso de Estudio 3 — Trampa de `@Version Long = 0L` y condiciones de carrera en numeración

- **Síntoma**: En filas existentes creadas antes de agregar `@Version` (`version IS NULL`) o en actualizaciones donde el DTO no traía `version`, Hibernate arrojaba `ObjectOptimisticLockingFailureException` (antes HTTP 500), y cada `INSERT` nuevo pasaba innecesariamente por `em.merge()`. Además, `countAll() + 1` para `VENTA-0001` y `countByType + 1` para `ENTR-0001` colisionaban con peticiones concurrentes o tras borrados.
- **Solución aplicada**:
  - `ProductoEntity.version`, `VarianteEntity.version` (y los nuevos `@Version` en `VentaEntity`, `ClienteEntity` y `UserStatsEntity`) se inicializan en `null`, y sus mappers preservan `null` sin forzar `0L`.
  - La migración `V2` hace backfill (`UPDATE ... SET version = 0 WHERE version IS NULL`), aplica `NOT NULL DEFAULT 0` y crea las secuencias PostgreSQL `venta_number_seq`, `movimiento_entrada_seq` y `movimiento_ajuste_seq` inicializadas por encima del máximo existente.
  - En `ConfiguracionEntity` se reemplazó `@Data` por `@Getter @Setter` para respetar el contrato de identidad de entidades JPA.

---

### Caso de Estudio 4 — Trampa `rollback-only` en `@Transactional` y eventos post-commit

- **Síntoma**: En el código anterior, `RegistrarVentaUseCase` (`@Transactional`) envolvía en `try/catch` la llamada a `GamificationDomainService.verificarLogros` (también `@Transactional` con propagación `REQUIRED`).
- **Por qué ese `try/catch` NO protege la venta**: en Spring AOP, cuando un método `@Transactional(REQUIRED)` interno lanza una `RuntimeException`, el interceptor de Spring marca la transacción física compartida como **`rollback-only`**. Aunque el método padre atrape la excepción y continúe normalmente, al finalizar `ejecutar()` Spring intenta hacer commit y lanza `UnexpectedRollbackException`, deshaciendo la venta completa.
- **Solución aplicada**:
  - `RegistrarVentaUseCase` publica un evento ligero `VentaRegistradaEvent`.
  - `GamificationVentaEventListener` lo escucha con `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` + `@Transactional(propagation = Propagation.REQUIRES_NEW)`.
  - Resultado: si la venta hace rollback, gamificación jamás se ejecuta; si la venta confirma y luego gamificación falla, el error queda aislado en una transacción independiente y jamás tumba la venta.

---

### Caso de Estudio 5 — Errores silenciosos de dinero, pronóstico de ferias y costo histórico

- **Cuatro bugs financieros corregidos**:
  1. **Truncamiento `.intValue()`**: `ObtenerDashboardUseCase` y `ObtenerReporteUseCase` acumulaban ingresos en `int[]` llamando `item.getSubtotal().intValue()`. Un producto de `S/ 29.99 × 3 = S/ 89.97` se registraba como `S/ 87.00` (o `89.00`), corrompiendo Top Productos, Productos Rentables y el Análisis ABC. Reemplazado por acumuladores `BigDecimal` exactos.
  2. **Pronóstico de ferias invertido**: `ObtenerReporteUseCase.calcularPromedioFeria` hacía `ventasPorFeria.values().stream().sorted(Comparator.reverseOrder()).limit(4)`. Ordenaba por **monto** en lugar de por **fecha**, promediando los 4 días récord de toda la historia en vez de las últimas 4 ferias. Ahora agrupa por `LocalDate` y ordena por `Map.Entry.comparingByKey().reversed()`.
  3. **Totales negativos y costo mutable**: `Venta.calcularTotal()` aceptaba descuentos mayores al subtotal (generando `total` y `tax` negativos) y hardcodeaba `1.18`. Ahora valida `0 <= discount <= subtotal`, lee `Configuracion.taxPercent` y guarda `unit_cost` en cada `VentaItem` para que cambiar el costo de un producto en el catálogo no reescriba la ganancia de meses pasados; además, `gananciaNeta` resta los descuentos reales otorgados.
  4. **Parámetros ignorados y código muerto**: `ObtenerDashboardUseCase` ahora respeta `periodo` (`hoy`, `semana`, `mes`, `anio`), corrige `"Sin ventas"` (antes inalcanzable porque todos los días arrancaban en `0`), alinea la proyección con las mismas 4 semanas cerradas en `America/Lima` y elimina el deprecado `new Locale("es", "PE")`.

---

### Caso de Estudio 6 — Paginación rota, doble consulta y `JpaSpecificationExecutor`

- **Síntoma**:
  - `ObtenerVentasUseCase.obtenerTodos(status, desde, hasta, pageable)` llamaba `ventaRepository.findByFecha` **dos veces**, devolvía toda la lista sin paginar dentro de `PageImpl` e ignoraba `status`.
  - `MovimientoController` recibía `productId`, `desde` y `hasta` pero los ignoraba por completo.
- **Por qué usamos `JpaSpecificationExecutor` en lugar de `(:param IS NULL OR ...)`**: en PostgreSQL + Hibernate 6, pasar un parámetro `null` en una consulta JPQL con `(:desde IS NULL OR v.createdAt >= :desde)` puede disparar `ERROR: could not determine data type of parameter`. Con `Specification`, los predicados se construyen dinámicamente solo para los filtros no nulos, generando SQL limpio, paginado en base de datos y 100% compatible con PostgreSQL.

---

## 4. Migraciones Flyway y Operación en Base de Datos

| Archivo | Qué hace | Seguro en BD existente |
|---|---|---|
| `V1__baseline_schema.sql` | Declara las 13 tablas con `CREATE TABLE IF NOT EXISTS`. | Sí (`baseline-on-migrate=true`, `baseline-version=1`). |
| `V2__integrity_indexes_sequences_and_audit.sql` | Añade `venta_items.variante_id`, `venta_items.unit_cost`, backfill `@Version`, `@Version` en `ventas`/`clientes`/`user_stats`, secuencias PostgreSQL sincronizadas con el máximo actual y 19 índices B-tree. | Sí (100% `IF NOT EXISTS` / idempotente). |

> **Importante**: A partir de Fase 2, `spring.jpa.hibernate.ddl-auto` queda en `validate` tanto en `dev` como en `prod`. Todo cambio futuro de esquema se realiza mediante una nueva migración `V3__...sql` versionada en `src/main/resources/db/migration/`.

---

## 5. Cobertura de Pruebas Actual (52 tests en verde)

| Suite | Tests | Qué verifica |
|---|---|---|
| `RegistrarVentaUseCaseTest` | 10 | Descuento variante+producto, `unitCost`, secuencia atómica, IGV configurado, rechazo de descuento excesivo, ítems duplicados sin sobreventa, bloqueo de variante ajena, producto inactivo, LTV y evento `VentaRegistradaEvent`. |
| `CancelarVentaUseCaseTest` | 3 | Restauración de stock en producto y variante, reversión de LTV/tier (`gold` → `silver`), bloqueo de recancelación (`409`) y venta inexistente (`404`). |
| `ProductoLifecycleUseCaseTest` | 4 | `PUT` sin `variants` conserva variantes y stock, `PUT` con `id` preserva UUID y `@Version`, bloqueo de variante ajena, borrado protegido ante ventas históricas y `version=null` en mappers nuevos. |
| `RegistrarMovimientoUseCaseTest` | 3 | Sincronización variante → producto padre en entradas y ajustes, secuencia atómica, costo calculado por delta en ajustes y rechazo de tipos/cantidades inválidas. |
| `FinanzasYReportesPrecisionTest` | 4 | Precisión de céntimos en Dashboard y Reportes, ganancia con `unitCost` menos descuentos, tolerancia a `cost=null`, `"Sin ventas"`, promedio móvil por fecha reciente y round-trip mutable de `VentaMapper`. |
| `LiquidacionServiceTest` | 6 | Clasificación `ACTIVO`/`LENTO`/`CONGELADO`, conteo de ferias, precios y resumen mixto. |
| `JwtServiceTest` + `UserDetailsServiceImplTest` + `SecurityAndExceptionHandlingWebMvcTest` | 22 | Seguridad completa de Fase 1 (RBAC, JWT, usuarios inhabilitados, anti-IDOR, sanitización y `GlobalExceptionHandler`). |

---

## 6. Guía de Autocomprobación (Preguntas para Estudiar la Fase 2)

1. **Transacciones Spring**: En `RegistrarVentaUseCase`, ¿por qué envolver `gamificationDomainService.verificarLogros()` en `try/catch` NO evitaba que fallara el commit de la venta, y qué garantizan juntos `TransactionPhase.AFTER_COMMIT` y `Propagation.REQUIRES_NEW`?
2. **JPA `isNew()`**: ¿Por qué inicializar `private Long version = 0L;` en `ProductoEntity` hacía que Spring Data JPA llamara `em.merge()` en vez de `em.persist()` incluso cuando `id == null`?
3. **Stock en líneas duplicadas**: Si un carrito trae 2 `VentaItem` distintos apuntando a la misma `varianteId` (cantidad 2 y cantidad 2, con stock 3), ¿en qué paso exacto de `RegistrarVentaUseCase` se detecta ahora el problema antes de tocar la BD?
4. **Inmutabilidad vs Hibernate**: ¿Por qué `Stream.toList()` en `VentaMapper.toEntity()` es peligroso para una relación `@OneToMany` de Hibernate frente a `new ArrayList<>()`?
5. **Costo histórico**: Si hoy vendes una casaca cuyo costo era `S/ 60` y el próximo mes el proveedor sube el costo a `S/ 80` (editas el producto), ¿por qué la columna `venta_items.unit_cost` evita que cambie la ganancia histórica del mes pasado?
6. **Flyway en producción**: ¿Qué papel cumple `spring.flyway.baseline-on-migrate=true` la primera vez que arrancas esta versión contra tu base `denraf_db` que ya tiene tablas y ventas reales?
