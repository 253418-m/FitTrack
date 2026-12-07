# Arquitectura FitTrack · objetivo v6.1

## Arquitectura del MVP entregado

La app contiene tres roles: ADMIN gestiona cupos y altas, TRAINER asigna rutinas y ATHLETE consume los procesos deportivos. ADMIN usa el registro HTTPS y no participa en el caché deportivo ni en FCM. Room 2 guarda la copia y el diario de cambios offline; sus pendientes se separan de confirmaciones del servidor. La API desplegada se consume por HTTPS. Los apartados anteriores al cierre reflejan decisiones y estados históricos. [Vista general](../README.md) · [Persistencia local](p10-offline-progress.md)


## P09.H · Límite de sesión biométrica

`BiometricViewModel` observa la sesión mediante `ObserveSession` y usa `ManageBiometricSession` para habilitar, desbloquear o revocar el acceso biométrico. Los casos de uso delegan al repositorio protegido, que conserva el control de generación y de persistencia. El flujo biométrico no inicia el enrolamiento para ADMIN. Se mantienen el cifrado con Android Keystore y la protección de captura del Login. [Auditoría final](p09-final-validation.md)

## P09.G · Login único y cierre de altas heredadas

La superficie pública de Android presenta AUTH-01 directamente, sin grafo de registro ni llamada Retrofit de alta heredada. Conserva la recuperación y biometría deportiva y abre el grafo correspondiente al rol devuelto por Login. La invalidación local por 401 sigue asociada a la generación de sesión, y HTTP 403 conserva las credenciales. Una revocación remota no limpia por sí sola los datos de un dispositivo desconectado.

El backend mantiene un endpoint sin dependencias de datos para informar 410 a clientes antiguos. El JWT versionado y `sport_authorizations` se aplican sin fallback. Las transacciones administrativas controlan capacidad por estado y rol. [Contrato](api-contract.md)

## P09.F · Android ADMIN

El Login conserva los tres roles explícitos. `FitTrackApp` monta un grafo ADMIN independiente con Inicio, Usuarios, Registrar, Detalle y Configuración. Contáctame usa la pantalla y el caso de uso existentes. P10.B.1 habilita biometría ADMIN de forma voluntaria mediante los casos de uso compartidos. El desbloqueo requiere validación remota; olvidar la cuenta limpia el acceso local. ADMIN permanece fuera del registro FCM y de los grafos deportivos. El registro público por invitación se conservó en P09.F hasta el corte de código P09.G.

`AdminViewModel` se comparte dentro del grafo y expone cuatro `StateFlow` para resumen, lista, registro y detalle. Sus casos de uso llaman al repositorio ADMIN, que usa Retrofit y el interceptor común, fijando cada solicitud a la generación y propietario originales. Las claves de idempotencia se mantienen en memoria para reintentos ambiguos dentro del grafo. Los datos administrativos se eliminan al cerrar el grafo y no se guardan en Room.

| Pantalla | Caso de uso | Endpoint | Prueba |
| --- | --- | --- | --- |
| ADMIN-01 | GetAdminSummary | E35 | AdminNetworkTest, AdminScreensTest, AdminRealApiInstrumentedTest |
| ADMIN-02 | ListAdminUsers | E37 | AdminWorkflowTest, AdminNetworkTest, AdminScreensTest |
| ADMIN-03 | RegisterAdminUser | E36 | AdminWorkflowTest, AdminNetworkTest, AdminRealApiInstrumentedTest |
| ADMIN-04 | GetAdminUser | E38 | AdminWorkflowTest, AdminScreensTest, AdminRealApiInstrumentedTest |
| ADMIN-05 | ResendAdminActivation | E39 | AdminWorkflowTest, AdminRealApiInstrumentedTest |
| ADMIN-06 | DeactivateAdminUser | E40 | AdminWorkflowTest, AdminRealApiInstrumentedTest |
| ADMIN-07 | ReactivateAdminUser | E41 | AdminWorkflowTest, AdminRealApiInstrumentedTest |
| ADMIN-08 | Contáctame y cierre de sesión existentes | E19 y cierre local | ContactTest, AdminRealApiInstrumentedTest |

## P09.D · Activación y SMTP

Las plantillas propias de FastAPI escapan toda interpolación externa. Los recursos CSS y JavaScript salen del mismo origen. La interfaz conserva etiquetas, foco, controles de contraseña y formato responsive. Sin SPA ni dependencias nuevas.

E43 prepara Argon2id antes de adquirir locks para acortar la sección crítica. Después adquiere lock de rol, fila de usuario y fila de token. Revalida autorización, vigencia y estado antes de confirmar credenciales, cuenta activa y consumo juntos. Una reserva válida no exige una plaza nueva. El conflicto de username revierte la operación y conserva el enlace disponible. El comprobante poscommit usa HMAC con un propósito separado de JWT y carece de identidad y material de activación.

SMTP usa STARTTLS o TLS implícito con contexto de certificados validado. El modo sin TLS solo se admite de forma explícita en SMTP de loopback, sin credenciales y con P09 aislado. La llamada ocurre después del commit del intento, sin locks ni transacción abierta. Replays nunca reenvían. Ninguna URL se deriva de Host o X-Forwarded-Host.

El filtro de acceso Uvicorn elimina la consulta de rutas de activación. En un futuro proxy Nginx se requiere un log específico con ruta sin consulta (`$uri`), evitando `$request`, `$request_uri`, `$args`, cuerpo, cookies y cabeceras de autorización para estas rutas. Limitar cuerpos de formulario y sanitizar reportes de errores y trazas del proxy. Mantener límites por IP de un proxy explícitamente confiable y en pruebas deshabilitar proxy headers. [Contrato](api-contract.md) · [Operación aislada](../backend/README.md)

## P09.C · Autenticación, autorización y operación privada

P09 aislado conserva su clúster, usuario, puerto, bases permitidas y FCM deshabilitado. El perfil operativo usa un PostgreSQL configurado explícitamente. API y CLI requieren el head `p10b1_exercises`. La activación operativa requiere HTTPS y el transporte SMTP verifica certificados. Consulta [perfiles de ejecución y pruebas manuales](runtime-environments.md).

El JWT P09 contiene session_version. La autenticación consulta el estado al acceder y revalida sesión y expiración tras los locks en operaciones sensibles. Coaching, rutinas, opiniones y hábitos conservan su lock compartido. Contáctame y FCM revalidan con el lock de fila de su actor. ADMIN no recibe permisos deportivos ni FCM. La evidencia deportiva sustituye invitaciones en servicios protegidos del runtime. Las invitaciones consumidas por el registro antiguo siguen generando evidencia válida. En P09.G las sesiones anteriores sin versión deben volver a iniciar sesión.

CLI privada (desde backend): `python -m app.gym_admin provision-admin`, `python -m app.gym_admin recover-admin --reason "Motivo operativo"` y `python -m app.gym_admin regularize-membership UUID --reason "Motivo operativo"`. El terminal solicita nombre, correo y usuario, y solicita y confirma la contraseña sin eco. En P09 la baja ordinaria se realiza con E40; el comando CLI anterior de baja redirige al flujo auditado. La CLI de invitaciones permanece disponible en el entorno aislado. La recuperación conserva el UUID y aumenta la versión. La regularización exige intervención del operador y no modifica el estado de cuenta.

El puerto de correo recibe el token transitorio tras el commit. El adaptador real y el origen HTTPS quedan en P09.D. La implementación de P09.C usa el transporte deshabilitado y un fake de pruebas. No hay transacción abierta durante la llamada al transporte. [API](api-contract.md) · [Locks y datos](data-model.md)

## P09.B · Persistencia verificada en PostgreSQL aislado

`users` admite tres roles y tres estados en la revisión p09b01_admin. Un trigger conserva la compatibilidad de los escritores históricos de is_active para cuentas deportivas con credenciales. Se añadieron los modelos de autorización deportiva, token, correo y auditoría y primitivas transaccionales de cupo, consulta de evidencia, rotación de digest y consulta de recibo. Permanecen fuera del flujo HTTP actual.

Register sigue escribiendo usuario activo y consumiendo invitación en su transacción. La CLI de baja y algunos fixtures aún escriben is_active. Login, users/me y el catálogo siguen preparados para identidades deportivas con credenciales completas. El Login y JWT operativos conservan el contrato anterior. La autenticación anterior asume credenciales completas y clientes de dos roles; ADMIN y cuentas pendientes permanecen exclusivos de fixtures aislados. P09.C debe incorporar los nuevos guards y la consulta de membresía, validar versiones JWT, adaptar DTO/sesión y coordinar escritores. P09.D incorpora la web y el proveedor de correo. P09.G cambia el registro y reconcilia autorizaciones generadas durante la ventana anterior si procede. La capacidad individual y los permisos deportivos vigentes conservan su comportamiento. [Modelo físico](data-model.md) · [Plan](development-plan.md)

## P09.A.1 · Arquitectura objetivo aprobada

El alcance queda aprobado para desarrollo. ADMIN, activación web y correo todavía no están implementados. Las integraciones deportivas de la sección vigente se conservan.

- **Android.** Nuevo feature administrativo con domain (modelos, interfaces y casos de uso), data (Retrofit, Serialización, DTO y mappers), presentation (ViewModel y UiState inmutable con MutableStateFlow privado) y di (Hilt). Composables recogen con collectAsStateWithLifecycle. Mantener corrutinas, errores tipados, Version Catalog, DataStore y Room deportivos. Login común enruta explícitamente los tres roles, sin selector. Register de ADMIN usa su repositorio propio y la sesión del operador. La gestión exige red y autorización confirmada. ADMIN reutiliza Contáctame desde Ajustes con HU06/HU07 y E19; carece de caché deportiva, biometría, pasos, recordatorios y registro FCM deportivo.
- **Backend.** FastAPI comprueba JWT, account_status y session_version antes de autorizar. Usar un predicado común de membresía y mantener propiedad/vínculo por recurso. El CLI privado aprovisiona y recupera la misma identidad ADMIN con auditoría e incremento de versión de sesión al recuperar credenciales. Registrar altas, bajas, reactivaciones y reenvíos sin secretos. Respetar el orden de locks de [datos](data-model.md) y revalidar sesión frente a escrituras concurrentes sensibles.
- **Web y correo.** HTML y CSS en el mismo FastAPI y origen HTTPS explícito, con JavaScript solo si aporta valor. GET es inocuo y POST consume y activa de forma atómica. Preparar el envío tras commit mediante un puerto de correo y adaptador falso para pruebas. El token original solo existe para preparar, transmitir y validar el enlace y en el correo necesario al destinatario. Excluirlo de BD, logs, auditoría y fixtures versionados, y deshabilitar rastreo de clics. Distinguir alta, aceptación del proveedor, fallo y resultado desconocido. [Contrato web](api-contract.md)
- **Compatibilidad.** En el corte, pedir una autenticación única a las sesiones antiguas sin versión. Conservar biometría deportiva y revalidación al restaurar. Una baja revoca el acceso en servidor; la aplicación limpia datos locales cuando vence la sesión o detecta revocación. Un cliente desconectado puede conservar datos ya leídos hasta esas comprobaciones. Mantener E26, ConfirmHaptic, Room, destinos FCM y aislamiento por cuenta.
- **C05 independiente.** BiometricViewModel consume SessionRepository directamente. Se registra la excepción a la regla de consumo de casos de uso y se propone encapsular ese acceso en un caso de uso en un cambio separado.

La calculadora integrada y sus referencias locales se describen en [HU24](user-stories.md#hu24--calculadora-corporal) y [growth](../app/src/main/resources/growth/README.md).


P08.A y P08.C usan FCM después del commit y WorkManager para la programación local del atleta. El [contrato vigente](push-notifications.md) describe el modelo de mejor esfuerzo del MVP y sustituye la propuesta histórica de outbox.

## P05.A.5 · Seguimiento automático

El acumulador eleva el total local al confirmado sin sumar historiales y conserva la referencia física durante una reconciliación del mismo día. Cada intervalo nuevo fija su referencia con la primera lectura. Seguimiento y Hoy presentan el mismo total dentro de su contexto autorizado.

Validación P05.A.5.2: 36 pruebas unitarias y 14 pruebas Compose pasaron. El E2E autenticado usó un sensor de prueba y FastAPI con PostgreSQL `fittrack_test` para comprobar 7,999, 8,000 y 8,120 pasos, restablecimiento y cierre de sesión.

El servicio Android de tipo `health` sostiene el listener único de `TYPE_STEP_COUNTER` fuera de la interfaz. El repositorio conserva el total por cuenta, fecha civil y generación, y desacopla las lecturas de las llamadas HTTP. E34 agrupa pendientes aproximadamente cada 30 segundos y conserva reconciliación ante resultados inciertos. La preferencia se restaura al abrir FitTrack con una sesión vigente. Force-stop, reinicio y restricciones del fabricante pueden interrumpir el seguimiento.

## P05.A · Sensor y sincronización
Feature steps separa StepSensor/StepPersistence/StepRepository y UseCases de AndroidStepSensor, StepPreferences, StepRepositoryImpl y presentación StepViewModel/Route/Screen. Hilt reutiliza sesión, Retrofit autenticado, conectividad y hábitos; MainActivity permanece intacta. SensorManager TYPE_STEP_COUNTER usa callbackFlow/trySend/awaitClose; disponibilidad real y permiso se revalidan. Listener único, detenido al pasar a segundo plano, perder permiso o sesión; sin servicio permanente. Primera lectura fija referencia, solo diferencias positivas ordenadas acumulan; reinicios establecen nueva base y los intervalos sin seguimiento no cuentan.
SharedPreferences privado persiste total observado e incertidumbre por cuenta/fecha civil America/Merida/generación, nunca referencia del sensor ni credenciales. Logout limpia y protege contra escrituras tardías. No suma confirmados ajenos al total de este dispositivo. Sincroniza acumulados al detener, cruzar meta, reconectar o reintentar; no por cada paso. HabitMutationCoordinator serializa E23/E25/E34, liga recibos a operación/cuenta/fecha y comprueba sesión dentro del lock; AuthorizedSession fija el TokenSnapshot utilizado por Retrofit. Conflicto o resultado ambiguo exige E22/E24 y decisión explícita antes de reescribir.
Hoy adopta E34 confirmado y recarga E24 sin perder borradores manuales ni revertir confirmación ante fallo de resumen; hábitos y rutinas mantienen estados independientes. Reset/generación invalida observaciones. Medianoche descarta pasos anteriores y conserva el recibo incierto con su fecha original para reconciliarlo. Sin sensor fake en producción ni mediciones físicas acreditadas.


## P04.A · Persistencia local de rutinas
Room 2.8.5/KSP: RoutineDatabase singleton Hilt y RoutineLocalDataSource; dominio AthleteRoutineStore/SyncAthleteRoutines y RoutineConnectivity, sin DAO en ViewModel. E09 y /users/me validan cuenta/vínculo antes de descargar E13 completo, y E09 vuelve a validarse antes de reemplazo transaccional. Hoy/fecha derivan subconjuntos sin borrar otras fechas. E14 valida detalles online; offline solo lee copia propia. NetworkCallback/callbackFlow libera registro en awaitClose; red disponible solo sugiere refresco, no acredita servidor accesible.
Sesión expirada/desconocida/Recovery no permite caché; restauración sigue exigiendo /users/me. TokenSnapshot vincula propietario validado, generación y vencimiento; no se persiste JWT en Room. Mutex/transacciones coordinan logout y respuestas tardías. Logout oculta estado y limpia datos locales, respaldos excluyen dominio database. Sin nuevo login ni escrituras offline, sin cifrado Room acreditado; revocación desconocida requiere conectividad. Validación final en cobertura.


**R3.0 · 28-11-2026:** prevalecen [decisiones v6.1](decisions.md) y [plan único](development-plan.md). Se reutilizan monolito modular FastAPI/SQLAlchemy/PostgreSQL y Android Screen→Route/ViewModel→UseCase→Repository→Retrofit, Hilt y sesión cifrada. Auth, coaching v6.0 y rutinas backend/entrenador ya existen; los estados anteriores que los describen como futuros son históricos.

Objetivo pendiente: capacidad individual/selección/cambio/cancelación comparten lock coaching 61001 y orden de locks vigente; opiniones incorporan módulo mínimo con agregados PostgreSQL reales. Sin nuevas capas distribuidas ni ADMIN móvil. Room privado y hábitos API siguen planificados. Pasos solo sensor, cuatro hábitos/meta3/4. Eventos FCM objetivo ROUTINE_ASSIGNED, COACHING_ASSIGNED y COACHING_CHANGED tras commit; eventos de solicitudes retirados del objetivo. Rutas/DTO exactos y migraciones previstas en [API](api-contract.md) y [modelo](data-model.md).

## Archivo histórico

Reglas, diagramas y estados siguientes incompatibles son históricos y sustituidos; evidencias de implementación se preservan.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

## Estado real

Un módulo Android `app` con Compose y pantalla de arranque; Hilt/KSP configurados. MainActivity únicamente aloja FitTrackApp bajo FitTrackTheme. El tema único y sus tokens están en `ui/theme`; los componentes reutilizables y previews en `core/designsystem`. El sistema de diseño recibe estado y callbacks, sin dependencias hacia features. Backend FastAPI independiente con `GET /health` y módulos `core`, `db`, `auth`, `users` para la etapa 03. Existen modelo, repositorio y servicios de autenticación, además de Alembic; la migración `users` y la integración PostgreSQL fueron validadas localmente en bases aisladas. La etapa 03 aún no está publicada. No existen ViewModels Android de negocio ni sesión Android.

## Android, etapas futuras

MVVM y Clean Architecture ligera, dentro del módulo `app`, organizada por `core` y `features/auth|calculator|habits|coaching|routines`. Crear solo capas necesarias. Presentation: Route obtiene ViewModel por Hilt y recolecta `StateFlow` con ciclo de vida; Screen recibe estado/callbacks. Domain: modelos, contratos y reglas sin Android, Compose ni DTO. Data: Retrofit/DTO/mappers, DataStore y repositorios. Dependencias de presentation y data apuntan a contratos domain; domain no depende de implementaciones. `MutableStateFlow` privado, eventos transitorios separados cuando aplique.

Navigation Compose de rutas tipadas: grafos Auth, Athlete y Trainer, una Activity, RootViewModel y back stack protegido. La calculadora se comparte, sin capa data. `viewModelScope`, funciones `suspend`, cancelación cooperativa y manejo tipado de errores. Retrofit 3, OkHttp y kotlinx.serialization se añadirán cuando exista comunicación remota; AuthInterceptor no leerá DataStore con `runBlocking`. Hilt enlazará contratos e implementaciones cuando existan.

Fuentes de verdad: API/PostgreSQL para usuarios, solicitudes, vínculos y rutinas; Preferences DataStore por usuario/fecha para hábitos y para metadatos de sesión (token protegido con Keystore); memoria de ViewModel para calculadora. Esta exclusión de Room es histórica: la rúbrica oficial de Unidad 4 exige caché local consultable sin conexión; su diseño se abordará en una operación posterior, sin cambios en el backend de etapa 03.

## Backend actual y futuro

FastAPI es un monolito modular. `main.py` compone routers y errores; `core` concentra configuración, Argon2id, JWT y errores; `db` crea engine y sesión por solicitud; `auth` separa router, schemas, servicio y dependencias; `users` separa modelo, repositorio, schema público y router. Los endpoints síncronos de DB/hash se ejecutan como `def` mediante el threadpool de FastAPI. Alembic versiona `users` con revisión `bd7cce2c8602`. La configuración se carga del entorno sin secreto predeterminado; SQLAlchemy oculta parámetros en errores. `PublicUser` contiene email para identidad autenticada y no debe reutilizarse como perfil público de entrenador. `coaching` y `routines` permanecen planificados y no tienen módulos vacíos.

## Despliegue futuro

```text
Android --HTTPS--> Nginx / EC2 --localhost--> Uvicorn / FastAPI --localhost--> PostgreSQL
                        |                  |
                        +------ EBS -------+
```

Una instancia EC2 con Ubuntu, Nginx y Systemd. No se ha desplegado. Puerto 443 previsto; 80 solo redirección/certificados; 22 restringido. Uvicorn y PostgreSQL sin exposición pública. Ver [aws-deployment.md](aws-deployment.md).

## Arquitectura objetivo histórica v5.0 (sustituida donde contradice v5.1)

MainActivity aloja Compose y delega a FitTrackApp; FitTrackApplication conserva Hilt. RootViewModel y AppNavHost se crearán cuando la autenticación/navegación los necesiten. Las Routes obtendrán ViewModels por Hilt y las Screens recibirán estado/callbacks. MainActivity no contiene lógica de negocio, permisos, hardware ni Firebase.

Hardware previsto: contador TYPE_STEP_COUNTER en habits con SensorManager y callbackFlow/trySend/awaitClose; listener solo durante seguimiento activo, ACTIVITY_RECOGNITION desde API 29, DataStore por usuario/fecha, alternativa manual y manejo de reinicio/cambio de fecha. Biometría opcional con AndroidX Biometric, Keystore y operación suspend cancelable asociada al ciclo de vida; JWT remoto sigue siendo obligatorio. Háptica con VibratorManager API 31+, Vibrator API 26–30, VibrationEffect y cancelación try/finally. Contratos/casos de uso de dominio puro e implementaciones hardware en data; Hilt liga interfaces. Paquetes se crearán al implementar.

Notificaciones: FCM solo transporta eventos remotos; FastAPI/PostgreSQL conservan autoridad. Los eventos autorizados TRAINER_REQUEST_RECEIVED/ACCEPTED/REJECTED y ROUTINE_ASSIGNED se registrarán en outbox dentro de la transacción y se procesarán tras commit, con reintentos/idempotencia. Android registrará instalación autenticada, verificará usuario/permisos al recibir/abrir y desvinculará al logout. WorkManager enviará recordatorios locales de hábitos pendientes, trabajo único por usuario, horario inicial propuesto 20:00 local configurable, sin hora exacta garantizada. POST_NOTIFICATIONS API 33+, canales API 26+. Sin Firebase Authentication ni base de datos Firebase.

## Arquitectura objetivo v5.1 propuesta (sustituye exclusiones anteriores)

**Fecha:** 27-11-2026. Room es obligatorio por la rúbrica; la frase histórica sobre ausencia de caché no rige como decisión futura. `main` Android permanece sin cambios. La etapa 03 backend está integrada mediante PR #2; solo Android auth y procesos posteriores están pendientes. [RF](requirements.md) · [procesos](business-processes.md).

```mermaid
flowchart LR
 A[Android Kotlin Compose] -->|HTTPS Retrofit 3 + OkHttp Bearer| B[Nginx EC2]
 B --> C[FastAPI Uvicorn]
 C --> D[(PostgreSQL)]
 C --> E[Firebase Admin SDK]
 E --> F[FCM Android]
 A --> G[(Room SQLite: rutinas autorizadas)]
 A --> H[DataStore: sesión y preferencias]
 A --> I[Keystore: protección token]
 A --> J[Hardware: pasos, biometría, vibración]
```

```mermaid
flowchart TD
 S[Screen sin lógica de negocio] --> R[Route / ViewModel]
 R -->|StateFlow UiState inmutable| S
 R --> U[UseCase domain]
 U --> RI[Repository interface domain]
 RI -.implementada por.-> IM[RepositoryImpl data]
 IM --> DS[Remote/Local/Hardware DataSource]
 DI[Hilt di] --> R
 DI --> IM
```

Domain contiene model/repository/usecase y no importa Android, Compose, DTO ni Room. DTO `@Serializable`, mappers y entidades Room permanecen en data; Hilt enlaza contratos desde di. `MutableStateFlow` privado, `StateFlow` público de solo lectura y `collectAsStateWithLifecycle`; `viewModelScope` y funciones suspend con concurrencia estructurada, propagando `CancellationException`. ViewModel consume UseCases, nunca Repository directamente. MainActivity conserva SRP. Crear capas solo al implementar una feature, sin paquetes vacíos.

```mermaid
sequenceDiagram
 participant UI as Login Screen
 participant VM as Auth ViewModel
 participant UC as Login UseCase
 participant REPO as AuthRepository domain
 participant IMPL as AuthRepositoryImpl data
 participant API as FastAPI
 participant DS as Session DataStore/Keystore
 UI->>VM: credenciales
 VM->>UC: login
 UC->>REPO: autenticar
 REPO->>IMPL: contrato implementado
 IMPL->>API: POST /auth/login
 API-->>IMPL: JWT + usuario o error
 IMPL->>DS: proteger sesión válida
 IMPL-->>UC: resultado de dominio
 UC-->>VM: resultado tipado
 VM-->>UI: UiState
 Note over API,DS: 401 posterior limpia sesión y vuelve a Login
```

```mermaid
flowchart LR
 VM[ViewModel] --> UC[UseCase domain]
 UC --> I[RoutineRepository domain]
 I -.implementada por.-> RR[RepositoryImpl data]
 RR --> REM[RemoteDataSource Retrofit DTO]
 REM --> API[API/PostgreSQL fuente de verdad]
 RR --> LOCAL[LocalDataSource Room por usuario]
 RR --> M[Mapper DTO/entidad a dominio]
 NET[Reconexión] -->|sesión y autorización| RR
 RR -->|401 o revocación| CLEAN[Ocultar/limpiar caché]
```

Room cachea rutinas y ejercicios, no escribe offline. Debe distinguir sin caché de lista vacía, indicar última actualización y revalidar acceso al volver red; conectividad no garantiza API disponible. No mostrar datos tras 401 o revocación expresa. Política conservadora aprobada D03: acceso offline solo con sesión local protegida, JWT aún vigente y última autorización conocida para la misma cuenta. La antigüedad de los datos se muestra por separado y **no concede permiso**; no existe extensión automática de 24 horas. Al expirar el JWT, se bloquea la consulta privada incluso sin red; biometría no lo renueva. Distinguir caché inexistente, vacía válida, desactualizada, sin red, fallo API, revocación expresa y sesión expirada. Al recuperar red, revalidar y reemplazar o retirar recursos revocados. La revocación remota no puede propagarse durante desconexión. Logout limpia caché y sesión. La política está aprobada por el usuario. DataStore conserva preferencias/sesión; P03 remoto aprobado desplaza hábitos como fuente de verdad, no las observaciones auxiliares del sensor.

```mermaid
flowchart LR
 P01[P01 solicitud confirmada] --> O[Outbox propuesto en PostgreSQL]
 P02[P02 rutina confirmada] --> O
 O --> AD[Firebase Admin SDK servidor]
 AD --> FCM[FCM dispositivo asociado]
 FCM --> NAV[Destino protegido con sesión vigente]
 STEP[Sensor de pasos] --> HU[UseCase P03] --> API[API hábitos]
 BIO[Biometría + Keystore] --> AUTH[Desbloqueo sesión vigente]
 HAPT[Vibrador] <-->|tras commit real| HU
```

```mermaid
flowchart LR
 MOBILE[Android] -->|HTTPS 443 certificado válido| NGINX[Nginx EC2]
 NGINX -->|localhost| UV[Uvicorn/FastAPI systemd]
 UV -->|localhost| PG[(PostgreSQL EBS)]
 UV -->|credencial servidor protegida| ADMIN[Firebase Admin]
```

Backend conserva monolito modular FastAPI existente; no se traslada MVVM al servidor. El backend actual solo tiene users/auth; coaching, rutinas, hábitos, contacto y dispositivos se diseñan para fases futuras. No hay despliegue AWS actual.

## Implementación Android 04.1 · 27-11-2026

Implementada localmente en un módulo: `features/auth/domain` contiene modelos, AuthRepository/SessionRepository y UseCases puros; `data` contiene AuthApi (fuente remota Retrofit), DTOs Serializable, mapeo explícito y AuthRepositoryImpl; `presentation` contiene AuthViewModel/RootViewModel y Screens sin negocio; `di` proporciona dependencias Hilt. Las Routes consumen StateFlow con collectAsStateWithLifecycle y ViewModels mediante hiltViewModel. MainActivity permanece intacta.

La raíz compone exclusivamente el grafo público o el privado por rol. Al cambiar la sesión se descarta el NavController del grafo anterior. No hay destino de rol ajeno ni datos ficticios de negocio. Las contraseñas viven solo en memoria y se descartan al abandonar el formulario; no se usa SavedStateHandle/rememberSaveable para ellas.

`core/network` incorpora origen permitido, Bearer únicamente para recursos privados, sin redirecciones ni reintento automático de POST. No hay logs HTTP sensibles. JSON/error se transforma a errores de dominio sin mostrar mensajes internos. 401 protegido invalida solo la generación que originó la solicitud; 403 no cierra sesión.

`core/session` cifra token y vencimiento AES/GCM con nonce generado por Cipher, clave no exportable Keystore y DataStore. Operaciones de cifrado/almacenamiento en Dispatchers.IO; mutaciones serializadas con Mutex. Una generación impide que una respuesta antigua reactive sesión tras logout o invalide otra cuenta. Un temporizador restringe acceso al vencer expires_in; al restaurar se exige /users/me. Fallo temporal conserva el ciphertext vigente y bloquea la UI privada con reintento/logout. Si falla la limpieza se bloquea la restauración y se reintenta eliminar; primero se invalida la clave para inutilizar residuos cifrados. No existe permiso offline adicional, Room, biometría ni refresh en esta entrega.

Dependencias fijadas y resueltas por Gradle: Retrofit/converter 3.0.0, OkHttp 4.12.0, Serialization JSON 1.8.1/plugin Kotlin 2.2.10, DataStore 1.1.7, Navigation Compose 2.9.0, Lifecycle 2.11.0, Hilt Compose 1.2.0, coroutines-test 1.10.2. Se conserva AGP con Kotlin integrado, KSP y Hilt existentes. Release sin URL configurada queda bloqueada antes del envío; HTTPS y URL pública siguen pendientes.

## Adaptación R1–R2 v6.0

Se reutilizan las capas Android 04.1 y sesión cifrada. RegisterInput/DTO usan invitationCode/invitation_code; desaparece el selector de rol y la API sigue siendo autoridad de navegación. El código solo vive en el estado en memoria del formulario, nunca en DataStore/SavedStateHandle ni logs. Errores de invitación/capacidad se mapean a dominio y español.

Backend incorpora modelo/service de invitaciones y CLI privada app.gym_admin, sin endpoints admin ni tercer rol móvil. Hash SHA-256 de códigos aleatorios secrets.token_urlsafe(32) (256 bits); emisión después de commit muestra el código una sola vez al operador. Bloqueos PostgreSQL pg_advisory_xact_lock de claves estables por rol se comparten entre emisión, consumo, revocación y desactivación. Todas las herramientas que muten capacidad deberán respetarlos. Capacidad = límite - activos - invitaciones vigentes no consumidas/no revocadas; vencidas no reservan. Configuración de límites en entorno privado del servidor.

Próximo bloque de pasos: SensorManager/TYPE_STEP_COUNTER → callbackFlow/trySend/awaitClose en DataSource → RepositoryImpl → UseCase → ViewModel. Mantener baseline por cuenta/dispositivo/día y reinicio, acumulación diaria y observaciones idempotentes, sincronizando solo día actual con sesión válida. Observación offline no equivale a confirmación remota; sin permisos/sensor queda pendiente. No hay entrada manual ni garantía de seguimiento 24 h o antifraude absoluto.

## P05.B

El cliente Retrofit de E26 convierte el cuerpo y la cabecera `X-Routine-Completion-Created` en un resultado de dominio. El ViewModel valida la rutina y la sesión, conserva el flujo de Room e invoca `ConfirmHaptic` solo para una creación confirmada. La hora del dispositivo no interviene en esa decisión.

Haptics expone UseCases por Hilt y guarda la preferencia por cuenta en DataStore. Android usa VibratorManager desde API 31 y Vibrator en API 26 a 30, con VIBRATE y un pulso de 100 ms. Sin motor o con la app en segundo plano se omite el pulso.

## P06.A · Backend de Contáctame

El módulo `app.contact` separa el router, los esquemas, el servicio y la persistencia. Reutiliza JWT, roles, sesión SQLAlchemy y errores normalizados. El servicio construye el recibo desde la fila insertada y lo entrega tras el commit. P06.B integra Retrofit, DTO y mappers, repositorio, casos de uso, Hilt, ViewModel, UiState, Compose e Intent externo. El correo se abre mediante un Intent independiente.

## P05.C.2 · Persistencia de sesión activa

La sesión ACTIVE usa el almacenamiento cifrado convencional de SessionStore (AES-GCM y Keystore). Habilitar biometría prepara una copia del mismo JWT y vencimiento en un archivo excluido de respaldos. Esa copia exige autenticación fuerte por operación y vincula cuenta, vencimiento, versión e identificador mediante datos autenticados. API 26–29 usa la política heredada de autenticación por operación y API 30+ exige AUTH_BIOMETRIC_STRONG. El permiso USE_BIOMETRIC no requiere solicitud en ejecución. Al cerrar voluntariamente, SessionStore invalida primero la clave de la copia activa y reemplaza el ciphertext por un marcador REMEMBERED vinculado al identificador biométrico en una transacción DataStore. La ausencia de una sesión persistida equivale a SIGNED_OUT. La restauración activa y el acceso biométrico validan cuenta, rol y vigencia con GET /users/me mediante una credencial limitada a esa solicitud. Solo después se publica SessionSnapshot y, al acceder con biometría, primero se persiste ACTIVE. Cerrar sesión detiene pasos, conserva las observaciones de la cuenta recordada y aplica la limpieza de Room existente.

## P06.R.1 · Consulta offline y capturas

Durante una sesión vigente, una desconexión o un fallo temporal del servidor permite leer la copia de rutinas autorizada en Room. La interfaz distingue una lista sincronizada vacía de la ausencia de copia. Los rechazos de autorización siguen bloqueando el acceso.

El último resumen de hábitos se conserva en memoria durante la sesión. Sobrevive a la recreación de pantallas y se muestra como pendiente de actualizar. Al cambiar la fecha en America/Merida, los datos del día anterior dejan de contar como progreso de hoy. La semana sigue visible y los días desconocidos se marcan como tales. El seguimiento conserva las observaciones locales del contexto autorizado y requiere confirmar el contexto del nuevo día antes de contabilizarlo. La reconexión vuelve a consultar el contexto y sincroniza según la cuenta, fecha y generación confirmadas.

Tras la muerte del proceso, la política D03 sigue exigiendo revalidación remota antes de mostrar datos privados. Expirar el JWT, cerrar sesión o recibir un 401 bloquea el acceso.

Las pantallas funcionales admiten capturas. La autenticación y las operaciones biométricas sensibles aplican FLAG_SECURE. Desde API 33, FitTrack desactiva las miniaturas de Recientes por separado. En versiones anteriores, las pantallas funcionales pueden aparecer en Recientes.

## P06.C.1 · Confirmación y reconexión

El usuario reportó capturas funcionales y observó la ausencia de confirmación de Contáctame y un indicador de desconexión persistente en pasos. El formulario presenta el recibo confirmado en un diálogo. Una respuesta real de resumen habilita el estado conectado y el seguimiento vuelve a intentar sincronizar sus observaciones pendientes. La comprobación física de estas correcciones queda pendiente.
