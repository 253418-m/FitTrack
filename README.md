# FitTrack Gym

FitTrack Gym es el MVP de Unidad 4 para gestionar un gimnasio desde Android. Reúne el alta de usuarios, la coordinación entre atletas y entrenadores y el seguimiento diario, que de otro modo quedan dispersos entre registros manuales, mensajes y notas.

## Alcance y roles

| Rol | Funciones |
|---|---|
| Administrador | Consulta cupos y usuarios, registra atletas y entrenadores, reenvía activaciones y desactiva o reactiva cuentas. |
| Entrenador | Consulta los atletas vinculados, asigna y gestiona rutinas y registra opiniones según el vínculo. |
| Atleta | Selecciona entrenador directamente, consulta y confirma ejercicios, registra hábitos y consulta su progreso. |

El MVP cubre vínculos y opiniones (P01), rutinas y cumplimiento (P02), hábitos y progreso (P03) y administración y activación (PN04). Incluye Login, Contáctame y calculadora corporal con referencias CDC y OMS. [Ingeniería de requerimientos](docs/ingenieria-de-requerimientos.md) · [Procesos y flujos](docs/business-processes.md) · [Requisitos](docs/requirements.md) · [Historias y criterios de aceptación](docs/user-stories.md)

ADMIN registra cada cuenta deportiva con nombre, correo y rol. La API comprueba el cupo por rol y reserva una plaza mientras la cuenta está pendiente. La persona recibe un enlace HTTPS de un solo uso, con vigencia de 24 horas, para establecer sus credenciales e iniciar sesión después en Android. El registro público por invitación se retiró. El endpoint anterior responde HTTP 410. [Contrato de API](docs/api-contract.md)

## Instalar el APK firmado

El Build 2 se instala en **Android 8.0 o superior** sin Android Studio. Obtén el archivo por el canal de entrega, verifica su SHA-256, ábrelo en Android y concede permiso de instalación a la aplicación que lo abre. Una instalación debug previa usa otro certificado. Usa un dispositivo de prueba separado si necesitas preservar esa instalación. Una actualización desde un release anterior requiere el mismo identificador y certificado y un `versionCode` mayor.

| Dato | Valor |
|---|---|
| APK de entrega | `FitTrack-Gym-v1.0-build2.apk` |
| Versión | `1.0`, `versionCode=2` |
| Paquete y SDK | `com.upchiapas.fittrack`, mínimo 26, objetivo 37 |
| Tamaño | 4 912 605 bytes |
| SHA-256 | `13FB63C385DBEAE60D9BD376C4D2B17B1A2FB3068826CE6E4BCB4CF31E973F71` |
| Firma | RSA 3072 bits, APK Signature Scheme v2 y v3 |

El inicio del Build 2 está validado. Las pruebas funcionales de etapas anteriores se registran con su alcance en la rúbrica. El APK se entrega fuera de Git. Antes de redistribuirlo fuera del canal autorizado, revisar las condiciones pendientes de los datos OMS. [Firma, certificado y actualización](docs/android-release-signing.md) · [Referencias de crecimiento](app/src/main/resources/growth/README.md)

## API y disponibilidad

- [API HTTPS](https://fittrack-gym.duckdns.org/)
- [Health check](https://fittrack-gym.duckdns.org/health)
- [OpenAPI](https://fittrack-gym.duckdns.org/openapi.json)

AWS debe permanecer disponible para login y validación de sesión, gestión administrativa, activación, consultas nuevas y sincronización. Nginx termina HTTPS y FastAPI usa PostgreSQL con TLS `verify-full`. La app release apunta al origen HTTPS anterior. [Despliegue](docs/aws-deployment.md)

## Arquitectura y tecnologías

Android usa MVVM y Clean Architecture. Compose observa el estado del ViewModel con StateFlow. Los casos de uso coordinan repositorios cuyas implementaciones resuelven acceso local y remoto. Hilt inyecta dependencias. Un interceptor OkHttp adjunta el JWT al origen de la API. El backend aplica autorización por rol y persiste los datos con SQLAlchemy y PostgreSQL.

| Área | Versiones del proyecto |
|---|---|
| Construcción | Gradle 9.6.0, AGP 9.5.2, Kotlin 2.2.10, compile SDK 37 |
| Android | Compose BOM 2026.02.01, Navigation Compose 2.9.0, Hilt 2.60.1, Coroutines 1.10.2 |
| Red y almacenamiento | Retrofit 3.0.0, OkHttp 4.12.0, Kotlin Serialization 1.8.1, Room 2.8.5, DataStore 1.1.7 |
| Notificaciones | Firebase BOM 35.2.0, WorkManager 2.11.0 |
| Backend | Python ≥3.11, FastAPI 0.165.0, SQLAlchemy 2.0.58, Alembic 1.20.1 |

`app/` contiene Android, pruebas y esquemas Room. `backend/` contiene FastAPI, pruebas y revisiones Alembic. `docs/` reúne diseño, requisitos, contratos y evidencias. [Arquitectura](docs/architecture.md) · [Version Catalog](gradle/libs.versions.toml)

## Ejecutar en desarrollo

**Android.** Instala Android Studio, JDK 21 y SDK 37. Abre la raíz del proyecto, prepara el SDK local, el archivo autorizado `app/google-services.json` del paquete `com.upchiapas.fittrack` y los CSV indicados en la guía de crecimiento. Mantén esos archivos locales.

```powershell
# Backend local, desde el emulador
.\gradlew.bat :app:assembleDebug
# Backend local, desde un teléfono de pruebas mediante ADB Reverse
adb -s SERIAL reverse tcp:8000 tcp:8000
.\gradlew.bat :app:assembleDebug "-Pfittrack.debugApiBaseUrl=http://127.0.0.1:8000/"
# Debug contra AWS
.\gradlew.bat :app:assembleDebug "-Pfittrack.debugApiBaseUrl=https://fittrack-gym.duckdns.org/"
```

**FastAPI.** Desde la raíz, prepara un PostgreSQL independiente de pruebas. Configura `DATABASE_URL` con `postgresql+psycopg://` y `JWT_SECRET_KEY` con al menos 32 bytes aleatorios mediante variables del proceso o un `.env` local ignorado. Usa `APP_ENV=development`, `P09_ISOLATED=false`, `FCM_ENABLED=false` y correo apagado para la ejecución local básica. Verifica base y rol antes de migrar. El head requerido es `p10b1_exercises`.

```powershell
Set-Location backend
py -3.13 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.lock
.\.venv\Scripts\python.exe -m alembic upgrade head
.\.venv\Scripts\python.exe -m alembic current
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-proxy-headers
```

El circuito local de activación por HTTP y SMTP de pruebas requiere el perfil aislado P09. Para entregar release, usa la guía de firma y la clave de distribución autorizada fuera del repositorio. [Backend](backend/README.md) · [Perfiles de ejecución](docs/runtime-environments.md) · [Firma release](docs/android-release-signing.md)

## Offline, notificaciones y hardware

Con sesión vigente y datos descargados, Room conserva la copia de rutinas y los cambios pendientes de hábitos y ejercicios. WorkManager reintenta su envío al recuperar conexión y la UI distingue los pendientes del estado confirmado. Hoy muestra cuatro tareas o cinco si existe rutina aplicable para la fecha `America/Merida`. La meta sigue siendo tres. [Persistencia y sincronización](docs/p10-offline-progress.md)

FCM avisa de la selección o cambio de entrenador y la asignación de rutinas. El recordatorio de hábitos es local, se programa con WorkManager y se limita a un aviso por atleta y día tras comprobar el progreso. El sensor de pasos aporta el conteo diario, la biometría protege el acceso recordado y la vibración confirma acciones completadas. [Notificaciones](docs/push-notifications.md) · [Hardware](docs/hardware-integration.md)

## Validación y documentación

P10 registró 134 pruebas unitarias focalizadas y 9 instrumentadas en un emulador aislado, además de compilaciones debug y release y ambos lint. La prueba de arranque de release reprodujo la falla anterior y confirmó el inicio corregido. Las comprobaciones físicas reportadas y las pendientes se documentan por separado. [Rúbrica de Unidad 4](docs/rubric-compliance.md) · [Auditoría P09](docs/p09-final-validation.md)

- [Modelo de datos](docs/data-model.md) · [Decisiones](docs/decisions.md) · [Plan e historial](docs/development-plan.md)
- [Sistema de diseño](docs/design/design-system.md) · [Inventario y referencias Figma](docs/design/mockup-inventory.md) · [Diseño de ADMIN](docs/design/p09-admin-ui-spec.md)
- [Cobertura académica](docs/course-coverage.md)

## Integrantes

- **Integrante 1 · `253418-m`**. Backend, PostgreSQL, seguridad, separación de entornos, publicación de tramos y cierre documental.
- **Integrante 2 · `253699-bot`**. Android, diseño y flujos de ADMIN, activación web, pruebas instrumentadas, progreso offline y empaquetado release.

Las contribuciones se conservan con sus autores y committers en el historial Git.
