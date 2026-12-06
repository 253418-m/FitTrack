# Requisitos de FitTrack · v6.1

## P10.B.1 · Progreso diario del atleta

El total de Hoy es cuatro sin rutina aplicable y cinco con rutina vigente para la fecha de negocio en America/Merida. El progreso parcial no suma una tarea. La última confirmación de ejercicio completa la rutina y suma la categoría. Se conservan las metas de hábitos, incluida la racha de tres de cuatro hábitos. Si falta un estado autorizado para rutinas, el porcentaje diario queda pendiente de verificación. El modo offline identifica el último estado guardado.

## P09.A.1 · Requisitos aprobados para el corte P09.G

Este bloque define el objetivo aprobado, todavía sin implementar. Hasta el corte aplican las reglas operativas v6.1. Se conservan los IDs y los resultados históricos. [Decisiones P09-D01–P09-D13](decisions.md) · [Procesos y permisos](business-processes.md) · [Historias](user-stories.md)

| ID | Alcance objetivo y trazabilidad |
|---|---|
| RF-01 | **Must.** Register Android exclusivo de ADMIN y conectado a la API. Solicita nombre completo, correo y rol deportivo. El backend asigna UUID y folio y crea pendiente sin credenciales ni sesión propia. Validaciones en ViewModel, errores visibles y conservación de sesión ADMIN. HU01, PN04. |
| RF-02–RF-05 | **Must.** Login común sin selector de rol, rol devuelto por servidor, sesión validada, logout y navegación aislada para tres roles. Los tres roles pueden usar biometría opcional y olvidar el acceso local. ADMIN requiere conexión y autorización confirmada para la gestión. HU02–HU05. |
| RF-47–RF-48 | **Must.** Reutilizar Contáctame, formulario/API e Intents también para ADMIN desde Ajustes. E19 admite explícitamente tres roles activos. HU06–HU07. |
| RF-57 | **Sustituido al corte.** El alta pública por invitación pasa a RF-01, RF-78, RF-79 y RF-81. Conservar la evidencia histórica. |
| RF-58 | **Must, adaptado.** Conservar consulta operativa de capacidad, límites y serialización por rol. Cuenta pendiente sustituye a la invitación como reserva tras el corte. Conservar capacidad individual y sus controles; retirar emisión de invitaciones y conservar revocación histórica privada cuando proceda. HU34, HU37. |
| RF-59 | **Must, adaptado.** Conservar baja autorizada, consulta y revisión privada de cuentas históricas. Desactivar impide login y revoca sesiones; regularización individual y auditada. HU34, HU51–HU52. |
| RF-74 | **Must.** Aprovisionar y recuperar un ADMIN único mediante CLI privado auditado. HU34, PN04. |
| RF-75 | **Must.** Consultar resumen real, listado con búsqueda y filtros y detalle mínimo de cuentas deportivas. HU47–HU49, PN04. |
| RF-76 | **Must.** Comprobar estado y autorización deportiva por separado. Preservar elegibilidad histórica y folios existentes, y regularizar solamente tras verificación privada. HU34, P01–P03/PN04. |
| RF-77 | **Must.** Mantener cupos globales e individuales. Pendiente reserva, activación convierte la reserva, baja libera y reactivación comprueba cupo. HU01, HU34, HU51–HU53, PN04. |
| RF-78 | **Must.** Reenviar enlace para una cuenta pendiente, revocando el anterior y registrando el resultado del intento. HU50, PN04. |
| RF-79 | **Must.** Activar en web mediante token y establecer username/contraseña sin cambiar correo o rol ni iniciar sesión. HU53–HU54, PN04. |
| RF-80 | **Must.** Confirmar y auditar baja y reactivación con motivo. Aplicar la transición y sus efectos sobre cupo, sesión, FCM, token y vínculos. HU51–HU52, PN04. |
| RF-81 | **Must.** Retirar altas públicas en Android y servidor, con 410 FEATURE_RETIRED al cliente anterior. Deshabilitar emisión CLI y conservar invitaciones históricas. HU01, HU33 histórica, HU34, PN04. |

| ID | Requisito no funcional Must y verificación |
|---|---|
| RNF-11 | Argon2 en credenciales nuevas y recuperadas, unicidad de ADMIN en PostgreSQL, validación en servidor de rol, estado y recurso. Probar dos aprovisionamientos concurrentes. |
| RNF-12 | Validar versión JWT en cada solicitud protegida. Probar revocación que sobrevive a reactivar, cambio de cuenta y revalidación al reconectar. La baja en servidor no retira de inmediato datos ya leídos en un dispositivo desconectado. |
| RNF-13 | Token criptográfico, digest persistido, 24 h, consumo atómico, orden de locks, folios y cupos concurrentes, e idempotencia sin secretos. Probar carreras y expiración con reloj controlado. |
| RNF-14 | Limitar login y activación con umbrales configurables, 429 y Retry-After. Probar respuestas genéricas y evitar enumeración por identidad, razón del rechazo o tiempo apreciablemente distinto. |
| RNF-15 | HTTPS en producción con origen explícito, escape de plantillas, POST del mismo origen y CSRF cuando corresponda. Aplicar no-store y no-referrer, sin recursos externos ni redirecciones derivadas del request. |
| RNF-16 | Redactar tokens, contraseñas y enlaces en logs, auditoría y telemetría. Excluir rastreo de clics. Probar mail con adaptador falso y tokens efímeros fuera de fixtures versionados. |

**Inventario objetivo al corte.** RF: 81 IDs, 10 sustituidos, 71 vigentes (67 Must, 4 Should, 0 Could). El cálculo parte de 64 vigentes, retira RF-57 y añade ocho Must. Los Should conservan RF-06/07/36/37. RNF: 16 IDs vigentes, todos Must (10 existentes y seis nuevos). Los elementos Won’t se documentan como exclusiones, sin IDs nuevos. P01–P03 conservan deportes, navegación, cuatro hábitos y meta 3/4, America/Merida, CDC/WHO, E26 y ConfirmHaptic, Room y destinos FCM. La interfaz debe cubrir carga, vacío, error recuperable, validación y confirmación sin reintroducir reinicio manual de hábitos.

La calculadora integrada y sus referencias locales se describen en [HU24](user-stories.md#hu24--calculadora-corporal) y [growth](../app/src/main/resources/growth/README.md).


## P05.A.5 · Seguimiento automático

RF-43–RF-45 muestran un único total diario acumulado también sin conexión cuando el contexto del día ya está validado. La sincronización se reanuda automáticamente al recuperar la conexión. El seguimiento continúa después de 8,000 pasos y el servidor confirma el cumplimiento del hábito.

RF-43–RF-45 admiten seguimiento automático opcional por cuenta mediante servicio Android de tipo `health`. El conteo autorizado continúa con la interfaz en segundo plano y se detiene al deshabilitarlo, perder permiso o perder la sesión. La duración JWT predeterminada es 24 horas.

## P03.A · Avance de RF-08/09 y RF-53–56
Backend implementado para WATER (8 vasos), SLEEP (8 horas desde P05.B.9), STRETCHING (10 minutos) y STEPS (8000), meta >=3/4. Tres marcas manuales; pasos derivados del total acumulado reportado, sin booleano manual. Privacidad ATHLETE, fecha America/Merida, UUID/revisión y progreso confirmado. Hoy consulta automáticamente el nuevo registro al cambiar la fecha en America/Merida y conserva el historial y las rachas. El DELETE solo se conserva por compatibilidad contractual, sin acción manual en Android. Racha actual/mejor Should implementada en backend, sin cambiar prioridades ni IDs; interfaz y sensor físico pendientes. Contrato operativo E22–E25/E34 en [API](api-contract.md) sustituye ejemplos históricos de cinco hábitos. Sin LOGRADO global.

## R3.3.4 · 28-11-2026

Decisión del usuario R3.3.4: RF-19/RF-64 buscan solo nombre y username; RF-30 identifica mediante nombre, @username y copia de usuario. UUID permanece técnico. Filtro de rutinas mediante calendario accesible sin restringir historial; refresco por gesto y recuperación explícita conservados.

## Requisitos normativos v6.1 · R3.0 · 28-11-2026

Fuente de decisiones: [V61-D01–D10 y precisiones propuestas](decisions.md). Este apartado describe la base operativa previa a P09.G junto con las reglas previas compatibles. El objetivo aprobado para el corte figura arriba. Implementación y evidencia se consultan en [cobertura](course-coverage.md).

RF-21–RF-25, RF-28 y RF-32–RF-34: **SUPERSEDED** por RF-63–RF-70/RF-73; no se reciclan sus IDs. Retiradas solicitudes/aceptación/rechazo y desvinculación unilateral TRAINER. RF-19/20 se amplían con RF-64; RF-26/27/29/30 conservan vínculo, finalización del atleta, detalle e identificación. RF-14/15 incorporan RF-71/72 y nunca reasignan propietario o vínculo. RF-08/09/53/54: cuatro hábitos, meta 3/4; RF-43–45/62 pasos exclusivamente sensor. RF-01/57 invitación y rol servidor; RF-58 conserva límites globales. Opiniones Should anteriores quedan sustituidas por Must.

| ID nuevo | Requisito verificable | Prioridad / HU / proceso |
|---|---|---|
| RF-63 | CLI consulta/configura capacidad individual inicial 10; ocupación derivada, no reducir bajo ocupación. | Must / HU37 / P01 |
| RF-64 | Catálogo/perfil con disponibilidad, promedio real nullable y cantidad; búsqueda nombre/usuario, filtro cupo y orden valoración. | Must / HU08,HU38 / P01 |
| RF-65 | Selección directa autorizada crea un único vínculo activo tras validar cupo concurrentemente. | Must / HU39 / P01 |
| RF-66 | Cambio con vínculo esperado atómico; fallo conserva relación anterior. | Must / HU40 / P01 |
| RF-67 | Operador finaliza mediante CLI con motivo/auditoría; atleta conserva finalización propia. | Must / HU12,HU41 / P01 |
| RF-68 | Consultar opiniones reales paginadas y agregados derivados; sin opiniones promedio null/cantidad 0. | Must / HU42 / P01 |
| RF-69 | Publicar/editar única opinión propia por entrenador; vínculo activo y cumplimiento real; rating 1–5, comentario <=500. | Must / HU43 / P01 |
| RF-70 | Entrenador consulta solo sus opiniones recibidas, no puede modificarlas. | Must / HU44 / P01 |
| RF-71 | Nivel exacto Principiante/Intermedio/Avanzado; selector y validación API/SQL con compatibilidad histórica revisada. | Must / HU45 / P02 |
| RF-72 | Fin/cambio cancela rutinas de hoy/futuro no completadas atómicamente y libera fecha sin borrar historial. | Must / HU46 / P01/P02 |
| RF-73 | FCM COACHING_ASSIGNED/COACHING_CHANGED/ROUTINE_ASSIGNED tras commit. Backend y contrato E20/E21 en [P08.A](push-notifications.md), cliente Android y recordatorio local en P08.C. Entrega real pendiente. | Must / HU23 / transversal |

Inventario RF previo a P09.G: 73 IDs históricos, 9 sustituidos, **64 vigentes: 60 Must, 4 Should (RF-06/07/36/37), 0 Could**. Las partes opcionales de RF-09 (rachas), RF-16 (Deshacer), RF-30 (compartir) se trazan a HU Should/Could sin rebajar su núcleo Must.

RNF vigentes consolidados (IDs nuevos, todos Must): RNF-01 autorización/privacidad/JWT; RNF-02 HTTPS y secretos fuera de Git; RNF-03 atomicidad, restricciones PostgreSQL y concurrencia; RNF-04 MVVM/Clean/Hilt y MainActivity SRP; RNF-05 Retrofit/Serialization/OkHttp/corrutinas; RNF-06 Room privado, lectura offline con JWT vigente y limpieza/revalidación; RNF-07 accesibilidad, español, Material 3 y fidelidad visual; RNF-08 pruebas UseCase/ViewModel con fakes y PostgreSQL real; RNF-09 Version Catalog y contribuciones reales; RNF-10 auditoría UTC, America/Merida y despliegue API/PostgreSQL con README URL real. **10 RNF Must, 0 Should/Could**; esta numeración consolida reglas previas, no afirma implementación.

P03: agua 8 vasos, sueño 8 horas, estirar 10 minutos, pasos 8000 por sensor; sin sensor/permiso pendiente explicado, sin pasos ficticios. Rutina independiente, hábitos privados. Room, FCM, tres hardware (pasos/vibración/biometría), Contactame/Intent y HTTPS obligatorios. La aceptación docente de biometría como tercer hardware fue confirmada por el usuario el 01-12-2026. Pagos/chat/múltiples gimnasios fuera de alcance.

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

Estado: contrato histórico v5.0 actualizado con propuesta v5.1. La etapa 03, integrada en develop por PR #2, implementó en código el componente backend de RF-01 y RF-02 (registro, login, JWT y usuario actual); su validación backend contra PostgreSQL real y HTTP local aprobó. La integración Android sigue pendiente. RF-03 a RF-05 requieren la etapa Android siguiente, y los demás requisitos siguen planificados. Dos roles registrados libremente: `ATHLETE` y `TRAINER`. Un entrenador admite muchos atletas; cada atleta, como máximo un entrenador activo. Toda autorización remota corresponde a la API.

| ID | Requisito |
|---|---|
| RF-01 | Registro con nombre personal obligatorio, username y correo únicos, contraseña confirmada y rol inmutable; unicidad de username y correo en PostgreSQL. |
| RF-02 | Login común por correo y contraseña; JWT e identidad con rol; errores comprensibles. |
| RF-03 | Sesión en Preferences DataStore, token protegido por Android Keystore y validación al abrir; desbloqueo biométrico opcional sin reemplazar login remoto JWT. |
| RF-04 | Logout borra sesión y estado privado, desvincula instalaciones, cancela recordatorios y seguimiento de hardware, limpia caché Room y back stack; el historial remoto permanece bajo la cuenta. |
| RF-05 | Navegación protegida por rol: atleta a Hoy, entrenador a Rutinas; backend es autoridad final. |
| RF-06 | Calculadora compartida: sexo de fórmula, actividad, peso, estatura y edad; meses cumplidos para menores de 20 años. Campos inicialmente vacíos y cálculo mediante botón. |
| RF-07 | Clasificación OMS, CDC o adulta según edad, metabolismo basal y estimación energética aplicables; cálculo local sin persistencia de medidas ni diagnóstico. |
| RF-08 | Cinco hábitos fijos con ID estable, checklist, progreso y pasos observados opcionalmente por sensor; persistencia remota propuesta para v5.1, con alternativa manual. |
| RF-09 | Progreso y meta diaria de tres de cinco hábitos son Must; racha actual/mejor e historial ampliado son Should. Fecha local inyectable y datos remotos confirmados. |
| RF-10 | Atleta consulta solo rutinas asignadas mediante vínculo activo; carga, vacío, error y reintento. |
| RF-11 | Detalle de rutina del atleta de solo lectura con entrenador y ejercicios ordenados. |
| RF-12 | Entrenador consulta solo rutinas propias, atleta asignado y estado del vínculo. |
| RF-13 | Detalle de rutina propia del entrenador con edición y eliminación. |
| RF-14 | Crear rutina para un atleta activo, con nombre, grupo, nivel, duración y uno o más ejercicios; transacción. |
| RF-15 | Editar rutina propia y ejercicios, reasignando solo a atleta activo; fecha original preservada. |
| RF-16 | Eliminar rutina propia con confirmación es Must; restaurar mediante Snackbar Deshacer es Should y requiere política de eliminación lógica aprobada. |
| RF-17 | Mis atletas muestra solo vínculos activos, identidad pública y conteo de rutinas del vínculo. |
| RF-18 | Retroalimentación y errores de todas las operaciones; éxito solo tras confirmación de API. |
| RF-19 | Atleta sin entrenador busca entrenadores por username o ID; debounce, cancelación y estados. |
| RF-20 | Perfil público básico del entrenador y estado de relación, sin datos privados. |
| RF-21 | Atleta envía solicitud `PENDING`; no se crea vínculo ni permisos de rutina. |
| RF-22 | Entrenador ve solo solicitudes recibidas con datos básicos y acciones. |
| RF-23 | Aceptar solicitud propia pendiente crea vínculo activo en la misma transacción; unicidad bajo concurrencia. |
| RF-24 | Rechazar cambia a `REJECTED` sin crear vínculo. |
| RF-25 | Atleta consulta estado `PENDING/ACCEPTED/REJECTED/CANCELLED`; cancelar pendiente es propuesta MVP. |
| RF-26 | Mi entrenador muestra identidad y fecha de vínculo o estados sin vínculo/solicitud. |
| RF-27 | Atleta termina vínculo con confirmación; registra actor/fecha y revoca acceso. |
| RF-28 | Entrenador termina vínculo de atleta propio; impide nuevas asignaciones, conserva usuarios. |
| RF-29 | Detalle de atleta vinculado: identidad, inicio, rutinas y acciones; sin hábitos o métricas. |
| RF-30 | Entrenador consulta y copia su username o UUID público completo para habilitar la búsqueda (Must); compartirlo mediante Intent es Could. |
| RF-31 | Registrar o actualizar instalación autenticada y token FCM de forma segura. |
| RF-32 | Push de nueva solicitud al entrenador. |
| RF-33 | Push de solicitud aceptada al atleta. |
| RF-34 | Push de solicitud rechazada al atleta. |
| RF-35 | Push de rutina asignada al atleta. |
| RF-36 | Recordatorio diario local de hábitos pendientes mediante WorkManager. |
| RF-37 | Preferencias de notificaciones por usuario, horario y activación. |
| RF-38 | Navegación protegida desde notificaciones. |
| RF-39 | Permisos y canales de notificaciones según API Android. |
| RF-40 | Retroalimentación háptica ante eventos reales. |
| RF-41 | Configuración opcional de biometría. |
| RF-42 | Desbloqueo biométrico local sin sustituir JWT. |
| RF-43 | Seguimiento de pasos con TYPE_STEP_COUNTER durante sesión activa. |
| RF-44 | Un total diario de pasos y progreso hacia 8,000. La conciliación de datos del dispositivo y servidor se gestiona internamente. |
| RF-45 | Estado del sensor, permisos y acceso a Ajustes cuando proceda. Sin entrada manual de pasos. |
| RF-46 | Desvincular instalaciones y cancelar trabajos/seguimiento al cerrar sesión. |

RF-31 a RF-46 son requisitos del propietario planificados, sin implementación. Los detalles como horario inicial 20:00, seguimiento por sesiones, almacenamiento de pasos y patrón de outbox son propuestas técnicas pendientes de validar. SRP de MainActivity es requisito no funcional confirmado por el propietario.

## Reglas y validaciones

Las solicitudes transitan solo de `PENDING` a `ACCEPTED`, `REJECTED` o `CANCELLED`. El vínculo es entidad independiente e histórica; la solicitud aceptada no cambia al desvincular. PostgreSQL debe impedir dos vínculos activos por atleta. La API debe comprobar rol, propiedad, vigencia y transiciones en cada operación, también bajo concurrencia. No se confía en IDs del cliente para determinar propietario. Rutinas: exactamente un atleta asignado, al menos un ejercicio, enteros positivos y ejercicios ordenados. Las reglas propuestas sobre solicitudes pendientes, acceso a rutinas históricas y eliminación se registran en [decisions.md](decisions.md).

La calculadora emplea peso para longitud OMS hasta 23 meses, IMC por edad y sexo CDC entre 2 y 19 años, e IMC adulto desde los 20. Para menores de 19 usa FAO/OMS/UNU para metabolismo basal y EER 2023 para energía diaria; entre 19 y 78 aplica Mifflin-St Jeor y desde 79 FAO/OMS/UNU. Desde 19 el mantenimiento multiplica la tasa basal por 1.2, 1.375, 1.55 o 1.725. El IMC adulto se clasifica sin redondear con límites 18.5, 25 y 30. Los campos comienzan vacíos; los resultados se calculan al pulsar Calcular y son orientativos.

Hábitos fijos: ocho vasos de agua, 8,000 pasos, siete horas de sueño, 30 minutos de entrenamiento y 10 de estiramiento. Se registran manualmente, salvo la integración opcional del sensor durante una sesión activa para observar pasos; el hábito de caminar 8,000 pasos conserva alternativa manual. No se promete seguimiento continuo de 24 horas. Si hoy aún no cumple y ayer sí, la racha previa continúa hasta terminar el día. Conservar historial suficiente para mejor racha y cruzar meses/años.

## Calidad, infraestructura y exclusiones

UI en español, Material 3 oscuro, accesibilidad (contraste 4.5:1, táctiles 48 dp, semántica, texto escalable), estados completos, pruebas unitarias, de red, UI, backend PostgreSQL y extremo a extremo. API REST propia, HTTPS en producción, datos sensibles fuera de Git, errores tipados y sin trazas internas. Una sola EC2 con PostgreSQL y FastAPI, presupuesto del laboratorio 50 USD; no RDS.

La exclusión anterior de Room/SQLite Android y consulta offline quedó sustituida: ambos son obligatorios según la rúbrica oficial de Unidad 4. Fuera del alcance actual permanecen Health Connect, GPS, cámara, micrófono, Bluetooth, NFC, chat, pagos, cambio de rol, panel admin, seguimiento corporal por entrenador, varios entrenadores activos, infraestructura distribuida y Firebase como sustituto de API. Hardware elegido, FCM como transporte y WorkManager para recordatorios sí son requisitos planificados.

## Actualización v5.1 propuesta · ingeniería de requerimientos

**Fecha:** 27-11-2026. Esta propuesta prioriza la [especificación y rúbrica oficiales](rubric-compliance.md) y conserva los 46 IDs anteriores; únicamente `users` y el backend de RF-01/02 están implementados. La etapa 03 se integró en `develop` mediante [PR #2](https://github.com/253418-m/FitTrack/pull/2), merge `12df7874276bece8e682a5540806238f2145fff1`. Los cambios de alcance posteriores requieren aprobación antes de implementarse.

**Negocio:** atletas necesitan rutinas personalizadas y progreso saludable; entrenadores necesitan administrar vínculos, atletas y rutinas. El MVP aporta P01 vínculo formal, P02 rutinas asignadas y P03 hábitos/actividad **propuesto** con datos de API; [flujos](business-processes.md), [historias](user-stories.md), [modelo](data-model.md) y [contrato](api-contract.md). La app web es opcional.

### Actores y matriz de permisos objetivo

| Funcionalidad | Público | ATHLETE | TRAINER | Restricción servidor |
|---|---|---|---|---|
| Registro/login | Sí | Sí | Sí | Rol elegido al registro, inmutable |
| Sesión, logout, identidad y Contáctame | Solo Login/registro; Contactame público no aprobado | Sí | Sí | JWT para recursos privados; 401 sin identidad |
| Búsqueda/perfil de entrenador | No | Sí | No | Perfil sin email, hash ni atletas |
| Crear/cancelar solicitud | No | Sí | No | Solo solicitud propia, sin vínculo incompatible |
| Recibir/aceptar/rechazar solicitud | No | No | Sí | Solo destinatario; 403 para rol ajeno |
| Consultar/terminar vínculo | No | Propio | Propio | Participante autorizado; máximo uno activo por atleta |
| Consultar atletas vinculados | No | No | Sí | Solo vínculos propios |
| Crear/editar/eliminar rutina | No | No | Sí | Entrenador propietario y vínculo vigente |
| Leer rutina y caché | No | Asignada | Propia | API revalida vínculo/propiedad; caché por usuario |
| Registrar/consultar hábitos | No | Propios | No | Identidad del JWT, nunca user_id del cliente |
| Push/dispositivo | No | Propio | Propio | Instalación asociada al usuario autenticado |
| Calculadora, preferencias, biometría | No | Propio | Propio | Datos locales segregados; biometría no sustituye JWT |

`401` significa autenticación ausente/inválida; `403` significa identidad válida sin permiso. Ocultar botones no sustituye autorización API. La UI debe presentar carga, vacío, error y reintento.

### RF incorporados — propuestos, sin implementación

| ID | Requisito | Origen / proceso |
|---|---|---|
| RF-47 | Contáctame envía formulario validado a `POST /api/v1/contact` y persiste mensaje real; backend implementado para ambos roles autenticados. Pantalla Android disponible para ambos roles. El correo se abre mediante un Intent independiente. | Docente, transversal |
| RF-48 | Contáctame abre al menos un Intent de contacto con dato autorizado y maneja ausencia de aplicación; `ACTION_SENDTO` abre una aplicación de correo con el destinatario institucional. Si no hay una compatible, se permite copiar la dirección. | Docente |
| RF-49 | Room guarda copia local de rutinas asignadas y ejercicios autorizados, con esquema versionado. | Docente, P02 |
| RF-50 | Atleta consulta copia Room vigente sin conexión; distinguir sin caché de lista vacía y mostrar antigüedad. | Docente, P02 |
| RF-51 | Al recuperar conectividad durante flujo activo, revalidar API y actualizar/eliminar copias; reintento manual y errores tipados. | Docente, P02 |
| RF-52 | Cache privada aislada por usuario y limpiada al logout; no mostrar ante 401/revocación expresa; acceso offline limitado a sesión previamente autenticada y vigente, sin nuevo login offline; revocación desconocida requiere conexión. P04.A implementado y validado automáticamente (ver cobertura). | Seguridad, P02 |
| RF-53 | Propuesta P03: API persiste por atleta/fecha el estado de cinco hábitos, progreso observado acotado y auditoría UTC, con unicidad real. | Negocio propuesto |
| RF-54 | Propuesta P03: API devuelve día, historial suficiente y rachas derivadas; meta al completar al menos 3 de 5. | Negocio propuesto |
| RF-55 | Propuesta P03: atleta corrige hábitos con versión optimista. Al cambiar de fecha, Hoy consulta el nuevo registro y conserva el histórico. El conflicto concurrente 409 no sobrescribe silenciosamente. El restablecimiento queda disponible por contrato para clientes anteriores. DELETE físico aprobado D04: comparar UUID de instancia no reutilizable y versión, incluso al recrear. | Negocio propuesto |
| RF-56 | Formularios, red y persistencia presentan errores tipados y reintento; nunca muestran éxito antes de confirmación remota. | Docente, transversal |

**Inventario propuesto: 56 RF únicos.** RF-08/09 pasan de persistencia exclusivamente DataStore a remota **solo si se aprueba P03**; se mantienen sus cinco hábitos, meta y semántica de racha. RF-04 pasa a limpiar también caché Room. RF-10/11 incorporan lectura offline condicionada. RF-31–35 y RF-40–45 permanecen planificados. No se reutiliza ningún ID con significado incompatible.

### Priorización MoSCoW revisada y cobertura

| Prioridad | Alcance verificable |
|---|---|
| MUST | HU01–HU23, HU30–HU32: auth, roles, Contactame, P01–P03 propuesto, CRUD de rutinas, progreso diario, Room, FCM y los tres hardware. RF-08, RF-09 (meta básica), RF-12, RF-16 (eliminar), RF-26 y RF-30 (consulta/copia del identificador público) se mantienen explícitos. También HTTPS, Clean/Hilt/Retrofit y pruebas de UseCase/ViewModel. |
| SHOULD | HU24–HU27 y HU29: calculadora, rachas ampliadas, recordatorio local, Deshacer y preferencias avanzadas. RF-09 (racha), RF-16 (Deshacer), RF-36 y RF-37 se separan de la funcionalidad Must correspondiente. |
| COULD | HU28: copiar/compartir username o UUID público mediante Intent; estadísticas adicionales e historial independiente de entrenamientos. |
| WONT en este MVP | Web opcional, chat, pagos, múltiples entrenadores activos, escritura offline, seguimiento avanzado de repeticiones, RDS, Redis, microservicios y Firebase Authentication. |

Las preferencias o permisos **indispensables** para recibir FCM y asociar/desasociar dispositivo son Must dentro de HU23/RF-31–RF-35, RF-38–RF-39 y RF-46; solo la personalización avanzada es Should. La activación biométrica es voluntaria para el usuario aunque HU22 se planifica como Must para demostrar el tercer hardware. No se rebajan compromisos ya acordados sin aprobación. P03 remoto sigue propuesto.

### Trazabilidad RF → HU (cobertura semántica planificada)

| RF | HU responsable | Proceso / observación |
|---|---|---|
| RF-01–RF-02 | HU01–HU02 | Auth; backend probado, Android pendiente |
| RF-03–RF-05 | HU03–HU05, HU22 | Sesión, logout, rol |
| RF-06–RF-07 | HU24 | Calculadora Should |
| RF-08–RF-09 | HU18–HU20, HU25–HU26 | P03; meta Must, rachas y recordatorio Should |
| RF-10–RF-11 | HU15, HU17 | P02; lectura autorizada/offline |
| RF-12–RF-13 | HU16, HU30 | P02; rutinas propias entrenador |
| RF-14–RF-16 | HU14, HU16, HU27 | P02; crear/editar/borrar Must, Deshacer Should |
| RF-17–RF-18 | HU13–HU16, HU30 | P02; atletas y estados de operación |
| RF-19–RF-20 | HU08 | P01; búsqueda/perfil público |
| RF-21–RF-24 | HU09–HU10 | P01; solicitud y resolución |
| RF-25–RF-26 | HU11, HU31 | P01; estado/entrenador activo |
| RF-27–RF-29 | HU12–HU13 | P01/P02; fin y detalle de atleta |
| RF-30 | HU08, HU32, HU28 | Búsqueda y copia Must; compartir Intent Could |
| RF-31–RF-35 | HU23 | FCM y dispositivos Must |
| RF-36–RF-37 | HU26, HU29 | Recordatorio/preferencias Should |
| RF-38–RF-39 | HU23 | Destino protegido, permiso/canal Must |
| RF-40–RF-42 | HU21–HU22 | Háptica y biometría Must |
| RF-43–RF-45 | HU20–HU22 | Pasos, disponibilidad y alternativas Must |
| RF-46 | HU04, HU23 | Logout y desasociación |
| RF-47–RF-48 | HU06–HU07 | Contactame Must |
| RF-49–RF-52 | HU04, HU17 | Room y seguridad offline Must |
| RF-53–RF-55 | HU18–HU19, HU25 | P03 remoto propuesto |
| RF-56 | HU06, HU14–HU19 | Errores y reintentos transversales |

**56 RF únicos en la matriz de requisitos; 32 HU propuestas.** La tabla indica planificación, no funcionamiento verificado. El único componente completo en backend sigue siendo auth etapa 03. Ver [contrato](api-contract.md), [procesos](business-processes.md), [HU](user-stories.md), [rúbrica](rubric-compliance.md).

**No funcionales:** Kotlin/Compose/Material 3, Navigation Compose, MVVM con dominio sin Android, StateFlow/UiState inmutable, corrutinas, Hilt, Retrofit/Serialization/OkHttp, Room y DataStore; accesibilidad, HTTPS, secretos fuera de Git, pruebas reales y Version Catalog. Proyecto de Cálculo Vectorial no aplica.

**Dependencias y aprobaciones:** 03.R.3 crea wireframes; 04 Android auth; 04.B Contactame; 05–10 P01/P02; 09.B Room; 11.A/B P03; luego FCM, hardware, HTTPS y aceptación. Aprobar P03, Contactame, política offline, riesgo biométrico y prioridades Should antes de implementar.

## Requisitos vigentes v6.0

RF-01 conserva identidad y validaciones y exige un código individual de invitación. Los nuevos códigos usan 12 caracteres sin símbolos ambiguos y se presentan en tres bloques de cuatro. Los anteriores conservan su valor exacto. El servidor asigna el rol y limita temporalmente los intentos de registro. RF-08/RF-09 pasan a cuatro hábitos y meta personal 3 de 4; entrenar 30 minutos se sustituye por cumplimiento independiente de la rutina asignada. RF-14 requiere fecha de asignación y unicidad por atleta/fecha. RF-19/RF-20 usan catálogo de entrenadores activos del gimnasio, manteniendo búsqueda username/UUID y vínculo formal. RF-43–RF-45 eliminan toda alternativa manual de pasos: sin sensor/permiso, tarea pendiente con explicación. Los RF anteriores incompatibles quedan históricos, no son criterios actuales.

| ID | Requisito v6.0 | Prioridad / estado |
|---|---|---|
| RF-57 | Registro mediante invitación individual válida, rol derivado, código no persistido en Android ni en texto claro en PostgreSQL | Must; IMPLEMENTED, E2E pendiente |
| RF-58 | CLI privada de capacidad/invitaciones; límites activos y reservas serializados por rol; emisión/revocación/consumo transaccionales | Must; IMPLEMENTED |
| RF-59 | Desactivar cuenta bloquea login y JWT anterior; revisión de usuarios anteriores sin desactivación automática | Must; IMPLEMENTED |
| RF-60 | Una rutina asignada por atleta y fecha local de gimnasio; Hoy muestra rutina y hábitos | Must; PLANNED |
| RF-61 | Atleta confirma cumplimiento de rutina propio; entrenador consulta historial de sus asignaciones, separado de hábitos privados | Must; PLANNED |
| RF-62 | Servidor deriva walk_completed de observación >=8000; rechaza booleano/entrada manual y evita duplicados de dispositivo/día | Must; PLANNED |

Inventario: RF-01–RF-62 (62 IDs), manteniendo trazabilidad histórica. Rutina no suma un quinto hábito ni modifica la meta personal. Room, FCM, tres hardware, Contactame, HTTPS y pruebas conservan obligatoriedad. Opiniones/puntuaciones Should después del núcleo; fuera de alcance pagos, mensualidades, aforo presencial, chat y múltiples gimnasios.

## P05.B

RF-40 contempla vibración por cuenta para el atleta al confirmar una nueva rutina completada (E26 con `X-Routine-Completion-Created: true`), el cruce de 8,000 pasos (E34) o la primera transición de menos de tres a tres o cuatro hábitos del día (E23 o E34). Si E34 alcanza ambas metas, emite un solo pulso. Para el entrenador, se emite un pulso al confirmar la creación y asignación (E15), una edición que cambie el contenido (E16) o la eliminación (E17).

## Convención permanente de mensajes

Los textos de la interfaz deben usar español natural y claro, preferentemente de México. Explican qué ocurrió y, cuando ayude, qué puede hacer la persona. Evitan detalles técnicos (API, servidor, token, caché, códigos internos) que no aporten a la acción. Distinguen con precisión acciones confirmadas, pendientes, datos guardados sin conexión, errores, permisos y hardware no disponible. Los códigos internos y detalles de implementación se conservan para el código y la documentación técnica; nunca se presenta como exitoso un cambio aún no confirmado.

## P05.C.2 · Persistencia de sesión activa

P05.C.2 actualiza HU22 y RF-03, RF-41, RF-42 y RF-45. Ambos roles restauran la sesión activa cifrada y vigente tras retirar FitTrack de Recientes, recrear el proceso o reiniciar el dispositivo. Al cerrar sesión voluntariamente, la copia recuperable queda inaccesible hasta que el usuario complete la autorización criptográfica y la validación remota. Olvidar cuenta elimina ese acceso local. La expiración original se conserva y una sesión vencida exige inicio de sesión con contraseña. El usuario confirmó el funcionamiento de la última versión en su celular.
