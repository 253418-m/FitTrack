# Decisiones y asuntos pendientes · FitTrack v6.1

## P09.A.1 · Decisiones aprobadas para el desarrollo

P09.0 auditó la línea base y P09.A definió la especificación. Esta sección aprueba el alcance y el diseño objetivo. La implementación sigue pendiente. El registro por invitación y los dos roles implementados describen la línea base operativa hasta el corte P09.G. Se conservan las decisiones anteriores como antecedente. Los IDs P09-D01–P09-D13 son independientes de D01–D11.

| ID | Decisión aprobada |
|---|---|
| P09-D01 | Un ADMIN para el único gimnasio del MVP. Aprovisionamiento y recuperación por CLI privado auditado sobre la misma identidad. Unicidad en PostgreSQL incluso si el ADMIN está inactivo. Login común sin selector, con rol determinado por el servidor. Alta pública y autodesactivación ordinaria de ADMIN excluidas. |
| P09-D02 | ADMIN da de alta solo ATHLETE y TRAINER previamente validados por el gimnasio. Solicita nombre completo, correo y rol. El servidor genera UUID y folio, crea la cuenta pendiente sin username ni hash de contraseña y conserva la sesión ADMIN. Alta sin motivo, contraseña temporal ni JWT para el destinatario. |
| P09-D03 | Folios MEM- y CON- por secuencias independientes, mínimo cuatro dígitos, crecientes, únicos bajo concurrencia, con saltos aceptables y sin reutilización. ADMIN queda fuera. El UUID conserva la identidad técnica y el username conserva su función en las vistas y el catálogo. |
| P09-D04 | account_status es la fuente de verdad. PENDING_ACTIVATION exige ambas credenciales nulas, ACTIVE ambas presentes, INACTIVE admite ambos pares. is_active solo durante la transición y con coherencia garantizada. Login y acceso protegido exigen ACTIVE. |
| P09-D05 | Conservar cupos existentes. Desarrollo verificado: 100 ATHLETE, 10 TRAINER y 10 plazas iniciales por entrenador, ajustables por los mecanismos vigentes. Pendientes reservan, activar convierte reserva en ocupación, expirar enlace conserva la reserva, desactivar libera. Reactivar exige cupo. Si baja el límite, bloquear altas/reactivaciones por encima del límite y permitir convertir una reserva existente sin aumentar el total. Excluir ADMIN. |
| P09-D06 | Separar autorización deportiva y estado de cuenta. Conservar exactamente la elegibilidad histórica. Las altas de ADMIN crean evidencia de autorización, que solo habilita recursos deportivos cuando hay cuenta activa y se cumplen rol y reglas del recurso. |
| P09-D07 | Preservar UUID, credenciales, correo, roles, vínculos y datos. Asignar folios faltantes de forma determinista. Las dos cuentas activas sin invitación consumida conservan sus permisos. Regularización privada con verificación, actor y motivo. |
| P09-D08 | Baja de cuenta deportiva con confirmación y motivo. Revocar sesiones y enlaces, desasociar FCM, liberar cupo y aplicar el fin de vínculo vigente. Cancelar solo rutinas elegibles de hoy o futuras sin cumplimiento. Conservar historial. |
| P09-D09 | Reactivación con confirmación, motivo y cupo. Con credenciales completas vuelve a ACTIVE. Sin ellas vuelve a PENDING_ACTIVATION con reenvío explícito. Se conservan vínculos cerrados, revocaciones y elegibilidad histórica. |
| P09-D10 | Comprobar session_version en cada acceso protegido. Incrementar en desactivación y recuperación de credenciales ADMIN, preservar al reactivar. Reautenticación única para sesiones anteriores al corte. Conservar biometría deportiva. ADMIN opera en línea con autorización confirmada. P10.B.1 habilita la biometría voluntaria con validación de sesión remota. Se mantienen las exclusiones de caché deportiva, pasos, recordatorios y FCM deportivo. |
| P09-D11 | Token opaco de 24 horas, uso único y propósito exclusivo. Usar fuente criptográfica, con 32 bytes como diseño candidato. Persistir digest y metadatos. GET no modifica ni consume. POST valida y confirma consumo, credenciales Argon2 y cambio de estado en una transacción. Reenvío invalida el enlace anterior. Correo y rol fijos. Login manual en Android tras activar. |
| P09-D12 | Mismo origen HTTPS configurado. Plantillas HTML y CSS en FastAPI, JavaScript mínimo si aporta valor. Adaptador de correo desacoplado y selección de proveedor en P09.D. Distinguir alta, aceptación del proveedor, fallo y resultado desconocido. Recuperar envío sobre la misma cuenta. Sin SPA administrativa, otro backend, App Links ni deep links de activación. |
| P09-D13 | En el corte G, retirar alta pública de Android y la creación en servidor. Antes de habilitar el flujo definitivo, cerrar el handler anterior en todas las instancias con 410 FEATURE_RETIRED, desactivar emisión CLI y mantener gym_invitations como historial. APK anteriores quedan sin capacidad de alta. |

**Precisiones de aprobación.** COR-01 adapta HU01, HU34, RF-01, RF-58 y RF-59, y retira HU33/RF-57 al corte. COR-02 amplía Contáctame a ADMIN mediante formulario, casos de uso, Intent y E19 explícito desde Ajustes. El permiso no se extiende a datos deportivos ni a FCM. COR-03 exige motivo de baja y reactivación con actor, fecha, acción y resultado auditables. COR-04 exige que E44 muestre éxito solo con prueba de activación poscommit. COR-05 distingue JSON administrativo y HTML público, y define conteos verificables. COR-06 vincula idempotencia a actor, operación y clave, con recibo histórico separado del estado actual. COR-07 limita el token original a la preparación, envío y validación necesarios, incluido el correo al destinatario, sin copiarlo a almacenamiento, logs, auditoría ni fixtures versionados. [Requisitos](requirements.md) · [Contrato](api-contract.md)

**Evidencia y aceptación externa.** Se conserva la evidencia de la auditoría y la implementación previa. Permanecen pendientes confirmación docente del Register restringido a ADMIN, proveedor, HTTPS público, cuatro referencias visuales y cierre físico e integral. El alcance no incluye pagos, mensualidades, contratos, datos bancarios, vencimientos de membresía, chat ni múltiples gimnasios.

## P05.A.5 · Seguimiento automático

El total diario parte del máximo entre el valor local válido y el confirmado para la misma cuenta, fecha y generación de restablecimiento. E34 recibe un acumulado. FitTrack no fusiona historiales de dispositivos simultáneos.

P05.A.5 sustituye la sesión manual del sensor por seguimiento automático opcional por cuenta y fija la duración predeterminada del JWT en 24 horas. Los JWT anteriores conservan su expiración. Cerrar sesión elimina el acceso local. Un JWT copiado sigue siendo válido hasta su vencimiento mientras la cuenta conserve acceso.

## P03.A · Precisión técnica vigente · 29-11-2026
Sin modificar decisiones de negocio v6.1: E22–E25 reutilizados y E34 añadido para separar pasos del reemplazo manual. Precondición explícita (UUID, revisión) o ambos null si ausente; valores idénticos no incrementan versión, pasos absolutos monotónicos por instancia. Se reutiliza advisory lock coaching 61001 antes de revalidar membresía para coordinar también desactivación; una mutación, un commit. UNIQUE mantiene defensa SQL. E24 deriva resumen/racha/semana de una sentencia, sin contadores almacenados. Racha actual incluye hoy cumplido o conserva la consecutiva hasta ayer mientras hoy está abierto; días pasados ausentes/incompletos interrumpen. Mejor racha se recalcula tras desmarcar/restablecer. Son precisiones técnicas de implementación, no nuevas instrucciones docentes. No se certifica origen físico de pasos.

## R3.3.4 · 28-11-2026

R3.3.4 · decisión expresa del usuario: búsqueda exclusiva por nombre y username; UUID interno sin cambios de esquema. Calendario Material 3 para consulta histórica y Pull to Refresh mejoran usabilidad; se conservan Reintentar y reconciliación explícita de escrituras. No equivale a aceptación manual de estas correcciones.

## Aplicación R3.2 · 28-11-2026

V61-D04/D05/D06 y V61-T05/T06 aplicadas al backend de opiniones. Elegibilidad exige atleta/entrenador activos autorizados, vínculo activo y cumplimiento persistido cuyo propietario original sea ese entrenador; experiencia de relación anterior sirve si existe nuevo vínculo activo. Lectura histórica no exige elegibilidad de escritura. Opinión permanece al finalizar/desactivar y sigue aportando al promedio; entrenador fuera de catálogo no se expone al atleta.

Escritura comparte lock61001 antes de revalidar, una transacción y commit antes de respuesta. Última escritura autorizada confirmada; PUT idéntico conserva timestamps. Paginación/total coherentes y agregados reales en una sentencia. No nueva instrucción docente; aceptación Android pendiente.

## Aplicación técnica R3.1 · 28-11-2026

V61-T01–T04/T06 aplicadas como criterios técnicos autorizados para esta etapa. Serialización global coaching 61001, con locks de cupo antes cuando procedan; servicios internos no hacen commit. Cambio valida destino antes de finalizar y rollback conserva anterior. Operador CLI se identifica por cuenta del sistema operativo (getpass.getuser), auditoría persistente motivo/fecha/relación; acceso al servidor debe seguir restringido.

Downgrade d603direct01 bloqueado explícitamente para evitar pérdida de capacidad/auditoría/cancelación. No hay reconciliación histórica necesaria en desarrollo según preflight. V61-T05 y opiniones quedan pendientes R3.2; no nuevas instrucciones docentes.

## Fuente normativa R3.0 · FitTrack v6.1 · 28-11-2026

Este apartado prevalece sobre reglas anteriores incompatibles. Aprobación del usuario, no nueva indicación docente. Los registros D01–D11 anteriores conservan sus IDs históricos; se utiliza el prefijo V61. Estado actualizado: R3.1 implementa localmente capacidad, selección/cambio, finalización, cancelación y niveles; opiniones R3.2 y Android v6.1 R3.3 siguen pendientes. El registro de aprobación R3.0 conserva su fecha y no acredita por sí mismo implementación.

| Decisión aprobada | Regla vigente objetivo |
|---|---|
| V61-D01 | Atleta autorizado selecciona entrenador; servidor crea vínculo directamente sin aceptación/rechazo. |
| V61-D02 | Capacidad individual inicial 10 atletas activos por entrenador, configurable; límites globales 100 atletas/10 entrenadores se conservan. |
| V61-D03 | Solo operador privado mediante CLI consulta/configura cupos; ningún ADMIN móvil ni API administrativa pública. |
| V61-D04 | Catálogo autorizado con identidad pública, capacidad total/ocupada/disponible y promedio/cantidad reales; búsqueda, disponibilidad y orden por valoración. Sin cupo permite consulta, no selección. |
| V61-D05 | Opiniones son Must; publicar es voluntario y nunca condiciona rutina o cambio. |
| V61-D06 | Una opinión editable por atleta/entrenador, rating entero 1–5, comentario opcional hasta 500; vínculo activo y al menos una rutina completada del propietario original para publicar/editar. Persistencia tras finalizar vínculo; promedio null y cantidad 0 sin registros. |
| V61-D07 | Cambio atómico: validar vínculo esperado y destino; finalizar anterior y crear UUID nuevo o rollback íntegro. |
| V61-D08 | Preservar usuarios, invitaciones, solicitudes históricas, relaciones, rutinas, ejercicios y cumplimientos; no reactivar relaciones ni alterar Carlos–Luis. Retirar escrituras de solicitudes. |
| V61-D09 | Navegación TRAINER Rutinas/Atletas/Opiniones; Opiniones sustituye Solicitudes, Mis atletas muestra capacidad del gimnasio. |
| V61-D10 | Fidelidad visual requiere revisión propia respecto a referencias finales; aprobación funcional no la acredita. |

Requisito adicional aprobado V61-NIVEL: valores exactos Principiante, Intermedio, Avanzado, selector Material 3 conservando valor al editar; dominio/API/SQL coherentes, previa revisión histórica sin conversiones arbitrarias.

### Precisiones técnicas propuestas (no aprobación expresa docente)

- V61-T01: ocupación derivada de trainer_athletes activos; disponibles = capacidad menos ocupados. CLI no reduce por debajo de ocupación. Si ocupación inicial supera 10, detener migración y pedir ajuste explícito; nunca desvincular automáticamente.
- V61-T02: atleta termina/cambia; entrenador deja de finalizar unilateralmente desde app. Operador CLI finaliza con motivo y auditoría, ended_by null y motivo ADMINISTRATIVE. Desactivación sigue liberando plazas.
- V61-T03: bajo lock coaching 61001, terminar/cambiar/desactivar cancela rutinas no completadas de hoy/futuro, preservando filas/ejercicios; cancelled_at UTC y cancellation_reason RELATIONSHIP_ENDED. COMPLETED y MISSED históricos intactos. CANCELLED se distingue de borrado e incumplimiento; libera fecha. Propiedad histórica y revocación de acceso del atleta se conservan.
- V61-T04: orden cupo global 60001/60002 cuando proceda → coaching 61001 → filas. Selección, cambio, CLI de capacidad, desactivación y mutaciones/cumplimiento de rutinas revalidan dentro de la transacción. No contar plazas mediante contadores editables.
- V61-T05: autor público de opinión = PublicMember (id,name,username), sin email ni hábitos; solo autor edita y solo mientras cumpla elegibilidad. Sin borrado público en este MVP. Paginación por offset/limit propuesta.
- V61-T06: conservar escrituras ambiguas bloqueadas hasta reconciliación GET; nunca repetir POST a ciegas ni atribuir causalidad a una coincidencia observada.

Ver [requisitos](requirements.md), [contrato objetivo](api-contract.md), [migraciones](data-model.md) y [plan único](development-plan.md).

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

## Requisitos confirmados por el propietario

MainActivity cumple responsabilidad única: aloja Compose, el tema y FitTrackApp, sin lógica de negocio. Son obligatorias API REST propia, FastAPI, PostgreSQL en la **misma instancia EC2** que la API, presupuesto académico de **50 USD**, dos roles y vínculo formal, CRUD de rutinas, integración de hardware solicitada por el docente y notificaciones push, hábitos locales y calculadora en memoria. Un solo módulo Android inicialmente. La exclusión anterior de Room es histórica y contradice la rúbrica oficial de Unidad 4; su incorporación queda pendiente de una decisión de alcance. No RDS, microservicios, Firebase como sustituto de la API ni aplicaciones separadas por rol. En etapa 01 solo se implementan arranque local y `GET /health`.

## Políticas de negocio propuestas para validar

1. Máximo una solicitud pendiente por atleta, con índice parcial.
2. Atleta vinculado no envía otra solicitud; pendiente puede cancelarse.
3. Rutina conserva referencia al vínculo por el que fue asignada.
4. Terminar vínculo revoca acceso del atleta a esas rutinas; entrenador mantiene propiedad.
5. Rutina de vínculo terminado requiere reasignación activa antes de editar.
6. Nuevo vínculo con entrenador anterior no reactiva rutinas antiguas.
7. Eliminación lógica `deleted_at` y restauración del mismo registro para Deshacer.
8. Meta diaria de hábitos: tres de cinco; conservar historial para mejor racha.
9. Servidor asigna fechas remotas, incluida creación de rutina inmutable.
10. UUID como ID público; en etapa 03 se adoptó username ASCII de 3–30 caracteres (`a-z`, `0-9`, punto, guion bajo), minúsculas y espacios externos eliminados; correo validado, minúsculas y máximo 254 caracteres.
11. Rangos seguros para peso, estatura y edad adulta por definir.
12. En etapa 03 se adoptó `error: {code, message, details}` y JWT HS256 de 30 minutos configurables, con issuer/audience fijos y clave externa de mínimo 32 bytes. No hay refresh ni revocación inmediata.

## Implementaciones técnicas propuestas dentro del plan v5.0

Para cumplir la integración de hardware se proponen tres familias: actuador, respuesta única y flujo continuo. La selección concreta se validará al implementar cada etapa.

- Actuador: vibración háptica con `VibratorManager`/ `Vibrator` según API, solo por eventos reales y con cancelación.
- Respuesta única: biometría opcional con AndroidX Biometric y Keystore; no reemplaza login/JWT remoto.
- Flujo continuo: `TYPE_STEP_COUNTER` mediante `SensorManager` y `callbackFlow`, solo durante **sesiones activas**, con alternativa manual para el hábito de caminar 8,000 pasos. No se promete seguimiento de 24 horas.
- Push: Firebase Cloud Messaging como transporte, Firebase Admin solo en servidor, `device_registrations` y `notification_outbox` propuestos para entregas tras commit e idempotencia.
- Recordatorios: WorkManager local por usuario con horario inicial propuesto de **20:00** configurable; sin garantía de hora exacta. Las preferencias y el cierre de sesión controlarán los trabajos.
- 24 vistas de diseño son inventario planificado, no pantallas implementadas.

## Contradicciones y fuentes

El contexto v5.0 sustituye exclusiones anteriores de sensores, push y WorkManager. Las solicitudes entre entrenador y atleta son obligatorias y una rutina solo puede asignarse a un atleta vinculado. Los diez mockups originales no cubren el alcance actual. El PDF aprobado y las exportaciones SVG/PNG están en el directorio hermano local `FitTrack-references`, fuera del repositorio. El tema de etapa 02.2 es oscuro fijo, sin colores dinámicos, con tokens centralizados y componentes Compose sin lógica de negocio. Los roles Material 3 se declaran explícitamente para evitar colores predeterminados ajenos. El rojo de marca `#DC2626` permanece como fondo del botón principal con texto blanco; `colorScheme.primary` usa `#FF7777` para texto y controles sobre superficies oscuras (6.33:1 sobre `#202020`, 5.65:1 sobre `#292929`). `onPrimary` usa fondo oscuro. El tema busca una Activity a través de ContextWrapper para configurar barras del sistema sin conversión directa insegura. `#777777` se reserva para bordes interactivos con contraste mínimo 3:1 en las tres superficies; `#353535` se conserva para divisores decorativos. El tema fuerza iconos claros en las barras del sistema. Se priorizan las páginas 4 y 20 sobre sus variantes; los glifos de Preview no definen la iconografía final. Los hallazgos sobre el repositorio docente fueron aportados por el supervisor y no se atribuyen a inspección directa en esta revisión. Ricetta y repositorios docentes no se modifican.

## Riesgos y pendientes técnicos

- Concurrencia al aceptar solicitudes, desvincular y asignar: restricciones y transacciones PostgreSQL con pruebas reales.
- DataStore no cifra: token protegido con Keystore y limpieza de estado al cerrar sesión.
- La advertencia **Starlette/httpx** se resolvió en etapa 03 usando `httpx2==2.16.2` solo en pruebas, conforme a la documentación actual de Starlette; la suite PostgreSQL real pasó sin esa advertencia. La primera ejecución aprobó 48 pruebas sin omisiones; la repetición sobre base ya migrada omitió solo el segundo downgrade por seguridad.
- Verificar permisos IAM, región, vigencia, tipos de instancia, precios y saldo antes de crear AWS. `t3.small` es opción, no recurso elegido.
- Una EC2 es punto único de fallo y exige respaldo/restauración externos autorizados. EBS, IPv4, transferencia, snapshots y créditos CPU pueden generar cargos.
- HTTPS exige nombre y certificado confiables; no desactivar validación TLS.
- La etapa 01 se publicó en GitHub con commit `16f05f788efcbd199278d0291d2e90f7b7974693`. La etapa 02.2 se publicó e integró en `develop` mediante PR #1, merge commit `581bc52523dace75d55b7cedee4c13c05064ef16`; la revisión 02.3 había aprobado compilación, 3 pruebas unitarias, lint y 11 pruebas instrumentadas en Pixel 10 Pro XL AVD. El arranque actual se verificó y la captura final se conserva fuera del repositorio. La prueba de contraseña se ajustó para distinguir `InputText` editable de `EditableText` enmascarado. Quedan pendientes la comprobación en dispositivo físico y TalkBack. La autoría real de la etapa 02 fue confirmada por el propietario como `253699-bot`; la identidad se configuró solo en este repositorio. El push de etapa 02 ya se realizó; en el momento de esa nota la etapa 03 aún no tenía commit ni push. El estado vigente se registra en la revisión v5.1 inferior.
- RDS se excluye por requisito y presupuesto. La omisión anterior de Room estaba pendiente de corrección en el commit de autenticación; la propuesta documental v5.1 inferior ya la sustituye, sin implementar Room.

## Decisiones técnicas de etapa 03

- SQLAlchemy 2 síncrono con psycopg 3; rutas `def` para operaciones bloqueantes. Sesión nueva por solicitud, commit/rollback desde servicio, cierre garantizado.
- Modelo único `users`; UUID y tiempos UTC asignados por servidor, `TIMESTAMPTZ`, restricciones UNIQUE y CHECK reales. Migración Alembic `bd7cce2c8602` aplicada en `fittrack_dev` y verificada con upgrade/downgrade/upgrade inicial en `fittrack_test`; ambas bases quedaron en head.
- Argon2id de 19 MiB, 2 iteraciones y paralelismo 1 según mínimo recomendado por OWASP. Sal aleatoria de la biblioteca; límite de contraseña 8–128 caracteres sin truncamiento.
- JWT HS256 con clave externa, firma, expiración, emisor, audiencia y claims obligatorios; `sub` UUID. La base sigue siendo autoridad para el rol. Hash ficticio para reducir diferencia temporal cuando no existe correo; no elimina toda filtración temporal. Protección contra intentos repetidos corresponde a endurecimiento posterior.
- `/health` no depende de PostgreSQL. No hay migraciones automáticas. `TEST_DATABASE_URL` se verifica antes de cualquier operación de integración y debe apuntar a `fittrack_test` local, diferente de desarrollo, con rol no superusuario.
- PostgreSQL 18.6 local responde en 127.0.0.1:5432, pero el servicio ya escucha también en 0.0.0.0 y ::. No se cambió su configuración; revisar alcance de red/firewall antes de considerar la instalación segura. Ambas bases FitTrack y sus roles propietarios se verificaron con servidor 18.6 real; no tienen SUPERUSER, CREATEDB, CREATEROLE, REPLICATION, BYPASSRLS ni CONNECT cruzado. El firewall no pudo leerse sin privilegios administrativos y `pg_hba_file_rules` denegó consulta (SQLSTATE 42501); no se comprobó exposición externa.
- `email-validator` rechaza dominios reservados `.test` en los ejemplos de prueba; se usan direcciones ficticias `example.com` para las pruebas. Dos usuarios ficticios creados durante validación HTTP permanecen en `fittrack_dev`; no se borraron usuarios existentes.
- En etapa 03.2 se limitó la contraseña de login a 128 caracteres sin normalización, se restringieron los nombres de campo en errores a una lista permitida, y SQLAlchemy/Alembic ocultan parámetros de consultas en sus errores. `PublicUser` incluye correo únicamente para el usuario autenticado y no es un esquema válido para futuros perfiles públicos. El control de intentos repetidos de login sigue pendiente antes del despliegue.

## Revisión de decisiones para v5.1 · 27 de noviembre de 2026

**Estado:** propuesta documental pendiente de aprobación. La etapa 03 de autenticación se integró mediante PR #2, merge `12df7874276bece8e682a5540806238f2145fff1`. Las decisiones históricas que excluían Room, limitaban hábitos a DataStore o fijaban siete entidades/46 RF como límite quedan **sustituidas** por la obligación docente y el alcance propuesto; los identificadores RF-01–RF-46 se conservan y se añaden RF-47–RF-56. Las 24 referencias visuales originales se preservan y se proponen vistas/variantes nuevas. Se mantienen 22 etapas principales más subetapas.

- **Por aprobar:** P03 hábitos diarios remotos frente a completaciones de rutina; esta propuesta elige hábitos para reutilizar Hoy y el sensor de pasos. No se implementan ambas.
- **Por aprobar:** Contactame autenticado para ambos roles, campos, retención de mensajes y al menos un canal Intent con dato de contacto real autorizado. Acceso público adicional no autorizado.
- **Por aprobar:** política offline conservadora: caché de la cuenta con sesión local protegida, JWT dentro de su vigencia y última autorización conocida; antigüedad de datos no concede acceso. JWT expirado bloquea lectura, incluso sin red. No se aprueba una extensión de 24 horas. Revalidar al recuperar conectividad, ocultar ante 401/revocación expresa y limpiar al logout. Sin red no se conoce revocación remota inmediata; biometría jamás renueva JWT.
- **Riesgo docente:** biometría puede considerarse transversal; confirmar que cuenta como tercer hardware. QR por cámara es alternativa, no cuarta integración aprobada.
- **Opcional técnico:** outbox transaccional para fiabilidad FCM; no es requisito literal. Evitar infraestructura desproporcionada.
- **Should conservados:** calculadora, rachas, WorkManager y Deshacer. Aplazar complejidad adicional si los Must no están verificados.

Ver [requisitos](requirements.md), [procesos](business-processes.md), [historias](user-stories.md) y [rúbrica](rubric-compliance.md). No se modificó implementación en 03.R.2.

## Corrección 03.R.2.1

Contacto autenticado toma nombre/correo de `users` y solo recibe asunto/mensaje; acceso público y retención siguen pendientes. P03 propone PUT completo con versión optimista y DELETE explícito del día propio, no PATCH simultáneo. Historial y rachas se derivan de días confirmados. Recordatorio local se omite cuando el progreso remoto no puede verificarse, evitando afirmar falsamente que faltan hábitos. La aprobación final del alcance sigue pendiente.

## Registro visual 03.R.3 y decisiones abiertas

Se inspeccionaron 13 PNG v5.1 y 24 vistas originales; 13 SVG homónimos se localizaron sin renderizado individual. [Inventario](design/mockup-inventory.md): 25 vistas únicas, diseño base revisado y cobertura parcial de 26 HU Must. HU32 exige consultar/copiar el identificador completo; HU28 mantiene compartir por Intent como Could. HU18 exige confirmación para restablecer el día. Los elementos ilustrativos de Stitch no amplían el contrato.

| Decisión propuesta | Justificación e impacto | Estado |
|---|---|---|
| P03 hábitos remotos | Tercer proceso con PostgreSQL y pasos; requiere API, pruebas y estados Hoy | Pendiente de aprobación |
| Lectura offline con JWT vigente | Separa antigüedad de caché de autorización; bloquea al expirar sesión | Pendiente de aprobación |
| Borrado físico o lógico del día | DELETE restablece progreso y recalcula rachas; define auditoría/retención | Pendiente de aprobación |
| Retención de Contactame | Limita datos personales y operaciones futuras | Pendiente de aprobación |
| Medio de contacto autorizado | ACTION_SENDTO necesita dirección real; sin ella solo formulario API | Pendiente de aprobación |
| Biometría como tercer hardware | Valor de protección privada, posible interpretación docente distinta; QR solo alternativa | Pendiente de confirmación docente |
| Reparto de subetapas | Preserva autoría real y distribución principal | Pendiente de acuerdo del equipo |

## D01–D11 · aprobación expresa del usuario · 03.R.4

Todas las decisiones de esta tabla están **APPROVED por el usuario**. No constituyen aprobación docente ni evidencia funcional.

| ID | Decisión aprobada y efecto normativo |
|---|---|
| D01 | P03 hábitos/actividad con API y PostgreSQL como fuente de verdad; cinco hábitos binarios (8 vasos, 8000 pasos, 7 horas, 30 minutos entrenar, 10 estirar), meta ≥3/5, progreso y rachas. Datos privados del atleta; DataStore solo preferencias y auxiliares. |
| D02 | Room conserva rutinas/ejercicios del atleta, lectura local, actualización al reconectar, aislamiento por cuenta, limpieza al logout y retirada al conocer revocación. Sin escritura offline. |
| D03 | Offline exige sesión protegida, JWT vigente, caché propia y última autorización válida; expiración bloquea. Biometría no extiende JWT ni existe permiso extra de 24 horas. Revocación no es instantánea sin red. |
| D04 | DELETE físico del registro diario propio, confirmación explícita, control concurrente y actualización de progreso/historial/rachas tras servidor. Comparar UUID de instancia no reutilizable y versión para impedir ABA entre eliminación y recreación; probarlo en 11.A. |
| D05 | Contactame autenticado desde Configuración para ambos roles. Nombre/correo derivados del usuario, solo lectura; asunto 1–120 y mensaje 1–2000; POST /api/v1/contact y éxito tras 201 persistido. El usuario descartó el envío SMTP para ajustar el alcance al requerimiento docente. Se conservan el formulario persistente y el Intent de correo independiente. |
| D06 | ACTION_SENDTO mailto con manejo de aplicación ausente. Canal independiente dirigido a `253418@it2id.upchiapas.edu.mx`, con opción de copiar la dirección si falta una aplicación. Validación física pendiente. |
| D07 | Conservar mensajes durante operación/evaluación MVP, acceso restringido y eliminación controlada posterior. Sin plazo exacto ni promesa de respuesta. P06.A solo expone el envío autenticado. Un POST repetido crea otro mensaje, por lo que P06.B debe evitar reintentos automáticos. |
| D08 | HW01 vibración, HW02 biometría voluntaria y HW03 pasos mediante DataSources, RepositoryImpl, UseCases/Hilt; permisos, alternativas y cancelación. El usuario confirmó el 01-12-2026 que el docente aceptó la biometría como tercer hardware. La cámara con QR sigue siendo una contingencia. |
| D09 | FCM/Admin: TRAINER_REQUEST_RECEIVED, TRAINER_REQUEST_ACCEPTED, TRAINER_REQUEST_REJECTED, ROUTINE_ASSIGNED; dispositivos asociados/desasociados con seguridad. WorkManager local solo si verifica meta pendiente. |
| D10 | Conservar 22 etapas, ramas, puntos de integración y funcionalidades Should/Could acordadas; subetapas aprobadas según plan. |
| D11 | Completar wireframes incrementalmente antes de cada feature Must, reutilizando componentes. Cobertura global parcial y C01 no completamente acreditado. |

**Verificaciones externas abiertas:** correo real autorizado; disponibilidad de hardware físico; brechas visuales Must; aclaración sobre historias por proceso y conversión de puntos; renderizado Mermaid y verificación independiente SVG; pruebas funcionales, seguridad, firewall, FCM y HTTPS. Estas verificaciones no suspenden la aprobación de alcance. Otras decisiones técnicas no incluidas, como el outbox o límites técnicos aún no fijados, conservan su estado propio.

## Decisiones vigentes v6.0 (aprobadas por el usuario)

V6-D01: FitTrack Gym, gimnasio único y dos roles móviles; administración CLI privada. V6-D02: invitaciones individuales por rol, capacidades iniciales configurables 100/10 y vigencia 48 h; rol servidor. V6-D03: catálogo activo y vinculación formal única. V6-D04: rutina diaria única por atleta/fecha, Hoy combina rutina y hábitos. V6-D05: cuatro hábitos (agua/pasos/sueño/estiramiento), meta 3/4; cumplimiento de rutina independiente e historial propio del entrenador. V6-D06: pasos automáticos exclusivamente, sin alternativa manual; opiniones/puntuaciones Should posteriores al núcleo.

Estas decisiones sustituyen D01 v5.1 en cantidad/meta/seguimiento y las reglas incompatibles de registro libre, campos role cliente y aplazamiento del historial independiente. Se conservan Room, acceso conservador con JWT vigente, Contactame, seguridad, FCM, hardware y HTTPS. No se modifican identidades Git ni atribuciones previas. Pendiente: políticas detalladas de fechas/dispositivo, relaciones al desactivar y visuales de las features futuras. No se afirma aceptación académica total.
## Decisiones técnicas P01.A · 2026-11-28

Se implementa la membresía de P01 con evidencia de invitación consumida por el mismo usuario/rol y cuenta activa. No se autorizan automáticamente usuarios anteriores, no se modifican sus logins y no se alteran Carlos/Luis.

Mutaciones serializadas por `pg_advisory_xact_lock(61001)`, distinto de cupos 60001/60002. Orden único: cupo por rol → coaching → fila de usuario (desactivación); coaching nunca solicita cupo. Todas las mutaciones revalidan cuenta/membresía tras el bloqueo. Las restricciones parciales únicas agregan protección PostgreSQL. El bloqueo se libera al commit/rollback. La creación/aceptación/resolución/finalización se confirma solo tras commit; una aceptación frente a desactivación termina sin vínculo activo al concluir ambas.

Desactivación CLI: en la misma transacción desactiva cuenta, cancela PENDING y finaliza vínculos con end_reason=ACCOUNT_DEACTIVATED y ended_by=NULL. Historial permanece; no se atribuye la acción a un participante ni se inventa ADMIN. Una vinculación posterior usa nuevo UUID. FCM permanece pendiente y no determina éxito de P01. Contratos definitivos en [API](api-contract.md).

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
Estas decisiones técnicas concretan P02 aprobado; sustituyen reglas históricas de reasignación y condiciones de Deshacer. No modifican D01–D11 ni implementan invitaciones cortas.

## P05.B.7 · Invitaciones

La CLI sustituye `secrets.token_urlsafe(32)` para nuevas emisiones por 12 elecciones criptográficas independientes de un alfabeto de 32 símbolos (60 bits). Presenta `XXXX-XXXX-XXXX` y almacena SHA-256 de los 12 símbolos en mayúsculas. En una colisión, PostgreSQL ignora solo el conflicto de hash y la CLI reintenta hasta un máximo de cinco intentos. La emisión conserva sus bloqueos, cupos y vigencia. La normalización se aplica únicamente al formato nuevo y los hashes anteriores se conservan.

El registro aplica una ventana móvil en memoria de 60 segundos, con 12 intentos por origen, un cupo adicional compartido para solicitudes reenviadas y 240 intentos totales por proceso. Se responde 429 con `Retry-After`. Uvicorn debe usar la dirección de la conexión (`--no-proxy-headers`). En varios procesos el límite requiere control compartido en el proxy de entrada.

## P05.B

P05.B.4 añade confirmaciones hápticas del entrenador en E15, E16 y E17. En E16 el cliente compara el contenido editable, ya que el servidor incrementa la revisión y reemplaza los identificadores de ejercicios incluso cuando se guarda el mismo contenido. Las lecturas de reconciliación no emiten pulsos.

En el Samsung se comprobó la presencia del motor, el permiso VIBRATE y la preferencia activa de la cuenta asociada al último cumplimiento registrado en desarrollo. Los relojes actuales diferían menos de un segundo. Durante P05.B.4, el historial disponible no mostraba una solicitud al motor de FitTrack. No se pudo reconstruir la hora de envío ni la revisión vista por el cliente durante el intento original. La causa del pulso ausente queda sin confirmar.

En P05.B.4, E26 devolvía solo la misma representación para un cumplimiento nuevo y para uno existente, y el cliente comparaba la fecha de cumplimiento con su reloj local. Se aprobaron 83 pruebas unitarias focalizadas, 3 pruebas instrumentadas de háptica y el flujo E2E de rutinas contra `fittrack_test`. Lint reportó 0 errores. Las pruebas automatizadas de háptica usan sustitutos del motor. La percepción del pulso y la biometría quedan pendientes.

La vibración se activa por defecto cuando DataStore confirma que la cuenta carece de una preferencia. Un fallo de lectura deja el estado desconocido y permite reintentar. Ante un fallo de escritura se muestra el último valor guardado. El pulso se cancela al desactivar, salir a segundo plano o cerrar sesión.

Desde P05.B.5, E26 distingue qué solicitud creó el cumplimiento mediante `X-Routine-Completion-Created`. El servidor decide bajo el bloqueo y emite la cabecera solo después del commit. Android elimina el filtro de reloj y permite la confirmación funcional sin pulso ante cabeceras ausentes, inválidas o repetidas. E23 y E34 comparan el estado anterior con la mutación confirmada. DataStore guarda el último logro diario por cuenta, fecha y generación para evitar otro pulso al volver a cruzar el mismo umbral. Alcanzar ambas metas con E34 produce un solo pulso.

En P05.B.5, el historial del Samsung registró un efecto de FitTrack de 100 ms con uso `TOUCH` finalizado, además de gestos de interfaz ignorados por ajustes del sistema. Los registros no permiten asociar ese efecto con el E26 original ni comprobar si el usuario lo percibió. Se mantuvieron el efecto y los ajustes del teléfono.

P05.B.6 revisó en modo de solo lectura la fecha reportada (2026-12-02). No había fila para el atleta en esa fecha. El índice único de PostgreSQL excluye filas borradas o canceladas y conserva la ocupación de las rutinas completadas. El selector interpreta en UTC los milisegundos de Compose para obtener una fecha civil y Retrofit envía su representación ISO. No quedó una captura del cuerpo de la solicitud original. El formulario podía seguir mostrando un conflicto anterior después de cambiar la selección.

El conflicto queda ligado al atleta y a la fecha enviados. Cambiar uno de ellos borra ese aviso y conserva el borrador. Al guardar datos válidos, el formulario libera el foco, cierra el teclado y presenta el estado de envío. Los errores locales muestran su límite correspondiente y llevan el foco al primer campo inválido. Los ejercicios mantienen su identidad al reordenarse o eliminarse. La zona desplazable reserva espacio para el teclado y conserva el diseño basado en los mockups 10 y 10.A de `mockups-final`. Las capturas de prueba con datos sintéticos se guardaron fuera del repositorio en `FitTrack-references/evidence/p05b/` como `p05b6-form-valid-save.png` y `p05b6-form-invalid-repetitions.png`. Las pruebas focalizadas de P05.B.6 aprobaron 55 casos unitarios Android, 7 casos Compose, 25 casos PostgreSQL y el E2E autenticado de rutinas. El selector fue probado cambiando de mes y conservando el borrador. Lint registró 0 errores, 26 advertencias y 1 sugerencia. El refinamiento V01 sigue pendiente.

P05.B.5 pasó 36 pruebas de rutinas con PostgreSQL, incluida la concurrencia y el rollback ante un fallo de commit. Pasaron 94 pruebas unitarias Android, 3 pruebas instrumentadas de háptica y el E2E autenticado, que observó `true` en el cumplimiento desde Android y `false` al repetirlo. Lint registró 0 errores, 26 advertencias y 1 sugerencia.

## P05.B.9 · Navegación, actualización y hábitos

La barra del atleta pertenece al contenedor autenticado. El indicador de deslizamiento se activa por solicitud manual y la carga inicial se presenta por separado. El indicador de acceso usa un círculo centrado de tamaño fijo.

El cambio de día en America/Merida invalida la vista diaria y vuelve a consultar los datos. Una operación incierta conserva su fecha original. No se borra el historial al cambiar de día. La meta de sueño pasa a 8 horas de forma prospectiva mediante la misma marca manual. El restablecimiento deja de ofrecerse en Android y su contrato se conserva por compatibilidad.

## P05.B.8 · Mensajes para la persona usuaria

La interfaz usa español natural, claro y consistente entre roles. Se ocultan términos de implementación cuando no ayudan a resolver la situación; los códigos internos permanecen intactos. Los estados pendientes o inciertos no se redactan como éxitos. El usuario confirma que las pruebas físicas de los nuevos códigos de invitación y de la vibración funcionaron; este dato se registra como confirmación manual del usuario, no como medición realizada por Codex.

## P05.C.2 · Persistencia de sesión activa

P05.C.2 corrige la restauración tras recrear la tarea, el proceso o el dispositivo. La copia cifrada de SessionStore conserva el acceso activo mientras la sesión siga vigente. Solo Cerrar sesión produce el marcador REMEMBERED. Si Android interrumpe el cierre después de eliminar la clave activa y antes de guardar el marcador, se exige contraseña. Los archivos biométricos de P05.C.1 sin sesión activa ni marcador tampoco identifican con certeza un cierre voluntario y requieren iniciar sesión y configurar la opción de nuevo. Olvidar cuenta invalida los registros y claves locales. No existe revocación remota desde esta acción. El acceso biométrico no renueva las 24 horas ni amplía los permisos offline. El usuario confirmó la validación física de la última versión de P05.C.2.
