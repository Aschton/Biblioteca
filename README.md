# 1. Museo de los Museos

App móvil Android (**Kotlin + Jetpack Compose, MVVM**) para explorar museos virtuales de Iberoamérica en un mapa, revisar un catálogo de cursos y productos, y gestionar pedidos. Se conecta a **3 microservicios Spring Boot con MySQL** y consume la **API externa Open-Meteo** para mostrar el clima en la ciudad de cada museo.

> Proyecto académico de DSY1105 (Desarrollo de Aplicaciones Móviles), Evaluación Parcial 4, Duoc UC. Todos los datos, precios, cuentas y envíos son **ficticios**.

```
MuseoDeLosMuseos/
├── android-app/                     ← abrir con Android Studio
│   ├── app/src/main/java/cl/duoc/museo/
│   │   ├── data/
│   │   │   ├── local/               ← Room: entidades, DAOs, base de datos
│   │   │   ├── remote/              ← Retrofit: un archivo por API (MuseosApi, CatalogoApi,
│   │   │   │                          PedidosApi, WeatherApi), DTOs, mappers y RetrofitClient
│   │   │   └── repository/          ← repositorios (unen Room + microservicios + API externa)
│   │   ├── ui/
│   │   │   ├── screens/             ← pantallas Compose
│   │   │   ├── components/          ← componentes reutilizables (WeatherCard, etc.)
│   │   │   ├── viewmodel/           ← un archivo por ViewModel
│   │   │   ├── navigation/          ← rutas y NavHost
│   │   │   └── theme/               ← colores y tipografía
│   │   ├── notifications/           ← notificaciones locales
│   │   └── util/                    ← validaciones, formato, cálculo de envío, QR
│   ├── app/src/test/                ← pruebas unitarias (mismas carpetas que main)
│   ├── museo-release.jks            ← llave de firma (ver 7.4)
│   └── release/                     ← APK firmado
└── backend/
    ├── ms-museos/   (8081)
    ├── ms-catalogo/ (8082)
    ├── ms-pedidos/  (8083)
    └── levantar-microservicios.bat
```

Cada microservicio sigue la misma arquitectura en capas:

```
src/main/java/cl/duoc/museo/<servicio>/
├── controller/   ← endpoints REST (solo reciben y responden, sin lógica)
├── service/      ← lógica de negocio y validaciones
├── repository/   ← acceso a datos (Spring Data JPA)
├── model/        ← entidades JPA (tablas MySQL)
├── dto/          ← objetos de entrada/salida (un archivo por DTO)
├── exception/    ← GlobalExceptionHandler y formato de error JSON
├── config/       ← CORS y datos de demostración (DataLoader)
└── client/       ← solo ms-pedidos: cliente HTTP hacia ms-catalogo
```

## 2. Integrantes

| Integrante | GitHub | Responsabilidades |
|---|---|---|
| Aschton Medolphe | [@Aschton](https://github.com/Aschton) | Desarrollo completo: app Android, microservicios Spring Boot, base de datos MySQL, pruebas unitarias y APK firmado |

**Planificación del proyecto (tablero Kanban en Jira):** https://bibliotecaa.atlassian.net/jira/core/projects/BIB/board?filter=&groupBy=none

![Tablero de planificación](docs/tablero-planificacion.png)

## 3. Cómo funciona la aplicación

### 3.1 Flujo general
1. Se levantan los 3 microservicios (Spring Boot) con MySQL encendido.
2. El usuario abre la app en el emulador e inicia sesión. Según su rol ve un menú distinto.
3. Cada vez que la app necesita datos (museos, productos, pedidos), la pantalla se los pide a su **ViewModel**, el ViewModel al **Repository**, y el Repository llama con **Retrofit** al microservicio que corresponde.
4. El microservicio recibe la petición en su **controller**, aplica la lógica en el **service** y guarda o lee en **MySQL** a través del **repository** (JPA).
5. La respuesta vuelve en JSON, Retrofit la convierte en objetos Kotlin y la pantalla se actualiza sola (StateFlow).
6. Para el clima, la app llama directamente a la **API externa Open-Meteo** con la latitud y longitud del museo.

```
Pantalla → ViewModel → Repository → Retrofit → Microservicio (controller → service → repository) → MySQL
```

### 3.2 Qué puede hacer cada rol
- **Cliente:** ve el mapa de museos y entra a su ficha (visita virtual, clima y pronóstico, favoritos y QR). Revisa el catálogo de cursos y productos, los agrega al carrito y hace pedidos con cálculo de envío. Ve su historial y recibe notificaciones cuando cambia el estado de un pedido.
- **Investigador:** crea y corrige fichas de museos (con foto y ubicación en el mapa). Las fichas quedan para que el administrador las publique.
- **Administrador:** publica, retira o elimina fichas de museos. Hace el **CRUD de productos** (crear con foto, modificar, desactivar y eliminar). Gestiona los pedidos (cambia el estado o los elimina) y publica avisos.

### 3.3 Ejemplo: crear un producto con foto (CRUD)
1. El administrador entra a **Catálogo → Nuevo producto**, llena el formulario (validado) y saca una foto con la cámara.
2. La app envía `POST /api/products` a `ms-catalogo`, que guarda el producto en la tabla `product` de MySQL.
3. Luego la app sube la foto con `POST /api/products/{id}/image` y el backend la guarda en la columna `image_data`.
4. Al editar se usa `PUT /api/products/{id}` y al borrar `DELETE /api/products/{id}`. Los cambios se ven en phpMyAdmin (`museo_catalogo` → `product`).

### 3.4 Ejemplo: hacer un pedido
1. El cliente agrega productos al carrito y elige país y tipo de envío.
2. La app envía el pedido a `ms-pedidos` (`POST /api/orders`).
3. `ms-pedidos` consulta precios y stock en `ms-catalogo` y le pide descontar el stock. Si no alcanza, el pedido se rechaza.
4. El pedido queda guardado en `museo_pedidos` y aparece en el historial del cliente.

### 3.5 Si la base de datos está apagada
Si MySQL está apagado, el microservicio responde **503** con un mensaje de error en JSON (`GlobalExceptionHandler`) y la app muestra *"No hay conexión con el backend. No se guardó nada"*. Nada se guarda en el teléfono en ese caso. El catálogo ya descargado se sigue viendo gracias a la caché local en Room (SQLite).

## 4. Cómo usar la aplicación

> Antes de abrir la app, enciende MySQL en XAMPP y levanta los microservicios (doble clic en `INICIAR-DEFENSA.bat` o en `backend\levantar-microservicios.bat`). Luego ejecuta la app desde Android Studio con **Run ▶** (ver sección 7).

### 4.1 Entrar a la app
1. Al abrir la app aparece la pantalla de **inicio de sesión**.
2. Escribe el correo y la contraseña de una de las cuentas de prueba:

   | Rol | Correo | Contraseña |
   |---|---|---|
   | Administrador | admin@museo.cl | Admin123 |
   | Investigador | investigador@museo.cl | Investiga123 |
   | Cliente | cliente@museo.cl | Cliente123 |

3. También puedes crear una cuenta nueva desde **Registrarse**. Los campos se validan: correo con formato correcto, contraseña segura y campos obligatorios. Si algo está mal, el error aparece bajo el campo.
4. La sesión queda guardada. Para salir, usa **Cerrar sesión** en el perfil.

### 4.2 Usar la app como Cliente
1. **Explorar museos:** en el **mapa** aparecen los museos. Puedes filtrar por país o proyecto y usar el botón de **mi ubicación**.
2. **Ver un museo:** toca un museo para abrir su ficha. Ahí ves la descripción, la **visita virtual**, el **clima actual y el pronóstico de 3 días** (Open-Meteo) y su código QR. Puedes marcarlo como **favorito**.
3. **Catálogo:** entra al catálogo de cursos, libros, materiales y artículos. Usa la búsqueda y los filtros por categoría.
4. **Comprar:** toca un producto, elige la cantidad y agrégalo al **carrito**. En el carrito eliges el país y el tipo de envío (estándar, express o retiro en sede), revisas el total y confirmas el pedido. La app revisa el stock con el backend antes de confirmar.
5. **Mis pedidos:** en el historial ves tus pedidos y su estado. Cuando el administrador cambia el estado, te llega una **notificación**.
6. **Lector QR:** escanea con la cámara (o elige una imagen de la galería) el QR de un museo o producto para abrir su ficha.
7. **Perfil:** puedes cambiar tu foto de perfil con la cámara.

### 4.3 Usar la app como Investigador
1. Entra con la cuenta de investigador.
2. Crea una **nueva ficha de museo**: llena el formulario (nombre, país, ciudad, descripción, clasificación, enlace de visita virtual), marca la ubicación y saca una foto.
3. Guarda. La ficha queda pendiente hasta que el administrador la publique.
4. Puedes volver a abrir tus fichas para **corregirlas**.

### 4.4 Usar la app como Administrador
1. **Fichas de museos:** revisa las fichas, y publícalas, retíralas o elimínalas.
2. **Productos (CRUD):**
   - **Crear:** nuevo producto → llena el formulario → saca una foto → guardar. La foto se sube al backend y queda en MySQL.
   - **Leer:** el producto aparece en el catálogo.
   - **Modificar:** abre el producto, cambia los datos (por ejemplo el precio) y guarda.
   - **Desactivar:** el producto deja de mostrarse a los clientes sin borrarse.
   - **Eliminar:** borra el producto del backend y de la app.
3. **Pedidos:** revisa los pedidos de todos los clientes, cambia su estado o elimínalos.
4. **Avisos:** publica avisos que verán los usuarios de la app.

### 4.5 Comprobar que los datos quedan en la base de datos
1. Con Apache y MySQL encendidos en XAMPP, abre http://localhost/phpmyadmin
2. Entra a `museo_catalogo` → `product` (productos), `museo_museos` (museos y avisos) o `museo_pedidos` (pedidos).
3. Lo que crees, modifiques o borres en la app se ve reflejado ahí al recargar.
4. La foto de un producto se puede ver en el navegador: `http://localhost:8082/api/products/{id}/image`

## 5. Funcionalidades

**Roles:** Administrador, Investigador y Cliente, cada uno con su propia navegación y permisos.

- **Inicio de sesión y registro** con validación de formularios. La sesión se guarda en el teléfono y los datos de cada usuario se mantienen separados.
- **Mapa de museos** (OpenStreetMap) con filtros por país y proyecto, y botón "mi ubicación".
- **Ficha de museo** con visita virtual, favoritos, código QR y **clima actual + pronóstico de 3 días (Open-Meteo)**.
- **CRUD de fichas de museo:** el Investigador crea y corrige fichas; el Administrador las publica, las retira o las **elimina**.
- **Catálogo** de cursos, libros, materiales y artículos, con búsqueda, filtros y validación de stock contra el backend.
- **CRUD de productos (Administrador):** crear, modificar, desactivar y **eliminar**.
- **Carrito y pedidos** con cálculo de envío ficticio (nacional, Latinoamérica o resto del mundo; estándar, express o retiro en sede). El descuento de stock lo hace `ms-pedidos` llamando a `ms-catalogo`.
- **Gestión de solicitudes (Administrador):** cambiar el estado de un pedido (el cliente recibe una notificación) o **eliminarlo**.
- **Lector QR** con CameraX + ML Kit (también desde la galería) e historial de lecturas.
- **Notificaciones** locales y avisos publicados en `ms-museos`.
- **Cámara** para la foto de perfil y las fotos de fichas y productos. La foto de cada producto se sube a `ms-catalogo` y queda guardada en MySQL (tabla `product`, columna `image_data`).
- **Caché local:** el catálogo y los museos descargados se guardan en Room (SQLite) para poder verlos aunque el backend no responda. **Crear, editar, eliminar y comprar requieren el backend**: si no está disponible, no se guarda nada y la app muestra *"No hay conexión con el backend"*.

## 6. Endpoints utilizados

### 6.1 API externa: Open-Meteo

API pública y gratuita, no necesita API key. Se consume con Retrofit (`data/remote/WeatherApi.kt`) desde `WeatherRepository`, y el resultado se muestra en la tarjeta **"Clima ahora en …"** de la ficha de cada museo. Sus datos **no se guardan en Room ni se envían a los microservicios**.

| Método | URL |
|---|---|
| GET | `https://api.open-meteo.com/v1/forecast?latitude={lat}&longitude={lng}&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=3` |

Ejemplo (Santiago): https://api.open-meteo.com/v1/forecast?latitude=-33.43&longitude=-70.64&current=temperature_2m,weather_code&timezone=auto

### 6.2 Microservicios propios (Spring Boot 3 + JPA + MySQL)

Cada microservicio tiene **su propia base de datos** (`museo_museos`, `museo_catalogo`, `museo_pedidos`) y se comunican por REST.

**ms-museos: `http://localhost:8081`**

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/museums?country=&project=` | Lista con filtros |
| GET | `/api/museums/{id}` | Detalle |
| POST | `/api/museums` | Crear ficha |
| PUT | `/api/museums/{id}` | Actualizar ficha |
| DELETE | `/api/museums/{id}` | Eliminar ficha |
| GET | `/api/qr/{code}` | Resolver QR `MUSEO:<id>` |
| GET / POST | `/api/notices` | Listar / publicar avisos |
| DELETE | `/api/notices/{id}` | Eliminar aviso |

**ms-catalogo: `http://localhost:8082`**

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/products?category=&q=` | Catálogo con filtros |
| GET | `/api/products/{id}` | Detalle |
| POST | `/api/products` | Crear |
| PUT | `/api/products/{id}` | Actualizar |
| PATCH | `/api/products/{id}/deactivate` | Desactivar |
| DELETE | `/api/products/{id}` | Eliminar |
| POST | `/api/products/{id}/image` | Subir la foto del producto (multipart, campo `file`). Se guarda en MySQL |
| GET | `/api/products/{id}/image` | Ver la foto guardada |
| GET | `/api/products/{id}/availability?qty=` | Validar stock |
| POST | `/api/products/{id}/decrease-stock` | Descontar stock (lo llama ms-pedidos) |
| GET | `/api/qr/{code}` | Resolver QR `PROD:<id>` |

**ms-pedidos: `http://localhost:8083`**

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/orders` | Crear pedido o solicitud de información (consulta precios y stock en ms-catalogo) |
| GET | `/api/orders?userEmail=` | Historial del cliente o de todos (Administrador) |
| GET | `/api/orders/{id}` | Detalle |
| PATCH | `/api/orders/{id}/status` | Cambiar estado |
| DELETE | `/api/orders/{id}` | Eliminar |
| POST | `/api/shipping/quote` | Cotizar envío |

## 7. Pasos para ejecutar

### 7.1 Requisitos
- Android Studio (incluye JDK 17+).
- MySQL 8 (XAMPP, Laragon o MySQL Server). Por defecto se usa el usuario `root` **sin clave**, como en XAMPP.
- Maven, solo si vas a levantar los microservicios por cmd (IntelliJ ya lo trae).

### 7.2 Levantar los microservicios
1. Enciende MySQL (en XAMPP: **Start** en MySQL). Las bases de datos se crean solas.
2. Si tu MySQL tiene otro usuario o clave, configúralos en la misma ventana de cmd antes de levantar:
   ```cmd
   set DB_USER=root
   set DB_PASSWORD=tu_clave
   ```
3. Levanta los tres:
   - **Opción A (cmd):** doble clic en `backend\levantar-microservicios.bat`. Se abren 3 ventanas.
   - **Opción B (IntelliJ):** abre cada carpeta `ms-*` y ejecuta su clase `Ms...Application`.
   - **Opción C (cmd, uno por uno):**
     ```cmd
     cd backend\ms-museos
     mvn spring-boot:run
     ```
4. Comprueba en el navegador:
   - http://localhost:8081/api/museums
   - http://localhost:8082/api/products
   - http://localhost:8083/api/orders

   La primera vez se cargan datos de demostración (12 museos, 8 productos).

> Levanta **ms-catalogo antes de crear pedidos**: ms-pedidos lo necesita para validar precios y stock.

### 7.3 Ejecutar la app
1. En Android Studio: **File → Open → `android-app`** y espera el *Gradle Sync*.
2. Crea un emulador (Device Manager → Pixel, API 34 o 35) y presiona **Run ▶**.
3. El emulador llega a tu PC por `10.0.2.2`, que ya está configurado.

**Teléfono físico:** en `app/build.gradle.kts`, reemplaza `10.0.2.2` por la IP de tu PC (la ves en cmd con `ipconfig`) en `MUSEOS_URL`, `CATALOGO_URL` y `PEDIDOS_URL`. Agrega esa IP en `app/src/main/res/xml/network_security_config.xml` y permite los puertos 8081 a 8083 en el Firewall de Windows.

**Cuentas de prueba:**

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | admin@museo.cl | Admin123 |
| Investigador | investigador@museo.cl | Investiga123 |
| Cliente | cliente@museo.cl | Cliente123 |

### 7.4 Generar el APK firmado (desde Android Studio)
1. Abre la carpeta `android-app` en Android Studio.
2. Menú **Build → Generate App Bundles or APKs → Generate Signed App Bundle or APK**.
3. Elige **APK** → **Next**.
4. La primera vez, crea la llave con **Create new...** (ruta `android-app\museo-release.jks`, alias `museo`, validez 25 años). Después se usa con **Choose existing...**.
5. Escribe las contraseñas del keystore y de la llave → **Next**.
6. Selecciona la variante **release** → **Create**.
7. El APK firmado queda en `android-app\app\release\app-release.apk`.

Las capturas de este proceso están en la sección 8.

La firma también queda configurada en `app/build.gradle.kts` (`signingConfigs.release`), que lee `keystore.properties`, para generar el APK por consola con `gradlew assembleRelease` si hace falta.

Para verificar la firma:
```cmd
"%LOCALAPPDATA%\Android\Sdk\build-tools\35.0.0\apksigner.bat" verify --print-certs app\release\app-release.apk
```

> ⚠️ En un proyecto real, el `.jks` y `keystore.properties` **nunca** se suben a un repositorio público. Aquí se incluyen porque la evaluación lo pide expresamente.

### 7.5 Pruebas unitarias y cobertura
**App (más de 130 pruebas con JUnit 4 + MockK + kotlinx-coroutines-test + MockWebServer)** sobre ViewModels, repositorios, utilidades, mapeos de red y la API externa:
```cmd
cd android-app
gradlew testDebugUnitTest
gradlew koverHtmlReportDebug
gradlew koverVerifyDebug
```
- Reporte de cobertura: `app\build\reports\kover\htmlDebug\index.html`
- `koverVerifyDebug` falla si la cobertura de la lógica baja del **80%**.
- Se mide la lógica: ViewModels, repositorios, `util` y `data.remote`. Quedan fuera la interfaz Compose, las clases que genera Room y el código de arranque.

**Microservicios (JUnit 5 + Mockito + MockMvc, con H2 en memoria, así que no necesitan MySQL):**
```cmd
cd backend\ms-pedidos
mvn test
```

## 8. Capturas de la firma del APK

**1. Llave de firma (`museo-release.jks`, alias `museo`)** en el asistente de Android Studio:

![Llave de firma](docs/firma-1-llave.png)

**2. Variante `release` firmada con la llave `museo`:**

![Variante release](docs/firma-2-release.png)

**3. APK firmado generado correctamente:**

![APK generado](docs/firma-3-apk-generado.png)

## 9. Arquitectura

```
UI (Compose) → ViewModel (StateFlow) → Repository ─┬─ Room (caché local, SQLite)
                                                   ├─ Retrofit → ms-museos   :8081 → MySQL museo_museos
                                                   ├─ Retrofit → ms-catalogo :8082 → MySQL museo_catalogo
                                                   ├─ Retrofit → ms-pedidos  :8083 → MySQL museo_pedidos
                                                   │                  └── REST → ms-catalogo (precios y stock)
                                                   └─ Retrofit → Open-Meteo (API externa)
```
