# Ingeniería de requerimientos · FitTrack Gym

## Negocio y alcance

FitTrack Gym reúne en una app Android el alta de cuentas, la vinculación entre atletas y entrenadores, el trabajo con rutinas y el seguimiento diario de un gimnasio. El MVP sustituye la coordinación dispersa entre registros, mensajes y notas por operaciones con identidad, autorización e historial. La API propia es la autoridad de los datos. Android muestra copias locales y cambios pendientes cuando aplica.

## Actores y permisos

| Función | Administrador | Entrenador | Atleta |
|---|---|---|---|
| Login, Contáctame, biometría voluntaria y cierre de sesión | Sí | Sí | Sí |
| Cupos por rol, altas, reenvío, desactivación y reactivación | Gestiona cuentas deportivas | — | — |
| Vinculación y opiniones | — | Consulta vinculados y opiniones recibidas | Selecciona, cambia o termina vínculo; opina cuando es elegible |
| Rutinas | — | Asigna y gestiona las propias según el vínculo | Consulta las asignadas y confirma ejercicios propios |
| Hábitos, pasos y recordatorio personal | — | — | Gestiona los propios |
| Calculadora y FCM deportivo | — | Según su rol | Según su rol |

El operador privado aprovisiona y recupera ADMIN por CLI. Es una operación mantenida fuera del flujo de usuarios. Los permisos detallados y estados de cuenta se conservan en la [matriz de procesos](business-processes.md) y el [modelo de datos](data-model.md).

## Flujos de negocio

| Proceso | Secuencia y resultado | Reglas y excepciones |
|---|---|---|
| P01 · Vinculación | Atleta consulta disponibilidad → selecciona entrenador → la API confirma el vínculo → el entrenador lo ve en su lista. | La selección es directa. Cupo y autorización se comprueban en servidor. El cambio conserva el vínculo previo si la nueva relación no puede confirmarse. |
| P02 · Rutinas | Entrenador vinculado asigna rutina → atleta consulta el detalle → confirma ejercicios → la API registra la finalización al confirmar el último. | Se aplican propiedad, fecha de negocio y estado de la rutina. Room conserva copias y ejercicios pendientes. Las operaciones offline se revalidan e intentan sincronizar al recuperar conexión. |
| P03 · Progreso diario | Atleta consulta Hoy → guarda agua, sueño y estiramientos → el sensor aporta pasos → consulta progreso e historial. | La meta es tres. Hoy tiene cuatro tareas o cinco con rutina aplicable. La fecha de negocio usa `America/Merida`; una rutina parcial no suma como completada. Los cambios locales pendientes se distinguen de los confirmados. |
| PN04 · Administración y activación | ADMIN registra a la persona → la API reserva cupo y crea la cuenta pendiente → correo con enlace HTTPS → la persona establece credenciales → Login común. | ADMIN puede operar sobre cuentas deportivas. El enlace dura 24 h y es de un solo uso. El registro público fue retirado y su endpoint anterior devuelve HTTP 410. |

[Flujos y alternativas completas](business-processes.md) · [Contrato REST](api-contract.md) · [Decisiones](decisions.md)

## MoSCoW

- **Must.** Login, sesión y navegación por rol, Contáctame, alta administrativa y activación, tres procesos deportivos, autorización, acceso offline previsto, FCM y tres tipos de hardware. Las historias y criterios de aceptación mantienen sus IDs originales.
- **Should.** Calculadora corporal, rachas ampliadas, recordatorio de hábitos y preferencias avanzadas, según las prioridades de sus historias. La prioridad indica su papel en el alcance, aunque la funcionalidad esté implementada.
- **Could.** Compartir la identificación pública con el Intent previsto en HU28.
- **Fuera del MVP.** Pagos, mensualidades, contratos, chat y múltiples gimnasios. Las solicitudes de vinculación y el alta pública por invitación se conservan en el historial del proyecto.

[Inventario normativo y prioridades](requirements.md) · [Historias completas](user-stories.md)

## Historias y criterios de aceptación

La tabla consolida historias del alcance. La última columna identifica la pantalla o referencia de diseño. Los IDs enlazan al catálogo vigente; las excepciones y los criterios ampliados se consultan allí.

| HU · prioridad | Historia | Criterio de aceptación | Vista o referencia |
|---|---|---|---|
| HU01 · Must | Como ADMIN quiero registrar una persona autorizada para iniciar su activación. | Con cupo y correo válido se crea una cuenta pendiente con folio y se muestra el resultado del envío. | ADMIN-03 |
| HU02 · Must | Como usuario quiero iniciar sesión para acceder a mi rol. | El servidor determina el rol y las credenciales inválidas muestran error. | AUTH-01 |
| HU04 · Must | Como usuario quiero cerrar sesión para proteger mi acceso. | La sesión local se limpia y Atrás no recupera pantallas privadas. | Ajustes por rol |
| HU06 · Must | Como usuario quiero enviar un mensaje al gimnasio para recibir ayuda. | Contáctame valida el formulario y representa el resultado de E19. | Contáctame |
| HU38 · Must | Como atleta quiero consultar disponibilidad para elegir entrenador. | Se muestran entrenadores autorizados y cupos; se distinguen vacío y error. | Catálogo y detalle de entrenador |
| HU39 · Must | Como atleta quiero elegir entrenador para crear mi vínculo. | Sin vínculo y con plaza se confirma una sola relación. | Selección directa |
| HU40 · Must | Como atleta quiero cambiar entrenador para continuar mi seguimiento. | La API conserva el vínculo previo si no puede confirmar el cambio. | Cambio de entrenador |
| HU14 · Must | Como entrenador quiero asignar una rutina para orientar al atleta. | Un vínculo autorizado permite guardar fecha y ejercicios con su orden. | Asignación de rutina |
| HU15 · Must | Como atleta quiero consultar la rutina asignada para realizar los ejercicios. | El detalle muestra ejercicios ordenados y su estado. | Lista y detalle de rutinas |
| HU17 · Must | Como atleta quiero consultar mi copia descargada para entrenar sin red. | Con sesión vigente se distingue copia guardada, vacío y ausencia de datos locales. | Estados offline de rutinas |
| HU18 · Must | Como atleta quiero registrar hábitos para actualizar mi progreso. | Hoy permite guardar los hábitos manuales y distingue pendientes de confirmados. | Hoy |
| HU19 · Must | Como atleta quiero ver el progreso y el historial para seguir mi actividad. | Hoy muestra el total aplicable a la fecha y conserva la meta de tres. | Hoy e historial |
| HU20 · Must | Como atleta quiero que se cuenten mis pasos para seguir mi meta. | Con sensor y permiso el seguimiento distingue pasos observados y confirmados. | Pasos |
| HU21 · Must | Como atleta quiero una confirmación háptica para reconocer el resultado. | La vibración corresponde a la confirmación efectiva según las preferencias. | Rutinas y ajustes |
| HU22 · Must | Como usuario quiero habilitar biometría para desbloquear mi cuenta recordada. | Se respeta la elección, disponibilidad de hardware y vigencia de la sesión. | Ajustes biométricos |
| HU23 · Must | Como usuario deportivo quiero avisos de eventos reales para llegar a la vista pertinente. | Los avisos se asocian a cuenta y rol y abren el destino autorizado. | Canal de actividad y destino |
| HU47 · Must | Como ADMIN quiero ver el resumen para priorizar altas. | Inicio muestra los cupos por rol y cuentas recientes de la API. | ADMIN-01 |
| HU48 · Must | Como ADMIN quiero buscar y filtrar para localizar una cuenta. | Los filtros combinables producen resultados paginados o un vacío verificable. | ADMIN-02 |
| HU53 · Must | Como persona registrada quiero activar mi cuenta para iniciar sesión. | GET muestra el formulario; POST con datos válidos activa una vez y confirma el resultado. | WEB-01 y WEB-02 |
| HU26 · Should | Como atleta quiero un recordatorio configurable para revisar mi meta. | Con permiso y meta pendiente comprobada, WorkManager puede emitir un aviso local por cuenta y día. | Recordatorio diario |

[Catálogo completo de historias](user-stories.md) · [Inventario de wireframes y pantallas](design/mockup-inventory.md) · [Diseños ADMIN y activación](design/p09-admin-ui-spec.md)

## Requisitos no funcionales y trazabilidad

Android usa Compose, MVVM, Clean Architecture y Hilt. Retrofit, Serialization y OkHttp conectan con FastAPI por HTTPS, con JWT y autorización de recurso. PostgreSQL conserva los datos del servidor y Room los datos privados locales de la sesión. Contratos, dependencias y estados de interfaz se documentan en sus fuentes técnicas.

[Arquitectura](architecture.md) · [API](api-contract.md) · [Persistencia offline](p10-offline-progress.md) · [Notificaciones](push-notifications.md) · [Hardware](hardware-integration.md) · [Matriz docente y evidencias](rubric-compliance.md)
