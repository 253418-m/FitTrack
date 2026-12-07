# Trazabilidad de la rúbrica · FitTrack v6.1

## Cierre del MVP · 7 de diciembre de 2026

Contrastado con los dos PDF locales `Rubrica_Proyecto_Unidad4.pdf` y `Proyecto_Unidad4_App_MVP.pdf`. Los estados valoran evidencia disponible. La calificación corresponde al docente. Las pruebas generales corresponden a sus builds de origen. Para el APK firmado Build 2 se verificaron el paquete, la firma y el arranque; falta evidencia de repetir todos los recorridos funcionales en esa versión.

| Criterio y peso | Estado | Evidencia y límites |
|---|---|---|
| C01 · Requerimientos y diseño · 10 % | CUMPLE | Matriz de tres roles, cuatro procesos, historias con aceptación, MoSCoW y referencias de wireframes Must. Entregar al docente acceso verificable a Figma y exportaciones autorizadas. [Requisitos](requirements.md) · [Historias](user-stories.md) · [Diseño](design/mockup-inventory.md) |
| C02 · Procesos del MVP · 15 % | CUMPLE PARCIALMENTE | Circuitos A–E de P09.H y recorridos reportados de alta, vínculo directo, rutina y hábitos. Falta acta integral de los Must y sus estados de interfaz en Build 2. [Procesos](business-processes.md) · [Evidencia](p09-final-validation.md) |
| C03 · Autenticación, roles y Contáctame · 10 % | CUMPLE PARCIALMENTE | Login, validación, JWT versionado, cierre y navegación por rol, alta administrativa E36, activación E42–E44 y Contáctame E19. Pendiente confirmación docente del Register restringido a ADMIN y demostración de Contáctame en el release entregado. [API](api-contract.md) |
| C04 · API REST y backend · 15 % | CUMPLE | FastAPI, PostgreSQL, HTTPS, JWT, roles, estados 401/403 y OpenAPI. `/health` y `/openapi.json` devolvieron HTTP 200 en el cierre. Ambos integrantes deben poder explicar endpoints en la defensa. [API](api-contract.md) · [AWS](aws-deployment.md) |
| C05 · MVVM, Clean Architecture e Hilt · 15 % | CUMPLE PARCIALMENTE | Capas, casos de uso, UiState, StateFlow y módulos Hilt. Hay ViewModels con colaboradores adicionales a los casos de uso, por ejemplo el coordinador y la conectividad en `HabitViewModel`. La dependencia biométrica directa de repositorio se corrigió en P09.H. [Arquitectura](architecture.md) |
| C06 · Red y persistencia · 10 % | CUMPLE | Retrofit 3, DTO serializables, mappers, OkHttp y estados de red. `OfflineJournalMigrationTest` comprobó Room 1→2 con conservación y aislamiento. La instrumentación aislada no cubrió una sincronización real extremo a extremo. [Offline](p10-offline-progress.md) |
| C07 · Notificaciones FCM · 10 % | CUMPLE PARCIALMENTE | Registro y desasociación de instalación, permiso, canal y destinos en código. Entrega de asignaciones FCM reportada en pruebas reales. Completar evidencia del toque, destino y desasociación en Build 2. El recordatorio local tiene evidencia independiente. [Notificaciones](push-notifications.md) |
| C08 · Hardware · 10 % | CUMPLE | Evidencia física reportada de podómetro, biometría y vibración en alta y rutina. Código de sensor, permisos, casos de uso y háptica encapsulados. Conservar evidencias de permiso, rechazo y ciclo de vida para la defensa. [Hardware](hardware-integration.md) |
| C09 · Calidad y trabajo en pareja · 5 % | CUMPLE PARCIALMENTE | 134 unitarias focalizadas y 9 instrumentadas en P10, README ejecutable y Version Catalog. `origin/main` acredita autores de ambas cuentas (48 commits I1 y 35 I2 al cierre). Firma, arreglo R8 y cierre documental están en la cadena pendiente de publicación. [Plan](development-plan.md#cierre-documental-p10e1) |

**Pendientes documentales:** confirmar el criterio docente de Register, compartir el paquete de evidencias y exportaciones de diseño fuera del repositorio con acceso para el docente y adjuntar, si se exige, un documento único que consolide la ingeniería de requerimientos. El PDF pide el documento de ingeniería de requerimientos. Sus secciones están repartidas entre requisitos, procesos, historias y diseño; no se encontró un entregable único final. Aclarar las condiciones de redistribución de referencias OMS.

**Pendientes operativos:** conservar la disponibilidad de AWS y vigencia HTTPS para la demostración; acreditar sincronización y destinos FCM en el APK firmado según el recorrido de entrega. Conservar la clave y sus respaldos fuera de Git.


## P09.H · Evaluación final de evidencia

La [matriz C01–C09](p09-final-validation.md#matriz-de-unidad-4) conserva los pesos de la rúbrica oficial y separa pruebas aisladas, condiciones de integración y evidencia académica pendiente. P09.H corrige la dependencia directa de sesión de `BiometricViewModel` registrada anteriormente en C05.

## P09.G · Cambio de alcance de registro

C01–C04 conservan trazabilidad entre PN04, E36 y E42–E44. El alta pública por invitación queda retirada en el código local. La aceptación docente del alta administrativa, la comprobación operativa HTTPS, la entrega de correo externo y las evidencias físicas siguen pendientes. [Plan y evidencia](development-plan.md)

## P09.F · Evidencia del módulo administrativo

C01–C03 cuentan con el flujo administrativo Android, el Login de tres roles y Contáctame reutilizado. C04–C06 cuentan con la integración de E35–E41, casos de uso, Retrofit y sesión protegida. C07 excluye ADMIN del registro FCM y conserva los permisos deportivos. La evidencia de hardware C08, HTTPS público, entrega externa de correo y confirmación docente se mantiene como seguimiento independiente. [Arquitectura](architecture.md) · [Plan y evidencia](development-plan.md)

## P09.E · Evidencia de presentación y trazabilidad

C01 y C02 cuentan con el [mapa de vistas, navegación y contratos](design/p09-admin-ui-spec.md). C03 conserva pendiente la validación en Android del registro administrativo y la confirmación docente. C04 conserva pendiente HTTPS público y la entrega externa de correo. La evidencia de C08 se mantiene independiente.

## P09.D · Evidencia focalizada de C03, C04 y C09

C03 incorpora activación web y posterior Login común comprobados por HTTP aislado. C04 incorpora E42–E44, PostgreSQL, OpenAPI y SMTP local con validación TLS de prueba. C09 incorpora concurrencia, regresiones y separación verificable de los commits locales de ambos integrantes. Se conserva la aceptación docente pendiente para Register ADMIN, la confirmación física de C08 y la evidencia de HTTPS público y de entrega externa. [Cobertura](course-coverage.md)

## P09.C · Evidencia focalizada de backend

C03 incorpora pruebas de Login ADMIN, vigencia de sesión, aislamiento de roles y Contáctame. C04 incorpora E35–E41 y sus contratos, verificados contra PostgreSQL aislado. La evidencia usa correo falso en pruebas y no acredita proveedor real, HTTPS público, Register Android definitivo, C08 ni cierre de la rúbrica. Continúan pendientes la confirmación docente sobre Register ADMIN y las evidencias integrales y físicas. [Cobertura](course-coverage.md)

## P09.B · Evidencia focalizada de C04 y C09

C04 incorpora evidencia de migración PostgreSQL aislada, esquema verificado con Alembic, preservación y prueba de restauración. C09 incorpora pruebas focalizadas de constraints, concurrencia e integridad y regresiones de usuarios, invitaciones, membresía, cupo y autenticación. Se mantienen los pesos C01–C09, aceptación docente de Register ADMIN pendiente, HTTPS público pendiente y confirmación física de C08 pendiente. La evidencia no acredita API ADMIN, activación web ni validación integral. [Resultados](course-coverage.md)

## P09.A.1 · Impacto académico aprobado, evidencia pendiente

Se conservan criterios y pesos oficiales. El cambio de Register no reduce los tres procesos deportivos ni Contáctame. La aceptación docente del Register restringido a ADMIN sigue pendiente.

| Criterio | Evidencia requerida para P09 |
|---|---|
| C01 · 10% | Matriz de tres roles, P01–P03 y PN04, 50 historias objetivo con MoSCoW, aceptación y referencias Must. Revisar correspondencia con la app tras implementar. |
| C02 · 15% | Recorrer P01–P03 con API real y membresía preservada y acreditar PN04 por separado. Verificar carga, vacío, error y reintento. V03 permanece pendiente. |
| C03 · 10% | Register Android por ADMIN contra API real, validación en ViewModel, errores visibles, Login común, persistencia/logout, 401, destinos por rol y Contáctame con E19 e Intents para los tres roles. Confirmar interpretación ante el docente. |
| C04 · 15% | Documentar JSON REST, HTML de activación, JWT, 401/403 y PostgreSQL. Verificar despliegue y HTTPS público desde Android y web antes de acreditarlos. |
| C05 · 15% | Feature con MVVM, Clean Architecture, Hilt y UseCases. BiometricViewModel consume SessionRepository directamente; proponer corrección separada mediante caso de uso. |
| C06 · 10% | Mantener Room, Retrofit y aislamiento de sesión. Probar reconexión, revocación y cambio entre tres roles. |
| C07 · 10% | Mantener destinos, entrega FCM real y prueba completa de asociación, baja y navegación de roles deportivos. ADMIN queda fuera de registro FCM. Mantener pendiente el cierre integral de C07. |
| C08 · 10% | Mantener pasos, biometría y ConfirmHaptic. Confirmación física y E26 permanecen en su línea de validación, sin atribuir al emulador evidencia de hardware. |
| C09 · 5% | Pruebas con fakes, versión catalogada, README y URL pública cuando exista, y evidencia de contribución de ambos integrantes. |

[Plan y pruebas](development-plan.md) · [Evidencia y pendientes](course-coverage.md)

C07 sigue pendiente de validación real de extremo a extremo en P08.D. El recordatorio de hábitos de P08.C es local y no acredita la entrega remota.

## P05.A.5 · Seguimiento automático
P05.A.5 amplía C08 con seguimiento opcional en segundo plano, permisos de actividad y notificaciones, y acumulación independiente de la red. La precisión física y el comportamiento con pantalla bloqueada quedan pendientes de evidencia.

## P05.A · C08 parcial
TYPE_STEP_COUNTER, ACTIVITY_RECOGNITION, callbackFlow y ciclo de vida integrados en Android con seguimiento exclusivamente en primer plano, persistencia aislada y sincronización E34 coordinada con E23/E25. Evidencia automatizada: 190 unitarias, 56 instrumentadas focalizadas y un E2E separado con sensor sintético, HTTP/PostgreSQL reales, umbrales 7999/8000 y reset/logout. Véase cobertura para límites y conteos. Sensor real no disponible en el emulador: validación física pendiente, sin acreditar mediciones reales, háptica, biometría ni C08 completo. Aceptación manual pospuesta y V01 conservados; sin LOGRADO global.


## P04.A · C06
C06 cuenta con evidencia de Room persistente real, esquema versionado, DAO transaccional, reapertura, aislamiento y consulta local de rutinas. Validación automatizada: 142 unitarias, 50 instrumentadas focalizadas y un E2E autenticado separado; detalle en cobertura. No acredita LOGRADO global. Solo lectura con sesión previamente validada y vigente; hardware/FCM/HTTPS/V01 y aceptación manual siguen pendientes.


## P03.B · Alcance Android
Implementadas HU18/HU19 y racha HU25 Should en Hoy, con datos reales de API, sesión y concurrencia; cobertura distingue 133 unitarias, 25 instrumentadas focalizadas y un E2E autenticado PostgreSQL adicional aprobado. La UI real registra tres hábitos, consulta persistencia/meta/racha y restablece con confirmación; error y conflicto se validan con fakes/Compose, sin atribuirles un fallo de red real E2E. Pasos recibidos son de solo lectura: TYPE_STEP_COUNTER, háptica, biometría y Room siguen pendientes. Sin LOGRADO global ni fidelidad integral acreditada; V01 y aceptación manual pospuesta conservados.

## P03.A · Alcance acreditado
Backend de HU18/19 y HU25 Should con persistencia real, seguridad y control concurrente; recepción de pasos HU20 preparada. [Cobertura](course-coverage.md) distingue TCP/PostgreSQL de interfaz y sensor físico pendientes. No se acredita P03 completo, fidelidad integral V01, Room, hardware ni LOGRADO global; pesos oficiales intactos.

## P02.D · Validación conjunta · 28-11-2026

P02.D acredita integración automatizada de vinculación, rutinas y opiniones: interfaz Android real con cuentas QA aisladas, TCP autenticado y persistencia PostgreSQL, diferenciados de las pruebas Compose con fixtures. Resultados y correcciones focalizadas en [cobertura](course-coverage.md). Estados de error/reintento y concurrencia se acreditan mediante regresiones, sin presentarlos como recorridos visuales E2E de fallo de red. Sin aceptación manual nueva ni fidelidad integral acreditada; V01, hábitos, Room, hardware y los tres procesos completos permanecen pendientes. No se declara LOGRADO global ni se cambian pesos oficiales.

## P02.C.1 · Estabilización · 28-11-2026

Estabilización focalizada de privacidad, concurrencia y navegación de HU15/HU35; resultados en cobertura. Conserva aceptación manual pospuesta, integración autenticada pendiente P02.D y fidelidad integral pendiente V01. No acredita LOGRADO global.

## P02.C · Alcance delimitado · 28-11-2026

HU15/HU35 incorporan consulta y cumplimiento Android ATHLETE, con UseCases, ViewModel propio, StateFlow, Retrofit existente y protección de sesión/mutaciones. Evidencia automatizada en [cobertura](course-coverage.md). Integración autenticada QA y refinamiento visual integral V01 pendientes. Aceptación manual pospuesta por decisión del usuario. No acredita Room/HU17, hábitos/racha, hardware, tres procesos completos ni LOGRADO global; pesos oficiales conservados.

## R3.3.5 · Cierre de R3.3 y metodología aprobada · 28-11-2026

Validación automatizada de R3.3 completada; la evidencia está en la sección R3.3.4.1. La aceptación manual de las últimas correcciones queda pospuesta por decisión del usuario y no se considera aprobada. La metodología futura y el estado pendiente de fidelidad visual se registran en el [plan de desarrollo](development-plan.md). No se declara cumplimiento global.


## R3.3.4.1 · Validación USB completada

Indicador de Rutinas elevado fuera de Content; indicadores coaching acotados al recurso correspondiente. Filtros de fecha/atleta se aplican localmente sobre la lista autorizada completa de E13, sin filtrado remoto; su estado local se conserva durante recarga. La aceptación manual del flujo completo con filtros permanece pendiente.

Samsung SM-S711B/API36 autorizado: compilación consolidada USB satisfactoria, 80 unitarias PASS/0 FAIL/0 SKIP y lint 0 errores/22 advertencias. AndroidJUnitRunner confirmó OK (27 tests) en las tres clases afectadas: calendario selecciona 29-11-2026 desde 28-11, confirma/limpia/cancela; conversión UTC civil; gesto genera una lectura; username copiado y UUID oculto; recuperación/reconciliación conservadas. Selectores obsoletos de icono y fecha completa se corrigieron tras fallos iniciales; no se suman reejecuciones. Prueba TCP desde teléfono obtuvo HTTP200 en health/OpenAPI y verificó E32, usando BuildConfig y ADB Reverse. Sin concesión de ACCESS_LOCAL_NETWORK en API36. Backend no se volvió a probar.

Ambos APK instalados con -r, sin borrar datos, con fittrack.debugApiBaseUrl=http://127.0.0.1:8000/. Aceptación manual y fidelidad integral pendientes; no acreditar cumplimiento global.

## R3.3.4 · 28-11-2026

R3.3.4 incorpora mejoras focalizadas solicitadas por el usuario; no cambia pesos ni acredita LOGRADO global. Aceptación manual de nuevas correcciones y P02.C pendientes.

## R3.3.3 · Evidencia Android delimitada · 28-11-2026

Estabilización focalizada de concurrencia, reconciliación y ciclo de navegación; resultados finales en [cobertura](course-coverage.md). Las capturas Compose del emulador contienen fixtures y la conectividad HTTP de Android no acredita operaciones autenticadas. Referencias y límites de comparación visual en [inventario](design/mockup-inventory.md). E32 mantiene total real y ratings individuales, sin promedio global calculado desde páginas.

Aceptación manual de P01 v6.1, fidelidad/accesibilidad integrales y P02.C siguen pendientes. Publicación/edición real de opiniones se aceptará conjuntamente con P02.C. No se modifica elegibilidad, prioridades ni C01–C09/pesos; sin LOGRADO global. No se repitieron pruebas backend ni se atribuyeron nuevas verificaciones docentes.

## R3.3.2 · Android v6.1 parcial de aceptación · 28-11-2026

Presentación de HU38–HU40/HU42–HU45 y finalización propia adaptada al backend operativo, con separación Route/Screen/ViewModel/UseCase, aislamiento de sesión y reconciliación sin reintento de escrituras. Solicitudes retiradas de producción. Evidencia: 75 unitarias PASS, 0 FAIL/0 SKIP; instrumentadas compiladas, no ejecutadas. [Cobertura](course-coverage.md) delimita resultados.

C01–C09 y pesos oficiales intactos. R3.3.3, aceptación manual, fidelidad visual, accesibilidad integral, P02.C, Room/FCM/hardware/HTTPS y demás obligaciones pendientes no quedan acreditados por esta compilación. Sin LOGRADO global.

## R3.2 · Backend opiniones · 28-11-2026

HU38/HU42/HU43/HU44 tienen backend operativo con PostgreSQL/REST y agregados reales; aceptación Android pendiente. Evidencia consolidada 163 PASS/0 FAIL/1 SKIP y TCP en [cobertura](course-coverage.md). No acredita P01 v6.1 completo, fidelidad visual ni LOGRADO global. Pesos C01–C09 intactos.

## R3.1.1 · Correcciones verificadas · 28-11-2026

138 PASS/0 FAIL/1 SKIP backend consolidado, incluidas 13 regresiones nuevas; detalle en [cobertura](course-coverage.md). Restricción SQL, lectura coherente y salida CLI tras commit verificadas. No acredita opiniones, Android v6.1, fidelidad visual ni rúbrica global; C01–C09 y pesos intactos.

## R3.1 · Evidencia backend parcial · 28-11-2026

Capacidad/selección/cambio, cancelación y nivel implementados y probados en backend; fuente de conteos y distinción TCP/fakes en [cobertura](course-coverage.md). No se repiten pruebas Android ni se añaden evidencias docentes. C01–C09/pesos intactos, sin LOGRADO global. Opiniones, Android v6.1, fidelidad, accesibilidad, Room/FCM/hardware/HTTPS mantienen pendientes.

## Trazabilidad vigente v6.1 · R3.0 · 28-11-2026

Se conservan íntegros C01–C09 y sus pesos oficiales en la tabla histórica siguiente; no se recalifica ni se declara LOGRADO global. La aprobación del usuario de V61-D01–D10 no equivale a aprobación docente ni implementación. La numeración C01–C09 sigue siendo referencia común de [historias](user-stories.md).

P01 v6.0 integrado PR5, auth PR4; P02 backend/entrenador versionados localmente. Evidencia previa, no repetida: backend 125 PASS/1 SKIP, HTTP TCP adicional 1 PASS, Android 54 unitarias/28 instrumentadas PASS, lint 0 errores/22 advertencias. Las 12 comprobaciones manuales P02.B son confirmación aportada por el usuario. Fidelidad visual integral pendiente; previews limitadas por NoSuchMethodError.

Obligaciones se mantienen: tres procesos completos, auth/roles, Contactame e Intent, API propia HTTPS/PostgreSQL, MVVM/Clean/Hilt, Retrofit/Serialization/OkHttp, Room consultable offline, FCM real, pasos/vibración/biometría, pruebas UseCase/ViewModel con fakes, Version Catalog, contribuciones reales de ambos y README con URL backend pública real. Riesgo biometría pendiente de validación docente. R3.0 solo actualiza trazabilidad, sin acreditar pendientes.

Opiniones pasan a Must; solicitudes se sustituyen sin reciclar HU/RF. [Requisitos](requirements.md) contiene conteos vigentes y [plan](development-plan.md) la única secuencia. Fidelidad, accesibilidad, HTTPS y simplificación segura de invitaciones conservan pendientes; no cambiar pesos por ampliación de alcance.

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

**Fecha:** 27-11-2026. **Fuentes oficiales:** `Proyecto_Unidad4_App_MVP.pdf` y `Rubrica_Proyecto_Unidad4.pdf`, ubicados en `FitTrack-references/material-docente` fuera del repositorio. Se citan por página y no se publican. Se extrajo el texto de las tres páginas de ambos documentos en la auditoría 03.R; no se verificó su maquetación visual. No se asigna una nota final. La portada de la rúbrica indica **40 puntos** (p. 1), mientras la tabla analítica suma **100 % / 100 puntos** (pp. 2–3); la conversión requiere aclaración docente. La frase sobre ≥15 historias puede interpretarse como total o por proceso; la rúbrica p. 2 dice 15 o más en el documento completo.

**Estados:** VERIFIED = evidencia comprobada del requisito completo; PARTIAL = parte implementada; PLANNED = aceptado en plan sin ejecutar; PROPOSED = decisión aún sin aprobar; MISSING = falta documentación o ejecución; NOT_VERIFIED = no se pudo comprobar. El estado documental y el funcionamiento se reportan por separado. Una prueba local no es CI; una intención de etapa no es implementación.

| Criterio / fuente | Requisito documental | Implementación actual | Prueba ejecutada y evidencia disponible | Pendiente verificable / trazabilidad | Estado documental / funcional |
|---|---|---|---|---|---|
| C01 · 10 % · rúbrica p. 2, proyecto p. 2 | Negocio, roles, 3 procesos, ≥15 HU, criterios, MoSCoW, wireframes Must | Alcance aprobado: RF-01–RF-56, HU01–HU32 y P01–P03; 24 vistas base + Contáctame (25 vistas únicas); 17 PNG v5.1 inspeccionados | Sin prueba nueva; inventario visual previo | P03 aprobado mediante D01; completar brechas de 26 HU Must y cotejar app; diseño base inspeccionado en 03.R.3; [RF](requirements.md), [HU](user-stories.md), [procesos](business-processes.md), [visual](design/mockup-inventory.md) | PARTIAL / MISSING |
| C02 · 15 % · rúbrica p. 2, proyecto p. 2 | Tres procesos completos, API real, roles, carga/vacío/error/reintento | Auth únicamente; P01/P02 planificados, P03 planificado y aprobado | HTTP auth local anterior, sin E2E de procesos | HU08–HU21, HU30–HU32; etapas 05–11 y 20–22; P01–P03 con datos PostgreSQL | PLANNED / MISSING |
| C03 · 10 % · rúbrica p. 2, proyecto p. 2 | Register/Login, ViewModel, sesión, roles, logout, Contáctame/Intent | Backend registro/login/me implementado; Android/contacto pendientes | PostgreSQL/HTTP local etapa 03 | HU01–HU07, HU22; 04/04.B; ViewModel, 401, logout y contacto persistido | PLANNED / PARTIAL |
| C04 · 15 % · rúbrica p. 2, proyecto p. 3 | API HTTPS, DB, JWT, 401/403, JSON, auth/me/contact/devices y CRUD | FastAPI/PostgreSQL/JWT auth implementados; otras 25 rutas futuras documentadas | 48 aprobadas iniciales; 47 aprobadas/1 omitida repetición local; Swagger auth | HU06, HU08–HU19, HU23, HU25, HU27, HU30–HU32; recursos, 403 real, HTTPS y dominio técnico de ambos; 04.B/05/08/11.A/17/21 | PLANNED / PARTIAL |
| C05 · 15 % · rúbrica p. 3, proyecto pp. 1 y 3 | MVVM/Clean/Hilt, UseCase, StateFlow y UiState | Hilt y sistema visual base; arquitectura objetivo documentada | Compilación y pruebas base Android previas, no ViewModel de negocio | HU01–HU32; 04–20; capas reales, fakes y composables sin negocio | PLANNED / PARTIAL |
| C06 · 10 % · rúbrica p. 3, proyecto p. 3 | Retrofit 3, Serialization, OkHttp, DTO/mappers, Room offline y errores | Documentado; aún no implementado | Ninguna prueba Room/Retrofit | HU03/HU04/HU15/HU17; 04/09.B; caché propia, JWT vigente, reconexión y 401 | PLANNED / MISSING |
| C07 · 10 % · rúbrica p. 3, proyecto pp. 2–3 | FCM, device registration, Admin, permiso, canal, destino | Eventos y contratos planificados | Ninguna prueba FCM real | HU23; RF-31–RF-35/RF-38–RF-39/RF-46; 17–18; entrega real en dispositivos | PLANNED / MISSING |
| C08 · 10 % · rúbrica p. 3, proyecto p. 2 | Tres hardware distintos útiles, capas, permisos y liberación | Vibración, biometría y pasos documentados | Ninguna prueba física | HU20–HU22; 14–16; validar equipo físico y aceptación docente de biometría | PLANNED / MISSING |
| C09 · 5 % · rúbrica p. 3, proyecto p. 3 | UseCases/ViewModels con fakes, Git ambos, README URL, Catalog | Version Catalog y contribuciones históricas; URL pública pendiente | Pruebas base Android previas y backend local; no sustituyen pruebas requeridas | HU Must y criterios; 20–22; pruebas ViewModel/UseCase, PR reales, URL HTTPS | PLANNED / PARTIAL |

## Estrategia de pruebas vinculada a las Must

- **Backend:** unitarias de reglas; PostgreSQL real para restricciones, propiedad, transacciones, concurrencia, migraciones y HTTP 401/403/409/422; fakes de Firebase Admin y después prueba FCM real. `fittrack_test` aislada; no SQLite como sustituto del servidor.
- **Android:** UseCases y al menos un ViewModel con fakes; validaciones, UiState y cancelación; Retrofit/MockWebServer, interceptor, 401/403, DataStore/Keystore, logout/back stack; Room DAO, aislamiento, offline, reconexión y revocación; Intents, notificaciones, permisos y hardware presente/ausente.
- **Aceptación:** P01–P03 completos con API real, ambos roles y dos dispositivos cuando el intercambio lo requiera; pruebas en dispositivo físico para hardware, push real y URL HTTPS pública. Capturar carga, vacío, error y reintento. Registrar resultado por HU y criterio, no convertir pruebas planificadas en aprobadas.
- **Evidencia histórica:** etapa 02, 3 unitarias Android y 11 instrumentadas; etapa 03, primera suite backend 48 aprobadas, repetición 47 aprobadas/1 omitida por downgrade ya realizado, 0 fallidas; pip/compileall/Alembic y HTTP local satisfactorios. No se ejecutaron pruebas durante esta actualización documental. No hay estados CI de GitHub registrados para PR #2.

**Riesgos:** alcance P03/contacto/caché aprobado; quedan validación de hardware físico, firewall PostgreSQL, protección contra abuso y despliegue HTTPS faltan. No declarar LOGRADO sin implementación y evidencia verificable.

**Revisión 03.R.2.1:** se verificaron por separado IDs, referencias, enlaces y formato; no se ejecutaron pruebas de aplicación ni se renderizaron diagramas Mermaid. La matriz visual de 26 HU Must fue cotejada en 03.R.3; quedan estados y wireframes obligatorios pendientes. Los PDF docentes se citan por nombre/página y no se incorporan al repositorio.

## Evidencia visual 03.R.3 (sin implementación)

Se abrieron los 13 PNG v5.1 y los 24 PNG de vistas principales originales, dos variantes y la lámina de notificaciones. Se localizaron 13 SVG homónimos, no renderizados individualmente. El [inventario visual](design/mockup-inventory.md) distingue **25 vistas únicas** (24 originales y Contáctame), 12 referencias nuevas de variantes/láminas, aceptación general de dirección visual y cobertura **parcial** de 26 HU Must. HU32 consulta/copia de identificación pública es Must; HU28 comparte mediante Intent como Could. HU18 incluye restablecimiento diario con confirmación, pero no existe aún wireframe del diálogo. Ninguna referencia demuestra API, Room, hardware físico, FCM ni pruebas de aceptación. C01 documental mejora en trazabilidad; C02–C09 no cambian a VERIFIED por esta inspección.

## Complemento 03.R.3.1

Se registraron 03.E (error de guardado), 03.F (409), 03.G (confirmación de restablecimiento) y 19.B (configuración entrenador con ajustes), inspeccionando solo sus PNG. Total: 17 PNG/17 SVG localizados, 25 vistas únicas, 56 RF, 32 HU (26 Must, 5 Should, 1 Could). C01 mejora evidencia visual de HU18 y configuración del entrenador; cobertura global parcial. C02–C09 no cambian de estado por disponer de imágenes. Permanecen pendientes expiración offline, permiso/sensor, estados biométricos y permiso/destino FCM; contacto y confirmaciones pueden reutilizar componentes, sujetos a cotejo y pruebas. Ver [inventario actualizado](design/mockup-inventory.md). Ninguna decisión de alcance pendiente queda aprobada.

## Evidencia incremental 04.1 · 27-11-2026

Android incorpora registro/login, UseCases, ViewModels Hilt, Retrofit/Serialization/OkHttp, sesión cifrada DataStore/Keystore y navegación protegida por rol. C03, C04, C05, C06 y C09 siguen PARTIAL funcionalmente: aún faltan E2E real 04.2, Contactame, Room, pruebas finales, HTTPS y demás recursos de negocio. No se acredita HU22, hardware físico ni aprobación docente.

Las pruebas de esta entrega son locales: fakes, MockWebServer y emulador; no se declaran CI. El [plan](development-plan.md) y [cobertura](course-coverage.md) registran alcance y resultados. Se mantienen íntegros D01–D11, la cobertura visual global parcial y verificaciones externas pendientes.

## Alineación v6.0 R1–R2

C01: requisitos/historias/procesos actualizados, visuales v6.0 parciales; sin LOGRADO global. C02: P01 selección/vínculo, P02 rutinas diarias y P03 cumplimiento/seguimiento planificados; no E2E de negocio. C03/C04: registro invitado, rol servidor, cuenta activa y CLI implementados; validación E2E móvil real pendiente. C05/C06: arquitectura Android/red/sesión reutilizada, Room pendiente. C07/C08: FCM/hardware pendientes; pasos sin alternativa manual, biometría con validación docente pendiente. C09: pruebas locales de regresión y concurrencia; sin CI nueva, commit ni autoría atribuida.

La actualización conserva los nueve criterios y sus pesos. No se repite auditoría oficial ni se declara cumplimiento funcional por documentos/previews. Brechas y evidencia histórica v5.1 permanecen diferenciadas.

## R2.2 — Validación de autenticación (2026-11-28)

El usuario reportó como satisfactorios los registros de Carlos (atleta) y Luis (entrenador), destinos Hoy/Mis rutinas, login de ambos roles, restauración de sesión vigente, logout con protección del back stack, logout sin conexión y aislamiento entre cuentas. Es evidencia manual reportada por el usuario, no una ejecución automatizada. R2.1.1 verificó HTTP Android 401/201/200 y confirmó el bloqueo de red local de Android 17 mediante revocación/concesión controlada del permiso debug.

Pendientes: errores E2E restantes, regresión instrumentada del manifiesto final, 403 en recursos de negocio, limpieza futura Room/FCM/hardware, biometría, HTTPS AWS, revisión de cuentas anteriores a invitaciones y seguridad/integración final. La cobertura visual global permanece parcial; las previews nuevas no se consideran inspeccionadas.
## P01.A · Backend de catálogo y vinculación · 2026-11-28

Autenticación R2 integrada previamente por PR #4, merge `97348ab047eefd3da4e396cc740b15febe1c7ab2`. P01.A implementa 12 endpoints en paquete coaching (model, schemas, service, router); catálogo autorizado, solicitudes y vínculos históricos. [Contrato vigente](api-contract.md) y [modelo](data-model.md).

Validación local: suite backend completa **90 PASS, 1 SKIP** (downgrade global omitido sobre base test previamente poblada); 29 casos nuevos P01 con PostgreSQL real, autorización 401/403/404, transacciones, concurrencia, finalización/desactivación y restricciones. Alembic check PASS en test y desarrollo. Migración `b601coaching01` aplicada a desarrollo tras respaldo privado verificado; igualdad exacta de los 8 usuarios y 10 invitaciones preexistentes. FastAPI health/OpenAPI HTTP 200; 12 rutas de coaching publicadas.

HU08–HU13, HU31 y HU32 mantienen pendiente integración y aceptación Android. No se acredita P01 completo, CI, FCM, rutinas ni aceptación total de rúbrica. Backend listo para P01.B, sin iniciarla automáticamente. Sin commit ni push.

## P01.B · Android entrenador · 2026-11-28

Backend P01.A versionado en `43b10ee11915058bac1c0c43224008362a64371e`. Android incorpora feature coaching con modelos/casos de uso de dominio, DTO/mappers Retrofit para E01–E12, RepositoryImpl y bindings Hilt. Se comparte Retrofit/OkHttp/interceptor JWT de autenticación; no se agrega almacenamiento de sesión ni dependencias.

Implementadas Mis atletas (E10 + pendientes reales E05), Solicitudes recibidas (E05/E06/E07), Detalle del atleta (E11/E12 con relationship.id) y Mi identificación (identidad autenticada; copia íntegra de username/UUID). Destinos Serializable privados TRAINER; inicio Mis rutinas, navegación Rutinas/Atletas, Configuración e identificación. ATHLETE conserva Hoy. HU10/HU12/HU13/HU32 implementadas en este bloque, pendientes de aceptación conjunta real P01.D.

Route/ViewModel/Screen separados, UiState inmutable y StateFlow con collectAsStateWithLifecycle. Cancelación y descarte por cuenta/generación/recurso; 401 usa la protección existente del interceptor, 403 no cierra sesión. Conflictos/timeouts provocan consulta GET sin repetir la mutación; recarga fallida tras éxito se informa por separado y bloquea nuevas mutaciones hasta reconciliar. Detalle revocado oculta información anterior.

Validación local: assembleDebug, testDebugUnitTest y lintDebug código 0; **32 unitarias PASS (7 nuevas), 0 fallos/omisiones**; **17 instrumentadas PASS (4 nuevas), 0 fallos/omisiones**. Regresión de navegación incluye ausencia de destinos TRAINER en ATHLETE y logout. Lint: 0 errores, 22 advertencias. Fakes/MockWebServer y Compose no equivalen a E2E del negocio. Backend no modificado ni suite repetida.

Visuales: inspeccionados PNG originales 08 (Mis atletas), 16 (Solicitudes recibidas), y variantes v5.1 07–10 / 11–16. Se adaptan métricas/identificadores ilustrativos al contrato público v6.0. Siete previews creadas; renderizadas e inspeccionadas lista vacía, solicitudes pendientes e identificación. Las otras cuatro quedan sin inspección de render. No se reabrió/renderizó el PDF base; se usaron sus PNG exportados. La cobertura visual global sigue parcial.

Pendientes: Android atleta P01.C y E2E conjunto P01.D (aceptación/rechazo/finalización con solicitudes reales), comprobación visual completa de estados/destinos y accesibilidad con fuentes grandes. No se alteran Carlos/Luis ni se crean solicitudes directamente en PostgreSQL. No se declara P01 completo, CI ni rúbrica totalmente acreditada.

Comprobación real en emulator-5554 con cuenta ficticia QA existente: login y consultas E10/E05 HTTP 200 en FastAPI; Mis atletas mostró lista vacía y 0 pendientes después de Actualizar; identificación y confirmación de copia UUID verificadas. Se corrigió el bloqueo del botón Actualizar tras error y se añadió regresión Compose. Se observó un fallo transitorio de transporte al navegar, recuperable con Actualizar; su diagnóstico de red adicional queda pendiente. Solicitudes recibidas mostró también el vacío confirmado después de Actualizar. No se afirma aceptación/rechazo/finalización E2E ni validación de todos los estados en dispositivo.

## P01.C · Android atleta · 28-11-2026

Implementación local sobre P01.B `3dbea27`: se reutilizan los 12 endpoints Retrofit, DTO, mappers, repositorio, cliente singleton, interceptor y sesión. Se agregan seis casos de uso y providers Hilt: catálogo, perfil, envío, solicitudes propias, cancelación y vínculo actual. No se modifica backend ni el contrato.

Hoy conserva su destino inicial y añade acceso privado ATHLETE a Mi entrenador, catálogo con búsqueda de hasta 100 caracteres y debounce de 300 ms, perfil público, solicitudes e información del vínculo activo. No existen accesos a rutinas futuras. HU08, HU09, HU11, HU12 y HU31 implementadas localmente; aceptación conjunta pendiente P01.D.

E09 determina el vínculo activo y E04 las solicitudes. El vínculo prevalece sobre PENDING e historial. Ante fallo GET se bloquea el envío; una solicitud ACCEPTED histórica no acredita vínculo. Enviar, cancelar y finalizar requieren confirmación y usan trainer.id, request.id y relationship.id respectivamente. Tras mutación se reconcilia mediante GET sin repetir POST; se distingue confirmación de mutación de recarga fallida. Búsquedas, recursos y sesiones usan cancelación y generaciones; logout descarta estado privado. Sin persistencia local de coaching.

Validación: assembleDebug, testDebugUnitTest, lintDebug y connectedDebugAndroidTest terminaron con código 0; 37 unitarias PASS (cinco nuevas), 20 instrumentadas PASS (tres nuevas), sin fallos ni omisiones, lint 0 errores y 22 advertencias. APK instalado después de las pruebas en emulator-5554; permiso debug ACCESS_LOCAL_NETWORK concedido. Pruebas Compose nuevas: envío bloqueado con estado desconocido, confirmación de envío y cancelación del diálogo de finalización; regresión de navegación existente conservada. Las cinco nuevas pruebas agrupan elegibilidad, historial, vínculo, fallo GET, envío y doble toque, cancelación, finalización por UUID de vínculo, timeout y reconciliación, 409, debounce y logout/relogin. No se repite suite backend.

Visual: ocho previews creadas; inspeccionadas Mi entrenador sin vínculo, catálogo y perfil. Se revisaron PNG base 11, 12, 14 y 15 y variante final 11-16 (solo búsqueda sin resultados). La exportación del perfil 13 no pudo abrirse; PDF no renderizado en este bloque. Se corrigió Surface de previews para aplicar contenido oscuro. Restan inspección de las otras previews, escalado y accesibilidad integral.

HTTP real: health y OpenAPI 200. No se acredita todavía flujo Android contra API real del atleta; no se han utilizado contraseñas privadas ni alterado Carlos/Luis. Para comprobación manual: iniciar sesión ATHLETE, abrir Hoy → Mi entrenador → Buscar entrenador, revisar catálogo y perfil. Reservar envío/aceptación/desvinculación conjunta para P01.D. El transporte transitorio reportado en P01.B sigue pendiente de reproducción con operación y excepción sanitizada; no se incrementan timeouts.

P01 sigue parcial; Room, FCM, hardware y rutinas permanecen pendientes. Sin commit ni push.

## P01.D.1 · Diagnóstico de comunicación inicial · 28-11-2026

El usuario reporta 18 comprobaciones manuales P01.D aprobadas con recuperación mediante Actualizar. Es evidencia manual aportada por el usuario; no acredita estabilidad ni ejecución automatizada de esos 18 casos.

Reproducción en emulator-5554: /users/me HTTP 200 a las 17:31:33; primera /coaching/me a las 17:31:45 falló durante lectura con IOException, "unexpected end of stream", canceled=false. Otra carga superpuesta produjo SocketException "Socket closed", canceled=true; la siguiente conexión obtuvo 200. Logs temporales anonimizaban UUID y excluían cabeceras, cuerpos, tokens y credenciales. FastAPI propio PID 29668 continúa en 127.0.0.1:8000; health/OpenAPI 200. Uvicorn configurado sin override usa timeout_keep_alive=5 segundos.

Causa respaldada en este entorno local: reutilización de socket ocioso cuyo extremo servidor ya cerró, visible como EOF al leer la siguiente respuesta con retryOnConnectionFailure(false). Las cargas de inicialización y ciclo de vida superpuestas agregaban cancelaciones. Corrección focalizada: pool únicamente DEBUG para host 10.0.2.2 con retención inactiva de 3 segundos, inferior al cierre local de 5; mantiene conexiones activas y reutilización breve, timeouts y retryOnConnectionFailure(false). No hay repetición automática de POST ni cambios de TLS/JWT/release. Los refresh idénticos ya activos se agrupan; cambios de recurso y refresco manual permanecen disponibles. Repository comprueba cancelación antes de convertir IOException en OFFLINE. TrainerViewModel distingue también la sesión autenticada completa, además del ID.

Validación diagnóstica posterior: /coaching/me, /requests/sent, /trainers y perfil devolvieron 200 tras pausas superiores a siete segundos, sin Actualizar inicial (17:33:40–17:33:54). Esto valida la corrección local observada, no una garantía global de estabilidad. Instrumentación temporal eliminada antes del build final.

Historial: ACCEPTED se presenta independientemente del vínculo actual; el contrato no identifica la solicitud originaria. Ya no se vincula historial a relación mediante trainer.id. Regresión con solicitud antigua y nuevo vínculo al mismo entrenador. Login: no se demostró defecto de habilitación; prueba Compose confirma que LoginInput válido habilita Iniciar sesión con mensaje de sesión expirada.

Gradle final assembleDebug, testDebugUnitTest, lintDebug y connectedDebugAndroidTest: código 0. XML: 39 unitarias y 22 instrumentadas PASS, sin fallos; lint 0 errores, 22 advertencias. Dos regresiones unitarias nuevas: retiro de socket inactivo sin retry y agrupación de carga inicial con refresco manual posterior. Dos Compose nuevas: historial independiente y login válido tras expiración. Backend no se vuelve a probar ni se modifica. APK final instalado después de instrumentadas.

Revisión visual focalizada: imágenes obtenidas e inspeccionadas para ResolvedRequestsPreview, AthleteDetailPreview, NetworkErrorPreview y AthleteNoResultsPreview, AthletePendingPreview, AthleteRejectedPreview, AthleteActivePreview, AthleteErrorPreview. AthletesContentPreview también devolvió imagen inspeccionable en un segundo intento; se verificaron lista, acciones y contador. Las previews muestran estructura, acciones y texto oscuro legible; no acreditan fidelidad exacta de tarjetas, accesibilidad integral ni fuentes grandes. Referencias PNG finales previamente inspeccionadas se conservan; PDF no se reabre.

Validación APK final: tres ciclos ATHLETE completos con cuenta ficticia QA (Mi entrenador, catálogo, perfil e historial), sin Actualizar inicial; se comprueba también Actualizar y retorno. TRAINER: Mis atletas y Solicitudes recibidas devolvieron vacío confirmado y E10/E05 HTTP 200 con cuenta QA. El primer bucle automático se interrumpió por ValueError del lector de jerarquía UI, sin evidencia de error HTTP; después se completaron tres entradas de Mis atletas y Solicitudes recibidas sin Actualizar inicial, incluyendo dos ciclos focalizados adicionales con Actualizar y retorno. Detalle real no ejecutado porque la cuenta QA no tiene vínculo. Pendiente manual: iniciar sesión con cuenta TRAINER autorizada con vínculo, abrir Atletas → detalle del atleta tres veces y comprobar carga inicial, retorno y Actualizar, sin finalizar el vínculo. No se altera ninguna solicitud ni relación Carlos–Luis, ni se crean datos para fabricar evidencia. P01.D.1 no cierra la aceptación global mientras falte la matriz completa posterior.

## P01.D.2 · Estados de navegación y terminología · 28-11-2026

Defecto visual reportado por el usuario: al volver al detalle del atleta tras siete segundos aparecía brevemente «El vínculo no está disponible» antes del contenido. No se clasifica como transporte. Causa demostrada en código: la primera composición del destino reutilizaba TrainerState de la lista (loading=false, detail=null) antes del evento ON_RESUME.

Corrección: DetailPhase Initial/Loading/Content/Unavailable/Error y detailAthleteId; el destino contrasta el atleta solicitado antes de dibujar información o acciones. Initial/Loading muestran «Cargando información del atleta...». Solo códigos 404 de recurso confirman Unavailable; 401, 403, desconexión, timeout y servicio conservan mensajes diferenciados y reintento. Las generaciones y cancelación existentes protegen resultados tardíos. Se conserva P01.D.1 y su pool debug sin modificarlo.

Revisión equivalente: catálogo requiere catalogConfirmed antes del vacío; perfil identifica el recurso seleccionado y su carga antes de presentar datos anteriores. Mi entrenador e historial ya exigen confirmed, y las listas del entrenador usan loading/loadFailed. No se cambian reglas ni endpoints.

Textos de producción: buscador «Nombre, usuario o ID»; «Copiar nombre de usuario», «Nombre de usuario copiado.», «Copiar ID» e «ID copiado.». Mi identificación etiqueta Nombre completo, Nombre de usuario e ID de miembro e incluye ayuda para compartirlos. Internamente UUID, username y parámetros HTTP se conservan; copia sin truncar el ID completo. Auth ya utiliza Nombre de usuario y no requiere cambio.

Regresiones nuevas: secuencia ViewModel Loading → Content, 404 → Unavailable y conexión → Error; Compose Initial, recurso diferente, Unavailable, Error y copia exacta del ID. Gradle final assembleDebug, testDebugUnitTest, lintDebug y connectedDebugAndroidTest: código 0. XML: 40 unitarias PASS (una nueva), 27 instrumentadas PASS (cinco nuevas); lint 0 errores y 22 advertencias. Copiar ID verificó exactamente el UUID de prueba completo mediante portapapeles. APK final instalado después de pruebas y permiso local debug concedido. No se atribuye validación real del detalle a estas pruebas con fakes. Previews afectadas actualizadas: dos nuevas de detalle y catálogo confirmado. Renderizador devolvió imagen actual del buscador, pero imágenes antiguas/incompletas de identificación y detalle; no se consideran inspección válida de su versión nueva. Pendiente manual: con sesión TRAINER autorizada con atleta vinculado, abrir detalle, regresar, esperar siete segundos y reabrir tres veces; verificar Actualizar, etiquetas nuevas de Mi identificación y copia de ID. No se solicita contraseña ni se altera Carlos–Luis. Inventario acumulado: 17 candidatos (16 modificados y un nuevo); los 12 de P01.D.1 se conservan, y P01.D.2 agrega cambios en TrainerScreens, TrainerPreviews, AthleteCoachingPreviews, CoachingTest y CoachingScreenInstrumentedTest.\n\n## Cierre funcional local P01 · P01.D.3\n\nEl usuario confirma que todas las comprobaciones manuales posteriores a P01.D.2 funcionan correctamente; se registra como evidencia manual reportada, separada de las 40 pruebas unitarias y 27 instrumentadas automatizadas. P01 queda aprobado funcionalmente en el entorno local, pero todavía no integrado en develop. Persisten fidelidad visual integral, auditoría completa de accesibilidad, HTTPS en AWS y refinamiento opcional de invitaciones; la cobertura de rúbrica no se declara total.

## P02.A · Backend de rutinas diarias · 28-11-2026

P01 integrado por PR #5, merge `50bf766b7af4012177c827daefedd2494688242e`; sus comprobaciones manuales finales fueron confirmadas por el usuario. P02.A implementado localmente, sin commit ni push. Android, Room, FCM y aceptación conjunta P02 siguen pendientes.

Validación PostgreSQL aislada: suite completa **125 PASS, 0 FAIL, 1 SKIP**; **35 casos nuevos** de rutinas. La omisión preexistente evita downgrade global de una base test poblada; el upgrade/downgrade de P02 sí se verificó en esquema transaccional aislado de fittrack_test. Alembic current/heads/check: c602routines01 y sin diferencias. Prueba HTTP TCP real adicional **1 PASS**, independiente de la suite: Uvicorn con fixtures en fittrack_test verificó creación 201, detalle/cumplimiento 200, ausencia de JWT 401 y rol incorrecto 403; health/OpenAPI 200. No se contabilizan reejecuciones como casos nuevos.

Desarrollo: pg_dump custom validado mediante lectura completa con pg_restore, SHA-256 y ACL privada; respaldo fuera del repositorio en FitTrack-references/private-backups. Migración b601coaching01 → c602routines01 aplicada tras aprobar pruebas. Comparación de contenido anterior/posterior preservó exactamente 8 usuarios, 10 invitaciones, 3 solicitudes y 1 vínculo. Alembic check satisfactorio. FastAPI actualizado conserva 127.0.0.1:8000. No se modificó Android ni se ejecutaron sus pruebas.

La cobertura visual y accesibilidad integral permanecen parciales; HTTPS AWS y futuras integraciones no se acreditan por estas pruebas.
C02/C03/C04/C05/C09 reciben evidencia backend de rutinas, autorización, transacciones y pruebas reales. No se declaran LOGRADO global ni P02 completo; Android, Room, FCM y HTTPS pendientes.

## P02.B · Implementación local en validación · 28-11-2026

Feature Android routines con dominio, API/DTO, mappers, RepositoryImpl, casos de uso y Hilt reutilizando Retrofit y sesión. E13–E17 y E26 preparados; cumplimiento no expuesto a TRAINER. Listado con filtros, detalle, formulario de ejercicios y eliminación con confirmación. Acceso desde detalle del atleta; autorización de edición compara relationship_id exacto con E10 y usa revisión original. Sin Room, FCM ni cambios backend.

Estado parcial: faltan completar cobertura de ViewModel/sesión, reconciliación por comparación de contenido ante escritura ambigua, refresco al retornar entre destinos y revisión visual integral. No se declara P02.B completo. Referencias PNG 07, 09 y 10 inspeccionadas; preview sin atletas intentada, bloqueada por Resources.NotFoundException de Material 3. Nuevas pruebas focalizadas de validación, fecha, JSON de propiedad, DELETE 204, complete sin cuerpo y formulario sin atletas. Gradle assembleDebug, testDebugUnitTest, lintDebug y connectedDebugAndroidTest terminaron con código 0. XML unitarios: 45 PASS, 0 FAIL, 0 SKIP (cinco casos nuevos); lint: 0 errores y 22 advertencias. La nueva prueba Compose verifica ausencia de atletas y Guardar deshabilitado; no se atribuye E2E real a fakes ni MockWebServer. Health y OpenAPI reales responden 200; CRUD real autenticado pendiente de sesión/vínculo QA autorizado. P02.C, Room, FCM y aceptación conjunta permanecen pendientes. Refinamiento de invitaciones conservado para etapa posterior.

## P02.B.1 · Estabilización de rutinas · 28-11-2026

Se conserva operación inmutable (tipo, campos/ejercicios, atleta/fecha y rutina/revisión original). POST ambiguo consulta por atleta/fecha y compara contenido normalizado; PUT compara contenido y revisión posterior; DELETE consulta detalle y lista, diferenciando ausencia de posible revocación. Timeout, I/O, respuesta inválida y 5xx bloquean nuevas escrituras hasta consulta y revisión explícita del estado observado. Actualizar conserva la operación; nunca repite POST/PUT/DELETE ni atribuye causalidad al resultado observado.

Éxito confirmado emite navegación al detalle actualizado o listado tras eliminar. Recarga fallida se informa separadamente. Borrador y revisión original permanecen ante error; descartar y recargar exige confirmación. El filtro de atleta se separa del formulario. Lifecycle agrupa consultas en curso; detalle identifica recurso; membresía tiene carga/error propios. ViewModel revalida vínculo exacto y estado antes de escribir; cambio de sesión cancela y limpia datos. Regresiones nuevas con fakes controlables para estas condiciones. Tarjetas de ejercicios y selector de atletas adaptados a PNG 07, 09, 10 y variante final 07–10 inspeccionados; preview aún bloqueada por clases antiguas del renderizador. Validación visual integral y CRUD real autenticado requieren aceptación manual.

El usuario aprobó v6.1; su formalización corresponde a R3.0 después de P02.B.2. Esta implementación conserva contrato v6.0; no implementa selección directa, cupos nuevos ni opiniones. Simplificación segura de invitaciones sigue pendiente. Validación final Gradle código 0: assembleDebug, testDebugUnitTest, lintDebug y connectedDebugAndroidTest. XML: 54 unitarias PASS (nueve nuevas), 28 instrumentadas PASS, cero fallos u omisiones; lint 0 errores y 22 advertencias. APK final instalado después de instrumentadas, con permiso debug de red local. Health/OpenAPI reales 200; no hay CRUD autenticado acreditado. La aceptación manual debe consultar, crear una rutina QA, revisar detalle, editar, verificar, eliminar solo esa rutina y comprobar ausencia y retorno entre pantallas. El renderizador sigue bloqueado por NoSuchMethodError; captura del runner no acredita fidelidad visual de la aplicación; no se acredita P02 completo, P02.C, Room ni FCM.

## P02.B.2 · Cierre funcional local · 28-11-2026

El usuario confirma que realizó las 12 pruebas manuales solicitadas y que todas fueron satisfactorias: listado, creación, navegación al guardar, detalle y ejercicios, edición persistida, rechazo de fecha duplicada, acceso desde detalle del atleta, retorno/carga y eliminación confirmada. Se registra como evidencia manual aportada por el usuario, distinta de las 54 pruebas unitarias y 28 instrumentadas automatizadas. P02.B queda aprobado funcionalmente en entorno local. La fidelidad visual integral sigue pendiente; las previews permanecen limitadas por NoSuchMethodError del renderizador. No se declara P02 completo ni cumplimiento total de la rúbrica.

## Plan v6.1 · refinamiento de dificultad

El usuario aprobó sustituir el nivel libre de rutina por Principiante, Intermedio o Avanzado. No se implementa en este bloque. R3.0 formalizará el requerimiento; R3.1 validará backend y persistencia tras revisar compatibilidad con registros históricos y sus datos existentes, sin conversiones arbitrarias; R3.3 añadirá selector Material 3 y conservará la opción actual al editar. También permanecen planificados asignación directa por cupos, opiniones y calificaciones Must, cambio transaccional de entrenador, alineación visual y simplificación segura de invitaciones. La aprobación del alcance no implica implementación; los contratos actuales no cambian aquí.

## P05.B.9

Se actualiza la navegación del atleta y la presentación de cargas. Hoy cambia automáticamente de fecha en Mérida y conserva historial y rachas. La meta de sueño visible pasa a 8 horas con el mismo registro manual y meta de tres de cuatro. El restablecimiento manual deja de mostrarse. La validación física de P05.B.8 fue reportada por el usuario.

## P05.B

Para C08, la validación automatizada cubre los eventos de atleta y entrenador. E26 usa una confirmación de creación posterior al commit. La percepción física del pulso y la biometría siguen pendientes.

C08 cuenta con pasos y una segunda integracion de hardware para vibracion. La comprobacion fisica de vibracion y la biometria quedan pendientes.

## P06.A · Contáctame

C03, C04, C05 y C09 incorporan la evidencia del endpoint E19 con autorización para ambos roles, persistencia transaccional y validación focalizada. RF-47 está implementado en el backend. La interfaz de HU06 y HU07/RF-48 están implementados. El flujo aporta trazabilidad a C02 y C06. P06.C mantiene pendientes la comprobación física, E2E y la entrega real de correo. Se conserva la aceptación docente de los tres tipos de hardware y el estado de C08.

## P05.C.2 · Persistencia de sesión activa

P05.C.2 mantiene la trazabilidad de C03 con los estados ACTIVE, REMEMBERED y SIGNED_OUT, y de C08 con biometría fuerte por operación, sensor continuo de pasos y vibración. La restauración de ACTIVE usa el almacenamiento cifrado convencional. Para recuperar REMEMBERED se exige la operación biométrica y la validación de la sesión vigente. El usuario confirmó que la última versión funciona correctamente en su celular. Las pruebas instrumentadas y E2E siguen pendientes de ejecución. El usuario confirmó el 01-12-2026 que el docente aceptó la biometría como tercer tipo de hardware. El cierre de C08 sigue pendiente de las comprobaciones técnicas y evidencias restantes.

## P06 · Validación reportada

El usuario confirmó el 01-12-2026 que las últimas pruebas físicas fueron satisfactorias. La consulta de solo lectura confirmó dos mensajes de Contactame en PostgreSQL. La evidencia automatizada registrada incluye 102 pruebas backend aprobadas y una omitida, 129 pruebas Android aprobadas en P06.R.1 y las suites focalizadas de contacto y pasos posteriores. Las pruebas instrumentadas recientes se compilaron y permanecen pendientes de ejecución. FCM y despliegue siguen pendientes.
