# Procesos de negocio · FitTrack v6.1

## P10.B.1 · Rutinas en Hoy

Los procesos deportivos de rutinas y hábitos comparten la vista Hoy. Desde el detalle, el atleta confirma ejercicios. El servicio completa la rutina al confirmar el último y registra un solo cumplimiento. La rutina cancelada o eliminada queda fuera de Hoy según la visibilidad vigente. La meta de hábitos y su seguimiento semanal conservan las reglas actuales.

## P09.G · Incorporación por PN04

En el código actualizado, ADMIN registra una cuenta deportiva por E36. La persona activa su cuenta en web y luego usa el Login común. Una cuenta pendiente ya ocupa plaza y las invitaciones históricas dejan de reservarla. La autorización para P01, P02 y P03 consulta la evidencia persistida. Los usuarios históricos mantienen su identidad y sus derechos previos. [Historias y trazabilidad](user-stories.md)

## P09.A.1 · PN04 y matriz de roles aprobada para P09.G

Se incorporará **PN04 · Administración y activación de usuarios**. Los procesos **P01** (selección y vinculación de entrenador), **P02** (gestión de rutinas) y **P03** (seguimiento diario) mantienen sus IDs, actores y reglas deportivas. Hasta P09.G, la matriz v6.1 inferior describe el comportamiento operativo.

| Permiso con sesión válida | ADMIN | ATHLETE | TRAINER |
|---|---|---|---|
| Login común, identidad propia, logout | Sí | Sí | Sí |
| Ajustes | Identidad, Contáctame y logout | Ajustes vigentes | Ajustes vigentes |
| Contáctame | Formulario por E19 e Intents | Formulario por E19 e Intents | Formulario por E19 e Intents |
| Resumen, alta, búsqueda, detalle, reenvío, baja y reactivación | Solo sobre ATHLETE/TRAINER | — | — |
| Catálogo, vínculo y capacidad individual | — | Consulta autorizada y selección/cambio/fin propios | Capacidad y atletas propios |
| Rutinas y cumplimiento | — | Lee y completa lo propio según vínculo | CRUD autorizado de rutinas propias, consulta de cumplimiento e historial |
| Opiniones | — | Consulta, publica y edita la propia si es elegible | Lee recibidas propias |
| Hábitos, pasos y recordatorio | — | Datos propios, preferencias y permisos vigentes | — |
| Calculadora | — | Sí | Sí |
| Registro FCM deportivo y biometría | — | Sí, con reglas propias vigentes | Sí, con reglas propias vigentes |

Login y activación son públicos, esta última exige un enlace de la cuenta pendiente. Las rutas protegidas requieren ACTIVE y versión de sesión válida. Responder 401 por sesión inválida, vencida o revocada y 403 por rol, membresía o permiso insuficientes. Los recursos deportivos comprueban autorización y propiedad o vínculo cuando corresponda. Las cuentas activas sin evidencia deportiva siguen usando solo las operaciones que ya estaban autorizadas. El operador CLI es una función privada, no un cuarto rol.

### PN04 · Administración y activación de usuarios

**Objetivo y valor.** Dar acceso a personas cuya inscripción o contratación ya validó el gimnasio. La entidad controla cupos y altas, y cada persona establece sus propias credenciales.

**Actores y precondiciones.** ADMIN activo aprovisionado por un operador mediante CLI, destinatario ATHLETE/TRAINER y proveedor de correo. Alta requiere validación previa del gimnasio, sesión ADMIN, correo único y cupo. Datos: nombre, correo y rol. El backend asigna UUID y folio.

**Flujo principal.** ADMIN entra por Login común, registra desde Android, el backend confirma una cuenta pendiente sin credenciales y reserva cupo. Se emite el enlace y se intenta el correo tras confirmar la transacción. El destinatario visita la web, establece credenciales y activa mediante POST. Después inicia sesión manualmente en Android.

**Alternativas y excepciones.** ADMIN puede buscar y consultar detalle. Enlace vencido o correo fallido/desconocido se recuperan por reenvío sobre la misma cuenta. Datos inválidos, correo ocupado o cupo agotado bloquean el alta. Un token inválido, usado o revocado bloquea la activación. Un username ocupado o contraseñas distintas permiten corregir mientras el token siga vigente. La baja y la reactivación requieren confirmación y motivo. Reactivar sin credenciales devuelve a pendiente, con reenvío explícito.

**Postcondiciones.** Se conserva la identidad y el historial. La baja libera cupo, revoca sesiones y enlaces, desasocia FCM y termina vínculos conforme a P01/P02, cancelando solo rutinas elegibles de hoy o futuras sin cumplimiento. Reactivar no restaura vínculos ni JWT ni añade membresía histórica. [Estados y cupos](data-model.md) · [Decisiones](decisions.md) · [Historias](user-stories.md)

## P03.A · Flujo backend operativo
Consultar día propio → ausencia confirmada o registro → crear con esperados null o corregir tres hábitos manuales con UUID/revisión → commit → estado confirmado. Pasos se sincronizan por E34 como total acumulado monotónico; meta tres de cuatro, rutina independiente. Solo hoy es mutable. Conflicto: recargar E22 antes de decidir, sin reenvío automático. Android cambia de fecha automáticamente en America/Merida y conserva el historial. El DELETE condicionado queda disponible por compatibilidad. Sin entrenador puede registrarse; TRAINER no accede. Reglas de racha y contratos en [API](api-contract.md); UI/sensor pendientes P03.B/hardware.

## Estado operativo R3.2 · 28-11-2026

P01 backend incorpora consulta de opiniones reales, publicación/edición voluntaria propia y consulta TRAINER recibidas. Vínculo activo y experiencia mediante cumplimiento real son simultáneos para escribir; historial persiste al finalizar/desactivar sin obligar a valorar para cambiar o completar rutinas. Promedios y conteos derivados; aceptación Android y visual pendientes. Contrato y evidencia en [API](api-contract.md) y [cobertura](course-coverage.md).

## Estado operativo R3.1 · 28-11-2026

P01 backend usa selección directa y cambio atómico con capacidad individual, finalización ATHLETE/CLI y retiro de solicitudes. P02 cancela hoy/futuro sin cumplimiento al terminar/cambiar/desactivar vínculo, conserva pasado/completadas e impide escribir canceladas. Las reglas descritas abajo pasan a operativas en backend salvo opiniones (R3.2), Android v6.1 y futuras integraciones. Incompatibilidad temporal del APK v6.0 registrada; P01/P02 v6.1 no se acreditan completos.

## Procesos y matriz vigente v6.1 · R3.0 · 28-11-2026

Los flujos anteriores incompatibles son históricos. Normas en [decisiones](decisions.md); trazabilidad en [historias](user-stories.md).

| Operación | ATHLETE | TRAINER | Operador CLI |
|---|---|---|---|
| Catálogo/opiniones públicas autorizadas | Consulta | Sus opiniones recibidas | Capacidad privada |
| Seleccionar/cambiar/finalizar vínculo | Propio, confirmación | Consulta atletas; sin finalización unilateral objetivo | Finalización motivada/auditada |
| Capacidad individual | Consulta pública | Solo consulta propia | Configura >= ocupación |
| Opinión | Publica/edita propia si elegible | Solo lectura recibida | Sin edición pública |
| Rutina | Lee/completa propia del vínculo activo hoy | CRUD propio permitido e historial | Sin suplantar cumplimiento |
| Hábitos | Solo propios | Sin acceso | Sin exposición en app |

### P01 · Selección y asignación de entrenador
Actores atleta, entrenador y operador privado. Precondición membresías activas/autorizadas. Atleta consulta catálogo, filtros y opiniones, confirma selección; API toma lock 61001, revalida disponibilidad y crea vínculo UUID nuevo tras commit. Sin cupo por concurrencia: 409 sin vínculo parcial. Cambio exige vínculo actual esperado; valida destino antes de terminar anterior, cancela rutinas elegibles y crea nuevo en una transacción; cualquier fallo conserva vínculo/rutinas anteriores. Destino igual al actual: conflicto sin recrear. Atleta termina propio; CLI puede finalizar con motivo según propuesta V61-T02. Entrenador consulta capacidad/atletas/opiniones. Opinión voluntaria requiere vínculo activo y cumplimiento; persiste al terminar. Ante conexión perdida se consulta E09 antes de otro intento; no simular éxito ni repetir escritura. Solicitudes solo historial retirado. HU08/HU12/HU13/HU31/HU32/HU37–HU44.

### P02 · Gestión de rutinas diarias
Entrenador propietario elige atleta vinculado, fecha hoy/futura America/Merida, nivel predefinido y ejercicios consecutivos desde cero; API confirma una asignación por atleta/fecha. Consulta propia histórica, filtros, edición y borrado lógico con revisión esperada, vínculo exacto activo y sin cumplimiento. Atleta solo lee vínculo activo y confirma hoy de forma idempotente (E26); entrenador no completa. Revisión obsoleta/fecha ocupada: 409 sin sobrescribir. Fin/cambio cancela hoy/futuro pendiente, libera fecha mediante índice parcial y conserva ejercicios; completadas/pasadas intactas. Nuevo entrenador no lee historial ajeno y nuevo vínculo no reactiva rutinas antiguas. Fallo ambiguo exige GET y conservación del borrador. HU14–HU17/HU30/HU35/HU36/HU45/HU46.

### P03 · Seguimiento diario
Atleta abre Hoy: rutina y cuatro hábitos con meta 3/4; confirma rutina independientemente. Agua/sueño/estiramiento se registran/corrigen remotamente con control concurrente; pasos solo observaciones del sensor, permisos y baseline cuenta/dispositivo/día/reinicio. Sin sensor no puede completar manualmente. Offline se conserva observación local diferenciada del dato remoto; Room de rutinas respeta sesión y revalidación. Conflictos no sobrescriben sin decisión; logout limpia datos privados y seguimiento. Entrenador ve cumplimiento de sus asignaciones, nunca hábitos personales. HU18–HU22/HU25/HU26/HU35.

Resultado objetivo: tres procesos completos; P01 v6.0 integrado, P02 backend/entrenador aprobados localmente y P03 pendiente no equivalen a aprobación v6.1.

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

**Estado:** alcance aprobado por el usuario el 27-11-2026; P01–P03 planificados. [Requisitos](requirements.md) · [Historias](user-stories.md) · [API](api-contract.md). Ningún proceso está implementado de extremo a extremo: Android aún presenta la identidad temporal. Los datos de cada proceso procederán de la API propia y PostgreSQL. Carga, vacío, error y reintento son estados obligatorios; un éxito visual exige confirmación del servidor.

## Negocio, actores y alcance

FitTrack conecta atletas que necesitan rutinas personalizadas y hábitos saludables con entrenadores que administran atletas y planes. `ATHLETE` solicita un único vínculo activo, consulta rutinas asignadas y registra su progreso; `TRAINER` resuelve solicitudes y administra rutinas propias. Ambos usan registro, login, sesión y Contáctame. La API verifica rol, propiedad y vigencia; ocultar controles no concede ni revoca permisos. El MVP demostrará P01, P02 y P03 de inicio a fin con persistencia real y pruebas de aceptación. La calculadora, rachas, recordatorios y Deshacer permanecen planificados, con prioridad revisable; no se eliminan por este documento.

## P01 · Vinculación atleta–entrenador

**Objetivo y valor:** establecer una relación formal y revocable que habilita la asignación de rutinas. **Actores:** atleta y entrenador. **Disparador:** atleta autenticado sin vínculo activo busca entrenador. **Precondiciones:** dos cuentas válidas de roles distintos, sesión vigente, sin vínculo ni solicitud incompatible. **Recursos:** `trainer_requests`, `trainer_athletes`; `users` ya existe. **Pantallas:** Buscar entrenador, Perfil público, Estado de solicitud, Solicitudes recibidas, Mi entrenador, Mis atletas. **Historias:** HU08–HU12 y HU31; HU23 para eventos push.

**Flujo:** buscar por username o UUID → abrir perfil público sin correo ni datos de atletas → enviar solicitud → API persiste `PENDING` → entrenador recibe evento `TRAINER_REQUEST_RECEIVED` → consulta solicitudes propias → acepta o rechaza → API confirma transición, crea vínculo atómicamente solo al aceptar → atleta recibe `TRAINER_REQUEST_ACCEPTED` o `TRAINER_REQUEST_REJECTED` → ambos consultan estado → cualquiera termina el vínculo activo bajo autorización. La entrega push no define el resultado de la transacción.

**Alternativos:** entrenador inexistente: vacío/404; duplicado o pendiente incompatible: 409; atleta ya vinculado: 409; cancelar pendiente: transición `CANCELLED`; rechazo: sin vínculo; conflicto concurrente: una sola aceptación válida; rol/propiedad ajenos: 403 o 404 sin filtrar datos; token ausente/expirado: 401 y retorno seguro a login; red caída: error y reintento, sin éxito ficticio. **Reglas:** máximo un entrenador activo por atleta; un entrenador puede tener muchos atletas; solicitud aceptada permanece histórica al terminar vínculo. Índice parcial y transacción harán cumplir unicidad. Política de solicitudes múltiples y acceso histórico permanece [pendiente](decisions.md).

**Postcondición:** estado persistido y consultable, acceso a rutinas condicionado al vínculo activo. **API prevista:** `/trainers`, `/trainers/{id}`, `/coaching/requests*`, `/coaching/me`, `/coaching/athletes*`, `/coaching/relationships/{id}/end` bajo `/api/v1`. **Aceptación:** pruebas HTTP de ambos roles, transiciones, concurrencia, 401/403, estados UI y push originado por evento real.

```mermaid
flowchart TD
 A[Atleta busca entrenador] --> B{¿Perfil autorizado?}
 B -- No --> X[Vacío o error y reintento]
 B -- Sí --> C[Enviar solicitud]
 C --> D{¿Reglas y transacción válidas?}
 D -- No --> X
 D -- Sí --> E[Solicitud PENDING y evento push]
 E --> F[Entrenador consulta y decide]
 F --> G{¿Aceptar?}
 G -- Rechazar --> H[REJECTED y aviso]
 G -- Aceptar --> I{¿Vínculo único confirmado?}
 I -- No --> X
 I -- Sí --> J[Vínculo activo y aviso]
 J --> K[Ambos consultan relación]
 K --> L[Participante autorizado termina vínculo]
 L --> M[Acceso revocado y relación histórica]
```

## P02 · Gestión y asignación de rutinas

**Objetivo y valor:** entregar un plan editable por entrenador y consultable por atleta incluso sin red durante una ventana limitada. **Actores:** entrenador y atleta. **Disparador:** entrenador selecciona un atleta vinculado. **Precondiciones:** vínculo activo y sesión autorizada. **Recursos remotos:** `routines`, `exercises`; **locales propuestas:** `cached_routines`, `cached_exercises` en Room, separadas por usuario. **Pantallas:** Mis atletas, Formulario/Detalle de rutina, Mis rutinas del entrenador y del atleta. **Historias:** HU13–HU17 y HU30; HU23 para asignación push.

**Flujo:** entrenador consulta atletas propios → elige atleta activo → define rutina y ≥1 ejercicio → API valida y confirma transacción → evento `ROUTINE_ASSIGNED` → atleta consulta lista/detalle autorizados → app guarda copia Room y fecha de actualización → sin conexión muestra copia vigente con indicador → al recuperar red mientras el flujo está activo, revalida sesión y vínculo, actualiza o elimina recursos revocados → entrenador edita/elimina según propiedad. No se escribe offline.

**Alternativos:** sin atletas/rutinas: vacío real; formulario inválido: 422; vínculo terminado: 403/409; recurso oculto: 404; 401: limpiar sesión y no mostrar caché; sin red y sin copia: estado sin caché; caché vencida: no revelar datos; fallo de sincronización: conservar copia permitida e indicar antigüedad y reintento; edición concurrente: política de versión pendiente. **Reglas:** solo entrenador propietario modifica; atleta solo lee durante vínculo autorizado; ejercicios ordenados y enteros positivos; PostgreSQL es fuente de verdad. La revocación remota no puede aplicarse instantáneamente a un dispositivo desconectado.

**Postcondición:** rutina confirmada en PostgreSQL y copia local acorde a última autorización comprobada. **API prevista:** CRUD `/api/v1/routines*`, `/api/v1/coaching/athletes*`. **Aceptación:** transacción, propiedad, lista/detalle, 401/403, caché offline, aislamiento, actualización, revocación al reconectar y limpieza en logout probados.

```mermaid
flowchart TD
 A[Entrenador elige atleta activo] --> B[Crear rutina y ejercicios]
 B --> C{¿API valida y confirma?}
 C -- No --> X[Error con corrección o reintento]
 C -- Sí --> D[Rutina persistida y push]
 D --> E[Atleta solicita rutinas]
 E --> F{¿API disponible y autorizada?}
 F -- Sí --> G[Mostrar y actualizar Room]
 F -- 401 o revocación --> H[Ocultar y limpiar datos privados]
 F -- Sin red --> I{¿JWT vigente y caché autorizada para cuenta?}
 I -- Sí --> J[Mostrar copia y antigüedad]
 I -- No --> K[Sin caché o sesión expirada; bloquear lectura]
 J --> L[Recupera red y revalida]
 L --> F
 G --> M[Entrenador edita o elimina con autorización]
```

## P03 · Seguimiento de hábitos y actividad física — propuesto

**Objetivo y valor:** confirmar progreso diario del atleta con datos persistidos y pasos observados. **Actor:** atleta. **Disparador:** abrir Hoy o corregir un hábito. **Precondiciones:** sesión vigente; fecha local y zona horaria definidas. **Recursos propuestos:** `daily_habits` remoto; DataStore solo para preferencias y observaciones auxiliares acotadas del sensor. **Pantallas:** Hoy, Seguimiento de pasos. **Historias:** HU18–HU21 y HU25–HU26 para rachas/recordatorio Should. La alternativa `routine_completions` queda fuera del MVP prioritario, según D01 aprobado.

**Flujo:** consultar día → registrar/corregir cualquiera de cinco hábitos (agua, 8 000 pasos, sueño, entrenar, estirar) → observar pasos durante sesión activa o marcar manualmente → API deriva propietario del JWT, valida fecha y actualización idempotente → confirma en PostgreSQL → devuelve progreso → UI muestra 3/5 como meta y rachas calculadas desde registros confirmados → vibración solo al confirmar por primera vez el logro correspondiente. No se conservan lecturas crudas indefinidamente ni se promete medición continua 24 horas.

**Alternativos:** sensor ausente o permiso rechazado/permanente: alternativa manual y Ajustes cuando proceda; reinicio del dispositivo/cambio de día/usuario: nueva línea base sin sumar indebidamente; error de red o persistencia: no declarar guardado, ofrecer reintento; 401/403: ocultar datos; concurrencia entre dispositivos: PUT completo con versión optimista y conflicto 409; recargar antes de reintentar. La fecha de seguimiento es local del atleta con zona IANA validada; marcas de auditoría UTC. La racha no se rompe durante el día aún abierto si ayer cumplió; se conserva historial suficiente para la mejor racha.

**Postcondición:** progreso diario real confirmado por API, visible solo a su propietario. **API propuesta:** `GET /api/v1/habits/daily/{date}`, `PUT /api/v1/habits/daily/{date}` para creación/reemplazo y corrección con versión, `DELETE /api/v1/habits/daily/{date}` para restablecer el día propio, `GET /api/v1/habits/history`; no se propone PATCH simultáneo. **Aceptación:** aislamiento, meta 3/5, fechas, corrección, concurrencia, paso manual/sensor, error/reintento y vibración posterior al commit probados.

```mermaid
flowchart TD
 A[Atleta abre Hoy] --> B{¿Sesión y fecha válidas?}
 B -- No --> X[Login o error]
 B -- Sí --> C[API entrega progreso]
 C --> D[Registrar o corregir hábito]
 D --> E{¿Sensor disponible y autorizado?}
 E -- Sí --> F[Observar pasos de sesión]
 E -- No --> G[Registro manual]
 F --> H[Enviar cambio idempotente]
 G --> H
 H --> I{¿PostgreSQL confirmó?}
 I -- No --> J[Error y reintento; sin éxito ficticio]
 I -- Sí --> K[Mostrar progreso y rachas]
 K --> L{¿Meta 3 de 5 recién alcanzada?}
 L -- Sí --> M[Confirmación háptica única]
 L -- No --> N[Continuar seguimiento]
```

**Revisión 03.R.2.1:** P03 distingue día ausente (200 con `exists:false`), creación con versión esperada nula, PUT completo con versión, consulta histórica y DELETE explícito con versión; el borrado recalcula rachas. El servidor no suma observaciones de pasos de varios dispositivos. En P02, la antigüedad de la copia no otorga autorización: solo hay lectura offline con sesión protegida, JWT vigente y última autorización conocida; la expiración bloquea el detalle. FCM puede fallar o retrasarse sin invalidar un vínculo o rutina ya confirmados. Véase [contrato API](api-contract.md).

## Procesos rectores v6.0

### P01 · Selección y vinculación
Atleta invitado/autenticado consulta catálogo de entrenadores activos del único gimnasio, selecciona por username/UUID y envía solicitud; entrenador activo acepta/rechaza; ambos consultan/cancelan/finalizan conforme a propiedad. Máximo un vínculo activo por atleta. Persistencia futura trainer_requests/trainer_athletes. Sin chat, grupos ni cuentas ADMIN móviles. Errores: cuenta inactiva/401, entrenador inactivo/no encontrado, vínculo existente, duplicado/409, prohibido/403 y fallo de red con reintento. Push informa, no condiciona la transacción. HU08–HU13, HU23, HU31–HU34; pruebas de propiedad, concurrencia, catálogo activo y ausencia de datos privados. Estado PLANNED; solo prerequisito auth/invitaciones implementado.
```mermaid
flowchart TD
 A[Atleta autenticado] --> B[Consultar catálogo activo]
 B --> C{Entrenador disponible y sin vínculo?}
 C -->|No| X[Informar vacío o conflicto]
 C -->|Sí| D[Persistir solicitud]
 D --> E{Entrenador decide}
 E -->|Rechaza| F[Persistir rechazo]
 E -->|Acepta| G{Reglas aún válidas?}
 G -->|No| X
 G -->|Sí| H[Crear vínculo atómico]
 H --> I[Consultar o finalizar vínculo]
```

### P02 · Gestión de rutinas diarias
Entrenador propietario selecciona atleta vinculado activo y fecha; crea rutina/ejercicios, consulta historial de sus asignaciones y edita/elimina según política vigente. Unicidad (atleta, fecha) validada en PostgreSQL; conflicto concurrente 409. Atleta recibe aviso y consulta su rutina diaria en Hoy/Detalle; Room mantiene copia autorizada de solo lectura, con JWT vigente y revalidación al reconectar. Recursos futuros routines/exercises; eventos ROUTINE_ASSIGNED. HU14–HU17/HU27/HU30/HU35/HU36, RF-60/RF-61. Precondiciones: sesión, roles y vínculo; postcondición: asignación confirmada. Sin vínculo, cuenta inactiva, fecha inválida, recurso ajeno, sesión expirada o red fallida no producen éxito ficticio. Estado PLANNED; pruebas de unicidad, fechas, CRUD, propiedad y cache.
```mermaid
flowchart TD
 A[Entrenador selecciona atleta y fecha] --> B{Vínculo activo y datos válidos?}
 B -->|No| X[Informar error]
 B -->|Sí| C{Existe rutina ese día?}
 C -->|Sí| D[Consultar o editar propia]
 C -->|No| E[Crear rutina y ejercicios]
 E --> F{Commit correcto?}
 F -->|No| X
 F -->|Sí| G[Atleta consulta en Hoy y Room]
 D --> H[Consultar historial propio]
 G --> H
```

### P03 · Cumplimiento y seguimiento
Atleta consulta Hoy con rutina diaria y cuatro hábitos: agua (8 vasos), caminar (8000 pasos), sueño (8 h) y estirar (10 min). Marca/corrige solo agua/sueño/estiramiento. Seguimiento activo observa pasos y sincroniza día actual idempotentemente con sesión válida; servidor deriva walk_completed. Rutina tiene cumplimiento independiente y no suma un hábito. Meta personal >=3 de4; rachas se derivan de hábitos confirmados y se recalculan ante corrección/DELETE confirmado conforme D04. Hábitos privados, entrenador solo consulta historial de sus rutinas. Sin sensor/permiso, caminar queda pendiente sin alternativa manual. Sin red solo observación local, nunca cambio confirmado. Recursos futuros daily_habits/routine_completions/routines; contratos detallados pendientes. HU18–HU21/HU25/HU26/HU35/HU36, RF-60–RF-62. Pruebas: propiedad, fechas, conflictos, duplicados de observación, reinicio/dispositivo y meta separada. Estado PLANNED; hardware no implementado en R1–R2.
```mermaid
flowchart TD
 A[Consultar Hoy] --> B[Obtener rutina y hábitos confirmados]
 B --> C{Tipo de avance}
 C -->|Personal editable| D[Enviar agua sueño o estiramiento]
 C -->|Pasos| E{Sensor permiso y sesión válidos?}
 E -->|No| X[Mostrar limitación y pendiente]
 E -->|Sí| F[Observar y sincronizar sin duplicar]
 C -->|Rutina| G[Confirmar cumplimiento propio]
 D --> H{Servidor confirma?}
 F --> H
 G --> H
 H -->|No| I[Conservar último estado y permitir reintento]
 H -->|Sí| J[Actualizar meta 3 de4 y rutina por separado]
```

## P02.A · Backend de rutinas diarias · 28-11-2026

P01 integrado por PR #5, merge `50bf766b7af4012177c827daefedd2494688242e`; sus comprobaciones manuales finales fueron confirmadas por el usuario. P02.A implementado localmente, sin commit ni push. Android, Room, FCM y aceptación conjunta P02 siguen pendientes.

Validación PostgreSQL aislada: suite completa **125 PASS, 0 FAIL, 1 SKIP**; **35 casos nuevos** de rutinas. La omisión preexistente evita downgrade global de una base test poblada; el upgrade/downgrade de P02 sí se verificó en esquema transaccional aislado de fittrack_test. Alembic current/heads/check: c602routines01 y sin diferencias. Prueba HTTP TCP real adicional **1 PASS**, independiente de la suite: Uvicorn con fixtures en fittrack_test verificó creación 201, detalle/cumplimiento 200, ausencia de JWT 401 y rol incorrecto 403; health/OpenAPI 200. No se contabilizan reejecuciones como casos nuevos.

Desarrollo: pg_dump custom validado mediante lectura completa con pg_restore, SHA-256 y ACL privada; respaldo fuera del repositorio en FitTrack-references/private-backups. Migración b601coaching01 → c602routines01 aplicada tras aprobar pruebas. Comparación de contenido anterior/posterior preservó exactamente 8 usuarios, 10 invitaciones, 3 solicitudes y 1 vínculo. Alembic check satisfactorio. FastAPI actualizado conserva 127.0.0.1:8000. No se modificó Android ni se ejecutaron sus pruebas.

La cobertura visual y accesibilidad integral permanecen parciales; HTTPS AWS y futuras integraciones no se acreditan por estas pruebas.
### Reglas vigentes P02.A (prevalecen sobre reasignación y eliminación históricas)

Día operativo centralizado en America/Merida, independiente del SO y de la fecha UTC; scheduled_date es DATE local ISO, auditoría TIMESTAMPTZ serializada UTC. Crear solo hoy/futuro, con membresías activas/autorizadas y vínculo activo propio. Una rutina no eliminada por atleta/fecha, incluso entre vínculos históricos. Propietario y relación originales inmutables: no hay reasignación, plantillas ni recurrencia.

Editar/reemplazar ejercicios o borrar lógicamente solo rutina actual/futura, sin cumplimiento y con vínculo activo. DELETE libera fecha; no borra historial ni ejercicios. Relación terminada revoca lectura/cumplimiento del atleta; entrenador conserva consulta histórica propia. Nuevo vínculo, incluso con mismo entrenador, no reactiva asignaciones previas; fecha ocupada histórica devuelve conflicto.

Cumplimiento independiente de hábitos: únicamente atleta asignado, fecha igual al día servidor, recurso no eliminado y vínculo activo. POST repetido válido conserva completed_at, revisión y una única fila. Es declaración del atleta, sin verificación física. Entrenador no completa, y rutina completada no se edita ni elimina.

Mutaciones comparten advisory lock transaccional coaching 61001; desactivación mantiene orden cupo 60001/60002 → coaching 61001 → filas. Rutinas no adquieren locks de cupo. Se revalidan membresía, vínculo y revisión después del lock; commit precede al éxito. Índice único parcial y FK compuesta protegen invariantes entre procesos. PUT/DELETE usan expected_revision; cumplimiento incrementa revisión solo una vez. Conflictos SQL conocidos se traducen sin exponer trazas.
P02 backend puede asignar, consultar, editar, eliminar lógicamente y confirmar cumplimiento. Android y las integraciones de caché/avisos del flujo permanecen pendientes. El cumplimiento de rutina de P03 ya dispone de contrato backend E26, separado de hábitos.
