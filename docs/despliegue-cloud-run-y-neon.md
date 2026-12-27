# Guía de Despliegue — Google Cloud Run + Neon PostgreSQL

> **Stack productivo**: Google Cloud Run (Java 21, `eclipse-temurin:21-jre-alpine`, usuario no-root `denraf`) + Neon PostgreSQL Serverless (`sslmode=require`) + Flyway (`V1`/`V2`/`V3`) + Hibernate `validate` + SSE en tiempo real (`/api/notificaciones/stream`).

---

## 1. Preparar la Base de Datos en Neon

1. Crea tu proyecto en [Neon](https://neon.tech) (PostgreSQL 16, región más cercana a tu servicio de Cloud Run, por ejemplo `us-east-1` si Cloud Run está en `us-east1`).
2. En **Connection Details**, copia la **Direct connection** (sin `-pooler`) en formato JDBC:
   ```text
   jdbc:postgresql://<ep-xxxx>.<region>.aws.neon.tech/neondb?sslmode=require
   ```
   - **¿Por qué Direct connection?** Con `application-prod.properties` (`maximum-pool-size=5`, `minimum-idle=0`, `max-lifetime=240000`, `keepalive-time=0`), HikariCP maneja el pooling local, permite scale-to-zero en Neon y ejecuta los advisory locks de Flyway sin conflictos con PgBouncer.
   - Si más adelante escalas a múltiples instancias y usas el host `-pooler` para `SPRING_DATASOURCE_URL` (añadiendo `&prepareThreshold=0`), define además `SPRING_FLYWAY_URL`, `SPRING_FLYWAY_USER` y `SPRING_FLYWAY_PASSWORD` apuntando al host directo (sin `-pooler`).

---

## 2. Generar Secretos Productivos

Genera un `JWT_SECRET` nuevo exclusivamente para producción (nunca reutilices el de desarrollo):

```bash
echo "base64:$(openssl rand -base64 32)"
```

Guarda `SPRING_DATASOURCE_PASSWORD` y `JWT_SECRET` en **Google Secret Manager** e inyéctalos con `--set-secrets`.

---

## 3. Desplegar en Google Cloud Run

Desde la raíz del proyecto (`denraf-backend`):

```bash
gcloud run deploy denraf-backend \
  --source . \
  --region us-east1 \
  --allow-unauthenticated \
  --memory 1Gi \
  --cpu 1 \
  --cpu-boost \
  --concurrency 80 \
  --min-instances 0 \
  --max-instances 1 \
  --timeout 3600 \
  --set-env-vars "SPRING_PROFILES_ACTIVE=prod,SPRING_DATASOURCE_URL=jdbc:postgresql://<HOST_NEON>/neondb?sslmode=require,SPRING_DATASOURCE_USERNAME=<USER_NEON>,APP_CORS_ALLOWED_ORIGINS=https://tiendas-denraf.vercel.app" \
  --set-secrets "SPRING_DATASOURCE_PASSWORD=denraf-db-password:latest,JWT_SECRET=denraf-jwt-secret:latest"
```

> Si prefieres una primera prueba rápida sin Secret Manager, puedes pasar `SPRING_DATASOURCE_PASSWORD` y `JWT_SECRET` dentro de `--set-env-vars`, y migrarlos luego a Secret Manager.

### Parámetros clave explicados

| Parámetro | Motivo |
|---|---|
| `--memory 1Gi` | Holgura necesaria para JVM + reportes Excel/PDF con Apache POI y OpenPDF (`-XX:MaxRAMPercentage=75.0`). |
| `--cpu-boost` | Acelera el arranque en frío (Spring Boot + Flyway `V1`–`V3` + Hibernate `validate`). |
| `--max-instances 1` + `--concurrency 80` | `SseNotificacionBroadcaster` mantiene suscriptores SSE en memoria; una sola instancia soporta hasta 80 conexiones/streams simultáneos asegurando que todos los usuarios conectados reciban notificaciones en tiempo real sin requerir Redis todavía. |
| `--timeout 3600` | Permite conexiones SSE (`/api/notificaciones/stream`) abiertas hasta 1 hora con heartbeat cada 25s sin cortes prematuros cada 60s. |
| `SPRING_PROFILES_ACTIVE=prod` | Desactiva Swagger/OpenAPI público, apaga logs SQL `DEBUG` y activa el tuning HikariCP para Neon. |
| `server.port=${PORT:8080}` | Escucha automáticamente en el puerto inyectado por Cloud Run. |
| `server.shutdown=graceful` + `ContextClosedEvent` + `exec java` | Cierra streams SSE inmediatamente al recibir `SIGTERM` y drena ventas en curso antes de detener el contenedor. |

---

## 4. Primer Arranque y Bootstrap del Primer `ADMIN`

1. Al completar el deploy, verifica los logs en Cloud Run:
   - `Successfully applied 3 migrations to schema "public", now at version v3`
   - `Started Application ...`
   - `13 logros predefinidos inicializados.`
2. Verifica que la API responde `401 JSON` en rutas protegidas:
   ```bash
   curl -i https://<TU_URL_CLOUD_RUN>/api/auth/users
   ```
3. Registra tu cuenta inicial vía `POST https://<TU_URL_CLOUD_RUN>/api/auth/register` (nace como `VENDOR`).
4. Abre el **SQL Editor** en la consola web de Neon y promueve tu usuario a `ADMIN` una única vez:
   ```sql
   UPDATE usuarios SET rol = 'ADMIN' WHERE email = 'tu-admin@denraf.pe';
   ```
5. Vuelve a iniciar sesión (`POST /api/auth/login`) y actualiza la URL del backend en tu frontend de Vercel (`https://tiendas-denraf.vercel.app`).
