# Notificaciones de FitTrack (RF-73, HU23, C07)

## P10.D.4.1 · Recordatorio diario

Es local y voluntario. La hora guardada sigue la zona civil del teléfono. La comprobación del progreso y la fecha de validez usan `America/Merida`. Cambiar la hora sustituye el trabajo único de la cuenta y desactivarlo lo cancela. El trabajo se conserva tras reiniciar, y se recalcula al cambiar la hora o zona del teléfono. Android puede retrasar WorkManager por batería, reposo o restricciones del fabricante. El aviso se descarta fuera del día de negocio, a partir de tres horas de atraso, sin sesión activa o cuando Android bloquea las notificaciones.

El trabajo ya puede ejecutarse sin la restricción de red inicial. Si la consulta transitoria falla, reintenta dentro de la ventana. El último progreso guardado puede evitar un aviso si la meta ya consta cumplida. Un progreso desconocido o sin confirmación reciente no produce un aviso. La entrega se deduplica por cuenta y día. El destino es Hoy. Las notificaciones remotas de asignación siguen su flujo FCM.


## P09.H · Recorrido en dispositivo físico

Con autorización para un proyecto Firebase de pruebas y sus credenciales del servidor, compilar el APK con su archivo Google Services y apuntar a la API de pruebas. Instalar en un Android físico e iniciar sesión como atleta sintético. Conceder el permiso de avisos y verificar en el backend, con acceso de prueba, que existe una asociación activa. Desde cuentas deportivas sintéticas, generar asignación y cambio de entrenador y asignación de rutina. Abrir cada notificación y registrar su canal, destino, rol y estado de sesión. Probar app en primer plano, segundo plano y con arranque desde la notificación. Cerrar sesión, confirmar la baja de la instalación y repetir con otra cuenta para comprobar aislamiento. Entrar como ADMIN y verificar que no aparece una nueva asociación ni un aviso deportivo.

El recordatorio de hábitos usa WorkManager local. Registrar su entrega aparte de FCM. Guardar únicamente capturas y resultados sin payloads, credenciales ni identificadores de instalación.

## P08.D · Validación física reportada

El 01/12/2026 el usuario confirmó la recepción real de ROUTINE_ASSIGNED,
COACHING_ASSIGNED y COACHING_CHANGED mediante FCM, y de DAILY_HABITS_REMINDER
mediante WorkManager. La consulta PostgreSQL reportada mostró una instalación
ATHLETE activa y ninguna tras cerrar sesión. Una rutina genera el evento al
asignarse, independientemente de la fecha programada.

Inicialmente E20 devolvía HTTP 404 y no aparecía en OpenAPI porque estaba
en ejecución una instancia desactualizada del backend. El usuario reinició
la instancia correcta. E20 apareció en OpenAPI y se observó el registro.
No se atribuyó la incidencia a Firebase, Retrofit o PostgreSQL.

La recepción y el registro observados son evidencia manual. Los permisos,
canales y navegación cuentan con evidencia técnica de implementación y
compilación. La navegación individual al pulsar cada aviso, cambios de
horario, reinicios, rotación y desconexión siguen pendientes de verificación
manual. No se atribuye una calificación docente para C07.

## P08.C · Cliente Android

Firebase Messaging 26.0.2 se resuelve mediante BoM 35.2.0 y Google Services 4.6.0. WorkManager 2.11.0 usa la inicialización del manifiesto y un punto de entrada Hilt para las dependencias de los workers. El JSON
de la app corresponde a `fittrack-gym-62dcb` y `com.upchiapas.fittrack`.
Las credenciales administrativas usan ADC en el servidor.

E20 se intenta al adquirir una sesión activa, al cambiar el token y al
recuperar conectividad. E21 se intenta antes del cierre explícito, con
un límite de tres segundos. La sesión local se cierra aunque E21 falle.
Una asociación anterior que no se pudo borrar puede impedir una
transferencia tras rotar el token (409). No se reutilizan JWT caducados
ni se cambia el UUID para eludir el conflicto.

Los eventos de datos requieren destinatario, rol, destino y sesión
vigente. Si el proceso está restaurando la sesión, WorkManager difiere la recepción hasta poder comprobarla, con vigencia local de una hora. Los avisos
usan canales privados de actividad y recordatorios. La solicitud de
permiso Android 13+ se muestra en contexto una vez. Un tap usa un
identificador local de un solo uso y se vuelve a comprobar tras restaurar
la sesión antes de abrir Rutinas, Atletas u Hoy.

Pantalla 21, Configurar recordatorio diario (PNG y SVG definitivos).
Solo ATHLETE. La preferencia local por cuenta comienza desactivada a
las 20:00. El switch y la hora se guardan localmente. WorkManager usa
trabajo único con conectividad y calcula la próxima hora civil en la
zona del dispositivo; una consulta fresca del día de Mérida determina si
se alcanzó la meta de 3 de 4. Se omiten avisos si falla la comprobación o
si la ejecución llega fuera del día o de la ventana de tres horas.
El historial local limita duplicados. Doze, la red, las restricciones de
batería, el cierre forzado y una sesión no restaurable pueden retrasar
u omitir avisos. Las preferencias no se sincronizan entre dispositivos.

Validación local: 20 pruebas unitarias aprobadas (17 de sesión y 3 de notificaciones), 0 fallos y 0 omisiones. APK e instrumentadas compilados. Lint: 0 errores y 39 advertencias en el build del APK. Las dos pruebas Compose del recordatorio se compilaron y quedan sin ejecutar.

P08.D debe comprobar en dispositivos reales E20/E21, los tres eventos,
permiso, canal, apertura y recordatorio en cuentas de prueba. C07 sigue
pendiente de entrega real. Antes de cambiar prioridad o TTL, medir la
demora de mensajes de datos con Doze; si se usa prioridad alta, limitarla
a avisos visibles. Definir TTL según la relevancia del evento.

## P08.A · Backend

E20 `PUT /api/v1/devices/{installation_id}` usa un UUID aleatorio por instalación y JWT de ATHLETE o TRAINER. El cuerpo acepta únicamente `{"platform":"ANDROID","fcm_token":"<token FCM>"}`. Responde 200 con `installation_id`. Una instalación se actualiza de forma idempotente. Un token ya asociado a otra instalación devuelve 409. Para cambiar de cuenta sobre la misma instalación, presentar el token actualmente vinculado o desvincular primero con el JWT anterior. La nueva cuenta puede rotarlo después de asociarse. PostgreSQL aplica unicidad y transferencia condicional atómica.

E21 `DELETE /api/v1/devices/{installation_id}` devuelve 204 al borrar la asociación propia y 404 si no está disponible para la cuenta. Ambos endpoints validan JWT (401 si falta, caducó o es inválido) e inputs (422). El token no se devuelve en la respuesta. `push_devices` guarda UUID de instalación, usuario (FK con borrado en cascada), token único, plataforma, generación interna y fechas UTC. La presencia de la fila representa una vinculación activa.

| Evento | Destinatario | Destino permitido | Recurso |
|---|---|---|---|
| ROUTINE_ASSIGNED | ATHLETE asignado | ROUTINES | Rutina |
| COACHING_ASSIGNED | TRAINER seleccionado | ATHLETES | Vínculo |
| COACHING_CHANGED | Nuevo TRAINER | ATHLETES | Nuevo vínculo |

El mensaje FCM contiene solo datos de cadena: `event_type`, `event_id` (tipo y UUID de recurso separados por dos puntos), `destination`, `recipient_id` y `resource_id`. Android debe comparar `recipient_id` con la cuenta activa antes de mostrar o abrir, deduplicar por `event_id`, aceptar únicamente destinos del rol y volver a consultar el recurso con JWT. El mensaje no concede permisos.

El backend intenta enviar tras commit. Un fallo del proveedor no revierte el negocio. Se aplica timeout HTTP de 3 s y un presupuesto de 5 s para iniciar envíos; la autenticación, los reintentos internos del SDK y la llamada ya iniciada pueden extenderlo. Una respuesta definitiva `UNREGISTERED` elimina solo la generación consultada. Los errores transitorios conservan el registro. Sin cola persistente ni garantía de entrega o envío exactamente una vez. Puede haber mensajes en vuelo durante logout o transferencia.

P08.B: habilitar Cloud Messaging para el proyecto Firebase correspondiente. Configurar ADC en el entorno del servidor. En desarrollo con cuenta de servicio, `GOOGLE_APPLICATION_CREDENTIALS` apunta a un archivo local fuera de Git y del APK. Activar `FCM_ENABLED=true` tras configurar ADC. El SDK se inicializa al primer envío. Mantener credenciales y cuerpos de petición fuera de logs. P08.C implementará registro al entrar, refresh del token, desvinculación antes de invalidar la sesión, permiso Android 13+, canal propio y navegación. Si el logout es offline o el JWT expiró, no se garantiza desvinculación inmediata: limpiar sesión local y descartar pushes de otras cuentas o sin sesión. Reconciliar la asociación al próximo login.

Desde `backend`, con `DATABASE_URL` de desarrollo verificada, aplicar posteriormente con ` .\.venv\Scripts\python.exe -m alembic upgrade h608push01`. Esta etapa aplica la migración solo a `fittrack_test`. C07 sigue pendiente de Android y entrega real.

Validación: 44 pruebas focalizadas aprobadas en PostgreSQL `fittrack_test`, con proveedor simulado para el envío. `pip check` sin conflictos. Alembic `current` y `heads` coinciden en `h608push01` y `check` no detectó operaciones pendientes.
