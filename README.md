# JADES Backend

API REST del sistema **JADES** (control de cuentas corrientes y ventas al crédito para pequeños comercios).
Proyecto académico del curso SI642 – Finanzas e Ingeniería Económica, UPC (ciclo 2026-20, sección 7666).

- [Frontend](https://github.com/JADES-ORG/jades-frontend)
- [Aplicación desplegada](https://77.113.176.108) (entorno académico, sujeto a disponibilidad).

---

## Tecnologías

| Capa | Tecnología |
| :--- | :--- |
| Lenguaje | Java 21 |
| Framework | Spring Boot 4.1.2 (Web MVC, Data JPA, Security) |
| Base de datos | PostgreSQL |
| Autenticación | JWT (`jjwt 0.13`) |
| Documentación API | Swagger / OpenAPI (`springdoc`) |
| Utilidades | Lombok, DevTools |
| Build | Maven Wrapper (`mvnw` / `mvnw.cmd`) |

---

## Estructura del proyecto

```text
src/main/java/com/upc/jadesbackend
├── config/        Configuración (OpenAPI)
├── controllers/   Endpoints REST
├── dtos/          Objetos de entrada/salida
├── entities/      Entidades JPA (Tienda, Cliente, Venta, Credito, Cuota, Pago, ...)
├── exceptions/    Manejo centralizado de errores
├── repositories/  Repositorios Spring Data
├── security/      JWT, filtros, login
├── services/      Lógica de negocio
└── util/          Motor financiero (CalculoFinancieroUtil)
```

El motor financiero se encuentra en [`CalculoFinancieroUtil.java`](src/main/java/com/upc/jadesbackend/util/CalculoFinancieroUtil.java).

---

## Convenciones de datos

Las tasas se reciben como **fracciones decimales**: 18 % = `0.18`, 125 % = `1.25`. Las tasas pactadas deben ser mayores a cero. Se utilizan 7 decimales en el porcentaje (9 en su fracción decimal), por ejemplo, 4.4030651 % = `0.044030651`. Las conversiones a tasas efectivas se redondean con esa precisión; se rechazan las tasas que se convierten en cero. Los importes monetarios se redondean a 2 decimales. El frontend debe dividir el porcentaje entre 100 antes de enviarlo al backend y multiplicar la fracción decimal por 100 para mostrar el porcentaje al usuario. Se mantienen los días calendario efectivamente transcurridos para gracia, pago único y mora, y la base comercial de 360 días al año y 30 días al mes para equivalencia de tasas y cuotas mensuales. Los cronogramas que no permiten cuotas positivas y saldos consistentes se rechazan. Los valores históricos no se reinterpretan automáticamente.

La moneda `PEN` o `USD` se configura una sola vez para cada cliente. En la edición de condiciones debe mostrarse como solo lectura; el backend rechaza el cambio.

## Cómo correrlo en local

### 1. Requisitos
- **JDK 21** (no basta con un JRE). Verifica con `javac -version`.
- **PostgreSQL** con una base de datos llamada `bd_JADES`.

Si no tienes PostgreSQL, puedes levantarlo con Docker:
```bash
docker run --name jades-postgres -e POSTGRES_DB=bd_JADES -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -p 5432:5432 -d postgres:16
```

La configuración de desarrollo utiliza `spring.jpa.hibernate.ddl-auto=update`. Hibernate actualiza el esquema a partir de las entidades JPA al iniciar; las columnas nuevas quedan nulas para operaciones antiguas cuya información original se desconoce. Para las pruebas finales se recomienda una base limpia, sin borrar la existente. Los datos iniciales y la base de datos definitiva serán proporcionados por el equipo; no se ejecuta una carga SQL de demostración.

### 2. Variables de entorno
Configura `DB_PASSWORD` y `JWT_SECRET` mediante variables de entorno también en desarrollo. El secreto JWT debe tener al menos 32 bytes y ser exclusivo de cada entorno. Las demás variables tienen los siguientes valores predeterminados:

| Variable | Valor por defecto |
| :--- | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/bd_JADES` |
| `DB_USER` | `postgres` |
| `DB_PASSWORD` | obligatorio |
| `JWT_SECRET` | obligatorio |
| `JWT_EXPIRATION_MS` | `1200000` (20 min) |
| `JADES_FRONTEND_ORIGIN` | `http://localhost:5173` |
| `PRODUCTOS_IMAGENES_DIR` | `./uploads/productos` |
| `PRODUCTOS_IMAGENES_BASE_URL` | `http://localhost:8080` |
| `JADES_RECUPERACION_DEMO` | `false` |

Ejemplo en PowerShell si tu PostgreSQL usa otro puerto o contraseña:
```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5433/bd_JADES"
$env:DB_PASSWORD = "mi_clave"
$env:JWT_SECRET = "una-clave-local-unica-de-al-menos-32-bytes"
```

### 3. Arrancar
```bash
# Windows
.\mvnw.cmd spring-boot:run

# Linux / Mac
./mvnw spring-boot:run
```

Cuando veas `Started JadesBackendApplication`, la API está lista en el puerto **8080**:
- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

### 4. Pagos y liquidación

- Cada compra de pago único o cuota mensual se cancela íntegramente; compras distintas pueden pagarse por separado.
- El pago único anticipado recalcula el interés compensatorio hasta la fecha efectiva con la tasa histórica. Desde el vencimiento se conserva el importe pactado y se añade mora si corresponde.
- En créditos mensuales se paga la cuota pendiente más antigua. Se permite adelantarla dentro de su mes de vencimiento, por su importe programado.
- Desde el mes de la primera cuota, se puede liquidar todo el crédito: las cuotas vencidas y las del mes incluyen interés pactado y mora cuando corresponda; las cuotas de meses futuros se cancelan por su amortización de capital.
- No se permiten meses adicionales de gracia para ventas nuevas o simulaciones. La gracia total obligatoria y los cronogramas históricos se conservan.
- Las ventas nuevas guardan el nombre y la unidad de medida del producto en `detalle_venta`. El historial no consulta esos datos en el catálogo vigente.
- Las cabeceras de cortes se construyen con las fechas históricas del ciclo, no con las condiciones vigentes del cliente. `calendariosMultiples` indica fechas diferentes y `calendarioIncompleto` señala información no disponible; cada obligación conserva sus fechas individuales.
- El historial de cortes distingue obligaciones pendientes de pagos registrados; incluye los pagos del ciclo pactado o del mes del pago efectivo. Sus totales de pagos no son un reporte de ingresos acumulable entre cortes.

| Método | Endpoint | Uso |
|---|---|---|
| GET | `/api/v1/pagos/cuotas/{idCuota}/importe?fechaPagoEfectivo=AAAA-MM-DD` | Consultar importe exacto de una obligación |
| POST | `/api/v1/pagos/cuotas/{idCuota}` | Registrar el pago completo de esa obligación |
| GET | `/api/v1/pagos/creditos/{idCredito}/liquidacion?fechaPagoEfectivo=AAAA-MM-DD` | Cotizar la liquidación de todas las cuotas pendientes |
| POST | `/api/v1/pagos/creditos/{idCredito}/liquidacion` | Registrar la liquidación total en una transacción |

Los POST reciben `monto`, `fechaPagoEfectivo` (AAAA-MM-DD), `horaPagoEfectivo` (HH:mm:ss) y `medioPago`. Los GET aceptan los parámetros opcionales `fechaPagoEfectivo` y `horaPagoEfectivo`. Si la fecha es hoy y se omite la hora, se utiliza la hora actual del servidor en Lima; para fechas anteriores se debe indicar la hora efectiva. No se aceptan momentos futuros ni anteriores a la compra. Si el corte y el vencimiento histórico coinciden por ajuste al último día del mes, el pago de esa obligación se permite estrictamente después de la hora de corte. Los demás pagos anticipados mantienen sus reglas. El administrador registra pagos y el cliente solo consulta sus propios datos. El cronograma original permanece intacto; los importes efectivamente cobrados se consultan en los pagos.

### Administración y configuración de tiendas

| Método | Endpoint | Rol |
|---|---|---|
| GET | `/api/v1/tiendas` | ADMIN_SISTEMA |
| GET | `/api/v1/tiendas/{id}` | ADMIN_SISTEMA |
| PUT | `/api/v1/tiendas/{id}` | ADMIN_SISTEMA |
| GET | `/api/v1/tiendas/{id}/configuracion` | ADMIN_NEGOCIO vinculado |
| PUT | `/api/v1/tiendas/{id}/configuracion` | ADMIN_NEGOCIO vinculado |

La lista y el detalle del administrador del sistema incluyen los datos generales y los administradores vinculados, sin contraseñas ni hashes. Las respuestas conservan los campos de resumen existentes. El PUT administrativo recibe `nombreTienda`, `razonSocial`, `documentoTienda`, `giroDeNegocio`, `direccion`, `telefonoTienda` y `correoTienda`. El documento debe tener 11 dígitos. Varias tiendas pueden compartir el mismo documento; el identificador interno de tienda distingue cada establecimiento. Si se reutiliza un esquema antiguo, verifica que no conserve una restricción de unicidad incompatible con esta regla. El PUT de configuración solo admite actualizar `nombreTienda`, `giroDeNegocio`, `telefonoTienda` y `correoTienda`; no modifica los datos legales, los usuarios, sus credenciales ni el estado de la tienda. Teléfono y correo son opcionales (null para eliminarlos). Las consultas están habilitadas para tiendas inactivas, pero ambos PUT requieren una tienda activa. La reactivación y desactivación siguen usando sus PATCH existentes. Las modificaciones se registran en la auditoría con los datos anteriores y posteriores.

### Imágenes de productos y servicios

Las imágenes PNG/JPEG se validan por contenido real (máximo 5 MB y 20 megapíxeles) y se guardan como PNG (máximo 20 MB procesados). PostgreSQL almacena solo su URL.

| Método | Endpoint | Cuerpo |
|---|---|---|
| POST | `/api/v1/tiendas/{tienda}/productos` | multipart: `producto` (JSON) y `archivo` (imagen obligatoria) |
| PUT | `/api/v1/tiendas/{tienda}/productos/{id}` | JSON para editar datos sin cambiar imagen; multipart con `producto` y `archivo` opcional para reemplazarla |
| POST | `/api/v1/tiendas/{tienda}/productos/{id}/imagen` | multipart: `archivo` para reemplazar solo la imagen |
| GET | `/api/v1/tiendas/{tienda}/productos/{id}/imagenes/{nombre}` | Devuelve el PNG con autenticación JWT |

En multipart, la parte `producto` debe tener Content-Type `application/json` y `archivo` contiene el fichero. No se debe enviar una URL nueva en `imagenProducto`; el backend la genera. Para mostrar la imagen, el frontend debe solicitar su URL con `Authorization: Bearer <token>` y usar el Blob recibido; al retirar la imagen de la vista debe revocar su object URL. Las tiendas inactivas pueden consultar imágenes, pero no subirlas ni modificarlas.

En Docker sobre AWS, configura `PRODUCTOS_IMAGENES_DIR` con una ruta dentro del contenedor respaldada por un volumen persistente, y `PRODUCTOS_IMAGENES_BASE_URL` con el origen HTTPS público estable del backend (no localhost). Por ejemplo, añade estas opciones al comando de ejecución del contenedor, usando el dominio real:

```bash
-v jades-productos:/app/uploads/productos \
-e PRODUCTOS_IMAGENES_DIR=/app/uploads/productos \
-e PRODUCTOS_IMAGENES_BASE_URL=https://api.example.com
```

El proceso del contenedor necesita permisos de escritura sobre el volumen. Conserva y respalda tanto el volumen de imágenes como PostgreSQL; no elimines el volumen al recrear el contenedor. Un volumen local sobre la VM no sustituye las copias de seguridad ni comparte archivos entre varias instancias. Las imágenes antiguas de prueba sin archivo deben cargarse nuevamente. Si cambia el dominio público, las URL absolutas ya guardadas deben actualizarse o mantenerse accesibles mediante el dominio anterior.

### 5. Ejecutar pruebas
Para verificar la API y las reglas financieras, utiliza Swagger o Postman con una base de datos de pruebas y credenciales autorizadas. Comprueba ventas antes y después del corte, tasas nominales y efectivas, pago único, cronograma francés, gracia, límites, pagos y mora, así como el aislamiento por tienda y moneda. No se debe utilizar la base desplegada para pruebas destructivas. El empaquetado Maven se realiza con `./mvnw -B clean package` (Windows: `.\mvnw.cmd -B clean package`).

---

## Problemas frecuentes

| Error | Causa | Solución |
| :--- | :--- | :--- |
| `No compiler is provided in this environment` | Maven usa un JRE o Java antiguo | Instala JDK 21 y apunta `JAVA_HOME` a él; reabre la terminal |
| `password authentication failed for user "postgres"` | La contraseña no coincide, o hay otro PostgreSQL en el puerto 5432 | Ajusta `DB_PASSWORD` o usa otro puerto con `DB_URL` |
| `Unable to determine Dialect without JDBC metadata` | Consecuencia del error de conexión anterior | Corrige la conexión a la BD |

---

## Seguridad
- Endpoints públicos POST bajo `/api/v1/autenticacion/`: `iniciar-sesion`, `registrar-cliente`, `recuperar-contrasena`, `verificar-codigo` y `restablecer-contrasena`.
- Swagger/OpenAPI es público en el backend; su acceso externo depende del proxy. Los demás endpoints requieren `Authorization: Bearer <token>`.
- Roles: `ADMIN_SISTEMA`, `ADMIN_NEGOCIO`, `CLIENTE`.
- Spring Security utiliza JWT y sesiones sin estado. No se guardan secretos ni credenciales reales en el repositorio.

### Precios del catálogo en soles y dólares opcionales

Para registrar o actualizar un producto o servicio se requieren dos precios positivos en PEN: `precioContado` y `precioCredito`. Los campos `precioContadoUsd` y `precioCreditoUsd` son opcionales: ambos pueden omitirse o enviarse como null; si se configura el producto en USD, ambos deben ser positivos. En una actualización, dejar ambos campos USD vacíos elimina los precios USD vigentes del catálogo. La simulación y el registro de venta seleccionan el precio a crédito en la moneda pactada con el cliente; si el producto no tiene precio en USD, no puede incluirse en una venta a crédito en esa moneda. No se aplica tipo de cambio. Los productos antiguos conservan sus campos de precio originales como PEN y pueden completar sus precios USD si el negocio los requiere. No se inventan importes USD ni se cambian los precios históricos de las ventas.

### Administradores de negocio en varias tiendas

`GET /api/v1/tiendas/administradores` (ADMIN_SISTEMA) lista administradores de negocio activos sin credenciales. En `POST /api/v1/tiendas`, enviar exactamente uno de `administrador` (datos de cuenta nueva) o `idAdministradorExistente` (ID de cuenta activa). Al asignar una cuenta existente no se modifica su contraseña ni sus datos. El selector existente `GET /api/v1/tiendas/mis-tiendas` devuelve las tiendas vinculadas.

### Cliente registrado en varias tiendas

El alta reutiliza una cuenta CLIENTE activa si el correo y el DNI corresponden a las fichas existentes; no cambia la contraseña de una cuenta vinculada. `contrasenaTemporal` se exige solamente para una cuenta nueva. Cada tienda tiene una ficha independiente y la baja de esa ficha no desactiva la cuenta compartida. El correo de acceso no es editable; tampoco el DNI de una ficha vinculada. `GET /api/v1/portal/mis-tiendas` devuelve las fichas y sus deudas por establecimiento y moneda, incluidas las fichas sin pendientes. Las rutas `GET /api/v1/portal/mi-cuenta`, `/api/v1/corte/mi-cuenta` y `/api/v1/mora/mi-cuenta` aceptan `idTienda`. Si el cliente tiene varias fichas, ese parámetro es obligatorio. Solo puede consultar las fichas de su propia cuenta. No se consolidan deudas de monedas distintas.

### Registro de ventas y cortes

El POST de ventas exige la cabecera `Idempotency-Key` (8 a 64 caracteres). El frontend debe generar una clave nueva por venta y reutilizarla si reintenta la misma operación; no debe usar una nueva clave al reintentar. La simulación no requiere clave. Las ventas bloquean la ficha del cliente, la condición crediticia y los productos seleccionados para evitar cambios simultáneos de estado o precio. Las restricciones únicas de correo, ficha por tienda y DNI, vínculo usuario-tienda y número de cuota protegen también las escrituras concurrentes. Antes de importar una BD existente, verificar duplicados y completar los precios USD únicamente en los productos que se ofrecerán en esa moneda. Los listados de corte mantienen `ciclo=AAAA-MM` y `fechaEvaluacion` opcionales; por defecto toman el mes y la fecha actuales de Lima.


---

## Despliegue académico en AWS

La aplicación utiliza Amazon EC2 (Amazon Linux 2023, t3.small, EBS gp3 de 20 GiB) y Amazon RDS PostgreSQL 16 con acceso público desactivado. En EC2, Caddy termina HTTPS y envía las solicitudes al contenedor frontend (Nginx); este sirve React y reenvía `/api/` al backend por la red interna de Docker.

```text
Navegador -> HTTPS / Caddy -> Nginx / React -> API Spring Boot -> RDS PostgreSQL
                                                    |
                                        volumen productos_data
```

Las imágenes del backend y frontend se construyen en una máquina local y se transfieren a EC2 con `docker save`, SCP y `docker load`. El despliegue es manual; no utiliza ECR ni CI/CD.

### Construcción de la imagen

Desde la raíz del backend:

```bash
docker build -t jades-backend:1.0 .
```

Construye también `jades-frontend:1.0` desde su repositorio. El Dockerfile del backend compila con JDK 21 y ejecuta el JAR con JRE 21.

### Docker Compose

El archivo de despliegue se mantiene en la carpeta `~/jades-deploy` de EC2, separado de los repositorios. Configuración de referencia de los servicios:

```yaml
name: jades
services:
  backend:
    image: jades-backend:1.0
    restart: unless-stopped
    environment:
      DB_URL: ${DB_URL}
      DB_USER: postgres
      DB_PASSWORD: ${DB_PASSWORD}
      JWT_SECRET: ${JWT_SECRET}
      JADES_FRONTEND_ORIGIN: ${PUBLIC_URL}
      PRODUCTOS_IMAGENES_DIR: /app/uploads/productos
      PRODUCTOS_IMAGENES_BASE_URL: ${PUBLIC_URL}
      TZ: America/Lima
    volumes:
      - productos_data:/app/uploads/productos
  frontend:
    image: jades-frontend:1.0
    restart: unless-stopped
    ports:
      - "127.0.0.1:8088:80"
    depends_on:
      - backend
volumes:
  productos_data:
```

Caddy se configura en `compose.override.yml` con los puertos 80 y 443, un Caddyfile montado en solo lectura y volúmenes persistentes para sus certificados. El archivo `.env` del servidor contiene la URL JDBC de RDS (con `sslmode=require`), la contraseña, el secreto JWT y `PUBLIC_URL`. Debe mantenerse privado y fuera de Git.

```bash
docker compose up -d
docker compose ps
```

Los puertos 8080 y 5432 no se exponen a Internet. SSH se limita a la IP autorizada; HTTP y HTTPS se permiten para el acceso web. RDS acepta conexiones desde la infraestructura EC2 autorizada. Conserva respaldos de PostgreSQL y del volumen de imágenes. No utilices `docker compose down -v` sobre el entorno desplegado.

El conjunto de datos académico se preparó por separado y no forma parte del inicio automático de Spring Boot. Las credenciales de demostración se entregan por un canal privado.
