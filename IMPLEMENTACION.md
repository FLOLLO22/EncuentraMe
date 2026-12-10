# EncuentraMe: registro de implementación

Fecha de esta versión: 2026-11-24.

## Fase A: descubrimiento y diseño

### Base técnica
Mismo stack que StockFácil (Spring Boot 4.1.1 · Java 21 · MySQL 8.4 · React + Vite + Bootstrap 5), derivado de la referencia `../pmng`. Se copiaron de forma deliberada las clases de infraestructura probadas en StockFácil (`ApiResponse`, manejo global de errores, paginación, JWT + refresh en cookie, limitador) con paquete propio. No hay código compartido entre proyectos.

### Decisiones aprobadas por el usuario
- React en el frontend.
- **Verificación de correo obligatoria.**
- **Las publicaciones no requieren aprobación previa**: se publican al instante y la moderación actúa sobre reportes.
- Despliegue en EC2 con IP + puerto.

### Supuestos documentados
- **Una comunidad por despliegue** (el documento pide "una comunidad definida"). La tabla `community` tiene una sola fila configurable (nombre, dominios permitidos, umbral de auto-ocultamiento). El rol del usuario vive en `users`, en lugar de una tabla `Membership`, porque no hay varias comunidades.
- **Dominios permitidos**: si el administrador configura dominios (p. ej. `utez.edu.mx`), solo se aceptan esos correos y la verificación demuestra que la persona controla la cuenta. Vacío = cualquier correo, pero igualmente verificado.
- **Primer administrador**: se crea al arrancar con `ENV_ADMIN_EMAIL`/`ENV_ADMIN_PASSWORD`, solo si no existe ningún ADMIN. No hay credenciales en el código ni en las migraciones.
- **Recuperación de contraseña**: como ya existe infraestructura de correo, se implementó completa (token aleatorio de un solo uso, hash en BD, 1 h de vigencia, respuesta idéntica exista o no la cuenta).
- **Búsqueda**: `LIKE` sobre título y descripción. Es suficiente para el volumen de una comunidad; si crece, se puede migrar a FULLTEXT.
- **Imágenes**: hasta 4 por publicación, JPG/PNG ≤ 5 MB, almacenadas en un volumen Docker con nombres UUID. Se re-codifican a JPEG (máx. 1600 px), lo que elimina EXIF/GPS.
- **Visibilidad**: todo el contenido requiere sesión (es interno de la comunidad). Los demás usuarios solo ven el **nombre público** del autor ("Ana L."); nunca el correo.
- **Categorías**: el script inicial carga 7 categorías genéricas y una zona "Zona general" como catálogo editable, no como datos de demostración.

### Roles y permisos (validados en backend)
| Acción | Usuario | Moderador | Admin |
|---|---|---|---|
| Ver y buscar publicaciones visibles | ✔ | ✔ | ✔ |
| Crear publicación, subir fotos | ✔ | ✔ | ✔ |
| Editar o cerrar publicación | solo propia | cerrar cualquiera | cerrar cualquiera |
| Ver detalles privados del anuncio | solo propio | ✔ | ✔ |
| Enviar solicitud | ✔ (no a lo propio) | ✔ | ✔ |
| Ver solicitud y mensajes | si es solicitante o autor | ✔ | ✔ |
| Aceptar, rechazar o confirmar entrega | si es autor | ✔ (queda en la bitácora) | ✔ |
| Reportar | ✔ | ✔ | ✔ |
| Ocultar, restaurar o retirar publicaciones; ver reportes y bitácora | ✘ | ✔ | ✔ |
| Usuarios, roles, suspensiones, catálogos, comunidad | ✘ | ✘ | ✔ |

Quien no participa en una solicitud recibe **404** (no 403), para no revelar que existe.

### Estados y transiciones
**Publicación** (`PostStatus`):
| Desde | Hacia | Quién |
|---|---|---|
| PUBLISHED | IN_REVIEW | automático al crearse una solicitud |
| IN_REVIEW | PUBLISHED | automático si no quedan solicitudes activas |
| IN_REVIEW | RESOLVED | autor o moderador al confirmar la entrega |
| PUBLISHED / IN_REVIEW | CLOSED | autor o moderador |
| cualquiera no retirado | REMOVED | moderador |

La marca `hidden` es independiente del estado: la activan los reportes (automático al llegar al umbral) o un moderador, y la quita un moderador.

**Solicitud** (`ClaimStatus`): `PENDING → ACCEPTED | REJECTED | WITHDRAWN`; `ACCEPTED → COMPLETED | CANCELLED | WITHDRAWN`. Solo una solicitud puede estar ACCEPTED por publicación. Al completar, las pendientes restantes se rechazan automáticamente. Todas las transiciones bloquean la fila de la publicación (`SELECT … FOR UPDATE`).

### Flujo de reclamación y verificación
1. Quien encontró un objeto publica una descripción **general**, guarda **detalles privados** (solo los ve él y la moderación) y define hasta 3 **preguntas de verificación**.
2. Quien cree ser el dueño envía una solicitud privada con una declaración y las respuestas, que son obligatorias.
3. El autor compara las respuestas con los detalles privados y acepta o rechaza. El solicitante nunca ve los detalles privados.
4. Con la solicitud aceptada, ambos coordinan la entrega en un **chat privado** dentro de la app (sin intercambiar teléfono; la interfaz advierte si se escribe uno).
5. El autor (o un moderador) confirma la entrega: la publicación queda **Devuelta**.

En objetos perdidos, el flujo es inverso: quien lo encontró envía la solicitud ("Creo que lo encontré") y el dueño verifica por mensajes.

### Protección de datos personales
- Correo nunca expuesto a otros usuarios; nombre público abreviado.
- La descripción pública rechaza teléfonos y correos (validación en el frontend; el backend limita longitudes).
- Las fotos se re-codifican sin metadatos y se sirven solo con sesión y según la visibilidad del anuncio (`Cache-Control: private`).
- Solicitudes, respuestas y mensajes son visibles solo para las partes y la moderación.
- Los tokens (refresh, verificación, restablecimiento) se guardan como hash SHA-256.
- El refresh token **rota** en cada uso. Hay un **margen de reutilización de 20 s**: si una renovación se cancela (recarga o cambio de red) y el navegador reenvía el token recién rotado, se emite una sesión nueva. Fuera de ese margen, reutilizar un token rotado se trata como robo y se cierran todas las sesiones del usuario. El margen **solo aplica a tokens rotados**: al cerrar sesión, al cerrar todas las sesiones o al detectar un robo, los tokens se **borran** en lugar de marcarse como revocados, así que no se pueden renovar ni dentro de los 20 s. Restablecer la contraseña también borra todas las sesiones abiertas.
- Los logs no incluyen contraseñas ni tokens. Excepción: el modo `ENV_MAIL_MODE=log`, **solo para desarrollo**, imprime el enlace.

### Anti-spam
10 publicaciones/día, 5 solicitudes/día y 10 reportes/día por usuario (configurable), un reporte por publicación por usuario, una solicitud activa por publicación por usuario, y límites de registro y login por IP.

### Modelo de datos (`V1__esquema_inicial.sql`)
| Tabla | Contenido |
|---|---|
| `community` | 1 fila |
| `users` | rol, estado PENDING/ACTIVE/SUSPENDED |
| `refresh_tokens`, `email_tokens` | sesiones y enlaces de correo |
| `categories`, `zones` | catálogos |
| `posts` | tipo, estado, `hidden`, `private_details`, `version` |
| `post_images`, `verification_questions` | fotos y preguntas |
| `claims`, `claim_answers`, `claim_messages` | solicitudes y conversación |
| `notifications` | avisos internos |
| `reports` | UNIQUE(post, reporter) |
| `moderation_actions` | bitácora inmutable; `actor_id` NULL = sistema |

No hay borrado físico: los anuncios se cierran o retiran y los usuarios se suspenden.

## Fase B: base ✔
Proyecto independiente `service/` + `client/`, Flyway, ESLint, Dockerfiles, `docker-compose.yml` con volúmenes para BD e imágenes, `.env.example` y `Jenkinsfile`.

- nginx: las cabeceras de seguridad viven en `client/security-headers.conf` y se incluyen en **cada** `location`. Con `add_header` dentro de un `location`, nginx descarta las cabeceras heredadas, y antes se perdían. El Dockerfile del cliente copia ese archivo.

## Fase C: funcionalidades ✔
Cuentas con verificación y recuperación · publicaciones con fotos · búsqueda con filtros (texto, tipo, estado, categoría, zona, rango de fechas) y paginación · solicitudes con preguntas, chat y entrega · notificaciones internas (contador cada 60 s) · reportes con auto-ocultamiento · panel de moderación y bitácora · administración de usuarios, catálogos y comunidad.

## Fase D: verificación (2026-11-24)
| Prueba | Resultado |
|---|---|
| `./mvnw test`: 17 pruebas de integración contra MySQL 8.4 | ✔ 17/17 (2026-12-04, tras agregar el manejo de subidas incompletas) |
| `npm run lint` / `npm test` (4) / `npm run build` | ✔ |
| E2E en Chrome headless (escritorio 1366 px + móvil 390 px) | ✔ sin errores de JS |

El E2E recorrió: registro → enlace de verificación → login → publicar "encontrado" con detalles privados, pregunta y foto → otro usuario (en móvil) no ve los detalles privados → solicita con respuesta → el autor recibe la notificación, acepta y escribe → chat en ambos sentidos → confirmación de entrega (estado Devuelto) → el admin cambia la configuración, agrega una zona y revisa la bitácora.

Se comprobó además que el archivo guardado en disco **no contiene EXIF**.

Las pruebas automatizadas cubren: login bloqueado sin verificar, enlace de un solo uso, restricción por dominio, restablecimiento de contraseña, respuesta neutra en "olvidé mi contraseña", permisos de moderación y admin, búsqueda y filtros sin fugas de correo o detalles privados, preguntas solo en encontrados, edición o cierre ajeno (404), flujo completo de reclamación con impostor, aceptación única, chat, rechazo automático de las demás al resolver, auto-ocultamiento por 3 reportes y restauración, retiro con cancelación de solicitudes, re-codificación sin EXIF, imágenes sin sesión (401), archivos que no son imagen, subida sin archivo (400 con mensaje claro), rotación del refresh token con margen de 20 s y cierre total fuera de él, token cerrado con logout que no se puede renovar y sesiones invalidadas al restablecer la contraseña.

**Corrección 2026-12-04:** una prueba manual contra el backend en ejecución mostró que subir una foto sin archivo respondía 500 ("error inesperado"). `GlobalExceptionHandler` ahora responde 400 con un mensaje claro ante parámetros o partes faltantes (`ServletRequestBindingException`, `MissingServletRequestPartException`) y validaciones de parámetros sueltos (`HandlerMethodValidationException`).

**Pendiente de verificar (no hay Docker en este equipo):** `docker compose`, pipeline de Jenkins y envío real por SMTP. En las pruebas el correo se intercepta, y en el E2E se usó el modo `log`.

## Despliegue: proxy único y entornos test/prod (2026-12-10)
Cambio pedido por el usuario para cumplir la rúbrica (cláusulas [4] y [5], pipelines de test y prod). Se basa en la configuración de la práctica con el profesor (`environmenet.zip`): nginx + certbot con `proxy_pass` a `host.docker.internal`.
- **Proxy común** en `../Proxy/`: es el único que abre 80/443. Hay un dominio DuckDNS, y cada app y entorno es un subdominio: `encuentrame.<DOMINIO>` (prod) y `encuentrame-test.<DOMINIO>` (test). Se eligieron subdominios en lugar de rutas (`/encuentrame/`) para no cambiar la base de la SPA, el alcance del Service Worker ni la ruta de la cookie.
- **Puertos en el host desde 8050** (pedido del usuario): EncuentraMe prod **8052**, test **8053**. No se abren en el Security Group.
- `docker-compose.yml`: se quitaron `container_name` e `image` fijos, para que test y prod convivan como proyectos de Compose distintos (`-p encuentrame-test` / `-p encuentrame-prod`) con contenedores, volúmenes y red propios.
- `Jenkinsfile`: uno solo para los dos jobs. Deduce el entorno de la rama (`test`/`prod`; las demás ramas fallan con un mensaje claro) y usa la credencial `encuentrame-env-<entorno>`. Fija `WEB_PORT`. En test corre las pruebas del backend y del frontend; en los dos entornos verifica `/api/health` al final. Las pruebas trabajan sobre una copia del código para no dejar archivos de root en el workspace.
- `client/nginx.conf`: confía en `X-Forwarded-For` y `X-Forwarded-Proto` solo cuando la petición viene de una red de Docker (172.16.0.0/12, 192.168.0.0/16), que es por donde llega el proxy. El puerto está cerrado hacia internet, así que nadie de fuera puede falsificar esas cabeceras, y el límite de intentos de login sigue siendo por IP real.
- `.env.example`: `ENV_COOKIE_SECURE=true` por defecto (todo va por HTTPS). `ENV_PUBLIC_URL` apunta al subdominio de cada entorno.
- **Verificado en local** con nginx 1.28 (sin Docker): sintaxis de `client/nginx.conf` y del proxy, enrutamiento de los seis subdominios, sustitución de `X-Forwarded-For`, redirección a HTTPS, reto ACME y HSTS sin duplicar. También se hizo una prueba de punta a punta con StockFácil real a través del proxy: registro, cookie `Secure`, login y refresh. **Pendiente en EC2:** Docker, Jenkins, certificado real y webhooks.

## Fase E: entrega
Ver `README.md`.

### Limitaciones
- Notificaciones solo dentro de la app (sin push ni correo de avisos).
- La búsqueda con `LIKE` no ordena por relevancia.
- El limitador de login está en memoria.
- Con HTTP plano el tráfico no va cifrado.
- La advertencia de datos de contacto en la descripción se aplica en el frontend.

### Siguientes pasos
Avisos por correo para solicitudes · HTTPS · FULLTEXT · almacenamiento S3 (basta implementar `StorageService`) · expiración automática de publicaciones antiguas.
