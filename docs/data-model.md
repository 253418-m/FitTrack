# Modelo relacional de FitTrack

## P04.A · Modelo Room privado Android
Esquema local versión 1 exportado en app/schemas/com.upchiapas.fittrack.core.database.RoutineDatabase/1.json. cached_routines: PK(ownerId,id), vínculo/entrenador/fecha/revisión/estado/syncedAt y payload público E14 sin ejercicios. cached_exercises: PK(ownerId,routineId,id), posición única por propietario/rutina, FK compuesta a rutinas ON DELETE CASCADE. routine_sync: PK(ownerId), vínculo/entrenador, fecha real de sincronización y relación pública. Cero metadatos significa nunca sincronizado; metadatos sin filas significa snapshot vacío confirmado. DAO reemplaza rutinas/ejercicios/metadatos en una transacción y elimina obsoletos; lectura propia transaccional, limpieza por cuenta y global de logout. No almacena tokens, contraseñas, correos privados ni invitaciones; PostgreSQL no cambia.


## P03.A · daily_habits vigente
Nueva tabla daily_habits en f605habits01 (padre e604reviews01): id UUID PK, athlete_id UUID FK users RESTRICT, habit_date DATE, water_completed/sleep_completed/stretching_completed BOOLEAN, steps INTEGER, revision INTEGER, created_at/updated_at TIMESTAMPTZ UTC; todos NOT NULL. UNIQUE(athlete_id,habit_date), CHECK steps>=0 y revision>0. El índice único sirve a consultas por atleta/fecha; no hay contadores redundantes de progreso ni racha. DELETE físico solo hoy con UUID/revisión; nueva instancia obtiene otro UUID (protección ABA). Downgrade bloqueado si contiene registros; prueba de ida/vuelta solo en esquema aislado sin datos. Las entidades PLANNED de hábitos del archivo histórico quedan sustituidas por esta tabla de cuatro hábitos. Tablas previas intactas.

## Implementación R3.2 · e604reviews01 · 28-11-2026

trainer_reviews: UUID PK; athlete_id/trainer_id FK users RESTRICT; rating INTEGER NOT NULL CHECK 1–5; participantes distintos; UNIQUE por pareja mediante índice; comment VARCHAR(500) nullable; created_at/updated_at TIMESTAMPTZ. Índice trainer_id/updated_at/id soporta paginación. Sin contadores/promedios almacenados. Metadata registrada en Alembic.

Upgrade aplicado en fittrack_test y fittrack_dev después de pruebas y respaldo custom privado verificado mediante lectura completa pg_restore, SHA-256 y ACL efectiva. Comparación íntegra de nueve tablas preservó usuarios8/invitaciones10/solicitudes3/relaciones1/rutinas1/ejercicios2/cumplimientos0/capacidades3/auditorías0. trainer_reviews vacía en desarrollo; Carlos–Luis intactos. Ambas bases e604reviews01 y check sin diferencias.

Downgrade focalizado hasta d603direct02 probado en esquema aislado vacío; bloqueado explícitamente si existen opiniones, sin cruzar frontera d603direct01. No se modificaron migraciones previas.

## Corrección R3.1.1 · d603direct02 · 28-11-2026

Nueva revisión incremental sin modificar d603direct01: ck_routine_cancellation exige ambos campos nulos o fecha y motivo no nulo RELATIONSHIP_ENDED; evita UNKNOWN aceptado por PostgreSQL. Metadata consistente. Auditoría previa: cero incompatibles en ambas bases. Upgrade y downgrade focalizado solo entre d603direct01/d603direct02 probados en fittrack_test; historial anterior permanece bloqueado. Desarrollo actualizado tras respaldo custom privado verificado con pg_restore, SHA-256 y ACL; comparación íntegra de filas confirma preservación. cancelled_at se normaliza UTC; deleted_at sigue independiente.

## Implementación R3.1 · d603direct01 · 28-11-2026

Aplicada en fittrack_test y fittrack_dev; nuevo head único d603direct01. trainer_capacities y coaching_audit persistidos; retirement_reason audita retiro de PENDING. Nuevos campos de cancelación/índice parcial y CHECK de niveles. Nuevos TRAINER reciben capacidad 10 dentro del registro autorizado sin cambiar auth externo. Downgrade explícitamente bloqueado por pérdida de información; upgrade y check aprobados en esquema aislado, sin downgrade desarrollo.

Preflight desarrollo: 8 usuarios, 10 invitaciones, 3 solicitudes resueltas (ninguna pendiente), 1 vínculo activo, 1 rutina Principiante, 2 ejercicios, 0 cumplimientos, 2 entrenadores activos autorizados. Ocupación máxima 1; cero rutinas actuales/futuras de vínculos terminados. No requirió reconciliación histórica. Respaldo custom privado fuera del repositorio, lectura completa pg_restore, SHA-256 y ACL restringida verificados. Comparación de todos los campos anteriores por fila confirmó preservación, no solo conteos; Carlos–Luis intactos.

El modelo objetivo siguiente es ahora operativo para R3.1; trainer_reviews permanece pendiente R3.2.

## Modelo objetivo v6.1 y migración · R3.0 · 28-11-2026

Diseño PLANNED, ninguna migración creada/aplicada en R3.0; revisión implementada c602routines01. Se comprobó en modelo existente que las tablas se llaman routines, exercises y routine_completions; propietario original deriva de trainer_athletes.

R3.1 incremental posterior a c602routines01:
- Añadir capacidad individual por entrenador (propuesta trainer_capacities: trainer_id UUID PK/FK users, capacity entero>=0 default10, updated_at UTC). Ocupados por COUNT de vínculos activos, disponibles derivados; roles/autorización en servicio. No bajar bajo ocupación.
- Mantener trainer_athletes y unicidad parcial por atleta activo; ampliar motivos de finalización con TRAINER_CHANGED/ADMINISTRATIVE. Operador administrativo no se atribuye al atleta: ended_by null, motivo y auditoría CLI privada con identidad real del operador.
- Mantener trainer_requests íntegra; PENDING pasa a CANCELLED con resolved_at y razón de retiro auditable en migración; resueltas intactas. No crear vínculos desde pendientes. Servicio retirado devuelve 410 y no puede eludir capacidad.
- routines agrega cancelled_at TIMESTAMPTZ nullable, cancellation_reason nullable; CHECK ambos nulos o ambos presentes con motivo admitido. Propietario, FK compuesta atleta/vínculo y ejercicios intactos. Índice único parcial (athlete_id,scheduled_date) WHERE deleted_at IS NULL AND cancelled_at IS NULL. Cancelación solo hoy/futuro no completado; misma transacción de fin/cambio; revisión aumenta.
- Auditar niveles históricos antes de CHECK level IN ('Principiante','Intermedio','Avanzado'). Si existen incompatibles, bloquear esa restricción hasta decisión explícita de compatibilidad; no cambiar valores arbitrariamente. API puede rechazar escrituras nuevas inválidas mientras se resuelve historial.
- Preflight R3.1 adicional: identificar rutinas no eliminadas de hoy o fechas futuras ligadas a relaciones ya terminadas y comprobar si el índice único actual bloquea nuevas asignaciones para esas fechas. Definir reconciliación explícita preservando rutinas y ejercicios (p. ej. cancelación histórica solo con motivo verificable); no inventar cancelled_at retroactivo ni modificar datos durante R3.0. Ocupación >10 también requiere ajuste autorizado previo, sin desvinculación automática.

R3.2 incremental sobre R3.1: trainer_reviews (id UUID PK, athlete_id/trainer_id FK users RESTRICT, rating entero, comment nullable varchar500, created_at/updated_at TIMESTAMPTZ). UNIQUE(athlete_id,trainer_id), CHECK rating 1–5, participantes distintos, longitud comentario<=500; índice trainer_id/updated_at/id para listado. Promedio y conteo por agregación real, no contadores almacenados. Elegibilidad se verifica con routine_completions→routines→trainer_athletes original y vínculo activo; identidad autor viene del JWT.

Estrategia: respaldo privado pg_dump verificable/ACL fuera del repo, verificar current_database, revisión y único head; upgrade/downgrade y restricciones/concurrencia exclusivamente fittrack_test. Solo tras pruebas y respaldo aplicar upgrade a fittrack_dev; nunca downgrade desarrollo. Comparar registros previos/posteriores, incluidos Carlos–Luis, invitaciones, solicitudes, ejercicios y cumplimientos. Resoluciones de PENDING y cancelaciones deben quedar auditadas como transición, no destrucción.

Concurrencia: locks globales de cupo 60001/60002 cuando necesarios → coaching 61001 → filas; mismo orden en CLI capacidad/desactivación, asignación/cambio y rutinas. Bajo lock revalidar miembros, ocupación, vínculo esperado y revisión; carrera con completar/editar/eliminar se serializa. Commit antes de éxito; rollback conserva vínculo anterior. Ver [decisiones técnicas](decisions.md) y [contrato objetivo](api-contract.md).

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

**Estado:** la etapa 03 añadió el modelo SQLAlchemy y la migración Alembic `bd7cce2c8602` únicamente para `users`. Se aplicó y comprobó en PostgreSQL 18.6 local sobre `fittrack_dev` y `fittrack_test`, con roles propietarios separados y sin acceso cruzado. Las restantes entidades siguen planificadas. Desarrollo y pruebas usarán PostgreSQL local/aislado; producción usará PostgreSQL dentro de la misma EC2 que FastAPI, nunca RDS.

`users`: UUID generado por servidor; `username` y `email` únicos en base y normalizados por API; `name` no único; `password_hash` Argon2id; `role` limitado por CHECK a `ATHLETE` o `TRAINER`; `created_at` y `updated_at` son `TIMESTAMPTZ` UTC asignados por servidor. No se ejecuta `create_all` ni migración al importar la aplicación.

| Entidad | Clave y campos propuestos | Relaciones y restricciones |
|---|---|---|
| `users` | `id UUID PK`, `username`, `name`, `email`, `password_hash`, `role`, `created_at`, `updated_at` | Username y correo únicos normalizados; rol `ATHLETE/TRAINER`; hash nunca en API. |
| `trainer_requests` | `id UUID PK`, `athlete_id FK`, `trainer_id FK`, `status`, `created_at`, `resolved_at?` | Índices por participantes/estado; transición terminal. Índice parcial para una pendiente por atleta si se aprueba. |
| `trainer_athletes` | `id UUID PK`, `trainer_id FK`, `athlete_id FK`, `started_at`, `ended_at?`, `ended_by? FK` | Un entrenador tiene muchos vínculos; índice único parcial por atleta donde `ended_at IS NULL`. Historial conservado. |
| `routines` | `id UUID PK`, `trainer_athlete_id FK`, `name`, `muscle_group`, `level`, `duration_min`, `created_at`, `updated_at`, `deleted_at?` | Propietario y atleta se derivan del vínculo; duración positiva; exactamente un vínculo. |
| `exercises` | `id UUID PK`, `routine_id FK`, `name`, `sets`, `repetitions`, `position` | Series/repeticiones positivas, posición no negativa y única por rutina; al menos uno por rutina validado en transacción. |

La API validará roles, propiedad, vínculo activo y fechas. Aceptación de solicitud/vínculo, desvinculación, asignación y CRUD de rutina serán transaccionales; restricciones de PostgreSQL resolverán carreras de aceptación. No duplicar contadores ni IDs de dueño en rutinas. Reasignar dentro de rutinas del mismo entrenador; terminar vínculo revocará acceso del atleta según política propuesta. La eliminación lógica requiere aprobación de la estrategia Deshacer.

Datos Android: DataStore de sesión con ID, rol y token cifrado por Keystore; DataStore de hábitos con ID de usuario, fecha local e IDs de hábitos completados. La calculadora permanece en memoria. No almacenar contraseñas, rutinas remotas ni métricas del atleta en la cuenta entrenador.

## Extensión v5.0 propuesta, sin migración actual

| Entidad | Campos propuestos | Regla |
|---|---|---|
| device_registrations | id, user_id, installation_id, registration_token, is_active, created_at, updated_at | Instalación ligada a usuario autenticado; evitar registros activos duplicados; desvincular al logout. |
| notification_outbox | id, recipient_id, event_type, resource_id, status, attempts, created_at, next_attempt_at, processed_at | Registrar en transacción de negocio; procesar después de commit; reintentos controlados. |

Plan histórico v5.0: siete entidades principales en PostgreSQL y hábitos locales; queda sustituido para la propuesta v5.1. DataStore conserva preferencias y datos auxiliares del sensor; no almacenar biometría. Estas dos entidades son propuestas técnicas, no tablas existentes.

## Modelo objetivo v5.1 propuesto — sin migraciones nuevas

**Fecha:** 27-11-2026. La afirmación histórica de siete entidades y hábitos solo DataStore queda sustituida para el alcance propuesto. **Solo `users` está implementada** mediante Alembic `bd7cce2c8602`. Las demás tablas necesitan aprobación, migraciones futuras y pruebas PostgreSQL. `notification_outbox` es decisión técnica propia, no exigencia literal docente. [Procesos](business-processes.md) · [API](api-contract.md).

| Entidad y estado | Propósito y campos propuestos | Claves, reglas, propiedad y eliminación |
|---|---|---|
| `users` IMPLEMENTED | UUID, username/name/email, hash, role, tiempos UTC | PK UUID; UNIQUE username/email; CHECK rol; no exponer hash. |
| `trainer_requests` PLANNED | UUID, athlete_id, trainer_id, status, created_at, resolved_at | FK users, CHECK estado, índices actor/estado, pendiente única por atleta por aprobar; historial, sin borrado físico ordinario. |
| `trainer_athletes` PLANNED | UUID, trainer_id, athlete_id, started_at, ended_at, ended_by | FK users; UNIQUE parcial atleta con ended_at NULL; relación histórica; acceso solo participantes. |
| `routines` PLANNED | UUID, trainer_athlete_id, nombre/grupo/nivel/duración, tiempos, deleted_at opcional | FK vínculo; duración positiva; propietario entrenador del vínculo; eliminación lógica solo si se aprueba Deshacer. |
| `exercises` PLANNED | UUID, routine_id, nombre, series, repeticiones, posición | FK rutina, CHECK positivos, UNIQUE (routine_id,position); eliminar junto a rutina según política. |
| `device_registrations` PLANNED | UUID, user_id, installation_id, registration_token protegido, active, tiempos | FK users, UNIQUE instalación activa, índice user_id; desasociar logout; nunca publicar token. |
| `notification_outbox` PROPOSED | UUID, recipient_id, event_type, resource_id, status, attempts, next_attempt_at, processed_at | FK destinatario, índices estado/fecha; reintentos tras commit; política de retención pendiente. |
| `contact_messages` · P06.A | `id UUID`, `sender_id UUID` FK a `users.id` con `RESTRICT` e índice, `sender_name VARCHAR(100)`, `sender_email VARCHAR(254)`, `subject VARCHAR(120)`, `message VARCHAR(2000)`, `created_at TIMESTAMPTZ` | Campos obligatorios. Asunto y mensaje deben contener caracteres distintos de espacios. Identidad e instantáneas derivadas de la cuenta autenticada. Retención D07. Migración incremental `g606contact01` con downgrade protegido si hay mensajes. |
| `daily_habits` PLANNED | UUID, user_id FK, local_date DATE, time_zone IANA, cinco booleanos, observed_steps no negativo, steps_source, version, created_at/updated_at TIMESTAMPTZ | UNIQUE (user_id,local_date), CHECK pasos≥0, CHECK versión>0; solo atleta propietario; PUT completo con versión, DELETE propio con versión; DELETE físico propio aprobado D04, comprobando UUID de instancia y versión. |

La propuesta de un registro por día evita tablas por cada hábito fijo. Las marcas de auditoría usan UTC; `local_date` se calcula con la zona IANA validada del atleta, nunca se equipara a la fecha UTC. El servidor obtiene `user_id` del JWT verificado. No almacenar lecturas crudas indefinidamente ni contadores de racha duplicados; derivarlos del historial confirmado. En P03 el cumplimiento manual y los pasos observados son datos distintos; la API decide el estado confirmado. No existe `routine_completions` en el MVP prioritario.

```mermaid
erDiagram
 USERS ||--o{ TRAINER_REQUESTS : athlete
 USERS ||--o{ TRAINER_REQUESTS : trainer
 USERS ||--o{ TRAINER_ATHLETES : athlete
 USERS ||--o{ TRAINER_ATHLETES : trainer
 TRAINER_ATHLETES ||--o{ ROUTINES : assigns
 ROUTINES ||--|{ EXERCISES : contains
 USERS ||--o{ DAILY_HABITS : owns
 USERS ||--o{ CONTACT_MESSAGES : sends
 USERS ||--o{ DEVICE_REGISTRATIONS : uses
 USERS ||--o{ NOTIFICATION_OUTBOX : receives
```

### Modelo local Room propuesto — SQLite, separado de PostgreSQL

`cached_routines`: clave compuesta `(owner_user_id,routine_id)`, vínculo/entrenador visibles, campos de lista/detalle, `last_authorized_at`, `last_synced_at`. `cached_exercises`: clave `(owner_user_id,routine_id,exercise_id)`, posición y datos de ejercicio; FK compuesta a rutina y borrado en cascada local. DAO consulta por dueño, sustituye lista/ejercicios autorizados en transacción y elimina al logout/revocación. Migraciones Room versionadas; pruebas de DAO, esquema, aislamiento y sustitución. La API/PostgreSQL es fuente de verdad; Room es copia. `owner_user_id` procede de sesión protegida, nunca de un campo arbitrario de UI.

```mermaid
erDiagram
 CACHED_ROUTINES ||--o{ CACHED_EXERCISES : contains
```

**Corrección 03.R.2.1:** `daily_habits` ausente significa día sin registro, no error. DELETE del propio día deja ausencia y obliga a recalcular rachas; se aplica borrado físico D04 con identidad de instancia y versión, sin reutilizar UUID al recrear. Las observaciones de pasos son valores absolutos de la fuente activa, no incrementos para sumar entre dispositivos; cambio de fuente requiere recarga y confirmación. En Room, `last_synced_at` expresa antigüedad, **no autorización**. Acceso offline exige sesión local protegida y JWT vigente; no hay permiso extra de 24 horas. La expiración bloquea lectura privada. Solo `users` tiene migración aplicada.

## Modelo vigente v6.0

**Implementado:** users agrega is_active boolean NOT NULL DEFAULT true (todos los usuarios previos permanecen activos). gym_invitations: id UUID PK; code_hash SHA-256 hex(64) UNIQUE NOT NULL; role ATHLETE/TRAINER con CHECK e índice; created_at/expires_at timestamptz requeridos; revoked_at/consumed_at opcionales; consumed_by UUID FK users ON DELETE RESTRICT. CHECK: expiración posterior a creación, consumed_at/consumed_by simultáneos, no revocada y consumida a la vez. No existe código en texto claro en tabla. Una transacción consume invitación y crea usuario; rollback conserva la reserva. Migración incremental a600invites01 sobre bd7cce2c8602; solo probada/aplicada en fittrack_test.

**Planificado:** routines añade scheduled_date y unicidad atleta/fecha; routine_completions representa cumplimiento independiente (una por rutina, autorización por atleta asignado; historial consultable por entrenador propietario). daily_habits se reduce a water/sleep/stretch y walk_completed derivado de pasos >=8000; meta 3/4. No se almacenan lecturas crudas indefinidamente. Diseño de observación idempotente por cuenta/fecha/dispositivo, revisión optimista y dispositivo activo pendiente del bloque de hardware/API; no sumar contadores entre dispositivos.

El inventario remoto objetivo pasa de 9 a 11 entidades: se agregan gym_invitations y routine_completions; solo users y gym_invitations están implementadas. La eliminación física D04 de hábitos conserva UUID de instancia/versión; no se aplica automáticamente al historial de rutinas. Desactivar no elimina usuarios, relaciones ni asignaciones. Futuras autorizaciones retirarán recursos de cuentas inactivas y conservarán historial del entrenador propietario según reglas del bloque de coaching/rutinas, pendientes de concretar y probar.
## Modelo vigente P01.A · 2026-11-28

Migración incremental `b601coaching01` posterior a `a600invites01`, aplicada y comprobada en fittrack_test y fittrack_dev. `trainer_requests` y `trainer_athletes` pasan a IMPLEMENTED. No se modificaron migraciones anteriores.

`trainer_requests`: id UUID PK; athlete_id y trainer_id UUID FK users RESTRICT, NOT NULL y distintos; status VARCHAR(9) NOT NULL; created_at TIMESTAMPTZ NOT NULL; resolved_at TIMESTAMPTZ nullable. CHECK de cuatro estados, resolución nula si y solo si PENDING y resolución no anterior a creación. Índices actor/estado; UNIQUE parcial athlete_id WHERE status='PENDING'.

`trainer_athletes`: id UUID PK; athlete_id y trainer_id FK users RESTRICT NOT NULL distintos; started_at TIMESTAMPTZ NOT NULL; ended_at TIMESTAMPTZ nullable; ended_by UUID FK users RESTRICT nullable; end_reason VARCHAR(19) nullable. UNIQUE parcial athlete_id WHERE ended_at IS NULL; índice trainer_id/ended_at. CHECK de fechas y finalización: activo sin ended_by/motivo; PARTICIPANT exige ended_by de uno de los participantes; ACCOUNT_DEACTIVATED exige ended_by NULL.

Cardinalidades: usuario atleta tiene muchas solicitudes/vínculos históricos pero solo una solicitud pendiente y un vínculo activo; entrenador admite muchos atletas. No hay borrado ni reactivación ordinarios: cada nuevo vínculo obtiene UUID nuevo. La desactivación conserva historial, cancela pendientes y finaliza activos atómicamente. No se crea actor ADMIN. Autorización mediante invitación consumida y cuenta activa; propiedad del recurso se verifica en servidor. El [contrato definitivo](api-contract.md) especifica DTO sin datos privados.

## P02.A · Backend de rutinas diarias · 28-11-2026

P01 integrado por PR #5, merge `50bf766b7af4012177c827daefedd2494688242e`; sus comprobaciones manuales finales fueron confirmadas por el usuario. P02.A implementado localmente, sin commit ni push. Android, Room, FCM y aceptación conjunta P02 siguen pendientes.

Validación PostgreSQL aislada: suite completa **125 PASS, 0 FAIL, 1 SKIP**; **35 casos nuevos** de rutinas. La omisión preexistente evita downgrade global de una base test poblada; el upgrade/downgrade de P02 sí se verificó en esquema transaccional aislado de fittrack_test. Alembic current/heads/check: c602routines01 y sin diferencias. Prueba HTTP TCP real adicional **1 PASS**, independiente de la suite: Uvicorn con fixtures en fittrack_test verificó creación 201, detalle/cumplimiento 200, ausencia de JWT 401 y rol incorrecto 403; health/OpenAPI 200. No se contabilizan reejecuciones como casos nuevos.

Desarrollo: pg_dump custom validado mediante lectura completa con pg_restore, SHA-256 y ACL privada; respaldo fuera del repositorio en FitTrack-references/private-backups. Migración b601coaching01 → c602routines01 aplicada tras aprobar pruebas. Comparación de contenido anterior/posterior preservó exactamente 8 usuarios, 10 invitaciones, 3 solicitudes y 1 vínculo. Alembic check satisfactorio. FastAPI actualizado conserva 127.0.0.1:8000. No se modificó Android ni se ejecutaron sus pruebas.

La cobertura visual y accesibilidad integral permanecen parciales; HTTPS AWS y futuras integraciones no se acreditan por estas pruebas.
## Modelo implementado P02.A · c602routines01

routines: id UUID PK; trainer_athlete_id + athlete_id FK compuesta hacia trainer_athletes(id,athlete_id), con índice único de identidad en el vínculo; scheduled_date DATE; name varchar100, muscle_group varchar100, level varchar50, duration_min entero 1–1440, revision >0; created_at/updated_at UTC; deleted_at nullable. UNIQUE parcial (athlete_id,scheduled_date) WHERE deleted_at IS NULL; índice vínculo/fecha. La duplicación athlete_id está protegida relacionalmente y no puede divergir del vínculo. Propietario deriva del vínculo persistido, sin trainer_id del cliente.

exercises: UUID PK, routine_id FK RESTRICT, nombre no vacío, sets 1–100, repetitions 1–1000, position >=0; índice único (routine_id,position). La aplicación exige 1–100 ejercicios y posiciones consecutivas; rutina y reemplazo de ejercicios se guardan en una sola transacción. routine_completions: UUID PK, routine_id FK UNIQUE RESTRICT, completed_at UTC; no duplica atleta ni contadores. Borrado lógico conserva historial; no aplica DELETE físico D04 de hábitos.

La migración incremental no modifica revisiones previas. Modelo metadata registrado en Alembic. Restricciones, rollback, upgrade/downgrade aislado y ausencia de diferencias autogeneradas comprobados.

### Reglas vigentes P02.A (prevalecen sobre reasignación y eliminación históricas)

Día operativo centralizado en America/Merida, independiente del SO y de la fecha UTC; scheduled_date es DATE local ISO, auditoría TIMESTAMPTZ serializada UTC. Crear solo hoy/futuro, con membresías activas/autorizadas y vínculo activo propio. Una rutina no eliminada por atleta/fecha, incluso entre vínculos históricos. Propietario y relación originales inmutables: no hay reasignación, plantillas ni recurrencia.

Editar/reemplazar ejercicios o borrar lógicamente solo rutina actual/futura, sin cumplimiento y con vínculo activo. DELETE libera fecha; no borra historial ni ejercicios. Relación terminada revoca lectura/cumplimiento del atleta; entrenador conserva consulta histórica propia. Nuevo vínculo, incluso con mismo entrenador, no reactiva asignaciones previas; fecha ocupada histórica devuelve conflicto.

Cumplimiento independiente de hábitos: únicamente atleta asignado, fecha igual al día servidor, recurso no eliminado y vínculo activo. POST repetido válido conserva completed_at, revisión y una única fila. Es declaración del atleta, sin verificación física. Entrenador no completa, y rutina completada no se edita ni elimina.

Mutaciones comparten advisory lock transaccional coaching 61001; desactivación mantiene orden cupo 60001/60002 → coaching 61001 → filas. Rutinas no adquieren locks de cupo. Se revalidan membresía, vínculo y revisión después del lock; commit precede al éxito. Índice único parcial y FK compuesta protegen invariantes entre procesos. PUT/DELETE usan expected_revision; cumplimiento incrementa revisión solo una vez. Conflictos SQL conocidos se traducen sin exponer trazas.
