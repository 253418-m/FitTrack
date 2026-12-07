# Contrato REST de FitTrack

## Vigencia en el MVP

El contrato público se consulta en [OpenAPI](https://fittrack-gym.duckdns.org/openapi.json). E36 y E42–E44 definen el alta administrativa y su activación; el registro público responde 410. E19 incluye ADMIN. Los bloques fechados de fases anteriores se conservan como trazabilidad. [Ejecución y entorno](../README.md)


## P10.B.1 · Confirmaciones por ejercicio

`PUT /api/v1/routines/{id}/exercises/{exercise_id}/complete` confirma un ejercicio de la rutina vigente del atleta autenticado para la fecha de negocio. Devuelve 200 con la representación de rutina y el campo aditivo `exercises[].completed_at`. Una solicitud repetida conserva el resultado. La última confirmación crea el cumplimiento global en la misma transacción y marca `X-Routine-Completion-Created: true`. Se mantienen los permisos y el POST E26 para clientes anteriores. Los ejercicios ya confirmados mantienen su identidad y fecha de confirmación frente a ediciones. Las reasignaciones incompatibles se rechazan con el conflicto de edición existente.

## P09.G · Corte implementado en el código

- `POST /api/v1/auth/register` está marcado como obsoleto en OpenAPI. Devuelve HTTP 410 `FEATURE_RETIRED` para cuerpos válidos, vacíos o inválidos. Carece de esquema de entrada y de efectos secundarios.
- E35 conserva todos los campos. `legacy_reserved` y `legacy_reserved_by_role` devuelven cero. `operational_available` y `target_available` coinciden en `max(0, límite − activas − pendientes)` por rol. E36 y E41 comparten el bloqueo transaccional por rol. Activar en E43 transforma una plaza ocupada.
- Login emite JWT con `session_version` entero no negativo. Las rutas protegidas rechazan con 401 una versión ausente o distinta de la persistida. La separación de permisos conserva HTTP 403. La evidencia deportiva procede de `sport_authorizations`.

El contrato se aplica al código P09.G en el entorno aislado. [Plan de corte](development-plan.md)

## P09.D · Activación web validada en aislamiento

| ID | Contrato implementado |
|---|---|
| E42 · GET /activate | Token URL-safe de 43 caracteres, consultado por SHA-256. 200 HTML con correo de solo lectura para token y cuenta elegibles. 404 genérico para enlaces inválidos, vencidos, usados o revocados, falta de autorización o estado no elegible. GET no consume. |
| E43 · POST /activate | Formulario URL-encoded de hasta 4096 bytes con token, username, password y password_confirmation exclusivamente. 303 a /activate/success tras commit, 422 HTML por campos, 409 HTML por username ocupado, 404 HTML por enlace no utilizable, 403 por origen incompatible, 429 o 503 HTML. Conserva correo, UUID, rol y folio. No emite JWT. |
| E44 · GET /activate/success | 200 HTML con comprobante firmado válido de cinco minutos. Cookie HttpOnly, SameSite=Lax, Path limitado y Secure con origen HTTPS. Se elimina al mostrar éxito. Acceso directo o comprobante alterado o vencido devuelve 404 neutro. |

Todas las respuestas del flujo llevan no-store, no-referrer, nosniff, CSP restrictiva y protección contra iframes. El presupuesto por origen y global se complementa con un presupuesto de ocho POST por digest por minuto. Un 429 incluye Retry-After. El formulario solo acepta su origen configurado cuando el cliente envía Origin y rechaza Fetch Metadata de otros sitios. La cookie solo acredita presentación de éxito.

E36 y E39 conservan sus respuestas y su idempotencia. El transporte SMTP devuelve ACCEPTED al recibir aceptación SMTP, FAILED ante fallo conocido y UNKNOWN si el resultado del envío es incierto. Un PENDING de cinco minutos se presenta como UNKNOWN. La recuperación usa E39 con clave nueva. Los tokens no aparecen en el JSON administrativo. [Configuración](../backend/README.md)

## P09.C · API y permisos implementados en aislamiento

E35 a E41 están implementados con los métodos y rutas JSON de P09.A.1. Se exige Bearer ADMIN activo, JWT versionado e Idempotency-Key UUID para mutaciones. E36 responde 201 y E39–E41 responden 200 tras commit. Los recibos contienen ID de operación y cuenta, rol, folio, estado resultante histórico, código y estado del intento si existe. E38 consulta el estado actual y el último intento, o null. El listado y el resumen se leen en una sola sentencia por operación. Los errores usan la envoltura existente y OpenAPI la documenta.

Antes del corte, E35 distinguía available_by_role (objetivo sin invitaciones), legacy_reserved_by_role y operational_available_by_role (establece la disponibilidad real del entorno mixto). P09.E.1 añade `capacity_by_role` sin retirar campos. Cada entrada (`ATHLETE`, `TRAINER`) contiene `limit` configurado, `occupied` (activos y pendientes del rol), `legacy_reserved`, `operational_available` y `target_available`. Los valores provienen de la consulta existente de una sola sentencia. Inactivos y ADMIN no ocupan plazas. Al reducir el límite, `occupied` puede superar `limit`; ambas disponibilidades tienen mínimo cero. Las altas por invitación y por ADMIN comparten su bloqueo de capacidad. El registro anterior sigue aceptando únicamente invitación para determinar el rol. Las dos clases de reservas cuentan para el límite y el consumo de invitación crea evidencia deportiva en su misma transacción.

Login y users/me comparten respuesta para los tres roles activos. No se emite JWT para pendientes o inactivos. En P09 se exige session_version entero no negativo y se contrasta con PostgreSQL. Ausencia, caducidad y revocación devuelven 401. Un rol no permitido devuelve 403, y un objetivo no administrable recibe 404. E19 incluye ADMIN. La API deportiva y FCM siguen limitadas a roles deportivos; las verificaciones de membresía conservan su alcance previo.

El reenvío se limita por cuenta con ACTIVATION_RESEND_SECONDS (60 s por defecto, incluye el envío inicial), 429 y Retry-After. Login se limita por proceso y origen, 60 solicitudes/minuto y 600 globales/minuto en el entorno local. Un replay no consume otro envío ni otra reserva. El transporte predeterminado registra FAILED cuando está deshabilitado; PENDING indica que aún no se reclamó el intento y UNKNOWN significa que puede haberse iniciado sin confirmación. ACCEPTED corresponde a aceptación del transporte, no a entrega. P09.C validó esta interfaz con un fake, sin correo real ni URLs de activación. E42 a E44 quedaban pendientes al cierre de P09.C.

## P09.A.1 · Contrato objetivo E35–E44 para el corte P09.G

Aprobado para desarrollo, sin rutas nuevas operativas. Se conservan E01–E34 y las convenciones REST de UUID, snake_case, UTC y envoltura error.code, error.message y error.details. Login y users/me se reutilizan con ADMIN y versión de sesión. En P09.G, POST /api/v1/auth/register devuelve 410 FEATURE_RETIRED sin crear cuenta. Mantener E19 POST /api/v1/contact y autorizar explícitamente ADMIN, ATHLETE y TRAINER activos sin ampliar permisos deportivos o FCM.

### JSON administrativo

Las rutas /api/v1/admin/* requieren JWT vigente de ADMIN. Usan 401 para sesión inválida, 403 para otro rol, 404 para objetivo inexistente o fuera del alcance, 422 para datos inválidos y 503 para fallos recuperables. Los DTO se limitan a UUID, nombre, correo, rol, folio, estado, username si existe, fechas e intento de correo cuando proceda. Se excluyen hashes, contraseñas, tokens, vínculos y datos deportivos privados.

| ID | Método y ruta | Solicitud, respuesta y efectos | Validación principal |
|---|---|---|---|
| E35 | GET /api/v1/admin/summary | 200 con registered_athletes, registered_trainers, active, pending_activation, inactive, available_by_role y recent_users. Los totales por rol incluyen los tres estados y excluyen ADMIN. Los tres conteos por estado agregan ambos roles deportivos y suman el total registrado. Disponibles por rol = máximo de cero y límite menos activos y pendientes. Recientes: hasta cinco registros por created_at descendente y UUID ascendente, con UUID, nombre, rol y estado. | Una instantánea, datos reales, prueba con cero filas, mezcla de estados y límite reducido. |
| E36 | POST /api/v1/admin/users | name, email, role e Idempotency-Key. 201 con recibo de alta y estado de correo conocido. 409 EMAIL_CONFLICT, GYM_CAPACITY_REACHED o IDEMPOTENCY_CONFLICT. Confirma transacción de cuenta, autorización, folio y metadatos antes del correo. | Nombre recortado 1–100, correo normalizado y válido hasta 254 caracteres, rol ATHLETE/TRAINER, campos extra rechazados. Concurrencia, timeout y sesión ADMIN intacta. |
| E37 | GET /api/v1/admin/users | query hasta 100 caracteres, role, status, limit 1–50 (20 por defecto), offset ≥ 0. 200 con items y total. Orden created_at descendente y UUID ascendente. | Buscar por nombre/correo/folio con parámetros y comodines literales. Probar filtros, paginación y vacío. |
| E38 | GET /api/v1/admin/users/{id} | UUID deportivo. 200 con detalle mínimo y último intento de correo, o null si no existe intento. | Probar exclusión de ADMIN como objetivo y ausencia de información privada extra. |
| E39 | POST /api/v1/admin/users/{id}/activation/resend | UUID e Idempotency-Key. 200 recibo de intento, 409 si no es pendiente y 429 por frecuencia. Revoca enlace anterior y prepara otro en una transacción. | Probar replays, enlace anterior, carrera con activación y timeout del proveedor. |
| E40 | POST /api/v1/admin/users/{id}/deactivate | UUID, reason e Idempotency-Key. 200 recibo con estado resultante, 409 si transición incompatible. Baja de activa o pendiente con efectos de P09-D08. | Confirmación en UI, validación de motivo, JWT revocado, cancelación selectiva y auditoría. |
| E41 | POST /api/v1/admin/users/{id}/reactivate | UUID, reason e Idempotency-Key. 200 recibo con ACTIVE o PENDING_ACTIVATION; 409 por cupo o transición incompatible. | Confirmación, ambas ramas, último cupo y preservación de permisos/vínculos. |

E40/E41 requieren reason de texto plano recortado, entre 1 y 500 caracteres, sin controles ni información sensible. Rechazar valores ausentes, solo espacios, campos extra y entradas inválidas con 422. Registrar actor, fecha, acción, motivo saneado y resultado. El alta inicial no solicita reason. Las lecturas son repetibles.

**Idempotencia y correo.** E36 y E39–E41 vinculan la clave a actor, operación y objetivo aplicable. Usar huella autenticada del request normalizado con lista explícita de campos y sin material secreto, headers de autorización o cuerpo completo. Misma clave y solicitud reproducen el recibo histórico, sin nueva cuenta, rotación ni envío. Misma clave con otro contenido devuelve 409 IDEMPOTENCY_CONFLICT. E38 indica el estado actual; un recibo histórico no lo sustituye. El estado de correo puede consultarse para ese mismo intento. 201 confirma el alta aunque falle el envío posterior al commit. FAILED es fallo conocido y UNKNOWN es resultado incierto, incluido un proceso interrumpido sin confirmación. ACCEPTED acredita aceptación del proveedor. El reenvío explícito usa una clave nueva y se hace sobre la misma cuenta. Sin persistir cuerpo de correo ni token original.

### HTML público de activación

| ID | Método y ruta | Respuesta y efectos | Validación principal |
|---|---|---|---|
| E42 | GET /activate?token=… | 200 HTML con correo registrado de solo lectura solo para token válido y cuenta elegible. 404 HTML genérico para enlace inválido, usado, revocado, expirado o cuenta no elegible. 429/503 HTML. GET no muta ni consume. | Escáner automático, recarga, vinculación al usuario y ausencia de identidad en rechazos. |
| E43 | POST /activate | Formulario con token, username, contraseña y confirmación. 303 a /activate/success tras commit. 422 HTML por campos, 409 HTML por username ocupado, 404 HTML genérico por enlace no utilizable, 429/503 HTML. El servidor ignora el valor visual del correo y rechaza campos enviados que intenten cambiar correo, rol o identidad. | Username recortado, minúsculas y regla vigente de 3–30 caracteres permitidos; contraseña 8–128, coincidencia y Argon2. Revalidar token, cuenta y propósito bajo locks. Consumo y activación atómicos, sin JWT. Un segundo POST carece de efecto. |
| E44 | GET /activate/success | 200 HTML de éxito únicamente con comprobante de presentación válido emitido tras el commit de E43. Acceso directo, comprobante ausente, inválido o expirado devuelve 404 HTML neutro. | Probar acceso directo, comprobante alterado, expiración y redirección tras commit. |

El comprobante de E44 se propone como cookie firmada de corta duración, HttpOnly, Secure en producción y SameSite=Lax, acotada a la ruta de éxito, sin identidad, credenciales ni material de activación. E44 valida propósito y vigencia y pide borrar la cookie tras mostrar la confirmación. No requiere tabla ni servicio nuevo. La URL final es fija. Las respuestas de activación usan `Cache-Control: no-store`. Las vistas que contienen el formulario usan `Referrer-Policy: origin` para que Chromium conserve `Origin` al enviar el POST. `Referer` contiene solo el origen, sin ruta ni token. Las demás respuestas mantienen `Referrer-Policy: no-referrer`. Usar plantillas con escape, POST de mismo origen y protección CSRF si una cookie pasa a autorizar una mutación. El token de E43 es explícito y la cookie de E44 solo acredita presentación. Excluir recursos externos y redirecciones abiertas. Construir el enlace desde el origen HTTPS configurado; redactar consultas, cuerpos y cookies sensibles en logs y telemetría. 429 incluye Retry-After. [Modelo](data-model.md) · [Decisiones](decisions.md)

## P03.A operativo · 29-11-2026
Corrección P03.B backend: f605habits02 incorpora habit_reset_generations (PK atleta/fecha, generación positiva). Ausencia inicial equivale a generación 0 sin crear filas por GET. DELETE efectivo incrementa generación en la misma transacción y borra físicamente valores diarios. E22/E24 y mutaciones devuelven reset_generation, incluso en ausencia; E23/E34 exigen expected_reset_generation entero estricto >=0 vigente además de UUID/revisión. Crear con una generación anterior devuelve 409 VERSION_CONFLICT. Registro y generación se leen en una misma sentencia SQL. La generación no contiene valores de hábitos borrados. Downgrade bloqueado si contiene generaciones.

Este apartado sustituye únicamente los contratos preliminares históricos de hábitos E22–E25. Prefijo /api/v1; exclusivamente ATHLETE activo con membresía autorizada, sin requerir entrenador. Propietario JWT; no se acepta user_id. Fechas civiles America/Merida; auditoría UTC.

| ID | Método y ruta | Contrato |
|---|---|---|
| E22 | GET /habits/daily/{date} | 200 DailyResponse propio, incluso ausente; sin crear filas. Consulta histórica/futura sin escritura. |
| E23 | PUT /habits/daily/{date} | Tres booleanos manuales estrictos y precondición; 201 creación o 200 actualización confirmada. Solo hoy. |
| E24 | GET /habits/history?from=YYYY-MM-DD&to=YYYY-MM-DD | 200 Summary; rango inclusivo hasta 366 fechas (por defecto semana actual), history contiene registros existentes; rachas calculadas desde todo el historial hasta hoy, no solo el rango. |
| E25 | DELETE /habits/daily/{date}?expected_id=UUID&expected_revision=N | Solo hoy; 204 después del commit; ausente/reemplazado/obsoleto: 409 VERSION_CONFLICT. |
| E34 | PUT /habits/daily/{date}/steps | Solo hoy; steps acumulados estrictos 0..2147483647 y misma precondición. 201/200 confirmado; máximo entre confirmado y reportado. |

E23 creación: `{"expected_reset_generation":0,"expected_id":null,"expected_revision":null,"water_completed":true,"sleep_completed":true,"stretching_completed":false}`. Actualización requiere ambos expected_id UUID y expected_revision entero positivo vigentes; todos los booleanos manuales son obligatorios. E34 ejemplo: `{"expected_reset_generation":0,"expected_id":"UUID","expected_revision":1,"steps":8000}`. Puede crear si ambos esperados son null y no hay fila. Campos extra, booleanos como enteros/pasos, pasos manuales booleanos, decimales y valores derivados enviados producen 422.

DailyResponse: `{"reset_generation":0,"exists":false,"id":null,"habit_date":"2026-11-29","water_completed":false,"sleep_completed":false,"stretching_completed":false,"steps":0,"steps_completed":false,"revision":null,"created_at":null,"updated_at":null,"completed_count":0,"goal_reached":false,"progress_percent":0}`. Existente conserva UUID y timestamps UTC; pasos >=8000 completan STEPS. Count 0..4; meta >=3; porcentaje count*25. PUT idéntico con precondición vigente y pasos repetidos/inferiores no alteran revisión ni updated_at; actualización efectiva incrementa revisión. E23 conserva pasos.

Summary: business_date, time_zone="America/Merida", today:DailyResponse, completed_count, goal_reached, progress_percent, goal_count=3, total_habits=4, current_streak, best_streak, week:[{date,state,record:DailyResponse}], history:DailyResponse[]. week siempre siete fechas lunes–domingo. state: PAST_REACHED, PAST_NOT_REACHED, TODAY_PENDING, TODAY_REACHED o FUTURE. Una sentencia PostgreSQL obtiene las filas que alimentan resumen, rachas e historial. La rutina no forma parte de la meta; Android consulta E13 por separado.

Errores existentes: 401 UNAUTHENTICATED, 403 FORBIDDEN/MEMBERSHIP_REQUIRED, 409 VERSION_CONFLICT, 422 VALIDATION_ERROR y 503 SERVICE_UNAVAILABLE, con envoltura `{"error":{"code":"VERSION_CONFLICT","message":"Registro actualizado o reemplazado; consulta el estado actual.","details":[]}}`. Fecha distinta de hoy en mutaciones: 422. E22 permite reconciliar UUID/revisión y contenido después de una respuesta incierta; no reintentar escrituras a ciegas ni atribuir causalidad a coincidencias. Tras DELETE ausente, consultar E22 y exigir reconocimiento explícito. Un UUID antiguo nunca actualiza una instancia recreada. Android debe confirmar restablecimiento y reiniciar su referencia de sensor local para no restaurar reportes anteriores. Backend recibe mediciones del cliente sin certificar su origen físico; TYPE_STEP_COUNTER pendiente. Android P03.B consume E22–E25 con null explícitos de creación, UUID/revisión/generación y fecha de negocio recibida de E24; E34 queda implementado en dominio/datos sin controles manuales. Hoy separa borrador y confirmación, conserva pasos y reconcilia E22/E24 ante conflicto o incertidumbre sin repetir escrituras. Un reset confirmado invalida el registro/borrador anterior y expone una versión local para integrar después el reinicio del sensor.

## R3.3.4 · 28-11-2026

E01: query busca únicamente nombre y username parciales, sin distinguir mayúsculas y quitando prefijo @. Un UUID no se compara con users.id. E02 y demás recursos conservan identificadores UUID. Filtros, autorización y agregados no cambian.

## Operativo R3.2 · 28-11-2026

E29–E32 implementados según la tabla v6.1 siguiente. E29 ATHLETE lista opiniones públicas de entrenador activo autorizado; E30 devuelve opinión propia y elegibilidad, incluso false con opinión conservada; E31 PUT crea/edita propia tras commit; E32 TRAINER lista únicamente recibidas. Sin DELETE ni POST alternativo. Rutas estáticas registradas antes de dinámicas.

ReviewInput rechaza extras; rating entero estricto 1–5 (sin bool, decimal ni cadena), comment nullable, recorte exterior antes de límite 500, vacío a null. ReviewResponse expone solo autor PublicMember y timestamps UTC. PUT idéntico normalizado conserva todos los timestamps; cambio real conserva id/created_at y actualiza updated_at. Última escritura autorizada confirmada; reconciliar respuesta perdida mediante E30 sin atribuir causalidad.

E01/E02 ahora calculan AVG real sin redondear y COUNT real en PostgreSQL; sin opiniones null/0. Agregados independientes de ocupación evitan multiplicación; una sentencia obtiene perfil/cupos/valoraciones. sort=rating descendente NULLS LAST y nombre normalizado/UUID. E33 permanece sin opiniones.

E29/E32: limit 1–50 default20, offset>=0 default0, orden updated_at DESC/id ASC. Página y total proceden de una sentencia; offset fuera de rango devuelve items vacíos y total real. Se conserva 401/403/404/422/503 y REVIEW_NOT_ELIGIBLE 403. Opiniones son texto plano; no se interpreta HTML. Evidencia y límites en [cobertura](course-coverage.md). Las menciones R3.1 a agregados transitorios describen su estado histórico.

## Correcciones R3.1.1 · 28-11-2026

E01/E02/E33 conservan DTO y rutas. Capacidad/ocupación/disponibles se obtienen en una sola sentencia con JOIN/agregación y una instantánea coherente, sin max artificial ni N+1. Perfil por ID devuelve 404 TRAINER_NOT_FOUND si no está disponible, sin next()/StopIteration. rating_average null/review_count 0 siguen transitorios R3.2. cancelled_at serializa UTC como los demás instantes; sin cambio de reglas de negocio.

## Operativo R3.1 · 28-11-2026

Implementados E01/E02 TrainerProfile, E09–E11 vigentes, E12 solo ATHLETE, E27 selección 201, E28 cambio 200 y E33 capacidad propia TRAINER. E03–E08 devuelven 410 FEATURE_RETIRED después de JWT/rol/membresía. La especificación objetivo siguiente rige estos endpoints ya operativos; E29–E32 siguen PLANNED R3.2. rating_average=null y review_count=0 son transición sin opiniones implementadas; sort=rating empata por nombre/ID hasta agregados reales R3.2.

RoutineResponse incorpora cancelled_at/cancellation_reason; CANCELLED tras COMPLETED y antes de estados por fecha. E15/E16 level exacto Principiante/Intermedio/Avanzado. Revisión/propiedad y límites anteriores se conservan. Cambio responde solo tras commit, usa expected_relationship_id, no reintenta escrituras. APK v6.0 temporalmente incompatible con rutas retiradas hasta R3.3.

## Contrato objetivo v6.1 · R3.0 · 28-11-2026 · estado actualizado por R3.1

La tabla conserva el diseño aprobado en R3.0; el apartado Operativo R3.1 anterior identifica qué endpoints ya están implementados. E29–E32 y las valoraciones reales siguen pendientes. El contrato v6.0/P02.A posterior se conserva como evidencia histórica donde fue sustituido. No reutilizar E01–E26. JSON snake_case, UUID completos, UTC ISO8601, envoltura de error existente. Roles activos y membresía por invitación consumida; perfiles sin email ni secretos.

| ID | Objetivo /api/v1 | Entrada / autorización | Respuesta |
|---|---|---|---|
| E01 | GET /trainers | ATHLETE; query <=100 normalizado, available_only bool=false, sort=name o rating | 200 TrainerProfile[] |
| E02 | GET /trainers/{trainer_id} | ATHLETE; UUID | 200 TrainerProfile |
| E03–E08 | Rutas históricas solicitudes | Retiradas del objetivo; tras transición JWT/rol primero, luego 410 FEATURE_RETIRED tanto lectura como escritura | Nunca crear/resolver pendientes; cliente requiere actualización |
| E09 | GET /coaching/me | ATHLETE | 200 {relationship: RelationshipResponse o null} |
| E10,E11 | GET /coaching/athletes y /coaching/athletes/{athlete_id} | TRAINER propietario activo | DTO vigente sin datos privados |
| E12 | POST /coaching/relationships/{id}/end | Objetivo solo ATHLETE participante; sin body; TRAINER 403 | 200 relación terminada |
| E27 | POST /coaching/relationships | ATHLETE; {trainer_id: UUID}; sin vínculo actual | 201 RelationshipResponse |
| E28 | POST /coaching/relationships/change | ATHLETE; {trainer_id: UUID, expected_relationship_id: UUID} | 200 RelationshipResponse del nuevo vínculo |
| E29 | GET /trainers/{trainer_id}/reviews | ATHLETE; limit 1–50 default20, offset>=0 default0 | 200 ReviewPage |
| E30 | GET /trainers/{trainer_id}/reviews/me | ATHLETE | 200 {review: ReviewResponse o null, eligible: bool} |
| E31 | PUT /trainers/{trainer_id}/reviews/me | ATHLETE elegible; {rating: entero1–5, comment: string<=500 o null} | 200 ReviewResponse persistida |
| E32 | GET /trainers/me/reviews | TRAINER; limit/offset iguales E29 | 200 ReviewPage propia |
| E33 | GET /coaching/capacity | TRAINER | 200 {capacity_total,capacity_occupied,capacity_available} enteros |

Registrar /trainers/me/reviews antes de rutas dinámicas; no interpretar me como UUID. sort=rating: promedio descendente, null al final, desempate name normalizado e id; sort=name mismo desempate por id. available_only filtra disponibles>0. Sin filtro conserva todos los entrenadores activos autorizados; query nombre/username parcial o UUID exacto, normaliza espacios/@.

TrainerProfile extiende PublicMember {id,name,username} con capacity_total, capacity_occupied, capacity_available, rating_average (número nullable), review_count (entero>=0). No extender PublicMember global para romper DTO existentes. RelationshipResponse conserva id,athlete,trainer,started_at,ended_at,ended_by,end_reason; motivos objetivo PARTICIPANT, ACCOUNT_DEACTIVATED, TRAINER_CHANGED, ADMINISTRATIVE.

ReviewResponse {id,author:PublicMember,trainer_id,rating,comment:null|string,created_at,updated_at}; ReviewPage {items:ReviewResponse[],total,limit,offset}. Orden updated_at desc,id estable. Promedio derivado sin redondear el dato persistido (no se almacena promedio); UI puede formatear. Elegibilidad para crear/editar exige relación activa y routine_completions de rutina cuyo vínculo original pertenezca al entrenador evaluado. Campos extra rechazados; autor/promedio/conteo nunca enviados por cliente. Sin borrado público; al perder vínculo opinión permanece legible pero no editable.

Errores: 401 UNAUTHENTICATED; 403 FORBIDDEN/MEMBERSHIP_REQUIRED; 404 TRAINER_NOT_FOUND/RELATIONSHIP_NOT_FOUND sin enumerar recursos privados; 409 TRAINER_CAPACITY_FULL, ACTIVE_RELATIONSHIP_EXISTS, RELATIONSHIP_NOT_ACTIVE, VERSION_CONFLICT (vínculo esperado obsoleto); 403 REVIEW_NOT_ELIGIBLE; 422 VALIDATION_ERROR; 503 SERVICE_UNAVAILABLE. Destino igual al actual devuelve 409 ACTIVE_RELATIONSHIP_EXISTS sin recrear. Reintento de E27 con vínculo existente no duplica; E28 con expected antiguo devuelve VERSION_CONFLICT. Si se pierde respuesta consultar E09/capacidad antes de decidir otro envío; estado coincidente no demuestra causalidad. No reintentar POST automáticamente.

### Extensión objetivo de rutinas
E13–E17/E26 conservan rutas y propiedad; level admite exclusivamente Principiante/Intermedio/Avanzado en escrituras. RoutineResponse agrega cancelled_at UTC nullable y cancellation_reason nullable (RELATIONSHIP_ENDED), status agrega CANCELLED. Precedencia COMPLETED → CANCELLED → SCHEDULED/PENDING/MISSED por fecha America/Merida. Lista/detalle TRAINER incluyen canceladas históricas propias no eliminadas, ATHLETE solo vínculo activo. Canceladas no editables/eliminables/completables; 409 respectivos existentes. Borrado voluntario sigue deleted_at, no se confunde con cancelación.

Fin/cambio/desactivación cancela hoy/futuro no completadas en misma transacción; pasadas y completadas preservadas; nueva relación no reactiva contenido. Rutina completada sigue ocupando fecha. expected_revision sigue obligatorio en PUT/DELETE; cancelación incrementa revisión. Los límites de ejercicios/duración y E26 idempotente del contrato implementado permanecen.

FCM futuro: ROUTINE_ASSIGNED, COACHING_ASSIGNED, COACHING_CHANGED tras commit; retirar eventos aceptación/rechazo. Validar al menos una entrega real de negocio, sin afirmar Firebase operativo. Contratos ajenos (auth/contacto/hábitos/dispositivos) conservan su estado previo.

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

**Estado:** `GET /health` → 200 `{"status":"ok"}` continúa midiendo solo el proceso FastAPI. En etapa 03 están implementados `POST /api/v1/auth/register`, `POST /api/v1/auth/login` y `GET /api/v1/users/me`; su validación PostgreSQL y HTTP local aprobó en bases exclusivas FitTrack. Las demás rutas de la tabla siguen planificadas bajo `/api/v1`.

## Contrato implementado en código

`POST /api/v1/auth/register` (201): JSON con `name`, `username`, `email`, `password`, `password_confirmation`, `role` (`ATHLETE` o `TRAINER`). `username` se recorta, convierte a minúsculas y admite 3–30 caracteres ASCII: letras, dígitos, punto y guion bajo. `name` se recorta, admite 1–100 caracteres y no es único. El correo se valida, recorta y normaliza a minúsculas, máximo 254 caracteres. La contraseña se conserva exactamente, de 8–128 caracteres; la confirmación debe coincidir. Los campos adicionales se rechazan. Duplicados de username o correo → 409. Datos inválidos → 422.

`POST /api/v1/auth/login` (200): JSON `{"email":"usuario@example.com","password":"<valor-local>"}`. Correo insensible a mayúsculas; contraseña de 1–128 caracteres, conservada sin normalizar ni truncar. Credenciales incorrectas → 401 con mensaje genérico.

Ambos éxitos devuelven `access_token: string`, `token_type: "bearer"`, `expires_in: integer` (segundos) y `user`: `id: UUID`, `name: string`, `username: string`, `email: string`, `role: "ATHLETE"|"TRAINER"`, `created_at: fecha ISO 8601 UTC`. Ningún campo es nullable. Nombres en snake_case. No se devuelve `password_hash`.

`GET /api/v1/users/me` (200) exige `Authorization: Bearer <JWT>`, resuelve el UUID firmado y vuelve a consultar el usuario en PostgreSQL; devuelve el mismo objeto `user` sin envoltura. Token ausente, inválido, expirado o usuario inexistente → 401 con `WWW-Authenticate: Bearer`. Una dependencia reutilizable de roles devuelve 403 para rol no permitido; no se creó un endpoint ficticio para demostrarla.

Errores: `{"error":{"code":"CODIGO","message":"Texto","details":[]}}`. Códigos: `VALIDATION_ERROR` (422), `INVALID_CREDENTIALS` y `UNAUTHENTICATED` (401), `FORBIDDEN` (403), `USERNAME_CONFLICT` y `EMAIL_CONFLICT` (409), `SERVICE_UNAVAILABLE` (503), `INTERNAL_ERROR` (500). Los detalles de validación contienen solo un `field` permitido (`name`, `username`, `email`, `password`, `password_confirmation`, `role`) o `request`, y un mensaje genérico; no repiten entradas, nombres arbitrarios de campos, contraseñas ni tokens. El contrato `/health` no cambia.

El JWT HS256 exige `sub` UUID, `iat`, `exp`, `iss=fittrack-api` y `aud=fittrack-clients`. Expira en 24 horas por defecto (`expires_in=86400`), configurable. Cerrar sesión elimina el acceso local; un JWT copiado sigue siendo válido hasta su expiración si la cuenta conserva acceso. No existen refresh tokens ni revocación inmediata. OpenAPI generado por FastAPI documenta las rutas realmente implementadas.

| Método | Ruta | Rol y propósito |
|---|---|---|
| POST | `/auth/register` | Público; registrar usuario y devolver sesión. |
| POST | `/auth/login` | Público; correo/contraseña y sesión. |
| GET | `/users/me` | Ambos; identidad vigente. |
| GET | `/trainers` | Atleta; buscar por username o ID. |
| GET | `/trainers/{trainer_id}` | Atleta; perfil público. |
| POST | `/coaching/requests` | Atleta; crear solicitud pendiente. |
| GET | `/coaching/requests/sent` | Atleta; solicitudes propias. |
| GET | `/coaching/requests/received` | Entrenador; solicitudes recibidas. |
| POST | `/coaching/requests/{id}/accept` | Entrenador destinatario; aceptar y vincular. |
| POST | `/coaching/requests/{id}/reject` | Entrenador destinatario; rechazar. |
| POST | `/coaching/requests/{id}/cancel` | Atleta solicitante; cancelar pendiente. |
| GET | `/coaching/me` | Atleta; vínculo activo. |
| GET | `/coaching/athletes` | Entrenador; atletas activos propios. |
| GET | `/coaching/athletes/{athlete_id}` | Entrenador; detalle de atleta vinculado. |
| POST | `/coaching/relationships/{id}/end` | Participante del vínculo; finalizar. |
| GET | `/routines` | Ambos; filtrado por propiedad o vínculo activo. |
| GET | `/routines/{id}` | Ambos; detalle autorizado. |
| POST | `/routines` | Entrenador; crear con ejercicios. |
| PUT | `/routines/{id}` | Entrenador propietario; editar y reasignar. |
| DELETE | `/routines/{id}` | Entrenador propietario; eliminar. |
| POST | `/routines/{id}/restore` | Entrenador propietario; restaurar, pendiente de estrategia. |

Las rutas de la tabla se anteponen a `/api/v1`. Respuestas privadas con `Authorization: Bearer <token>`, nunca token en URL. Códigos previstos: 200/201/204 éxito; 400 petición inválida; 401 no autenticado; 403 prohibido; 404 inexistente/no visible; 409 conflicto; 422 validación; 500 error inesperado. La estructura uniforme de errores ya se aplica a las rutas actuales; las rutas futuras deben respetarla sin exponer trazas, hashes ni recursos privados.

URL local prevista: `http://10.0.2.2:8000/` desde emulador; `http://127.0.0.1:8000/` desde host. HTTP local solo en debug. Producción: `https://<dominio-o-host-validado>/` por definir en etapa 21; sin IP ni dominio inventados. Configurar BASE_URL en un solo lugar cuando se integre Retrofit. No desactivar validación TLS.

## Extensión histórica v5.0 (revisada por la propuesta v5.1)

| Método | Ruta completa | Propósito |
|---|---|---|
| PUT | /api/v1/devices/{installation_id} | Registrar/actualizar instalación del usuario autenticado y token FCM de forma segura. |
| DELETE | /api/v1/devices/{installation_id} | Desvincular instalación propia autenticada. |

No existe endpoint público para enviar notificaciones arbitrarias. Los dos endpoints de dispositivos son planificados y no están implementados. FastAPI/PostgreSQL determinarán destinatarios de eventos después de confirmar transacciones.

## Extensión v5.1 propuesta — rutas no implementadas

**Fecha:** 27-11-2026. Se conserva íntegro el contrato implementado de auth y `/health` descrito arriba. **Solo esas cuatro rutas de negocio existen actualmente en OpenAPI.** Las rutas de esta sección son planificadas o propuestas; sus cuerpos definitivos y políticas abiertas requieren aprobación. JSON usa snake_case, fechas ISO 8601 con zona, UUID y errores `{"error":{"code":"…","message":"…","details":[]}}`. No colocar JWT en URL. [RF](requirements.md) · [HU](user-stories.md) · [procesos](business-processes.md).

| ID | Método y ruta bajo /api/v1 | Rol/propiedad; parámetros y cuerpo | Éxito; errores; efecto/evento | HU; etapa; estado |
|---|---|---|---|---|
| E01 | GET /trainers?query= | ATHLETE; username o UUID, sin email privado | 200 lista; 401/403/422/503 | HU08; 05; PLANNED |
| E02 | GET /trainers/{trainer_id} | ATHLETE; perfil público mínimo | 200; 401/403/404 | HU08; 05; PLANNED |
| E03 | POST /coaching/requests | ATHLETE; trainer_id UUID | 201 PENDING; 401/403/404/409/422; evento recibido | HU09; 05; PLANNED |
| E04 | GET /coaching/requests/sent | ATHLETE propio | 200 lista/estado; 401/403 | HU09/HU11/HU31; 05; PLANNED |
| E05 | GET /coaching/requests/received | TRAINER destinatario | 200 lista; 401/403 | HU10; 05; PLANNED |
| E06 | POST /coaching/requests/{id}/accept | TRAINER destinatario; sin body | 200 vínculo; 401/403/404/409; evento aceptado | HU10; 05; PLANNED |
| E07 | POST /coaching/requests/{id}/reject | TRAINER destinatario | 200 estado; 401/403/404/409; evento rechazado | HU10; 05; PLANNED |
| E08 | POST /coaching/requests/{id}/cancel | ATHLETE solicitante | 200 estado; 401/403/404/409 | HU11; 05; PLANNED |
| E09 | GET /coaching/me | ATHLETE propio | 200 vínculo/estado; 401/403 | HU31; 05; PLANNED |
| E10 | GET /coaching/athletes | TRAINER propio | 200 lista; 401/403 | HU13; 05; PLANNED |
| E11 | GET /coaching/athletes/{athlete_id} | TRAINER del vínculo | 200 detalle mínimo; 401/403/404 | HU13; 05; PLANNED |
| E12 | POST /coaching/relationships/{id}/end | Participante propio | 200 fin; 401/403/404/409; revoca acceso | HU12; 05; PLANNED |
| E13 | GET /routines | Ambos; servidor filtra propietario/vínculo | 200 lista; 401/403/503 | HU15/HU17/HU30; 08; PLANNED |
| E14 | GET /routines/{id} | Dueño o atleta vinculado | 200 rutina y ejercicios; 401/403/404 | HU15/HU17/HU30; 08; PLANNED |
| E15 | POST /routines | TRAINER; vínculo activo, datos y ≥1 ejercicio | 201; 401/403/409/422; evento asignada | HU14; 08; PLANNED |
| E16 | PUT /routines/{id} | TRAINER propietario; cuerpo completo válido | 200; 401/403/404/409/422 | HU16; 08; PLANNED |
| E17 | DELETE /routines/{id} | TRAINER propietario | 204; 401/403/404/409; revoca lectura | HU16; 08; PLANNED |
| E18 | POST /routines/{id}/restore | TRAINER propietario, solo si Deshacer aprobado | 200; 401/403/404/409 | HU27; 13; PROPOSED |
| E19 | POST /api/v1/contact | ATHLETE/TRAINER; Bearer JWT; solo subject y message | 201 id/created_at; 401/403/422/429/500/503 | HU06/RF-47; backend P06.A |
| E20 | PUT /devices/{installation_id} | Ambos; instalación propia, token FCM | 200; 401/403/409/422; asocia/actualiza | HU23; backend P08.A |
| E21 | DELETE /devices/{installation_id} | Ambos; instalación propia | 204; 401/403/404; desasocia | HU04/HU23; backend P08.A |
| E22 | GET /habits/daily/{date} | ATHLETE propio; fecha ISO local | 200 día/progreso; 401/403/422 | HU19/HU26; 11.A; PLANNED |
| E23 | PUT /habits/daily/{date} | ATHLETE propio; creación o reemplazo completo, versión esperada | 201 creación / 200 reemplazo; 401/403/409/422/503 | HU18/HU20; 11.A; PLANNED |
| E24 | GET /habits/history?from=&to= | ATHLETE propio; rango acotado | 200 días y rachas; 401/403/422 | HU19/HU25; 11.A; PLANNED |
| E25 | DELETE /habits/daily/{date} | ATHLETE propio; versión esperada | 204 tras borrar; 401/403/404/409; recalcula historial | HU18/HU19; 11.A; PLANNED |

### Contratos nuevos propuestos, sin alterar autenticación

**Contacto E19 · P06.A.** `POST /api/v1/contact` requiere `Authorization: Bearer <JWT>` de una cuenta activa `ATHLETE` o `TRAINER`. Android muestra el nombre y el correo de la cuenta como solo lectura y envía exclusivamente `subject` y `message`.

- Solicitud JSON `{"subject":"Consulta sobre mi cuenta","message":"Necesito orientación sobre una rutina."}`. Ambos campos son obligatorios. Se recortan espacios exteriores y se validan longitudes de 1–120 y 1–2000 caracteres respectivamente. Se conserva Unicode y los saltos de línea interiores. Se rechazan campos adicionales, valores en blanco, caracteres nulos y exceso de longitud.
- Respuesta `201 Created` tras el commit `{"id":"00000000-0000-4000-8000-000000000001","created_at":"2026-11-27T00:00:00Z"}`. El servidor deriva el UUID y guarda una instantánea del nombre y correo de la cuenta autenticada. El recibo devuelve solo UUID y marca UTC. Confirma el commit del mensaje en PostgreSQL.
- Errores con el formato `{"error":{"code":"VALIDATION_ERROR","message":"Datos inválidos.","details":[{"field":"subject","message":"Valor inválido."}]}}`. `401 UNAUTHENTICATED` lleva `WWW-Authenticate: Bearer`. `403 FORBIDDEN` corresponde a roles no permitidos. `422 VALIDATION_ERROR` rechaza el cuerpo. `429 RATE_LIMITED` incluye `Retry-After` en segundos. Por defecto el máximo es de 5 mensajes por 10 minutos y 20 por 24 horas, en ventanas móviles por cuenta. `503 SERVICE_UNAVAILABLE` cubre fallos de almacenamiento y `500 INTERNAL_ERROR` fallos inesperados.
- Cada POST aceptado crea un mensaje. Si se pierde la respuesta, el resultado puede ser incierto y repetirlo puede duplicarlo. El cliente debe evitar reintentos automáticos. D07 conserva los mensajes durante operación y evaluación del MVP con acceso restringido. La pantalla de P06.B envía solo los dos campos permitidos y ofrece `ACTION_SENDTO` independiente a `253418@it2id.upchiapas.edu.mx`.

**Hábitos E22–E25.** `{date}` es fecha local ISO `YYYY-MM-DD` acompañada por `time_zone` IANA validada; servidor deriva propietario de JWT. `GET` del día ausente devuelve 200 `{"exists":false,"date":"2026-11-27","habits":{"water":false,"walk":false,"sleep":false,"train":false,"stretch":false},"observed_steps":0,"completed_count":0,"goal_met":false,"version":null}`; ausencia no es 404 ni fallo de red. Si existe, `exists:true` y `version` entero positivo. `GET /history` devuelve días confirmados dentro de un rango acotado, racha actual y mejor derivadas de esos días, con paginación/retención por definir.

`PUT /habits/daily/{date}` es **reemplazo completo** del estado del día, creación si `expected_version:null` y no existe, o actualización/corrección si coincide la versión; no se propone PATCH en v5.1. Ejemplo técnico preliminar a completar en 11.A con UUID de instancia además de versión (no constituye contrato final concurrente): `{"time_zone":"America/Mexico_City","habits":{"water":true,"walk":false,"sleep":true,"train":false,"stretch":true},"observed_steps":1200,"steps_source":"device_current","expected_version":1}`. Cinco booleanos requeridos; pasos entero ≥0 y ≤límite técnico por aprobar. `steps_source` distingue observación del sensor de marca manual. El servidor no suma lecturas ni contadores de distintos dispositivos; el cliente envía el valor absoluto observado del dispositivo activo para ese día y un cambio de dispositivo exige recarga y confirmación explícita. La API devuelve `201` al crear o `200` al reemplazar, con representación confirmada, `completed_count`, `goal_met`, `updated_at` UTC y nueva versión. `409 VERSION_CONFLICT` propuesto indica versión distinta: recargar y mostrar conflicto, sin reintento ciego. Reenvío idéntico después de perder respuesta puede devolver 409; el cliente consulta y compara el estado confirmado antes de decidir si repetir. Así no se promete idempotencia de transporte no implementada.

`DELETE /habits/daily/{date}` restablece el día eliminando el registro propio completo, con `expected_version` como parámetro obligatorio; `204` tras commit, `404 NOT_FOUND` propuesto si no existe y `409 VERSION_CONFLICT` si la versión cambió. El día queda sin registro y rachas/historial se recalculan; las correcciones ordinarias de un hábito se hacen con PUT, no con DELETE. D04 exige borrado físico; no aplica a rutinas. La meta sigue siendo ≥3 de 5. No hay escritura offline ni segundo recurso de completaciones.

**Rutas restantes.** E01–E02 exponen solo `id UUID`, `username`, `name` y datos públicos aprobados; `email`, hash y atletas nunca aparecen. E03–E12 usan UUID de solicitud/vínculo, estados `PENDING/ACCEPTED/REJECTED/CANCELLED`, transición y propiedad atómicas; 409 para transición o vínculo incompatible. E13–E17 devuelven rutinas con `id UUID`, `trainer_id UUID`, `athlete_id UUID`, `name string` 1–100, `group string`, `level string`, `duration_minutes integer >0`, `exercises[]` con `name`, `sets integer >0`, `repetitions integer >0` y `position integer >=0`; campos de grupo/nivel y límites finales se aprobarán antes de implementar. GET filtra por propietario/vínculo vigente; POST/PUT exigen entrenador propietario y atleta vinculado, 409 ante vínculo caducado, 422 ante campos inválidos. E18 restauración solo si se aprueba Deshacer. E20–E21 asocian `installation_id UUID` y token FCM no vacío con la identidad del JWT; respuesta nunca devuelve token, rotación reemplaza asociación y logout la elimina. Preferencias locales no son endpoint. Todos los eventos push se originan **después** de la transacción de negocio; su entrega no define el éxito de la operación.

No hay claves, tokens ni contraseñas reales en estos ejemplos. `GET /health` no prueba PostgreSQL. Las rutas futuras no aparecen actualmente en OpenAPI.

**D04 aprobada:** DELETE elimina físicamente el registro diario propio tras confirmación y control optimista. Para evitar ABA al borrar y recrear, las mutaciones deben comparar identidad de instancia del registro (UUID no reutilizable) y versión; una recreación obtiene UUID nuevo, y una petición con identidad antigua devuelve 409. No reiniciar una versión como única prueba de identidad. El detalle técnico deberá concretarse y probarse en 11.A antes de implementar, sin cambiar auth existente.

## Contrato vigente v6.0 · registro por invitación (IMPLEMENTED)

Esta sección sustituye el cuerpo de registro libre descrito históricamente. POST /api/v1/auth/register recibe exclusivamente:
```json
{"name":"Persona de prueba","username":"persona_demo","email":"demo@example.com","password":"solo-ejemplo-no-operativo","password_confirmation":"solo-ejemplo-no-operativo","invitation_code":"codigo-ilustrativo-no-valido"}
```
Se conservan validaciones de identidad y contraseña. invitation_code: secreto individual que Android conserva solo en memoria. El formato nuevo usa 12 caracteres de `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` y acepta tres bloques de cuatro separados por guiones o un bloque continuo, sin distinguir mayúsculas y con espacios exteriores opcionales (máximo 128 caracteres de entrada). Los códigos anteriores de 16–128 caracteres se buscan exactamente como llegan. role se rechaza como campo extra (422); el rol procede de la invitación. Éxito 201 con access_token/token_type/expires_in/user sin cambios. Código incorrecto/expirado/revocado/consumido: 400 INVALID_INVITATION genérico. Cupo agotado/reducido: 409 GYM_CAPACITY_REACHED. Exceso de intentos de registro: 429 RATE_LIMITED con `Retry-After` en segundos. Se preservan 409 de unicidad, 422, 503 y envoltura error. Login y /users/me mantienen rutas/cuerpos; cuenta inactiva recibe el mismo 401 genérico que credenciales/token inválidos. No se añaden rutas administrativas HTTP.

Contratos futuros PLANNED: catálogo filtra TRAINER activo; asignación incluye scheduled_date y unicidad (athlete_id, scheduled_date); cumplimiento se autoriza por atleta asignado y se consulta por propietario entrenador. P03 recibirá solo los tres hábitos editables water/sleep/stretch, más observación de pasos por vía específica; walk_completed será derivado, nunca booleano editable. Endpoints/payload exactos de rutinas/cumplimiento/observaciones deben cerrarse en sus bloques antes de implementarse; los cuerpos v5.1 de cinco booleanos quedan históricos. Sin hardware no hay cumplimiento manual del objetivo de pasos.
## Contrato vigente P01.A · v6.0 · 2026-11-28

E01–E12 están IMPLEMENTED en backend; su integración Android está pendiente. Esta sección sustituye sus descripciones preliminares incompatibles. Prefijo real `/api/v1`. No se emiten eventos FCM todavía; los eventos previstos quedan para su etapa.

**Membresía:** JWT válido, cuenta activa, rol exigido y existencia de invitación con `consumed_by = user.id`, `consumed_at != null`, `revoked_at = null` y rol coincidente. Las cuentas anteriores no autorizadas quedan fuera de P01; su login no cambia. El rol se valida mediante `require_roles`. El catálogo solo contiene entrenadores con esa misma membresía.

**DTO públicos definitivos:**
- `PublicMember`: `id UUID`, `name string`, `username string`. Sin email, métricas ni datos de autenticación.
- `RequestResponse`: `id UUID`, `athlete PublicMember`, `trainer PublicMember`, `status PENDING|ACCEPTED|REJECTED|CANCELLED`, `created_at datetime UTC`, `resolved_at datetime UTC|null`.
- `RelationshipResponse`: `id UUID`, `athlete PublicMember`, `trainer PublicMember`, `started_at datetime UTC`, `ended_at datetime UTC|null`, `ended_by UUID|null`, `end_reason PARTICIPANT|ACCOUNT_DEACTIVATED|null`.
- `CurrentCoaching`: `relationship RelationshipResponse|null`. Sin vínculo devuelve HTTP 200 con `{"relationship":null}`.

| ID | Método/ruta | Entrada | Respuesta / efecto |
|---|---|---|---|
| E01 | GET /trainers | query opcional string ≤100 | 200 PublicMember[]; sin filtro catálogo completo; espacios externos y @ inicial normalizados; nombre/username parcial sin comodines aportados por cliente o UUID exacto; orden username/id; [] válido |
| E02 | GET /trainers/{trainer_id} | UUID | 200 PublicMember activo autorizado |
| E03 | POST /coaching/requests | {"trainer_id":"00000000-0000-4000-8000-000000000001"}; extras prohibidos | 201 RequestResponse; crea PENDING |
| E04 | GET /coaching/requests/sent | Sin cuerpo | 200 RequestResponse[] propios; fecha descendente/id |
| E05 | GET /coaching/requests/received | Sin cuerpo | 200 RequestResponse[] destinatario; fecha descendente/id |
| E06 | POST /coaching/requests/{id}/accept | UUID, sin cuerpo | 200 RequestResponse ACCEPTED; crea vínculo atómicamente; consultar vínculo mediante E09/E10 |
| E07 | POST /coaching/requests/{id}/reject | UUID, sin cuerpo | 200 RequestResponse REJECTED |
| E08 | POST /coaching/requests/{id}/cancel | UUID, sin cuerpo | 200 RequestResponse CANCELLED |
| E09 | GET /coaching/me | Sin cuerpo | 200 CurrentCoaching |
| E10 | GET /coaching/athletes | Sin cuerpo | 200 RelationshipResponse[] activos propios; orden started_at/id |
| E11 | GET /coaching/athletes/{athlete_id} | UUID | 200 RelationshipResponse activo propio; atleta público mínimo |
| E12 | POST /coaching/relationships/{id}/end | UUID, sin cuerpo | 200 RelationshipResponse terminado; conserva historial |

Roles: E01–E04/E08/E09 ATHLETE; E05–E07/E10/E11 TRAINER; E12 ambos participantes. E02 es ATHLETE. Toda mutación revalida membresía/estado después del bloqueo. Solo PENDING admite resolución; solo vínculo activo admite finalización.

**Errores:** envoltura existente `{"error":{"code":"PENDING_REQUEST_EXISTS","message":"La operación entra en conflicto con el estado actual.","details":[]}}`.
401 `UNAUTHENTICATED` para JWT ausente/inválido/expirado o cuenta inactiva; 403 `FORBIDDEN` para rol y `MEMBERSHIP_REQUIRED` para miembro no autorizado; 404 `TRAINER_NOT_FOUND`, `REQUEST_NOT_FOUND`, `ATHLETE_NOT_FOUND`, `RELATIONSHIP_NOT_FOUND` para inexistencia o acceso ajeno; 409 `PENDING_REQUEST_EXISTS`, `ACTIVE_RELATIONSHIP_EXISTS`, `REQUEST_NOT_PENDING`, `RELATIONSHIP_NOT_ACTIVE`; 422 `VALIDATION_ERROR`; 503 `SERVICE_UNAVAILABLE` para fallo de persistencia. No se expone existencia de solicitudes/vínculos ajenos.

Ejemplo de vínculo:
```json
{"id":"00000000-0000-4000-8000-000000000003","athlete":{"id":"00000000-0000-4000-8000-000000000001","name":"Atleta de ejemplo","username":"atleta_ejemplo"},"trainer":{"id":"00000000-0000-4000-8000-000000000002","name":"Entrenador de ejemplo","username":"coach_ejemplo"},"started_at":"2026-11-28T07:00:00Z","ended_at":null,"ended_by":null,"end_reason":null}
```

## P02.A · Backend de rutinas diarias · 28-11-2026

P01 integrado por PR #5, merge `50bf766b7af4012177c827daefedd2494688242e`; sus comprobaciones manuales finales fueron confirmadas por el usuario. P02.A implementado localmente, sin commit ni push. Android, Room, FCM y aceptación conjunta P02 siguen pendientes.

Validación PostgreSQL aislada: suite completa **125 PASS, 0 FAIL, 1 SKIP**; **35 casos nuevos** de rutinas. La omisión preexistente evita downgrade global de una base test poblada; el upgrade/downgrade de P02 sí se verificó en esquema transaccional aislado de fittrack_test. Alembic current/heads/check: c602routines01 y sin diferencias. Prueba HTTP TCP real adicional **1 PASS**, independiente de la suite: Uvicorn con fixtures en fittrack_test verificó creación 201, detalle/cumplimiento 200, ausencia de JWT 401 y rol incorrecto 403; health/OpenAPI 200. No se contabilizan reejecuciones como casos nuevos.

Desarrollo: pg_dump custom validado mediante lectura completa con pg_restore, SHA-256 y ACL privada; respaldo fuera del repositorio en FitTrack-references/private-backups. Migración b601coaching01 → c602routines01 aplicada tras aprobar pruebas. Comparación de contenido anterior/posterior preservó exactamente 8 usuarios, 10 invitaciones, 3 solicitudes y 1 vínculo. Alembic check satisfactorio. FastAPI actualizado conserva 127.0.0.1:8000. No se modificó Android ni se ejecutaron sus pruebas.

La cobertura visual y accesibilidad integral permanecen parciales; HTTPS AWS y futuras integraciones no se acreditan por estas pruebas.
## Contrato vigente P02.A · E13–E17 y E26

Este apartado sustituye los ejemplos preliminares de rutinas anteriores. E01–E12 se conservan; E18 (Deshacer) no se implementa. E26 era un identificador libre.

| ID | Método y ruta /api/v1 | Entrada | Resultado |
|---|---|---|---|
| E13 | GET /routines | scheduled_date opcional; athlete_id opcional solo TRAINER | 200 RoutineResponse[]; vacío [] confirmado |
| E14 | GET /routines/{id} | UUID rutina | 200 RoutineResponse |
| E15 | POST /routines | CreateRoutine | 201 tras commit |
| E16 | PUT /routines/{id} | UpdateRoutine completo + expected_revision | 200 confirmado |
| E17 | DELETE /routines/{id} | query expected_revision entero >=1 obligatorio | 204 sin cuerpo tras borrado lógico |
| E26 | POST /routines/{id}/complete | Sin cuerpo (se rechaza cualquier cuerpo) | 200 con `RoutineResponse` y `X-Routine-Completion-Created` |

E26 envía `X-Routine-Completion-Created: true` cuando la transacción crea el cumplimiento y `false` cuando ya existía. El servidor determina el valor bajo el bloqueo de la operación y envía la cabecera después de confirmar la transacción. Un reintento idempotente conserva cuerpo, revisión y `completed_at`. Los clientes anteriores pueden seguir leyendo el mismo JSON. Los clientes con vibración confirman el cumplimiento sin emitir un pulso si la cabecera está ausente o es inválida.

CreateRoutine: athlete_id UUID, scheduled_date YYYY-MM-DD, name 1–100, muscle_group 1–100, level 1–50, duration_minutes entero 1–1440, exercises 1–100 elementos. Textos recortados y no vacíos; enteros estrictos (booleanos rechazados). ExerciseInput: name 1–100, sets 1–100, repetitions 1–1000, position 0–99; posiciones únicas consecutivas desde cero, ordenadas en respuesta. Son límites técnicos adoptados al no existir máximos previos. Campos adicionales rechazados; trainer_id no admitido. UpdateRoutine contiene los mismos campos editables, sin athlete_id y con expected_revision >=1: no cambia identidad ni vínculo.

RoutineResponse: id UUID, relationship_id UUID, athlete/trainer PublicMember {id,name,username}, scheduled_date, name, muscle_group, level, duration_minutes, status, completed_at nullable, created_at, updated_at, revision y exercises [{id,name,sets,repetitions,position}]. UUID completos, JSON snake_case, instantes UTC. Estado derivado: COMPLETED si hay cumplimiento; en otro caso SCHEDULED futuro, PENDING hoy, MISSED pasado. No se guarda status redundante.

Listado TRAINER: asignaciones propias no eliminadas, actuales e históricas; ATHLETE: solo del vínculo activo. Orden fecha descendente y UUID; ejercicios por posición. Cargas selectin y consulta agrupada de identidades evitan N+1; listo para futura caché Room, sin implementarla.

Errores con envoltura existente: 401 UNAUTHENTICATED, 403 FORBIDDEN/MEMBERSHIP_REQUIRED, 404 ROUTINE_NOT_FOUND (ajeno/eliminado/revocado), 409 ROUTINE_DATE_CONFLICT, RELATIONSHIP_NOT_ACTIVE, ROUTINE_NOT_EDITABLE, ROUTINE_NOT_DELETABLE, ROUTINE_NOT_COMPLETABLE y VERSION_CONFLICT; 422 VALIDATION_ERROR; 503 SERVICE_UNAVAILABLE. Una fecha ocupada no sobrescribe historial. No se reintentan mutaciones automáticamente.

Ejemplo ficticio de creación:
```json
{"athlete_id":"00000000-0000-4000-8000-000000000001","scheduled_date":"2026-12-02","name":"Pierna","muscle_group":"Pierna","level":"Intermedio","duration_minutes":45,"exercises":[{"name":"Sentadillas","sets":3,"repetitions":12,"position":0}]}
```

ROUTINE_ASSIGNED tendrá su punto de integración tras commit de E15. No hay envío FCM ni notification_outbox en P02.A.

### Reglas vigentes P02.A (prevalecen sobre reasignación y eliminación históricas)

Día operativo centralizado en America/Merida, independiente del SO y de la fecha UTC; scheduled_date es DATE local ISO, auditoría TIMESTAMPTZ serializada UTC. Crear solo hoy/futuro, con membresías activas/autorizadas y vínculo activo propio. Una rutina no eliminada por atleta/fecha, incluso entre vínculos históricos. Propietario y relación originales inmutables: no hay reasignación, plantillas ni recurrencia.

Editar/reemplazar ejercicios o borrar lógicamente solo rutina actual/futura, sin cumplimiento y con vínculo activo. DELETE libera fecha; no borra historial ni ejercicios. Relación terminada revoca lectura/cumplimiento del atleta; entrenador conserva consulta histórica propia. Nuevo vínculo, incluso con mismo entrenador, no reactiva asignaciones previas; fecha ocupada histórica devuelve conflicto.

Cumplimiento independiente de hábitos: únicamente atleta asignado, fecha igual al día servidor, recurso no eliminado y vínculo activo. POST repetido válido conserva completed_at, revisión y una única fila. Es declaración del atleta, sin verificación física. Entrenador no completa, y rutina completada no se edita ni elimina.

Mutaciones comparten advisory lock transaccional coaching 61001; desactivación mantiene orden cupo 60001/60002 → coaching 61001 → filas. Rutinas no adquieren locks de cupo. Se revalidan membresía, vínculo y revisión después del lock; commit precede al éxito. Índice único parcial y FK compuesta protegen invariantes entre procesos. PUT/DELETE usan expected_revision; cumplimiento incrementa revisión solo una vez. Conflictos SQL conocidos se traducen sin exponer trazas.
