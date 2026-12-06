# Cobertura académica FitTrack · v6.1

## P09.H · Evidencia y límites de la entrega

La [validación final](p09-final-validation.md) reúne evidencia de P01–P03 y PN04, las rutas de los tres roles, las pruebas PostgreSQL y Android, y el estado de C01–C09. El registro administrativo por E36 y la activación E42–E44 cuentan con trazabilidad. La interpretación docente de Register, la URL pública, las pruebas físicas y la publicación de las contribuciones permanecen como comprobaciones separadas.

## P09.G · Evidencia del corte

AUTH-01 valida credenciales y conserva el Login de los tres roles. El registro entregable corresponde a E36, alta administrativa seguida de activación web. Se mantiene Contáctame. Las suites históricas se cuentan solo cuando se ejecutan en esta etapa. [Plan y evidencia](development-plan.md)

## P09.F · Aplicación Android ADMIN

El módulo administrativo incorpora Compose y Material 3, ViewModel con StateFlow, casos de uso, repositorio, Retrofit y DTOs serializables, e inyección Hilt. Reutiliza la restauración de sesión y el manejo de 401 del núcleo. El filtro y la paginación se evalúan en el servidor y la información administrativa no se guarda en Room. [Mapa de arquitectura y pruebas](architecture.md)

## P09.E · Evidencia de diseño

La [especificación P09.E](design/p09-admin-ui-spec.md) contrasta los mockups administrativos con los DTO reales y documenta la inspección local del flujo web. Las referencias actualizadas de AUTH-01, ADMIN-04 a ADMIN-08 y EMAIL-01 siguen pendientes. La evidencia corresponde a diseño y web local. La implementación y las pruebas de Android ADMIN son posteriores.

## P09.D · Evidencia de activación web y correo

- 22 casos únicos de P09.D aprobados. El pase completo registró 21; el pase focalizado posterior probó el error HTML de indisponibilidad y repitió dos controles relacionados. Los 19 casos fuera de esa segunda selección ya estaban aprobados.
- 91 regresiones de autenticación y P09.C aprobadas. Cero fallos u omisiones. Alembic current y heads reconocieron p09b01_admin y check no detectó cambios de esquema.
- HTTP real por loopback para ATHLETE y TRAINER con SMTP local: alta pendiente, Login rechazado, captura de HTML y texto plano, activación, confirmación, Login posterior, identidad y folio conservados, permisos correctos y enlace usado rechazado.
- SMTP TLS implícito local: certificado sintético no confiable rechazado y CA de prueba confiada explícitamente aceptada. Los casos SMTP separados verificaron rechazo y resultado incierto y ausencia de reenvío en un replay.
- Chromium midió el formulario con los estilos del proyecto a 320 y 1440 px y verificó ancho, ausencia de desbordamiento horizontal y tamaño del botón. La comprobación de layout usó una plantilla sin token. Las imágenes nuevas de referencia siguen pendientes de revisión en P09.E.
- PostgreSQL 18 aislado en 127.0.0.1:55419, con SCRAM y usuarios sintéticos. Los servidores temporales se detuvieron. No hay evidencia de HTTPS público ni entrega externa. Se conservan los pendientes académicos previos. [Contrato](api-contract.md) · [Plan](development-plan.md)

## P09.C · Validación de backend aislado

- **PostgreSQL:** clúster sintético PostgreSQL 18 en 127.0.0.1:55419. Se cotejó data_directory durante el arranque controlado. Las pruebas operaron mediante SCRAM, rol fittrack_p09_runner sin privilegios administrativos y bases exclusivas. Los servidores HTTP de prueba y el clúster se detuvieron al finalizar.
- **Pruebas nuevas:** 17 casos únicos aprobados, 13 en el pase inicial satisfactorio y cuatro controles adicionales. Incluyen E35–E41, JWT versionado, revocación, roles, Contáctame, CLI, concurrencia, cupos, reserva antigua, idempotencia, fallo de correo, rollback y HTTP real por loopback con transporte falso.
- **Regresiones:** 263 casos únicos aprobados, 254 en el pase amplio y los nueve restantes tras ajustar fixtures de rol, aislamiento CLI y límites históricos de downgrade. Incluye las 77 pruebas fuera de la selección de P09.B. La comprobación de regresión se hizo en esquemas dedicados; 148 casos quedaron fuera de la selección puntual de revalidación y 13 quedaron fuera de los cuatro controles adicionales. Estas selecciones no se suman como pruebas nuevas. Sin fallos ni omisiones pendientes en las selecciones ejecutadas.
- **Migración previa:** 10 casos P09.B aprobados, incluido respaldo/restauración sintética. Alembic current y heads en p09b01_admin; check sin operaciones nuevas. OpenAPI expone siete operaciones administrativas JSON. La prueba TCP arrancó Uvicorn solo en loopback, validó OpenAPI y registró una cuenta sintética con el fake.
- **Límites:** C03/C04/C09 reciben evidencia de backend. El modo aislado no acredita correo real, activación web, Android, HTTPS público o validación integral. Se mantienen pendientes C05, C07, C08 y la aceptación docente en los términos ya documentados.

[Contrato](api-contract.md) · [Arquitectura y CLI](architecture.md)

## P09.B · Evidencia técnica aislada

- **Entorno:** Python 3.13.14, PostgreSQL 18 en clúster local separado, Alembic 1.20.1, SQLAlchemy 2.0.58 y psycopg 3.3.9. El rol de pruebas fue propietario de las bases aisladas, sin superusuario ni privilegios globales de creación, roles, replicación o bypass RLS.
- **Migración:** se ejecutaron upgrade a h608push01, upgrade a p09b01_admin, current, heads y check. Alembic no detectó operaciones pendientes. El roundtrip a h608push01 con esquema vacío y la reaplicación aprobaron. Downgrade con datos bloqueado.
- **Preservación:** se verificaron huellas de filas históricas, claves foráneas validadas, estados y folios esperados y equivalencia de membresía por usuario. Se restauró con pg_restore el pg_dump de h608push01 y se repitió la migración en la copia restaurada. Los datos eran sintéticos.
- **Pruebas:** 10 casos P09.B y 16 regresiones focalizadas aprobadas. En la selección de regresión quedaron fuera 77 casos. Se adaptaron dos fixtures: identidad de fuente servidor sin editar el rol persistido y reducción de cupo reproducible con dos reservas. Las reejecuciones no se contabilizan como casos nuevos.
- **Alcance:** C04 y C09 reciben evidencia aislada de PostgreSQL, migración y pruebas. Continúan pendientes API ADMIN, JWT versionado, web, correo, corte, HTTPS público, evidencia integral y confirmación física C08. [Modelo](data-model.md) · [Rúbrica](rubric-compliance.md)

## P09.A.1 · Trazabilidad documental y evidencia

P09.0 completó la auditoría. P09.A completó la especificación. P09.A.1 formaliza las decisiones aprobadas en la línea P09 y prepara la rama independiente. Estos hitos no acreditan ADMIN, activación web, correo transaccional, migración ni cambio del registro operativo. Se conservan los resultados focalizados y su alcance original. La especificación de PN04 y el mapa académico se consultan en [procesos](business-processes.md) y [rúbrica](rubric-compliance.md).

Pendientes: V03 y validación integral; cierre C07 con evidencia de entrega FCM real y recorrido completo (se conserva la recepción reportada en [P08.D](push-notifications.md)); confirmación física C08 y vibración sin causa confirmada; corrección independiente de C05 por el uso directo de SessionRepository en BiometricViewModel; HTTPS público; evidencia de contribuciones de ambos integrantes y condiciones de redistribución OMS. Confirmar con el docente Register restringido a ADMIN y cotejar las cuatro referencias visuales en P09.E. Selección de proveedor de correo corresponde a P09.D. [Etapas](development-plan.md)

## Registro de revisión V01.F

El usuario confirmó satisfactoriamente la revisión física focalizada V01.F.2.B y aprobó el refinamiento visual. Las comprobaciones automatizadas y físicas son evidencias independientes. Permanecen pendientes V03 de validación integral, D01 de despliegue AWS y HTTPS, F01 de auditoría final y las condiciones de redistribución OMS.

La calculadora integrada y sus referencias locales se describen en [HU24](user-stories.md#hu24--calculadora-corporal) y [growth](../app/src/main/resources/growth/README.md).


## P05.A.5 · Seguimiento automático
P05.A.5 añade una regresión que entrega lecturas con E34 bloqueado mientras la interfaz está en segundo plano. JUnit Android registró 191 pruebas aprobadas. Pasaron 23 pruebas instrumentadas focalizadas y un E2E autenticado con lecturas sintéticas, FastAPI y `fittrack_test` reales, incluidos 7999/8000 pasos, reset y logout. Android confirmó el servicio en primer plano. Lint registró 0 errores, 26 advertencias y 1 indicación. Ambas bases conservaron sus huellas y development volvió a responder 200 en health y OpenAPI, con Alembic `f605habits02` y JWT de 1440 minutos. Las siete capturas externas están en `FitTrack-references/evidence/p05a-automatic/`. La validación física de precisión y continuidad corresponde al teléfono autorizado.

## P05.A · Sensor, E34 y Hoy
Validación consolidada final sobre código definitivo: XML JUnit **190 PASS, 0 fallos, 0 errores, 0 omisiones**; lint **0 errores, 25 advertencias y 1 hint** (tres sugerencias UseKtx nuevas). Ambos APK compilados con API de emulador. Instrumentación focalizada **56 PASS**: StepScreenTest 10, HabitScreenTest 12, autenticación/navegación 1, repositorio offline 11, Compose offline 6, Room 8, rutinas atleta 7 y TCP health/OpenAPI 1. No es regresión instrumentada completa; las reejecuciones no se suman.
E2E separado: StepWorkflowE2ETest + test_p05a_android_e2e.py, AndroidJUnitRunner **OK (1 test)** y pytest **1 PASS** representan el mismo flujo. UI autenticada contra FastAPI/fittrack_test reales; solo el sensor se sustituye en el APK instrumentado mediante reflexión acotada al repositorio Hilt y se restaura al finalizar, sin gancho ni fake en producción. Verifica inicio, primera lectura como referencia, diferencia positiva, detención, E34 acumulado, 7999 pendiente y 8000 confirmado. Cuatro checkpoints PostgreSQL/E24 PASS (7999, 8000, reset, logout): hábitos manuales preservados, 2/4→3/4 y 50%→75%, racha 0→1; exactamente dos PUT de pasos. Reset incrementa generación, elimina registro y descarta observaciones previas; nueva primera lectura no restaura pasos. Logout limpia almacenamiento/listener. Ajustes del harness resolvieron un EntryPoint de test no incluido en el componente de producción y selectores ambiguos; solo se acredita ejecución final.
Regresión reproducida de medianoche: una escritura incierta perdía su recibo/fecha original; ahora descarta pasos antiguos y conserva la clave para consultar E22 de su fecha original antes de resolver el bloqueo. Unitarias cubren acumulador, persistencia, sesión, mutex, respuestas tardías, reset, conflictos y confirmación E34 sin perder borradores.
Emulador API37: SensorManager confirma TYPE_STEP_COUNTER **no disponible**. No se acredita medición física, flujo de permiso del sistema en hardware real ni sensor 24h. Permisos/estados UI y lecturas se validan con fixtures. Se preservan exactamente las huellas de todas las tablas de fittrack_dev y fittrack_test, ambas f605habits02; una instancia development restaurada, health/OpenAPI HTTP200, QA eliminado y sesión cerrada. No se repitió backend completo.
Diez capturas externas en evidence/p05a/validated-final: seis p05a-fixture-* y cuatro p05a-e2e-fake-sensor-* (UI autenticada/API real, sensor sintético). Evidencia parcial C08; aceptación manual pospuesta y V01 pendiente, sin LOGRADO global.


## P04.A · Room y lectura offline
C06/HU17/RF-49–RF-52: Room 2.8.5 real con KSP, esquema local v1 exportado, claves por propietario, FK compuesta con cascada y reemplazo transaccional del snapshot completo. La consulta local vacía sin metadatos no equivale a snapshot vacío autorizado. /users/me y E09 validan cuenta/vínculo, E13 sin filtros reemplaza y E09 vuelve a validar antes de commit; filtros/Hoy derivan subconjuntos. Se conserva timestamp de descarga. Lectura offline exige sesión validada, propietario y generación/vencimiento del token; sin login nuevo offline ni escrituras/cumplimiento local. Limpieza serializada al logout, revocación o cambio de vínculo; DB excluida de backups, sin cifrado Room declarado. Regresiones focalizadas corrigieron autorización por propietario además de generación, preservación del cumplimiento confirmado en caché, ausencia de entrenador sin snapshot y ocultación de la fila tras E14 denegado. La fixture anterior de sesión expirada se hizo explícitamente vigente, conservando el control de expiración.
XML unitario final: 142 PASS/0 FAIL/0 ERROR/0 SKIP (9 nuevas, incluidas carga, filtros, snapshots vacíos/ausentes, doble refresco, logout, respuestas tardías y ocultación tras E14 denegado). Lint 0 errores/22 advertencias/1 hint y ambos APK compilados para URL de emulador. Instrumentación focalizada: 50 PASS/0 FAIL/0 SKIP distintos: Room persistente 8, repositorio con Room real y API controlada 11, Compose offline 6, rutinas atleta 7, rutinas entrenador 4, autenticación 1, hábitos 12 y TCP 1. No es la suite instrumentada completa; no se suman reejecuciones.
E2E separado OfflineWorkflowE2ETest supervisado por test_p04a_android_e2e.py: AndroidJUnitRunner OK (1 test) contra FastAPI y fittrack_test reales. Dos atletas y entrenador creados por invitaciones QA; descarga UI, comprobación SQL Room persistente, lectura de lista/detalle sin backend, reconexión, revocación por atleta autorizado, ocultación y limpieza, logout, segundo atleta sin caché y sin información ajena. Cuatro checkpoints reales PASS. Corte del servidor QA: fallo de transporte real, sin afirmar pérdida de red del dispositivo. Harness conserva keep-alive 5s como development; intentos anteriores con 1s provocaron Offline en segundo login por socket cerrado y no se acreditan. Sin reintentos automáticos de escrituras.
Huellas exactas de todas las tablas de development y test iguales antes/después; ambas f605habits02, una instancia local development y health/OpenAPI200. Se limpian solo UUID QA y archivos privados temporales. Capturas externas evidence/p04a distinguen reales de fixtures; V01/aceptación manual pospuesta. No se repitió suite backend. No acredita LOGRADO global, hardware, FCM ni HTTPS de despliegue.


## P03.B · Evidencia Android · 29-11-2026
Suite unitaria XML final: 133 PASS/0 FAIL/0 SKIP (29 casos nuevos de hábitos incluidos, no sumados otra vez). Retrofit verifica E22–E25/E34, null explícitos, generación, pasos separados, errores/cancelación y respuesta inválida. Fakes controlables verifican borrador/confirmación, 3/4 frente a 4/4, rachas servidor, conflicto, incertidumbre, revisión/rebase explícitos, doble envío, reset, fallo de recarga, fecha y aislamiento/respuestas tardías. E34 no tiene invocación manual. Lint 0 errores/22 advertencias/1 hint; ambos APK compilados con URL de emulador http://10.0.2.2:8000/.

AndroidJUnitRunner final en emulator-5554/API37: 12 nuevos Compose PASS y 13 regresiones afectadas PASS (rutinas atleta, calendario/CRUD, logout y TCP health/OpenAPI200); 25 casos distintos, sin sumar reejecuciones. El E2E opt-in HabitWorkflowE2ETest pasó por separado: OK (1 test), supervisado por test_p03b_android_e2e.py sobre FastAPI y fittrack_test reales. Login atleta QA por invitación autorizada, ausencia confirmada, tres marcas manuales, guardar/confirmar, consulta persistida, reset/confirmar, ausencia y logout desde interfaz. Checkpoint SQL antes del reset acredita tres booleanos, pasos 0, 75%, meta y racha actual/mejor 1; después acredita borrado físico y generación 1, progreso/rachas 0. No contar el supervisor pytest como otro E2E.

Se corrigieron únicamente auxiliares de evidencia: captura de ventana completa para diálogos, espera de animación y zonas seguras de fixtures; la sincronización UI/SQL usa archivo y stat sin operadores de shell. Primeros intentos fallidos no se acreditan ni se acumulan. Capturas finales externas diferenciadas en evidence/p03b/validated-final, comparadas con 03/03.E/03.F/03.G/24; pluralización singular corregida. Error de guardado/conflicto son fixtures, no desconexión real E2E. Datos QA eliminados por UUID; huellas exactas de todas las tablas de dev y test coinciden con el estado previo al E2E. Development restaurado con una instancia 127.0.0.1:8000, ambas bases f605habits02 y Alembic check sin operaciones; health/OpenAPI200. Carlos–Luis y datos de demostración preservados. APK final de emulador instalado y abierto sin sesión QA.

Racha Should implementada en backend y Android; TYPE_STEP_COUNTER, háptica, V01 y aceptación manual pospuesta permanecen pendientes. Operación pendiente conservada al navegar, sin persistencia tras muerte del proceso; sin escrituras offline ni reintentos ciegos. No se acredita fidelidad integral, hardware ni LOGRADO global.

## P03.B · Corrección backend previa · 29-11-2026
Reproducido en PostgreSQL: creación antigua tras DELETE devolvía 201. f605habits02 conserva únicamente generaciones por atleta/fecha y exige precondición de generación además de UUID/revisión. Pruebas focalizadas finales: 52 PASS (11 nuevas regresiones, incluidas creación manual/pasos antigua, generación vigente, aislamiento, rollback, concurrencia y downgrade protegido). Suite completa: 215 PASS/0 FAIL/2 SKIP (protección de downgrade de base poblada y E2E Android opt-in). Ambas bases migradas, Alembic check sin diferencias, respaldo externo custom con lectura completa/SHA-256/ACL y contenido de todas las tablas previas idéntico. Health/OpenAPI200 verificados tras reiniciar FitTrack. La corrección se versiona separadamente antes de Android; no se suman reejecuciones.

## P03.A · Evidencia backend · 29-11-2026
Pruebas nuevas focalizadas: 41 PASS, incluidos dominio, PostgreSQL aislado, concurrencia y TCP real autenticado. Comprueban precondiciones, recreación/ABA, privacidad, medianoche America/Merida, pasos 7999/8000 monotónicos, progreso y rachas, semana de siete fechas cruzando año, rollback y restablecimiento. Migración aislada upgrade/downgrade seguro y Alembic check; downgrade poblado bloqueado. Una fixture inválida de membresía se corrigió sin cambiar restricciones de invitaciones. Regresión final consolidada: 204 PASS/0 FAIL/2 SKIP (downgrade destructivo de base poblada y E2E Android opt-in, ajeno a esta etapa). La expectativa de rutas OpenAPI se amplió tras el único fallo inicial de regresión. No se suman reejecuciones. Ambas bases en f605habits01, Alembic check sin diferencias. Desarrollo migrado después de pruebas y respaldo custom privado; lectura completa pg_restore, SHA-256 y ACL verificados. Comparación exacta preservó las diez tablas anteriores: ocho usuarios, diez invitaciones, tres solicitudes, un vínculo activo Carlos–Luis, tres capacidades, una rutina/dos ejercicios, cero cumplimientos/opiniones/auditorías. daily_habits vacía en desarrollo. Instancia local FitTrack reiniciada exclusivamente en 127.0.0.1:8000; health y OpenAPI200 con E22–E25/E34 disponibles. Sin pruebas Android; UI y sensor no acreditados.

## P02.D · Validación conjunta · 28-11-2026

Regresión backend PostgreSQL completa: 163 PASS/0 FAIL/1 SKIP (downgrade destructivo de base poblada bloqueado); incluye TCP real de selección/cambio y opiniones. Android XML final: 104 PASS/0 FAIL/0 SKIP; lint 0 errores/22 advertencias (más un hint), assembleDebug y assembleDebugAndroidTest satisfactorios para http://10.0.2.2:8000/.

Suite instrumentada completa final en emulator-5554/API37: AndroidJUnitRunner OK (48 tests), con 47 PASS/0 FAIL y una omisión opt-in (-4) del E2E que requiere el entorno QA exclusivo. Ese mismo caso pasó por separado contra PostgreSQL real; quedan 48 casos Android distintos aprobados entre ambas ejecuciones, sin sumar reejecuciones. TCP del emulador confirma health/OpenAPI200 y E32.

E2E autenticado separado: AndroidJUnitRunner OK (1 test), supervisado por pytest test_p02d_android_e2e.py (1 PASS/0 FAIL/0 SKIP). Recorre 18 pasos reales: login de ambos roles, catálogo, elección directa, Mis atletas, creación de rutina de hoy con dos ejercicios, Hoy/listado/detalle, cumplimiento, publicación de opinión y consultas finales del entrenador. Persistencia SQL verificada: rutina Intermedio/45 minutos, dos ejercicios, cumplimiento y una opinión. TCP secundario acredita aislamiento/JWT/roles, nombre/username/@, capacidad, idempotencia, restricciones de rutina completada/futura/duplicada, edición de opinión con mismo UUID, promedio/count, cambio fallido por cupo conservando vínculo, cambio satisfactorio, cancelación futura, historial y revocación. Los restantes escenarios de concurrencia/fecha pasada/errores y reintento se cubren con las regresiones existentes; no se presentan como pasos UI E2E adicionales.

El caso E2E es opt-in mediante FITTRACK_ANDROID_QA=1: requiere puerto 8000 reservado, emulador y ejecución serial sobre fittrack_test. El invocador detiene únicamente Uvicorn identificado y restaura development en finally. Invitaciones autorizadas, contraseñas aleatorias temporales, sin datos QA en development; limpieza exclusiva de UUID propios. Ambas bases e604reviews01; al finalizar, test conserva sus dos usuarios preexistentes y cero relaciones/rutinas/opiniones QA, development conserva sus conteos y Carlos–Luis activo. Health/OpenAPI200 restaurados. Las capturas reales están fuera del repositorio en evidence/p02d.

Correcciones demostradas: host Hilt MainActivity y claves propias de fixtures en logoutRemovesPrivateGraph, conservando aserciones; retorno Atletas → Rutinas con popBackStack y pestaña actual sin navegación duplicada, para que collectAsStateWithLifecycle observe el guardado. El E2E reproduce ese retorno y confirma que permite guardar/navegar. Se ajustaron selectores del test a acciones clicables y el nombre persistente duration_min (DTO duration_minutes). No se cambió el negocio, backend de producción ni MainActivity. No sumar reejecuciones ni contar el supervisor pytest como otra ejecución UI. Aceptación manual pospuesta y fidelidad integral pendiente V01.

## P02.C.1 · Estabilización · 28-11-2026

Regresiones adicionales con respuestas tardías no cooperativas verifican E26/E14 del vínculo anterior, revalidación revocada/fallida, cierre explícito y nueva rutina autorizada, lecturas anteriores al cumplimiento, cancelación de detalle y conservación de operaciones/filtros. Cuenta, rutina, atleta, entrenador y vínculo se verifican antes de aplicar resultados. Una confirmación de E26 permanece separada de acceso/relectura. Ante E14 revocado se retiran datos; solo E09 satisfactorio permite estado observado y reconocimiento, sin atribuir éxito ni fracaso del envío. Validación final P02.C.1: XML 104 unitarias PASS/0 FAIL/0 SKIP (ocho regresiones adicionales frente a 96); AndroidJUnitRunner OK (12 tests), siete Compose de atleta (incluido Atrás real), cuatro regresiones de rutinas y TCP real health/OpenAPI200/E32 desde emulator-5554/API37. Lint 0 errores/22 advertencias y ambos APK compilados con URL http://10.0.2.2:8000/. Primer intento del runner terminó Process crashed sin ejecutar casos; ejecución final tras detener procesos satisfactoria, sin sumar reejecuciones. Sin pruebas backend repetidas. Integración autenticada QA y fidelidad integral no acreditadas.

## P02.C · Evidencia del atleta · 28-11-2026

Implementadas vistas 03/05/06 para consulta autorizada y cumplimiento. Se reutilizan E09/E13/E14/E26 y el interceptor existente; lista ATHLETE sin athlete_id, E26 sin cuerpo. Fakes verifican estado, fecha civil, ausencia confirmada, errores, aislamiento y reconciliación. XML final unitario: 96 PASS/0 FAIL/0 SKIP (16 casos adicionales frente a 80). AndroidJUnitRunner final: OK (11 tests), seis nuevos Compose y cuatro regresiones de calendario/CRUD, más TCP real health/OpenAPI200/E32 usando BuildConfig http://10.0.2.2:8000/ y permiso debug API37. Lint 0 errores/22 advertencias; assembleDebug y assembleDebugAndroidTest satisfactorios. Una fixture con vínculo heredado oculto y selectores de fecha/idioma se corrigieron tras fallos iniciales; dos arranques del runner devolvieron Process crashed y no se acreditan. Sin sumar reejecuciones. Capturas de fixtures regeneradas con Surface del tema; no son integración autenticada. No se repitieron suites backend. APK final del emulador reinstalado con -r y abierto: arranque frío Status ok, proceso activo y sin salida AndroidRuntime:E para su PID. No se usaron credenciales ni datos de demostración; esta comprobación no acredita integración autenticada. No se promete persistencia de operaciones pendientes tras muerte del proceso. Aceptación manual pospuesta; integración autenticada QA corresponde a P02.D.

## R3.3.5 · Cierre de R3.3 y metodología aprobada · 28-11-2026

Validación automatizada de R3.3 completada; la evidencia está en la sección R3.3.4.1. La aceptación manual de las últimas correcciones queda pospuesta por decisión del usuario y no se considera aprobada. La metodología futura y el estado pendiente de fidelidad visual se registran en el [plan de desarrollo](development-plan.md). No se declara cumplimiento global.


## R3.3.4.1 · Validación USB completada

Indicador de Rutinas elevado fuera de Content; indicadores coaching acotados al recurso correspondiente. Filtros de fecha/atleta se aplican localmente sobre la lista autorizada completa de E13, sin filtrado remoto; su estado local se conserva durante recarga. La aceptación manual del flujo completo con filtros permanece pendiente.

Samsung SM-S711B/API36 autorizado: compilación consolidada USB satisfactoria, 80 unitarias PASS/0 FAIL/0 SKIP y lint 0 errores/22 advertencias. AndroidJUnitRunner confirmó OK (27 tests) en las tres clases afectadas: calendario selecciona 29-11-2026 desde 28-11, confirma/limpia/cancela; conversión UTC civil; gesto genera una lectura; username copiado y UUID oculto; recuperación/reconciliación conservadas. Selectores obsoletos de icono y fecha completa se corrigieron tras fallos iniciales; no se suman reejecuciones. Prueba TCP desde teléfono obtuvo HTTP200 en health/OpenAPI y verificó E32, usando BuildConfig y ADB Reverse. Sin concesión de ACCESS_LOCAL_NETWORK en API36. Backend no se volvió a probar.

Ambos APK instalados con -r, sin borrar datos, con fittrack.debugApiBaseUrl=http://127.0.0.1:8000/. Aceptación manual y fidelidad integral pendientes; no acreditar cumplimiento global.

## Evidencia R3.3.3 · 28-11-2026

Regresiones añadidas sobre reconciliación única, navegación consumida una vez, operación retenida al recrear destino/logout, recarga antigua frente a otro perfil y páginas tardías tras refresh en ambos roles. Unitarias XML: **80 PASS, 0 FAIL, 0 SKIP**, cinco casos más que R3.3.2, sin sumar reejecuciones. Lint: **0 errores, 22 advertencias**. assembleDebug satisfactorio. Se mantienen advertencias previas y deprecación ClipboardManager; sin dependencias nuevas.

Una ejecución instrumentada detectó timeout del HTTP real desde Android: el permiso runtime debug API 37 no estaba preparado tras reinstalar el APK. Se añadió concesión explícita y comprobación del permiso declarado antes del caso TCP, sin cambiar seguridad release, red ni backend. Suite instrumentada completa final XML: **37 PASS, 0 FAIL, 0 SKIP**, incluido TCP real de health/OpenAPI desde 10.0.2.2. No confundir finalización de TestRunner con aprobación. Un intento de compilación simultánea sufrió bloqueo Windows de classes.jar; repetición secuencial de unitarias/lint/assembleDebug satisfactoria, sin clean ni dependencias nuevas. Una ejecución filtrada adicional registró fallo de arranque del proceso de instrumentación aunque Gradle devolvió éxito: no se acredita ese resultado. Sus tres casos de captura se repitieron directamente con AndroidJUnitRunner (1 y 2 casos OK) y después con Gradle de forma secuencial: XML final filtrado 3 PASS/0 FAIL/0 SKIP. No se suman estas reejecuciones a los 37. XML de la suite completa preservado externamente en FitTrack-references/evidence/r333/instrumented-final37.xml.

APK final instalado después de las instrumentadas mediante install -r, sin desinstalación ni limpieza manual. Arranque frío satisfactorio en emulator-5554/API 37: pantalla de inicio de sesión y proceso vivo, sin errores AndroidRuntime del proceso. Permiso debug ACCESS_LOCAL_NETWORK concedido; host health/OpenAPI HTTP 200. No hay sesión autorizada disponible: consultas y mutaciones autenticadas reales pendientes del usuario. La revisión visual utiliza capturas Compose con fixtures, separadas de un smoke autenticado real. [Inventario](design/mockup-inventory.md) identifica referencias y limitaciones. E32 ofrece total y ratings individuales, sin promedio global. Aceptación manual y publicación/edición real de opiniones junto a P02.C pendientes; no se acredita fidelidad integral ni P01 v6.1 completo. Sin pruebas backend repetidas.

## Evidencia R3.3.2 · 28-11-2026

Gradle :app:testDebugUnitTest y :app:compileDebugAndroidTestKotlin satisfactorios. XML consolidado: **75 PASS, 0 FAIL, 0 SKIP**; no sumar reejecuciones a este conteo. Se conservan regresiones de autenticación, Retrofit v6.1 y CRUD rutinas. Pruebas de solicitudes incompatibles se sustituyeron por selección/cambio y ausencia de rutas retiradas.

Fakes controlables verifican elección/cambio/finalización, vínculo esperado obsoleto, cupo agotado conservando anterior, doble envío, incertidumbre persistente, reconciliación fallida/observada con revisión explícita, éxito con recarga fallida, logout durante mutación, generaciones de cuenta/perfil/búsqueda, debounce/filtros, elegibilidad y borrador, publicación/edición, rating inicial cero, comentarios de 500/501 puntos de código (incluidos emoji), errores independientes, paginación remota sin duplicados y reintento sin avanzar offset. CANCELLED no permite editar/eliminar en ViewModel.

Compose actualizado y compilado: estados inicial/carga/error/ausencia, confirmaciones, entrenador lleno, opinión sin rating inicial, capacidad cero, identidad/copia completa, lectura de opiniones, prohibición de finalización TRAINER, barra Rutinas/Atletas/Opiniones y selector precargado al editar. **No se ejecutaron instrumentadas** ni lint completo en este bloque; no hay evidencia nueva del emulador, HTTP Android o aceptación manual. Las advertencias de ClipboardManager deprecado permanecen; no se cambió autenticación.

Referencias reales inspeccionadas y adaptaciones en [inventario](design/mockup-inventory.md). Sin render de previews ni acreditación de fidelidad integral. Backend/DB/datos de demostración intactos; no se repitió suite backend.

## Evidencia R3.2 · 28-11-2026

Suite consolidada: **163 PASS, 0 FAIL, 1 SKIP**; 25 casos adicionales frente a 138 previos, sin sumar reejecuciones. Primera consolidada detectó expectativa OpenAPI antigua; corregida. SKIP previo protege base test poblada. PostgreSQL real verifica entradas estrictas, normalización, límites, elegibilidad, persistencia histórica/no-op, unicidad SQL/concurrente, agregados sin N+1, paginación coherente, carreras frente a cambio/finalización/desactivación/cumplimiento y frontera segura de migración.

TCP real Uvicorn/fittrack_test verifica rutina201, no elegible403, cumplimiento200, eligible true, publicación/edición200 mismo UUID, agregados reales, E32, inválido422, rol403 y fin conserva opinión/bloquea edición. Fixtures privadas eliminadas; no Carlos–Luis. No prueba Android/manual/visual nueva.

Migración e604reviews01/check aprobados en ambas bases, respaldo privado y contenido de nueve tablas preservado. Cobertura no acredita fidelidad visual, accesibilidad integral, HTTPS ni rúbrica global. Regresiones adicionales verifican JWT expirado, membresía sin autorización, experiencia de otro atleta/entrenador, conservación ante desactivación, rutina cancelada no elegible y rollback ante fallo de persistencia. Una fixture de membresía inicialmente violó el CHECK terminal de invitaciones; se corrigió para retirar únicamente la autorización de la fixture sin modificar reglas de invitaciones. Ejecución consolidada final aprobada.

## Evidencia focalizada R3.1.1 · 28-11-2026

13 casos nuevos PASS: cinco combinaciones SQL de cancelación, UTC/borrado independiente, MISSED real preservado, rollback de cambio conservando rutina y vínculo, consulta única/perfil no disponible, cupos durante cambio concurrente, dos resultados CLI tras commit y migración correctiva reversible. Suite consolidada final XML: 138 PASS, 0 FAIL, 1 SKIP; incluye TCP previo, no sumar ejecuciones focalizadas. Primera ejecución consolidada encontró expectativa antigua de revisión tras downgrade parcial; corregida, ejecución final aprobada. SKIP preexistente evita downgrade destructivo de base poblada. Sin nueva evidencia Android/manual/visual.

fittrack_test y fittrack_dev en d603direct02 y Alembic check sin diferencias. Auditoría cancelaciones sin incompatibles, respaldo privado completo y contenido de nueve tablas conservado; vínculo Carlos–Luis intacto.

## Evidencia R3.1 · 28-11-2026

Suite revisada v6.1: solicitudes sustituidas por retiro y asignación directa; los conteos no se suman al baseline v6.0. Ejecución completa inicial final 115 PASS/0 FAIL/1 SKIP tras adaptar expectativa de downgrade; 9 regresiones adicionales de carreras/cancelación/niveles PASS y 1 prueba TCP real PASS. Suite consolidada final: 125 PASS, 0 FAIL, 1 SKIP (incluye el caso TCP); conteos de XML JUnit. No sumar ejecuciones focalizadas ni interpretar como 125 casos nuevos. La omisión preexistente evita downgrade destructivo de base test poblada. No Gradle ni nueva evidencia manual/visual.

TCP real Uvicorn con fixtures invitados en fittrack_test: catálogo/capacidad 200, asignación 201, cambio 200, cupo agotado 409, retiro 410 y nivel inválido 422. No TestClient para ese transporte. Desarrollo health/OpenAPI 200 tras reinicio de única instancia propia; contenido previo preservado. Opiniones/valoraciones reales y APK compatible pendientes R3.2/R3.3.

## Cobertura vigente R3.0 · v6.1 · 28-11-2026

Formalización documental, sin implementación adicional ni nuevas pruebas. Auth integrado PR4; P01 v6.0 PR5/50bf766; backend P02.A 98cd0d0, Android entrenador P02.B 53b39f5 versionados localmente. Evidencia previa: backend 125 PASS/0 FAIL/1 SKIP y HTTP TCP adicional 1 PASS; Android 54 unitarias y 28 instrumentadas PASS, lint 0 errores/22 advertencias. Usuario confirma 12 pruebas manuales de rutinas satisfactorias; se conserva como evidencia aportada, no ejecución automatizada de esta etapa.

Objetivo v6.1 aprobado: [decisiones](decisions.md), [requisitos](requirements.md), [historias](user-stories.md), [procesos](business-processes.md). Cupos individuales, selección/cambio, opiniones Must, cancelación y niveles siguen PLANNED R3.1–R3.3; contrato v6.0 aún operativo. P02.C y P03, Room, hardware, Contactame/Intent, FCM real, AWS/HTTPS y URL pública siguen pendientes según [plan único](development-plan.md).

Trazabilidad documental consolidada: 64 RF vigentes/10 RNF/43 HU; historias sustituidas no cuentan. No implica tres procesos completos ni LOGRADO global. En R3.0 seguían abiertas la fidelidad visual, la accesibilidad integral y la aceptación docente de biometría. El usuario confirmó esta última el 01-12-2026. Las comprobaciones técnicas de C08 siguen pendientes. No se inspeccionan PDFs docentes ni se atribuyen nuevas instrucciones al docente en R3.0.

## P06.A · Contáctame

E19 aporta evidencia para C03 (autenticación y roles), C04 (REST y PostgreSQL), C05 (separación de capas) y C09 (pruebas). HU06/RF-47 tiene soporte de backend. P06.B implementa la pantalla de HU06 y el Intent independiente de HU07/RF-48. P06.C queda para validación física y E2E.

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

**Evidencia existente de etapa 01:** MainActivity delega la UI a FitTrackApp (SRP); la revisión previa reportó compilación Android, una prueba unitaria, lint, dos pruebas backend de health, pip check y compileall satisfactorios. Esa evidencia no demuestra funcionalidades futuras ni cumplimiento de rúbrica. Registrar archivos, pruebas y resultados reales conforme se ejecuten las etapas.

| Fuente | Aplicación prevista | Etapa y evidencia pendiente |
|---|---|---|
| Evaluación I | Calculadora local: Compose, ViewModel, StateFlow, funciones puras y campos numéricos | HU24; fórmulas y UI |
| Evaluación II | Propuesta P03: hábitos remotos, DataStore auxiliar, Flow, pasos por sesiones y recordatorios Should | 11.A/B, 16, 19; fecha, aislamiento, sensor y trabajos |
| Evaluación III | API REST, JWT, PostgreSQL, Hilt/Retrofit, vínculos, CRUD y notificaciones remotas | 03–10, 13, 17–18, 20–22; backend, red, UI, seguridad y E2E |
| Android Basics 1 | Kotlin, recursos, estructura Android, Compose y SRP de MainActivity | 01; evidencia local previa de compilación y código |
| Android Basics 2 | Estado, formularios, validaciones y pruebas de lógica | 04, 10, 12; pruebas pendientes |
| Android Basics 3 | Colecciones, LazyColumn, Material y accesibilidad | 02: tema, componentes, tipografía y previews implementados; listas y pantallas completas pendientes en 06–12 |
| Android Basics 4 | ViewModel, Lifecycle, StateFlow, navegación tipada y UDF | 04–12, 18; pruebas de navegación/estado pendientes |
| Android Basics 5 | Corrutinas, Retrofit, JSON, repositorios, errores y Hilt | 04–10, 17–18; MockWebServer e integración pendientes |
| Android Basics 6 | Preferences DataStore, Room para rutinas offline e integridad PostgreSQL remota | 03–04, 09.B, 11, 16, 19; aislamiento y sincronización pendientes |
| Android Basics 7 | WorkManager para recordatorios configurables de hábitos | 19; programación, fecha y cancelación pendientes |
| Android Basics 8 | Interoperabilidad Views/Compose | No requerida para la UI declarativa; revisar compatibilidad de BiometricPrompt en 15 |

| Tema transversal | Etapa | Evidencia pendiente |
|---|---|---|
| Responsabilidad única de MainActivity | 01 | Inspección de MainActivity y FitTrackApp; compilación previa reportada |
| Actuador háptico | 14 | Vibración real, compatibilidad y cancelación |
| Respuesta única biométrica | 15 | Éxito, errores, cancelación y sesión protegida |
| Flujo continuo de pasos | 16 | callbackFlow, sesión activa, permisos y alternativa manual |
| Backend push | P08.A | [Registro JWT y eventos tras commit](push-notifications.md). Proveedor simulado en pruebas. Entrega real y C07 pendientes. |
| FCM Android | P08.C | Permisos, canales, recepción y navegación protegida. Recordatorio con WorkManager. Validación física en P08.D. |
| WorkManager | 19 | Trabajo único por usuario y cancelación |
| Seguridad e integración | 20 | Autorización, concurrencia y pruebas locales |
| AWS | 21 | EC2 única, PostgreSQL, HTTPS, presupuesto y respaldo |
| Aceptación final | 22 | E2E, dispositivos, criterios oficiales y evidencias |

La fase 02.2 aporta evidencia local previa de Compose, Material 3, state hoisting, tema oscuro, tipografía, previews y accesibilidad: 3 pruebas unitarias y 11 instrumentadas aprobadas en Pixel 10 Pro XL AVD, render de previews y arranque real verificado antes de los ajustes 02.3. En la revisión 02.3 aprobaron compilación, 3 pruebas unitarias, lint y 11 pruebas instrumentadas actuales en Pixel 10 Pro XL AVD; el arranque tras los ajustes se verificó visualmente. La prueba de contraseña ahora comprueba el texto enmascarado en `EditableText` y los botones deshabilitados reciben una pulsación táctil de prueba. Esta evidencia cubre el sistema de diseño; no demuestra pantallas funcionales ni cumplimiento completo de la rúbrica. La rúbrica oficial de Unidad 4 exige Room con SQLite y consulta offline de un recurso. PostgreSQL sigue siendo la base relacional remota y DataStore conserva sesión y preferencias; la implementación de Room queda planificada y aprobada, pendiente de implementación. No declarar cobertura académica completa sin criterios oficiales del docente y pruebas ejecutadas.

**Etapa 03, evidencia actual:** FastAPI modular, SQLAlchemy 2, Alembic, Argon2id, JWT y Pydantic validados con PostgreSQL 18.6 local. La primera suite sobre `fittrack_test` vacía aprobó 48 pruebas sin omisiones, incluidas migración upgrade/downgrade/upgrade, unicidad concurrente y ambos roles. La repetición tras corregir Alembic y las pruebas de seguridad aprobó 47 con 1 omisión deliberada del segundo downgrade sobre una base ya migrada; no hubo fallos ni advertencia Starlette/httpx. `pip check`, `compileall`, `alembic check` y HTTP local de registro, login y `users/me` satisfactorios. La regresión Android anterior de etapa 03.1 aprobó assembleDebug, 3 pruebas unitarias y lint (0 errores, 12 advertencias); no se modificó Android en esta revisión. La etapa 02 quedó integrada en `develop` mediante PR #1 y merge commit `581bc52523dace75d55b7cedee4c13c05064ef16`. La integración Android de autenticación sigue pendiente para etapa 04. La evidencia técnica redactada está en el directorio local hermano `FitTrack-references/evidence/stage-03/validation.txt`, fuera del repositorio.

## Cobertura oficial propuesta v5.1

La fuente vigente para los nueve criterios es [trazabilidad de rúbrica](rubric-compliance.md), contrastada con `Proyecto_Unidad4_App_MVP.pdf` y `Rubrica_Proyecto_Unidad4.pdf`. Las exclusiones históricas de Room quedan sustituidas: Room con consulta offline es obligatorio. Contactame, tres procesos completos, FCM, tres hardware y pruebas Android específicas siguen pendientes. El backend de etapa 03 fue integrado con PR #2; sus pruebas locales no equivalen a CI ni demuestran cumplimiento integral de la aplicación. La diferencia entre 40 puntos de portada y pesos analíticos de 100 se documenta sin inventar conversión.

## Evidencia local 04.1 · 27-11-2026

Se implementó la parte Android de HU01–HU05/RF-01–RF-05: registro/login contra contrato real, capas domain/data/presentation con Hilt, DTO/mappers, errores tipados, sesión cifrada y navegación por rol. C03/C04/C05/C06/C09 avanzan parcialmente; no alcanzan VERIFIED por este cambio. Room y Contactame siguen en sus etapas.

**Resultados 04.1:** assembleDebug, testDebugUnitTest y lintDebug con código 0; 25 pruebas unitarias aprobadas (22 nuevas y 3 previas), cero fallos; lint sin errores y 22 advertencias de versiones disponibles, etiqueta redundante y recursos previos sin uso. La suite instrumentada completa terminó con código 0; después del ajuste IO se repitieron selectivamente las dos nuevas pruebas, ambas aprobadas en emulator-5554 (Android 17). El aviso sun.misc.Unsafe proviene de protobuf del ejecutor. Un error inicial de lint en el test se corrigió con ViewModelProvider.Factory, sin deshabilitar comprobaciones.

Pruebas unitarias locales: validaciones y normalización sin alterar contraseña, ambos roles, HTTP con MockWebServer (rutas/JSON/Bearer/401/403/409/422), restauración/expiración, logout, respuestas antiguas y fallos de almacenamiento; pruebas de UseCases y ambos ViewModels con fakes. Instrumentación en emulador Android 17: cifrado con nonce distinto, DataStore, invalidación de clave y cambio del grafo tras logout. Estos resultados no son GitHub Actions ni E2E con PostgreSQL.

Fuentes: contrato y esquemas backend leídos directamente; documentos rectores y siete referencias PNG pertinentes consultados. Los PDF docentes siguen externos; no se reextrajo su texto en esta etapa porque pdftotext no está instalado. Se reutilizó la auditoría oficial 03.R; no se atribuye una nueva inspección visual de PDF.

## Validación R1–R2 FitTrack Gym v6.0 · 27-11-2026

Backend: 61 aprobadas (incluida CLI privada de emisión/listado/revocación sin exponer códigos en listados), 0 fallidas, 1 omisión (downgrade global histórico omitido porque fittrack_test ya contiene tablas; se probó el nuevo upgrade/downgrade/upgrade en esquema aislado transaccional de esa misma base, con usuario previo preservado). La fixture verifica base, host local, rol no superusuario y propiedad antes de migrar/pruebas. Alembic check en fittrack_test: sin nuevas operaciones. fittrack_dev permanece en bd7cce2c8602; consulta de solo lectura informa 1 ATHLETE y 1 TRAINER anteriores sin modificar.

Android: assembleDebug, testDebugUnitTest y lintDebug código0; 25 unitarias aprobadas, 0 fallos; lint0 errores/22 advertencias. Incluye DTO sin role/código en memoria, errores invitación/capacidad y regresión de sesión; nueva GymRegisterPreview renderizada. E2E móvil real v6.0, hardware, Room, FCM, Contactame y HTTPS pendientes. Las pruebas instrumentadas históricas de 04.1 no se presentan como nueva ejecución v6.0. Errores iniciales de expectativas antiguas/test se corrigieron; no se deshabilitaron pruebas. Sin CI, commit ni push nuevos.

## Validación R2.1 · 28-11-2026 (PARCIAL)

**Desarrollo:** destino local fittrack_dev y revisión bd7cce2c8602 verificados antes de modificar; head único a600invites01. Respaldo custom pg_dump de 4274 bytes en FitTrack-references/evidence/v6-auth/private/fittrack_dev_20261127_235826.dump, fuera de Git, con SHA-256 cb9de1290e517268180df219d65ef4dc279f8f95f28804ff6f6b80f65c5203df. pg_restore verificó listado y lectura completa del archivo sin restaurar datos. ACL comprobada: solo usuario local y SYSTEM. Upgrade head aplicado; revisión, is_active, tabla, CHECKs, FK, índice y Alembic check satisfactorios. Los dos usuarios previos se compararon antes/después y se conservaron activos exactamente; no hubo downgrade/drop/truncate en desarrollo.

**HTTP real:** Uvicorn actualizado en 127.0.0.1:8000, sin access log; health y OpenAPI200. Registro ATHLETE/TRAINER201 con rol de invitación; código ausente/role extra422; código incorrecto/usado400 INVALID_INVITATION; duplicados409; login/me200; credenciales incorrectas/token ausente/inválido401. Consumo y paso reserva→ocupado comprobados en PostgreSQL. CLI real capacity/legacy-users/invite/list/revoke/deactivate ejercitada sin publicar códigos; una cuenta ficticia desechable nueva se desactivó y perdió acceso con JWT previo. Se conservan las dos cuentas anteriores y una cuenta ficticia activa nueva por rol. Capacidad final ATHLETE:100 límite/2 activos/0 reservas/98 disponibles; TRAINER:10/2/0/8. Invitaciones de prueba sin usar revocadas. No existe prueba403 de negocio porque no hay recurso restringido aún.

**Regresión:** pytest exclusivamente fittrack_test verificado:61 aprobadas/0 fallidas/1 omitida (downgrade global histórico por base ya poblada; migración incremental probada en esquema transaccional aislado). assembleDebug/testDebugUnitTest/lintDebug código0:25 unitarias aprobadas/0 fallos; lint0 errores/22 advertencias (versiones, etiqueta redundante y recursos previos). connectedDebugAndroidTest final código0, XML:13 aprobadas/0 fallidas/0 omitidas. Un primer intento instrumentado fue interrumpido por instalación paralela del APK; se repitió sin interferencia. Aviso sun.misc.Unsafe de protobuf del ejecutor, sin actualizar dependencias ni deshabilitar pruebas.

**Sesión:** revisión puntual confirma AES/GCM/Keystore/DataStore, expiración de servidor, validación /me al restaurar, generaciones contra respuestas antiguas/401 ajeno y bloqueo al fallar almacenamiento. Pruebas unitarias y de Keystore/logout instrumentadas aprobadas; no equivalen a E2E móvil real. Manifiestos/HTTPS release conservados. Única corrección funcional R2.1: texto de sesión expirada cambiado a «Tu sesión ha expirado. Conéctate a Internet e inicia sesión para continuar.».

**Bloqueo UI:** APK debug instalado después de la instrumentación en emulator-5554 (Pixel 10 Pro XL, Android17). Login aparece en jerarquía de accesibilidad, pero la superficie de la app se captura negra y pulsar Crear cuenta mediante ADB y herramienta IDE no cambia la pantalla. Reproducido tras reiniciar solo el proceso y prueba reversible de renderer; causa app/emulador no determinada. Renderer original skiagl y conectividad habilitada al terminar. Las capturas negras son diagnóstico, NO evidencia visual aprobada de Login/Registro. No se insertaron credenciales/códigos en esas capturas. Las cuentas de ambos roles se crearon por HTTP, no por UI.

| Caso E2E real | Estado | Evidencia / acción manual pendiente |
|---|---|---|
| E01 Registro ATHLETE | BLOCKED | No se pudo abrir Registro; resolver superficie negra en emulador/dispositivo antes de rellenar invitación individual |
| E02 Registro TRAINER | NOT_RUN | Crear invitación TRAINER en terminal privada y registrar desde UI; debe abrir Mis rutinas |
| E03 Login y rol | NOT_RUN | Entrar con cada cuenta ficticia y comprobar Hoy/Mis rutinas |
| E04 Invitación inválida/reutilizada | NOT_RUN | En Registro válido en los demás campos, enviar código inválido o consumido; esperar mensaje genérico |
| E05 Confirmación distinta | NOT_RUN | Introducir contraseñas distintas; esperar error y botón deshabilitado |
| E06 Credenciales incorrectas | NOT_RUN | Login con contraseña errónea; esperar error genérico sin acceso privado |
| E07 Duplicados | NOT_RUN | Usar invitación vigente y correo/username de prueba existente; esperar409 y reserva disponible |
| E08 Restauración | NOT_RUN | Tras login, forzar cierre solo de app y abrir; validar /me y mismo rol |
| E09 Red y reintento | NOT_RUN | Con sesión vigente, desconectar red/reabrir, verificar bloqueo privado y reintentar tras reconectar |
| E10 Logout/back stack | NOT_RUN | Cancelar diálogo primero; después confirmar, pulsar Atrás y reabrir sin recuperar privado |
| E11 Logout offline | NOT_RUN | Desde sesión validada, desconectar, salir y reabrir; Login sin recuperar sesión; restaurar red |
| E12 Cambio de cuenta | NOT_RUN | Logout atleta→login entrenador y recorrido inverso sin datos/navegación cruzados |

Para retomar: comprobar visualmente Login en emulador desde Android Studio; si sigue negro, probar otro AVD/dispositivo o reiniciar manualmente ese emulador antes de diagnosticar cambios de código. Instalar app-debug.apk después de finalizar instrumentación, sin instalaciones concurrentes. Mantener FastAPI activo y las direcciones debug existentes. Obtener invitaciones en CLI privada, nunca en argumentos/logs/capturas; capturar formularios vacíos y destinos seguros. No marcar estos casos PASS por los tests con fakes.

Evidencias externas: evidence/v6-auth/diagnostico-login-negro.png y 01-login.png (ambas diagnóstico negro); R2.1-results.json (sin secretos), scripts privados de comprobación y respaldo restringido. Faltan capturas funcionales de registro, roles, error, logout y red. No se acredita validación completa ni listo para versionado. Sin commit ni push.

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

## P06 · Validación reportada

El usuario confirmó el 01-12-2026 que las últimas pruebas físicas fueron satisfactorias. La consulta de solo lectura confirmó dos mensajes de Contactame en PostgreSQL. La evidencia automatizada registrada incluye 102 pruebas backend aprobadas y una omitida, 129 pruebas Android aprobadas en P06.R.1 y las suites focalizadas de contacto y pasos posteriores. Las pruebas instrumentadas recientes se compilaron y permanecen pendientes de ejecución. FCM y despliegue siguen pendientes.
