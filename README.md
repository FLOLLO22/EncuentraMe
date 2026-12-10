# EncuentraMe

Objetos perdidos y encontrados para una comunidad (universidad, empresa, edificio): publicaciones con fotos, búsqueda, solicitudes privadas de recuperación con preguntas de verificación, chat privado, notificaciones internas y moderación.

- **Backend:** Spring Boot 4.1.1 · Java 21 · Spring Security (JWT + refresh HttpOnly) · JPA · Flyway · MySQL 8.4 · Spring Mail
- **Frontend:** React 19 · Vite 8 · React Router · Bootstrap 5
- **Despliegue:** Docker Compose en EC2 + Jenkins (pipelines de test y prod), detrás del proxy HTTPS común (`../Proxy/`)

Diseño, flujo de reclamación, permisos, estados y verificación: [`IMPLEMENTACION.md`](IMPLEMENTACION.md).

## Variables de entorno
| Variable | Descripción |
|---|---|
| `WEB_PORT` | Puerto del frontend **en el host** (prod 8052, test 8053; en Jenkins lo fija el `Jenkinsfile`). No se abre en el Security Group |
| `ENV_DB_NAME`, `ENV_DB_USER`, `ENV_DB_PASS`, `ENV_DB_ROOT_PASS` | MySQL |
| `ENV_JWT_SECRET` | Mínimo 32 caracteres (`openssl rand -base64 48`) |
| `ENV_COOKIE_SECURE` | `true` en la EC2 (HTTPS por el proxy); `false` solo en local por `http://localhost` |
| `ENV_PUBLIC_URL` | URL pública, usada en los enlaces de los correos: `https://encuentrame.<DOMINIO>` (prod) o `https://encuentrame-test.<DOMINIO>` (test) |
| `ENV_MAIL_MODE` | `smtp` (producción) o `log` (solo desarrollo: imprime el enlace en la consola) |
| `ENV_MAIL_FROM`, `ENV_SMTP_HOST`, `ENV_SMTP_PORT`, `ENV_SMTP_USER`, `ENV_SMTP_PASS` | Servidor de correo |
| `ENV_ADMIN_EMAIL`, `ENV_ADMIN_PASSWORD`, `ENV_ADMIN_NAME` | Primer administrador (se crea solo si no hay ninguno) |
| `ENV_POSTS_PER_DAY`, `ENV_CLAIMS_PER_DAY`, `ENV_REPORTS_PER_DAY` | Opcionales: límites anti-spam |

### Correo con Gmail (opción gratuita)
1. Activa la verificación en dos pasos en la cuenta de Google.
2. Crea una **contraseña de aplicación** y úsala como `ENV_SMTP_PASS`.
3. `ENV_SMTP_HOST=smtp.gmail.com`, `ENV_SMTP_PORT=587`.

AWS bloquea el puerto 25 de salida en EC2; el 587 funciona sin trámites. Alternativa: Amazon SES, que requiere verificar el remitente y salir del sandbox.

## Ejecución con Docker
```bash
cp .env.example .env    # edita los valores
docker compose up -d --build
# http://localhost:8052  (para HTTP en local pon ENV_COOKIE_SECURE=false)
```
1. Entra con `ENV_ADMIN_EMAIL` / `ENV_ADMIN_PASSWORD` y cambia la contraseña en **Mi perfil**.
2. En **Administración → Comunidad** define el nombre y los dominios de correo permitidos.
3. En **Zonas** registra las ubicaciones generales (Biblioteca, Cafetería, Edificio A…).

Los datos y las fotos persisten en los volúmenes `encuentrame-db-data` y `encuentrame-uploads`. No uses `docker compose down -v`.

**EC2 (test y prod):** guía completa en [`../DESPLIEGUE_EC2.md`](../DESPLIEGUE_EC2.md).

| Entorno | Rama | Job de Jenkins | Credencial *Secret file* | Puerto en el host | URL pública |
|---|---|---|---|---|---|
| test | `test` | `encuentrame-test` | `encuentrame-env-test` | 8053 | `https://encuentrame-test.<DOMINIO>` |
| prod | `prod` | `encuentrame-prod` | `encuentrame-env-prod` | 8052 | `https://encuentrame.<DOMINIO>` |

- El mismo `Jenkinsfile` sirve a los dos jobs y deduce el entorno de la rama. En test corre las pruebas antes de desplegar.
- Los puertos 8052/8053 no se abren en el Security Group; se entra por el proxy.
- En test puedes usar `ENV_MAIL_MODE=log` si no quieres enviar correos reales.
- Respaldos (prod):
  ```bash
  docker exec encuentrame-prod-encuentrame-db-1 sh -c 'mysqldump -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE"' > respaldo.sql
  docker run --rm -v encuentrame-prod_encuentrame-uploads:/d -v "$PWD":/b alpine tar czf /b/fotos.tgz -C /d .
  ```

## Desarrollo local
```bash
cd service
ENV_DB_HOST=127.0.0.1 ENV_DB_PORT=3306 ENV_DB_USER=... ENV_DB_PASS=... ENV_JWT_SECRET=secreto-de-desarrollo-de-mas-de-32-caracteres \
ENV_COOKIE_SECURE=false ENV_MAIL_MODE=log ENV_ADMIN_EMAIL=admin@local.mx ENV_ADMIN_PASSWORD=Admin12345 ./mvnw spring-boot:run
cd client && npm install && npm run dev      # http://localhost:5173
```
Con `ENV_MAIL_MODE=log`, el enlace de verificación aparece en la consola del backend.

## Pruebas
```bash
cd service && ./mvnw test        # MySQL en 127.0.0.1:3307 (dev/devpass) por defecto; configurable con TEST_DB_*
cd client && npm run lint && npm test && npm run build
```
Ver la sección de pruebas de `../StockFacil/README.md` para levantar un MySQL temporal con Docker.
