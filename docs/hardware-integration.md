# Integración de hardware

## P09.H · Comprobación física pendiente

Usar un Android físico con cuentas sintéticas, una API de pruebas y el APK correspondiente a la revisión auditada. Registrar modelo, versión de Android, SHA, rol, permisos y resultado observable en una ficha de pruebas.

1. **Pasos.** Iniciar sesión como ATHLETE, conceder actividad física, activar el seguimiento en Hoy y anotar el valor inicial. Caminar una distancia corta contando pasos, pasar la app al fondo, bloquear y volver a abrir la pantalla. Comparar el conteo con el recorrido y confirmar sincronización al recuperar red. Desactivar el seguimiento y comprobar que deja de registrar pasos para esa cuenta.
2. **Biometría.** En ATHLETE, TRAINER y ADMIN, entrar por contraseña en un dispositivo con biometría inscrita. Habilitar biometría en Ajustes, confirmar el prompt del sistema, cerrar y volver a abrir la app. Probar una cancelación y un desbloqueo correcto. Cerrar sesión y confirmar que la opción de acceso recordado ya no abre el grafo anterior. Para ADMIN, olvidar la cuenta localmente y comprobar que el Login por contraseña sigue disponible. Probar también la confirmación háptica en un alta ADMIN exitosa con vibración activada y desactivada.
3. **Háptica.** Activar la opción de vibración donde esté disponible y completar una acción cubierta por `ConfirmHaptic` con cuenta sintética, por ejemplo una confirmación de rutina. Registrar si se percibe el efecto. Repetir con la opción desactivada. El resultado automatizado y el valor observado en el dispositivo se anotan por separado.
4. **Push.** Seguir el recorrido de entrega y navegación por rol descrito en [Notificaciones](push-notifications.md).

Guardar evidencia en `FitTrack-references/evidence/p09h/`. Excluir credenciales, tokens, datos biométricos y pantallas protegidas.

## P05.E · Aceptación docente de biometría

El usuario confirmó el 01-12-2026 que el docente aceptó la biometría como tercer tipo de hardware. FitTrack integra vibración háptica (HW01), biometría mediante AndroidX Biometric y Android Keystore (HW02) y pasos mediante `TYPE_STEP_COUNTER` (HW03). Siguen pendientes las pruebas instrumentadas y E2E de la última versión biométrica y las comprobaciones restantes para el cierre de C08.

## Plan original

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

Estado: propuesta documental v5.1; no hay adaptadores, permisos ni pantallas implementados.

## Flujo continuo: pasos

Atleta/habits usará SensorManager.TYPE_STEP_COUNTER. Un adaptador Android expondrá callbackFlow con trySend y awaitClose; registrará listener solo durante seguimiento activo y lo liberará al cancelar. El ViewModel recogerá StateFlow con lifecycle. Se requiere ACTIVITY_RECOGNITION desde API 29, detección de ausencia de sensor y alternativa manual. La lectura es acumulada desde reinicio: dominio puro calculará progreso por usuario/fecha, reinicios, duplicados y cambios de día. DataStore persistirá observaciones locales. No prometer medición continua de 24 horas.

## Respuesta única: biometría

Desbloqueo opcional con BiometricManager, BiometricPrompt, Keystore y CryptoObject cuando aplique. El adaptador ligado al ciclo de vida de presentation convertirá callbacks en suspend cancelable, distinguirá fallo no terminal/cancelación/error/éxito y evitará reanudar dos veces. No guardar Activity en singleton, huellas, fotografías ni contraseñas. JWT remoto y login por contraseña siguen disponibles; sesión remota expirada exige login. Evaluar FragmentActivity solo al implementar si la API elegida lo requiere.

## Actuador: háptica

VibratorManager API 31+ y Vibrator API 26–30, VibrationEffect y permiso VIBRATE cuando corresponda. Caso de uso suspend con try/finally cancelará motor, comprobará hasVibrator y evitará superposición. SUCCESS, ERROR y ACHIEVEMENT solo tras eventos reales, según preferencias; no por recomposición, errores repetitivos de campos ni duplicando vibración del sistema.

Contratos y casos de uso de dominio sin Android; Hilt conecta adaptadores. Los paquetes core/hardware/actuator, core/hardware/biometric y features/habits/data/hardware/steps se crearán cuando se implementen.

## Alineación propuesta v5.1

La especificación exige **tres tipos distintos de hardware**, sin imponer una categoría de cada uno. Ninguna integración está implementada; se validará en dispositivo físico. Arquitectura común: interfaz en `domain`, DataSource y RepositoryImpl en `data`, UseCase consumido por ViewModel, provisión Hilt. Fakes prueban disponibilidad, cancelación, permiso y errores; Compose solo observa UiState. Ver [P03](business-processes.md) y [HU](user-stories.md).

| Tipo | Valor y proceso | Permiso / manejo | Ciclo y prueba |
|---|---|---|---|
| VibratorManager / Vibrator | Confirmar una meta P03 **persistida**; nunca por recomposición | `VIBRATE` manifiesto; comprobar existencia, sin permiso runtime | VibrationEffect, cancelación y `try/finally`; fake y equipo físico |
| BiometricPrompt / Keystore | Proteger sesión y rutinas privadas P02; activación voluntaria | BiometricManager, disponibilidad, rechazo y credencial alternativa; no almacenar muestra ni contraseña | `suspendCancellableCoroutine`, cancelar prompt, no prolongar JWT; fake y equipo físico |
| TYPE_STEP_COUNTER | Progreso P03 durante observación real | `ACTIVITY_RECOGNITION` cuando aplique; rechazo, rechazo permanente, Ajustes y entrada manual | `callbackFlow/awaitClose`, liberar listener; baseline por usuario/fecha/reinicio; fake y equipo físico |

Los pasos observados no son una lectura continua garantizada 24 horas. No guardar lecturas crudas indefinidamente. En v5.1 quedaba abierta la aceptación docente de la biometría. Escaneo QR por cámara para identificar entrenador es alternativa documentada, no integración adicional autorizada.

## HW03 vigente v6.0 · sin implementación en R1–R2

Se sustituye toda alternativa manual previa: usuario no ingresa pasos ni marca walk_completed. SensorManager TYPE_STEP_COUNTER, callbackFlow/trySend/awaitClose, DataSource/RepositoryImpl/UseCase/Hilt; ACTIVITY_RECOGNITION cuando corresponda. Sin sensor, permiso rechazado o permanentemente rechazado, explicar limitación y mantener objetivo pendiente (Ajustes solo cuando aplique). Meta 8000; servidor deriva cumplimiento.

Gestionar baseline/reinicio/fecha/cuenta/dispositivo, valor absoluto diario e identidad de observación para evitar duplicados; no sumar dispositivos indiscriminadamente. Sin red mostrar observado local separado de confirmado; al recuperar conexión con sesión vigente sincronizar día actual de forma idempotente. No hay promesa 24 h ni antifraude absoluto. Vibración: meta personal 3/4 confirmada; biometría voluntaria para proteger sesión, sin extender JWT. Mantener cancelación/ciclo de vida/pruebas físicas en bloques posteriores.
