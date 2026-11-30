# TeqGastos

Aplicación Android para la **rendición de gastos de técnicos en terreno**. El técnico fotografía sus boletas y arma rendiciones. La jefatura revisa cada gasto (aprueba, observa o rechaza) y Finanzas da la aprobación final y registra el pago.

La app (Kotlin + Jetpack Compose) consume dos **microservicios Spring Boot** con bases MySQL propias, mediante Retrofit. Además usa Room como copia local, para que las pantallas carguen al instante y funcionen sin señal.

Asignatura DSY1105 · Desarrollo de Aplicaciones Móviles · Duoc UC · Evaluación Parcial 4

---

## 1. Integrantes

| Nombre | GitHub |
|---|---|
| Benjamín Carrillo | [@BenjaminCarrillo](https://github.com/BenjaminCarrillo) |
| _(completar nombre)_ Hernández | [@Hiko-shr](https://github.com/Hiko-shr) |

**Repositorios**

| Proyecto | Enlace |
|---|---|
| App Android | https://github.com/Hiko-shr/groupe7_app |
| Microservicio de usuarios (`ms-usuarios`) | _(completar enlace)_ |
| Microservicio de rendiciones (`ms-rendiciones`) | _(completar enlace)_ |
| Tablero Trello | _(completar enlace)_ |

---

## 2. Funcionalidades

### Técnico
- **Inicio:** resumen del mes (en borrador, en aprobación, por reembolsar, reembolsado), aviso de rendiciones observadas y la rendición en curso.
- **Mis rendiciones:** lista con filtros (Todas, Borrador, En aprobación, Observadas).
- **Nueva rendición:** gastos generales o comisión de servicio, período de máximo 31 días y centro de costo.
- **Registrar gasto:**
  - Foto del comprobante con la cámara y ubicación GPS.
  - Boleta, factura o ticket, con validación del **RUT chileno (módulo 11)**.
  - **Topes por categoría:** por gasto o diario. Si la categoría lo permite, el exceso se admite con justificación; si no, se descuenta del reembolso.
  - **Detección de comprobantes duplicados** (RUT + folio) contra todos los gastos del servidor.
- **Detalle de la rendición:** totales por medio de pago, exceso, reembolso estimado e historial de estados.
- **Enviar a aprobación**, y responder las observaciones de la jefatura para reenviar.

### Jefatura
- **Bandeja** con las rendiciones enviadas por su equipo: total, alertas por exceso y días de espera.
- **Revisar cada gasto:** aprobar (puede rebajar el monto), observar (con comentario) o rechazar (con motivo).
- **Finalizar la revisión:** la rendición queda aprobada, observada (vuelve al técnico) o rechazada.

### Finanzas
- **Bandeja** de rendiciones aprobadas por la jefatura, con el monto aprobado y el reembolso.
- **Aprobación final** o rechazo con comentario.
- **Registrar pago:** una transferencia por una o varias rendiciones del mismo técnico, con número de operación.

### Comunes
- **Inicio de sesión** validado por el microservicio de usuarios. La sesión se guarda con DataStore.
- **Perfil** con tema claro u oscuro y estado de los permisos.
- **Avisos de error del servidor:** sin conexión, comprobante duplicado, etc.

---

## 3. Arquitectura y tecnologías

```
App Android (MVVM)                         Microservicios (Spring Boot 4 · Java 21)
┌──────────────┐   ┌──────────────┐        ┌───────────────────────┐   ┌──────────────────────────┐
│ UI (Compose) │ → │  ViewModel   │        │ ms-usuarios    :8081  │   │ ms-rendiciones    :8084  │
└──────────────┘   └──────┬───────┘        │ MySQL teqgastos_      │   │ MySQL teqgastos_         │
                   ┌──────▼───────┐ HTTP   │       usuarios        │   │       rendiciones        │
                   │ Repositorio  │ ─────→ └───────────────────────┘   └──────────────────────────┘
                   └──────┬───────┘ Retrofit
                   ┌──────▼───────┐
                   │ Room (caché) │
                   └──────────────┘
```

- **App:**
  - Kotlin, Jetpack Compose y Material 3, con arquitectura MVVM (ViewModel + StateFlow).
  - Navigation Compose para moverse entre pantallas.
  - Retrofit + Gson para hablar con los microservicios.
  - Room (copia local), DataStore (sesión y tema), Coil (fotos) y Play Services Location (GPS).
- **Microservicios:** Spring Boot, Spring Data JPA y MySQL (XAMPP). Los errores se devuelven como `{"status": 409, "message": "..."}`, y la app muestra ese mensaje.
- **Cómo se sincronizan los datos:** la pantalla recibe al instante lo guardado en Room y, al mismo tiempo, se piden los datos frescos al microservicio. Las escrituras van primero al servidor, que vuelve a validar las reglas, y después se actualiza Room.

---

## 4. Endpoints

La "API externa" que consume la app son los dos microservicios REST propios, a través de Retrofit (`model/remote/UsuariosApi.kt` y `model/remote/RendicionesApi.kt`).

Desde el emulador, el computador se llama `10.0.2.2`. Las URLs están en `model/remote/RetrofitClient.kt`.

### ms-usuarios — `http://localhost:8081`

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/api/usuarios/login` | Inicio de sesión: `{correo, clave}`. Responde 401 si las credenciales son incorrectas |
| GET | `/api/usuarios` | Lista los usuarios |
| GET | `/api/usuarios?jefaturaId={id}` | Técnicos del equipo de una jefatura |
| GET | `/api/usuarios/{id}` | Obtiene un usuario |
| POST | `/api/usuarios` | Crea un usuario. Responde 409 si el correo ya existe |
| PUT | `/api/usuarios/{id}` | Actualiza un usuario |
| DELETE | `/api/usuarios/{id}` | Elimina un usuario |

### ms-rendiciones — `http://localhost:8084`

**Catálogos**

| Método | Endpoint | Descripción |
|---|---|---|
| GET / POST | `/api/categorias` | Lista o crea categorías (con tope por gasto o diario) |
| GET / PUT / DELETE | `/api/categorias/{id}` | Obtiene, actualiza o elimina una categoría |
| GET / POST | `/api/centros-costo` | Lista o crea centros de costo |
| GET / PUT / DELETE | `/api/centros-costo/{codigo}` | Obtiene, actualiza o elimina un centro de costo |

**Rendiciones**

| Método | Endpoint | Descripción |
|---|---|---|
| GET | `/api/rendiciones?usuarioId=` · `?estado=` · `?usuarioIds=1,2&estado=` | Mis rendiciones, por estado o la bandeja de la jefatura |
| GET | `/api/rendiciones/{id}` | Obtiene una rendición |
| POST | `/api/rendiciones` | Crea una rendición. El servidor asigna el número `RND-AAAA-NNNNNN` |
| PUT | `/api/rendiciones/{id}` | Actualiza una rendición en borrador u observada |
| DELETE | `/api/rendiciones/{id}` | Elimina una rendición en borrador |
| POST | `/api/rendiciones/{id}/enviar` | El técnico la envía a aprobación |
| POST | `/api/rendiciones/{id}/estado` | La jefatura finaliza (aprobada, observada o rechazada) o Finanzas rechaza |
| POST | `/api/rendiciones/{id}/aprobar-finanzas` | Aprobación final de Finanzas |
| GET | `/api/rendiciones/{id}/historial` | Historial de cambios de estado |

**Gastos**

| Método | Endpoint | Descripción |
|---|---|---|
| GET | `/api/gastos?rendicionId=` · `?usuarioId=` · `?usuarioIds=` · `?estadoRendicion=` | Gastos filtrados |
| GET | `/api/gastos/{id}` | Obtiene un gasto |
| POST | `/api/gastos` | Crea un gasto. Valida RUT, folio y duplicados (409) |
| PUT | `/api/gastos/{id}` | Actualiza un gasto en borrador u observado |
| DELETE | `/api/gastos/{id}` | Elimina un gasto |
| POST | `/api/gastos/{id}/resolver` | La jefatura aprueba, observa o rechaza el gasto |
| GET | `/api/gastos/duplicado?rut=&folio=&excluirId=` | Indica en qué rendición ya está ese comprobante |
| GET | `/api/gastos/acumulado?usuarioId=&categoriaId=&fecha=&excluirId=` | Lo ya gastado ese día en la categoría (tope diario) |

**Pagos**

| Método | Endpoint | Descripción |
|---|---|---|
| GET | `/api/pagos` | Lista los pagos |
| POST | `/api/pagos` | Registra una transferencia y deja las rendiciones como pagadas |

La colección de Postman con todos los endpoints y el flujo completo está en `postman/TeqGastos.postman_collection.json`.

---

## 5. Pasos para ejecutar

### Requisitos
- Android Studio, con un emulador Android 8.0 (API 26) o superior.
- JDK 21, para los microservicios.
- XAMPP con MySQL (usuario `root`, sin contraseña).
- Postman.

### Paso a paso
1. **Inicia MySQL** desde el panel de XAMPP. Las bases `teqgastos_usuarios` y `teqgastos_rendiciones` se crean solas.
2. **Levanta los microservicios.** En la carpeta de cada uno, ejecuta:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
   - `ms-usuarios` queda en el puerto **8081**.
   - `ms-rendiciones` queda en el puerto **8084**.
3. **Carga los datos de prueba:**
   1. En Postman, usa **Import** y elige `postman/TeqGastos.postman_collection.json`.
   2. Clic derecho en la colección → **Run collection** → **Run**.
   3. Se crean los usuarios, las categorías, los centros de costo y rendiciones de ejemplo en todos los estados.
4. **Ejecuta la app.** Hay dos opciones:
   - Abre este proyecto en Android Studio y pulsa **Run ▶** con el emulador encendido.
   - O arrastra `app/release/app-release.apk` al emulador para instalar el APK firmado.
5. **Ingresa** con alguno de estos usuarios. Todos tienen la contraseña `Teq12345`.

   | Rol | Correo |
   |---|---|
   | Técnico | `tecnico@teqmed.cl` |
   | Jefatura | `jefatura@teqmed.cl` |
   | Finanzas | `finanzas@teqmed.cl` |

> En un teléfono físico, cambia `10.0.2.2` por la IP del computador en `RetrofitClient.kt` y en `res/xml/network_security_config.xml`.

---

## 6. Pruebas unitarias

Las pruebas están en `app/src/test`. Usan **JUnit 4**, **MockK**, que simula los repositorios, la API y la base de datos, y **kotlinx-coroutines-test**. Son más de 200 pruebas sobre:
- **ViewModels:** estados de pantalla, validaciones y llamadas al repositorio.
- **Repositorios:** sincronización entre Room y el microservicio, y el comportamiento sin conexión.
- **Validadores y reglas de negocio:** RUT, topes, montos y fechas.
- **Mappers y manejo de errores HTTP** de la capa remota.

**Cómo ejecutarlas:** clic derecho en `app/src/test/java` → **Run 'Tests' with Coverage**. También se pueden correr por terminal:

```powershell
.\gradlew testDebugUnitTest
.\gradlew createDebugUnitTestCoverageReport   # reporte en app/build/reports/coverage/test/debug/index.html
```

**Cobertura de líneas de la lógica**

| Paquete | Cobertura |
|---|---|
| `viewmodel` | 96 % |
| `model.repository` | 82 % |
| `model.remote` | 91 % |
| `model.validation` | 100 % |
| `model.rules` | 100 % |

> Las pantallas (`ui`), los DAO y la base de datos Room no se cuentan. Necesitan Android real y se prueban con pruebas instrumentadas, no unitarias.

---

## 7. APK firmado

| | |
|---|---|
| APK firmado | `app/release/app-release.apk` |
| Keystore | `app/keystore/teqgastos.jks` |
| Alias | `teqgastos` |
| Configuración | bloque `signingConfigs` de `app/build.gradle.kts` |

**Cómo generar el APK:** en Android Studio, **Build → Generate Signed App Bundle or APK… → APK**. Elige el keystore `app/keystore/teqgastos.jks` y la variante **release**. El APK queda en `app/release/app-release.apk`.

También se puede generar por terminal, porque la firma está configurada en Gradle:

```powershell
.\gradlew assembleRelease
# queda en app/build/outputs/apk/release/app-release.apk
```

![Keystore .jks en el proyecto](docs/jks.png)

![APK firmado](docs/apk-firmado.png)

> La contraseña del keystore está en `build.gradle.kts` porque la evaluación pide incluir la firma en el repositorio. En un proyecto real iría en `local.properties` o en variables de entorno, fuera de Git.
