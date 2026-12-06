# P09.H · Validación final FitTrack Gym

| Decisión | Estado |
|---|---|
| Auditoría P09.H | COMPLETADO. Verificaciones ejecutables en aislamiento. |
| Integración | LISTA para revisión y preparación de PR a `develop` cuando se autorice. |
| Entrega académica | CON PENDIENTES de evidencia externa, física y docente. |

## Validación técnica

- **Backend:** 298 casos aprobados en la suite completa con los cinco circuitos Android opt-in. Un caso omitido por la protección de downgrade en una base poblada. El recorrido ADMIN añadido después pasó por separado, para **299 aprobados únicos**. PostgreSQL 18 aislado en loopback 55419, clúster `fittrack_p09c_isolated`, rol no superusuario `fittrack_p09_runner`. `alembic current`, `heads` y `check` confirmaron `p09b01_admin` sin divergencias. Se verificaron 25 claves foráneas, todas validadas. Pasó el caso de respaldo, restauración y comparación de datos sintéticos de P09.B. Las revisiones anteriores se conservaron.
- **Android:** `:app:assembleDebug`, `:app:testDebugUnitTest` (241 aprobadas) y `:app:lintDebug` aprobados. `:app:connectedDebugAndroidTest` encontró 150 casos, con 141 aprobados, dos fallos iniciales y siete casos sujetos a prerrequisitos. Los dos fallos se resolvieron en una ejecución focalizada. Seis de los siete casos se ejecutaron después con API real, dejando **149 aprobados únicos** y un caso biométrico con hardware habilitado pendiente. La primera ejecución aislada y los APK de los circuitos omitieron `:app:processDebugGoogleServices`. Una compilación adicional con Google Services habilitado aprobó usando como entrada de solo lectura la configuración legítima de `com.upchiapas.fittrack`. Ese APK se compiló sin instalarlo ni usarlo para emitir notificaciones.
- **Arquitectura:** el módulo Android ADMIN conserva la cadena Compose → ViewModel → caso de uso → repositorio → Retrofit. El dominio separa los modelos de los DTO. Hilt provee dependencias, Compose recoge StateFlow por ciclo de vida y el filtro de ADMIN descarta solicitudes obsoletas. Room conserva la consulta deportiva en modo lectura sin red y con sesión válida; la información ADMIN queda en el grafo y no se almacena en Room.
- **Contratos y seguridad:** se revisaron OpenAPI, E19, E35–E44 y la ruta 410 sin acceso a base de datos. Pruebas de login, estado de cuenta, separación de roles, versionado y revocación JWT, idempotencia, concurrencia, autorizaciones históricas, regularización privada y folios inmutables. E42/E43 comprobaron vigencia de 24 h, consumo único, digest y redacción; Argon2id protege las contraseñas. Las pruebas de E42–E44 cubren origen permitido, cookies y CSP. SMTP local verificó aceptación del mensaje; la entrega a un buzón externo requiere evidencia aparte. [Contrato y seguridad](api-contract.md)

## Circuitos con datos sintéticos

| Circuito | Evidencia y alcance |
|---|---|
| A · Alta y activación | `test_android_registration_cutover`: E36, SMTP local, E42–E44, Login de atleta y entrenador activados y separación de grafos. Ambos enlaces son de único uso. |
| B · Relación y rutina | `test_authenticated_android_workflow` (P02.D): relación autorizada, asignación, cumplimiento y opinión con UI, TCP y PostgreSQL. Los endpoints del circuito preservan roles y persistencia. |
| C · Hábitos, pasos y offline | P03.B: hábitos confirmados y persistidos. P05.A: E34 y 7999/8000/8120 mediante sensor de prueba, UI y PostgreSQL reales. P04.A: Room consultable al apagar la API, recuperación al reiniciar, revocación y aislamiento. |
| D · Baja y alta | TCP y PostgreSQL: E40 retira la asociación de dispositivo, cierra relación, libera cupo y revoca la sesión. E41 recupera el estado con cupo sin restablecer el JWT anterior. La regresión P09.C valida historial, rutinas y rollback. El recorrido adicional de ADMIN cubre ambas acciones para cuenta pendiente. |
| E · Errores y reintentos | API real: 401 para sesión revocada, 403 para rol fuera de alcance y replay idempotente por HTTP; la recuperación de red usa P04.A. La llegada tardía de respuestas de otra sesión se controla determinísticamente con MockWebServer y las pruebas de generación de sesión. |

## Hallazgos, correcciones y evidencia visual

- `BiometricViewModel` llamaba directamente a `SessionRepository`. Ahora usa `ObserveSession` y `ManageBiometricSession`. Una prueba verifica que ADMIN no inicia el enrolamiento incluso si un repositorio devuelve un registro recordado. Las pruebas existentes preservan la cancelación, el doble callback, restauración y cierre deportivos.
- Los cuatro bancos históricos esperaban una revisión Alembic anterior y la UI de QA aún buscaba textos o acciones retirados. Se actualizó el head esperado y se adaptaron selectores, foco, navegación y recuperación al reconectar. La siembra histórica sintética se mantiene para validar cuentas migradas. El circuito A cubre el mecanismo definitivo de alta.
- El primer chequeo Android TCP falló porque la API de QA estaba detenida. Aprobó con API temporal y ADB reverse. La prueba de guardar rutinas desplazaba la pantalla mientras se abría el teclado; ahora solicita foco en el campo antes de comprobar visibilidad, guardado único y conservación de los dos ejercicios.
- Se contrastaron AUTH-01, ADMIN-01 a ADMIN-08, WEB-01 a WEB-04 y EMAIL-01 con las exportaciones y la [especificación de diseño](design/p09-admin-ui-spec.md). La evidencia H incluye Login vacío con protección activa, grafos de los tres roles y ocho capturas de ADMIN, con datos sintéticos. Se repitieron tres pruebas de ADMIN con fuente al 130 % y las tres pasaron. El recuento principal conserva los casos únicos. El comportamiento de TalkBack y con clientes de correo reales requiere verificación manual.
- El podómetro se comprobó por código, ciclo de vida y sensor sintético. Las pruebas biométricas validan estado y almacenamiento protegido en el emulador. La háptica se comprobó mediante llamada a `ConfirmHaptic` y el doble de hardware; permanece pendiente percibir el pulso en dispositivo. FCM conserva permisos, canales y ruteo; el ensayo ADMIN confirmó cero asociaciones de dispositivos. P08.D aporta recepción reportada por el usuario, con tap y entrega integral de la revisión actual aún por verificar.

**Evidencia local.** `FitTrack-references/evidence/p09h/` contiene capturas de Android y las tres páginas de la rúbrica para consulta local. Se inspeccionaron ambas fuentes oficiales en `FitTrack-references/material-docente`. La rúbrica se leyó visualmente y las tres páginas de `Proyecto_Unidad4_App_MVP.pdf` se verificaron por extracción de texto, tras un problema de glifos en el render de Windows.

## Matriz de Unidad 4

La portada de la rúbrica indica 40 puntos y la tabla analítica suma 100 puntos ponderados. La matriz conserva los pesos de la tabla y deja la conversión al docente. C01 aplica el mínimo de 15 historias en el documento según la rúbrica. Conviene aclarar con el docente si en el enunciado del proyecto la frase sobre historias por proceso exige un mínimo adicional.

| Criterio y peso | Exigencia de la rúbrica | Estado | Evidencia y siguiente comprobación |
|---|---|---|---|
| C01 · 10 % | Negocio, matriz de roles, al menos tres flujos, 15 HU con criterio de aceptación, MoSCoW, wireframes Must y correspondencia con la app | CUMPLIDO Y VERIFICADO | Cuatro procesos, tres roles, 50 HU vigentes y exportaciones cotejadas con la app. [Historias](user-stories.md) · [Inventario](design/mockup-inventory.md) |
| C02 · 15 % | Tres procesos completos con API real y roles distintos cuando aplica, criterios Must y estados de carga, vacío, error y reintento | CUMPLIDO Y VERIFICADO | Circuitos A–E y pruebas de Compose, PostgreSQL y acceso deportivo. [Procesos](business-processes.md) |
| C03 · 10 % | Register/Login por API, validación y error en UI, token y rol abstraídos, interceptor, persistencia, logout, 401, grafos por rol y Contáctame con API e Intents | IMPLEMENTADO CON EVIDENCIA PENDIENTE | AUTH-01, E19, E36 y E42–E44. Confirmar con el docente la interpretación del registro administrativo. [Contrato](api-contract.md) |
| C04 · 15 % | API propia desplegada con HTTPS y base en servidor, JWT, roles, códigos HTTP, recursos mínimos y OpenAPI; ambos integrantes pueden explicar endpoints | PARCIAL | FastAPI, PostgreSQL, OpenAPI, 401/403/410 y SMTP local probados. Verificar endpoint HTTPS público y demostración de ambos integrantes. [AWS](aws-deployment.md) |
| C05 · 15 % | MVVM, Clean Architecture, Hilt, composables observando StateFlow por ciclo de vida, UiState inmutable, casos de uso y repositorios por capa | CUMPLIDO Y VERIFICADO | `AdminViewModel` y `BiometricViewModel`, flujos Compose y corrección biométrica probada. [Arquitectura](architecture.md) |
| C06 · 10 % | Retrofit 3, Serialization y OkHttp con interceptor; DTO confinados a data; Room consultable sin red y actualizado al reconectar; errores para UI | CUMPLIDO Y VERIFICADO | `AuthModule`, mapeo de DTO, `RoutineDatabase`, P04.A con corte TCP y recuperación. [Arquitectura](architecture.md) |
| C07 · 10 % | Alta/baja de dispositivo, envío del backend con Firebase Admin ante un evento real, permiso contextual, canal, tap al destino y cuenta de servicio fuera de la app | IMPLEMENTADO CON EVIDENCIA PENDIENTE | E20/E21, `PushRuntime`, outbox y recepción histórica reportada. Repetir entrega–tap con APK definitivo en equipo físico y contrastar ambos roles y ADMIN. [Notificaciones](push-notifications.md) |
| C08 · 10 % | Tres tipos de hardware útiles, interfaces de dominio/casos de uso, permisos, rechazo permanente y liberación | IMPLEMENTADO CON EVIDENCIA PENDIENTE | `AndroidStepSensor`, `ManageBiometricSession`, Android Keystore y `ConfirmHaptic`. Evidencia de fake y emulador. Verificar sensor y efecto perceptible en equipo físico. [Hardware](hardware-integration.md) |
| C09 · 5 % | Pruebas de casos de uso y ViewModel con fakes, commits de ambos en GitHub, README con pasos y URL, Version Catalog | PARCIAL | Suites ejecutadas, contribuciones locales verificadas y `gradle/libs.versions.toml`. Faltan publicación autorizada y URL pública. [Instalación](../README.md) |

## Integridad del worktree original

La rama protegida `fix/validation-regressions` parte de `24239a1`. Se verificaron las seis huellas de la ronda anterior. Las adaptaciones se aplicaron de forma localizada en FitTrack-P09.

| Cambio del worktree original | Resultado en P09.H |
|---|---|
| `AuthNavigationInstrumentedTest.kt` | Ya incorporado en P09.G: acción accesible Configuración y verificación de la pantalla antes de Logout. Se actualizó la construcción del ViewModel para el caso de uso biométrico. |
| `HabitWorkflowE2ETest.kt` | Incorporado en H: Configuración se abre por su descripción accesible y se verifica antes de cerrar sesión. |
| `OfflineWorkflowE2ETest.kt` | Incorporado en H: se usa Atrás accesible, captura de ventana y un reintento explícito si la solicitud coincidió con la reconexión; se mantienen las aserciones de Room, red y limpieza. |
| `StepWorkflowE2ETest.kt` | Incorporado en H: selectores accesibles y texto vigente; se mantienen los checkpoints de 7999, 8000, 8120, desconexión de sensor y logout. |
| `WorkflowE2ETest.kt` | Incorporado en H: búsqueda por nombre o usuario, navegación y campos según UI final; se conservan las pruebas de relación, rutina, permisos y opinión. |
| `backend/tests/test_auth_unit.py` | La ruta FCM ya figuraba en P09.G. H recupera la comprobación de ambos métodos y añade E19 y E35–E44, manteniendo la aserción de 410 obsoleto y sin esquema de entrada. |

## Integración y publicación futura

Las referencias locales iniciales sitúan `develop` y `origin/develop` en `24239a1`, y `main` y `origin/main` en `16f05f7`. Los recuentos izquierda/derecha iniciales fueron 0/10 y 0/65, respectivamente. Son referencias locales en caché. El destino propuesto del PR es `develop`; volver a verificar el remoto, reglas de rama y permisos de las dos cuentas cuando se autorice publicar.

Si ambos integrantes deben publicar sus propios tramos, usar sesiones de autenticación separadas y comprobar la cuenta del transporte y el OID remoto antes y después de cada avance. Identidad de autor y committer se verifican con `git log`, y la cuenta autenticada se comprueba por separado en el gestor de credenciales autorizado. Respetar los cambios de mano existentes: I1 hasta `0ccccad`, I2 hasta `5d4b494`, I1 hasta `803d0b8`, I2 hasta `c1ab79d`. Continuar en H con I1 hasta `7c48fe0`, I2 hasta `357e122` e I1 hasta el commit local de este informe. En cada tramo, verificar que el OID remoto es ancestro de la punta que se publicará y usar una actualización fast-forward de la misma rama. Ante divergencia, detener y resolver explícitamente. Confirmar los OID y autores en GitHub antes de abrir el PR. Sin reescritura de autorías ni force-push.

La ventana operativa se prepara por separado. [Corte y recuperación sin reabrir el alta pública](development-plan.md)

## Validación manual pendiente

Seguir el [recorrido de hardware](hardware-integration.md) y el [recorrido FCM](push-notifications.md) con equipos y cuentas de prueba. Usar correo de prueba aprobado en dos clientes reales, comprobar recepción, botón y enlace alternativo, uso único y vencimiento. Con el endpoint público de pruebas autorizado, confirmar certificado válido y origen consensuado desde Android y navegador, luego verificar Login, E36 y E42–E44. Pedir al docente una confirmación explícita de que el registro administrativo satisface C03 y cómo convertir los 40 puntos de portada en los pesos analíticos. Guardar evidencia con fecha, revisión, dispositivo, rol, estado y resultado. Excluir credenciales, tokens, IDs de instalación y datos personales.
