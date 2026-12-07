# Plan incremental FitTrack · v6.1

## Cierre documental P10.E.1

### Estado de integración y publicación

`origin/develop` está en `2c1a5b0`, `origin/main` en `695339b`; develop es ancestro de main. Ambos contienen `c7a6769`, `ec15394`, `3ddf507`, `7cd0f12`, `2047a2d` y `d0e7a89`. Quedan por publicar `dea3059` (firma), `1f824a3` (R8) y los dos commits documentales de esta rama. El worktree Runtime parte de `1f824a3`; FitTrack-P09 queda limpio en `90ae4bc`. FitTrack queda en `24239a1` con seis archivos de pruebas sin commit y su equivalencia revisada en [P09.H](p09-final-validation.md).

Referencias históricas con OID solo local: `feat/calculator` conserva `cfa5e08` y `a42853e`, con la calculadora incorporada por `9541a54`. `backup/p02d-before-sanitization` conserva `e513070`, `80d95b5` y `baa415f`. El último es equivalente por patch-id a un commit integrado; el alcance visual y de rutinas evolucionó en las ramas integradas, incluidas `314bcc5` y `f1db9ec`. Las variantes antiguas se conservan como antecedentes, sin propuesta de merge ni equivalencia línea por línea. Las ramas locales `main` y `develop` están atrasadas frente a origin; `feat/daily-routines-sanitized` apunta al mismo `b578e5e` publicado en el historial de rutinas.

1. Con autorización de publicación, hacer `git fetch origin --prune`. Confirmar ambas bases y que la rama remota documental esté ausente o en el OID exacto del último tramo confirmado. Revisar permisos y reglas antes de publicar.
2. Con la cuenta de transporte `253699-bot`, publicar primero `git push origin 1f824a3:refs/heads/docs/final-mvp-delivery`. Ese tramo incluye `dea3059` y `1f824a3`; comprobar la punta con `git ls-remote --heads origin refs/heads/docs/final-mvp-delivery`.
3. Con `253418-m`, desde `docs/final-mvp-delivery` y previa verificación de ascendencia, publicar `git push origin HEAD:refs/heads/docs/final-mvp-delivery`. Verificar el OID final y los cuatro commits con sus autores y committers en GitHub. Si cambia una referencia, detener y revisar; no forzar la rama.
4. Abrir PR `docs/final-mvp-delivery → develop`, revisar el diff y preservar los cuatro commits mediante merge commit cuando se cumplan las reglas. Después abrir PR `develop → main` y verificar ancestry en ambas ramas. Desplegar solo si se autoriza por separado.

### Inventario documental

| Archivos | Antes del cierre | Después |
|---|---|---|
| `README.md` | DESACTUALIZADO y con duplicación de hitos | VIGENTE como entrada operativa y académica |
| `android-release-signing.md`, `aws-deployment.md`, `architecture.md`, `api-contract.md`, `rubric-compliance.md`, `development-plan.md` | DESACTUALIZADO en estado de entrega o corte | VIGENTE en la sección de cierre; hitos previos conservados |
| `business-processes.md` | DESACTUALIZADO en la fila de biometría | VIGENTE en el resumen de roles y procesos |
| `notifications.md` | DUPLICADO frente a `push-notifications.md` | HISTÓRICO con enlace a la fuente vigente |
| `backend/README.md`, `runtime-environments.md`, `data-model.md`, `p10-offline-progress.md`, README de growth | VIGENTE en la sección operativa | VIGENTE, con enlaces desde README |
| `requirements.md`, `user-stories.md`, `decisions.md`, `course-coverage.md`, `design/design-system.md`, `design/mockup-inventory.md`, `design/p09-admin-ui-spec.md` | VIGENTE como trazabilidad, con secciones históricas | VIGENTE; las rutas absolutas de exportaciones son referencias locales, Figma es el acceso portable |
| `hardware-integration.md`, `push-notifications.md`, `p09-final-validation.md` | HISTÓRICO como evidencia de etapas, con guías técnicas reutilizables | HISTÓRICO como evidencia; la matriz de cierre fija el alcance de las verificaciones actuales |
| Documento único de ingeniería de requerimientos | FALTANTE como artefacto unificado | VIGENTE en [Ingeniería de requerimientos](ingenieria-de-requerimientos.md), con trazabilidad a los documentos fuente |


## P10.B.1 · Seguridad y registro ADMIN

ADMIN puede activar biometría después de autenticarse y volver a entrar tras validación del servidor. Desde Ajustes puede olvidar el acceso local sin alterar su cuenta. El alta confirmada de un atleta o entrenador emite una única confirmación háptica por cuenta creada y respeta la preferencia local. La aceptación de correo es independiente. ADMIN conserva el aislamiento deportivo y de FCM.

## P10.B.1 · Progreso diario con rutina

La revisión Alembic `p10b1_exercises` añade la confirmación a los ejercicios existentes y completa ese dato para rutinas ya finalizadas. El downgrade rechaza perder avances parciales. Room conserva la representación descargada sin una tabla adicional. Hoy combina los hábitos confirmados y las rutinas del mismo usuario, generación de sesión y fecha. La interfaz distingue el último estado guardado de una consulta que aún no ha podido verificar la disponibilidad de rutina. Las capturas de pruebas se guardan fuera del repositorio.

Validación aislada: 244 unitarias Android, 48 instrumentadas focalizadas, compilación debug y lint aprobados. PostgreSQL confirmó `p10b1_exercises` sin divergencias. Pasaron 121 regresiones backend y dos circuitos con Android, API y PostgreSQL, uno de rutinas y progreso diario y otro de Room offline. El circuito de Hoy comprobó 4/4 sin rutina, 4/5 pendiente y parcial, y 5/5 tras confirmar el último ejercicio. Usó un emulador y datos sintéticos con FCM deshabilitado. Evidencia local en `FitTrack-references/evidence/p10b1/`.

## P09.H · Auditoría final

La [auditoría de cierre](p09-final-validation.md) registra los circuitos repetidos, correcciones, evidencias de la rúbrica y plan de contribuciones por tramos. La integración se propone hacia `develop` tras verificar el estado remoto. El corte operativo, HTTPS público, correo externo, comprobaciones físicas y aceptación docente conservan sus propios requisitos.

## P09.G · Retiro en código y corte operativo futuro

Este bloque cambia backend y Android en aislamiento. Las instancias y bases operativas conservan el estado desplegado hasta una ventana autorizada.

1. Verificar versión, capacidad, integridad de folios y autorizaciones y hacer un respaldo verificable de datos y configuración. Probar la restauración en aislamiento.
2. Bloquear el alta pública en el ingreso y retirar o aislar todas las instancias antiguas que aún escriban altas. Deshabilitar la emisión de invitaciones y conservar su historial.
3. Aplicar las migraciones pendientes con acceso restringido. Comparar integridad, conteos y evidencia deportiva antes de admitir tráfico. Revisar los prerequisitos de configuración de producción, HTTPS y SMTP.
4. Verificar 410 en todas las instancias, disponibilidad en E35, alta y activación sintéticas por E36 y E42–E44, y separación de roles. Las sesiones incompatibles requieren Login nuevo.
5. Distribuir el Android actualizado. Si se necesita recuperación, conservar el bloqueo de alta pública en el ingreso y usar una versión compatible que mantenga el retiro o restaurar con las escrituras bloqueadas. Validar antes de reanudar el flujo administrativo.

En PostgreSQL aislado pasaron 293 pruebas de backend. Se omitieron cuatro circuitos Android históricos de ejecución explícita y un downgrade destructivo en una base poblada. Alembic conservó `p09b01_admin` y no detectó divergencias. El circuito adicional con Android, API real y SMTP local verificó el alta administrativa, el bloqueo de Login antes de activar, el canje único de ambos enlaces y el Login en los grafos de atleta y entrenador. Android aprobó la compilación debug, lint, 240 pruebas unitarias y 29 instrumentadas focalizadas en Pixel 10 Pro XL. El APK debug de prueba se compiló sin el paso Google Services en este worktree aislado.

La evidencia visual está fuera del repositorio en `FitTrack-references/evidence/p09g/`. AUTH-01 es un render de prueba del formulario vacío con la protección de captura activa. Las capturas de ADMIN, ATHLETE y TRAINER muestran sus grafos con datos sintéticos.

P09.H requiere su propia autorización. [Contrato y condiciones](api-contract.md)

## P09.F · Implementación Android ADMIN

Android incorpora el grafo ADMIN y las ocho vistas acordadas, conectadas a E35–E41 y a Contáctame E19. El alta pública permanece disponible hasta P09.G. El [mapa de arquitectura](architecture.md) relaciona pantallas, casos de uso, endpoints y pruebas.

La compilación debug, las pruebas unitarias (242 aprobadas, sin omisiones) y lint se ejecutaron con referencias locales CDC/OMS, enlazadas mediante un script Gradle temporal. La configuración de prueba omitió el paso Google Services porque el worktree aislado carece de archivo Firebase. El código y las configuraciones versionadas de ambas integraciones se conservan.

En el Pixel 10 Pro XL virtual pasaron las 14 pruebas de la selección Compose, navegación, sesión y Contáctame. Las pruebas instrumentadas históricas fuera de esa selección no se ejecutaron en esta ronda. Las tres pruebas Compose ADMIN volvieron a pasar con la fuente del emulador al 130 %.

El circuito instrumentado con API real completó Login ADMIN, resumen, alta sintética de atleta y entrenador, búsqueda y filtro, detalle, reenvío, desactivación, reactivación a pendiente, actualización de ambos cupos y cierre de sesión. Se verificó PostgreSQL aislado `fittrack_p09_test` en 127.0.0.1:55419, revisión `p09b01_admin` y cero dispositivos FCM asociados a ADMIN. Se usó ADB reverse y el origen debug local permitido, con correo y FCM deshabilitados. La API, el clúster y el puente temporal se detuvieron al finalizar. [Capturas ADMIN-01 a ADMIN-08](<C:/Users/migue/AndroidStudioProjects/FitTrack-references/evidence/p09f/verified-overview.png>).

## P09.E · Validación de diseño parcial

Se verificaron ADMIN-01 a ADMIN-03 y WEB-01 a WEB-04 y se refinó la presentación web y la plantilla HTML del correo. La [especificación P09.E](design/p09-admin-ui-spec.md) detalla qué datos existen en E35 a E44, los componentes Compose reutilizables y las referencias que faltan. P09.F y el corte P09.G permanecen pendientes.

La selección P09.D se reejecutó en PostgreSQL aislado con SCRAM y SMTP local de prueba. Resultado: 22 aprobadas, sin fallos ni omisiones. Alembic check sin operaciones nuevas, y OpenAPI generó las rutas E35 a E44. El formulario se inspeccionó en Chromium a 320, 390, 768 y 1440 px.

## P09.D · Activación y correo validados localmente

Se registró el cierre integrado de P09.A.1–C en un commit local del integrante 1 y se transfirió la identidad del worktree al integrante 2. P09.D completa E42–E44, las plantillas WEB-01–04 y EMAIL-01 y el adaptador SMTP configurable. La cadena de migraciones permanece en p09b01_admin.

P09.E conserva la revisión de diseño. P09.F conserva Android ADMIN. P09.G conserva el corte coordinado y la habilitación operativa. P09.H conserva la validación integral. El proveedor externo, el dominio público y HTTPS siguen pendientes. [Evidencia](course-coverage.md)

## P09.C · Backend administrativo en aislamiento

E35 a E41, JWT versionado, E19 para ADMIN, predicado deportivo y CLI privada están implementados. El registro previo permanece habilitado en el laboratorio y comparte cupos y evidencia con el alta ADMIN. La configuración bloquea el arranque con destino operativo.

P09.D queda pendiente de autorización para E42–E44, origen HTTPS, proveedor y correo. P09.E retiene revisión visual, P09.F Android, P09.G el retiro definitivo del registro público y la reautenticación única, y P09.H la validación integral. [Evidencia](course-coverage.md)

## P09.B · Persistencia y migración verificadas

P09.B validó `h608push01 → p09b01_admin` en PostgreSQL 18 exclusivo. Se comprobaron tanto esquema vacío como fixtures históricos, restauración, equivalencia de membresía por UUID y concurrencia de ADMIN, folios, tokens y cupos. El downgrade solo se ensayó con éxito en esquema vacío y se bloqueó con datos. [Evidencia](course-coverage.md)

Al cierre de P09.B, P09.C quedaba pendiente de autorización. Debe integrar guards, sesiones, membresía y operaciones ADMIN con el contrato aprobado. P09.D y P09.G conservan el orden y las condiciones aprobadas. El registro actual permanece operativo bajo sus reglas existentes. No se aplicó la migración a fittrack_dev ni a producción.

## P09 · Línea administrativa

P09.0: auditoría completada en solo lectura. P09.A: especificación completada. P09.A.1: formalización aprobada y preparada en worktree independiente FitTrack-P09, rama feat/p09-admin-activation, desde 24239a1e19fe8392ca53513031a746f6df1c16c0. Los seis cambios preexistentes de pruebas pertenecen a fix/validation-regressions. No se publican ni se incorporan aquí. [Decisiones](decisions.md)

| Etapa pendiente | Archivos candidatos y dependencia | Pruebas y criterio de salida |
|---|---|---|
| P09.B · Datos y migración | users, membresía, Alembic, gym_admin.py; requiere revisión documental y autorización específica. | Ensayar en PostgreSQL aislado desde h608push01. Comparar permisos, identidades, historial y FK. Probar ADMIN único, folios y cupos concurrentes y restauración. |
| P09.C · Backend y autorización | auth, seguridad, dependencias, E19 y admin; requiere B. | Matriz de roles, 401/403, sesiones revocadas, acciones con motivo, aislamiento e idempotencia. |
| P09.D · Activación y correo | Token, páginas HTML, configuración pública y puerto de correo; requiere datos y API. | Reloj y proveedor falsos, GET inocuo, POST atómico, E44 con prueba poscommit, reenvío y carreras. Seleccionar proveedor en esta etapa. |
| P09.E · Diseño visual | Inventario y especificaciones ADMIN/WEB/EMAIL/AUTH; puede avanzar en paralelo tras revisión de A.1. | Revisar cuatro referencias nuevas, estados, contraste, teclado y accesibilidad. |
| P09.F · Android ADMIN | Feature administrativo, navegación, Auth, Contáctame y guardas de efectos por rol; depende de C/E y contrato web de D. | UseCases/ViewModels, MockWebServer, Compose y alta contra API aislada con sesión ADMIN intacta. |
| P09.G · Corte del registro | Backend auth/register, CLI de invitaciones, Login y rutas Android; depende de B–F y ensayo. | Cerrar alta pública en todas las instancias en el mismo corte que habilita el modelo nuevo; deshabilitar emisión, mantener historial, responder 410 a clientes antiguos y reautenticar sesiones anteriores. Un rollback no reabre el alta pública. |
| P09.H · Validación integral | Suites aisladas, Android/web y documentos de cobertura; requiere flujo desplegable en entorno de prueba. | E2E con datos controlados, preservación, concurrencia y regresión deportiva. TLS y validaciones físicas por separado; no sumar reportes parciales como suite integral. |

Se preservan V03, entrega real FCM y validación integral de C07, confirmación física de C08, excepción C05 de BiometricViewModel, HTTPS público, evidencia de participación del equipo y condiciones de redistribución OMS. Ninguna etapa P09.B–H se ha iniciado.

## V01.F · Revisión de cierre

El usuario realizó V01.F.1 en su teléfono y reportó correcciones focalizadas de contacto, pasos y opiniones. En V01.F.2 las decisiones y reglas vigentes prevalecen sobre los mockups. Se excluye 03.G, se adapta el conteo visible de 03 y 24 y se separa la opinión confirmada de su aviso temporal.

El usuario confirmó satisfactoriamente la revisión física focalizada V01.F.2.B y aprobó el cierre del refinamiento visual. Permanecen pendientes V03 de validación integral, D01 de despliegue AWS y HTTPS, F01 de auditoría final y las condiciones de redistribución de las referencias OMS.

La calculadora integrada y sus referencias locales se describen en [HU24](user-stories.md#hu24--calculadora-corporal) y [growth](../app/src/main/resources/growth/README.md).


## P08.A · Backend de notificaciones push

Registro y desvinculación JWT, migración `h608push01` y tres eventos tras commit. Véase el [contrato de notificaciones](push-notifications.md). P08.B confirmó ADC del proyecto `fittrack-gym-62dcb`. P08.C incorpora el cliente Android y el recordatorio voluntario. P08.D debe comprobar la entrega real para C07.

## P05.A.5 · Seguimiento automático
P05.A.5 integra seguimiento automático, servicio en segundo plano, sincronización agrupada y JWT de 24 horas. La comparación de precisión con marcha real en mano y bolsillo sigue pendiente. V01 conserva el refinamiento visual.

## P05.A · Pasos en primer plano
Implementación de TYPE_STEP_COUNTER, permisos, acumulación, persistencia por cuenta/fecha/generación y sincronización E34 desde Hoy. Coordinación compartida E23/E25/E34, sesión fijada por solicitud y recibos de incertidumbre por operación; regresión de medianoche reproduce y corrige pérdida de la fecha original al reconciliar. Se conservan hábitos manuales y rutinas. Validación final detallada en cobertura, sin sumar reejecuciones ni repetir backend completo.
P05.B queda como siguiente etapa sin iniciar. Validación física de sensor pendiente; aceptación manual pospuesta, V01 pendiente. No se acredita cumplimiento global, háptica ni biometría.


## P04.A · Room para HU17/RF-49–RF-52
Persistencia y consulta offline de rutinas propias implementadas y validadas automáticamente: 142 unitarias, 50 instrumentadas focalizadas y un E2E autenticado separado, con persistencia real; resultados finales en cobertura. Se mantienen hábitos/rutinas independientes, sesión vigente, autoridad remota y mutaciones online. C06 se acredita solo con persistencia real y E2E comprobados en cobertura. Hardware, FCM, HTTPS de despliegue y V01 siguen pendientes; aceptación manual pospuesta.


## P03.B · Android de hábitos y rachas · 29-11-2026
Feature habits con dominio/UseCases, Retrofit autenticado, DTO, Hilt y ViewModel retenido por navegación autenticada. Hoy conserva rutina autorizada y añade hábitos, rachas/semana E24, borrador manual, guardado confirmado y reset condicionado. E34 preparado en dominio/datos, sin control manual ni sensor. Conflicto/resultado incierto se reconcilian por E22/E24 y requieren revisión explícita; errores de hábitos/rutinas no ocultan el otro recurso. La corrección backend f605habits02 quedó en commit independiente previo. Validación Android completada: 133 unitarias, 25 instrumentadas focalizadas y un E2E autenticado independiente aprobados, sin sumar reejecuciones; evidencia final en cobertura. El E2E verifica SQL de meta 3/4 y restablecimiento, limpia QA y restaura development. Operaciones pendientes sobreviven a navegación, no a muerte del proceso. Sensor, háptica y V01 pendientes; aceptación manual pospuesta.

## P03.A · Backend de hábitos · 29-11-2026
Implementación backend de cuatro hábitos y racha Should completada; contratos E22–E25/E34 y migración f605habits01. Evidencia final en [cobertura](course-coverage.md). La implementación Android sigue pendiente P03.B: Hoy/hábitos/racha y reconciliación; hardware TYPE_STEP_COUNTER posterior. V01 mantiene refinamiento visual integral y aceptación manual pospuesta. No se inicia P03.B ni se acredita P03 completo.

## P02.D · Validación conjunta · 28-11-2026

Flujo autenticado de 18 pasos validado desde la interfaz Android contra FastAPI y fittrack_test reales, seguido de integración TCP de escenarios secundarios. Se corrigió el retorno Atletas → Rutinas: popBackStack recupera la entrada existente y mantiene activa su observación de ciclo de vida; pulsar la pestaña seleccionada no duplica rutas. Se corrigió también el host Hilt de la prueba de logout. Resultados consolidados en [cobertura](course-coverage.md). Backend development restaurado sin cambiar .env, datos QA eliminados por UUID y vínculo Carlos–Luis conservado.

Siguiente etapa P03.A: cuatro hábitos privados (agua 8 vasos, sueño 7 horas, estiramiento 10 minutos, pasos automáticos 8000), meta 3/4, racha Should desde persistencia real; el día actual abierto no la interrumpe. Rutina independiente. P03.B incorporará hábitos/racha a Hoy; V01 conserva refinamiento visual integral. Aceptación manual pospuesta. Sin iniciar estas etapas ni publicar/integrar la rama.

Revisión de publicación por patrones en los siete commits locales y cambios P02.D: sin coincidencias de JWT, claves privadas ni URI PostgreSQL; no constituye auditoría exhaustiva. El README de e513070 conserva históricamente un identificador de dispositivo físico; el actual usa DEVICE_SERIAL. No se reproduce ni se reescribe el historial. Push y PR a develop con Merge Commit quedan sujetos a autorización posterior; main/develop se conservan intactas.

## P02.C.1 · Estabilización · 28-11-2026

P02.C.1 estabiliza vigencia de E26/E14, invalidación de lecturas previas, recuperación E09 de operaciones inaccesibles y cierre explícito tras revisión. Atrás cierra detalle y cancela su consulta; cambiar de pestaña conserva operación/filtro y limita lecturas al recurso visible. Eliminado HomeContent sin consumidores. No se amplía alcance. Evidencia en cobertura; al cerrar P02.C.1, P02.D estaba pendiente.

## P02.C · Rutinas del atleta · 28-11-2026

Hoy, listado con filtro remoto de fecha E13, detalle E14 y cumplimiento voluntario E26 reutilizan dominio, Retrofit, repositorio, UseCases y Hilt existentes. El atleta no envía athlete_id ni dispone de creación/edición/eliminación. Fecha civil America/Merida; timestamps conservados en UTC. ViewModel propio retenido en navegación autenticada, invalidación de vínculo/sesión, consultas cancelables y operación incierta reconciliable por E14 sin reenvío automático. Aceptación manual pospuesta. Integración autenticada con QA aislado reservada a P02.D.

Plan vigente: P03.A incorporará backend de cuatro hábitos y racha diaria; P03.B incorporará hábitos y racha a Hoy. Racha Should: días consecutivos con al menos tres de cuatro hábitos cumplidos, calculados desde persistencia real; el día actual abierto no la rompe y la rutina es independiente. No implementados en P02.C. V01 realizará refinamiento visual integral antes de validación y entrega final. Consultar obligatoriamente mockups en cada etapa funcional.

Validación automatizada P02.C completada: 96 unitarias PASS/0 FAIL/0 SKIP; 11 instrumentadas focalizadas PASS en emulator-5554/API37, incluido TCP health/OpenAPI. Lint 0 errores/22 advertencias; ambos APK compilados. Evidencia y límites en cobertura e inventario visual. Al cerrar P02.C, P02.D estaba pendiente.

## R3.3.5 · Cierre de R3.3 y metodología aprobada · 28-11-2026

La validación automatizada de R3.3 quedó completada según la evidencia R3.3.4.1 documentada abajo. Por decisión del usuario, la aceptación manual de estas últimas correcciones se pospone a una revisión posterior; no se registrará como aprobada. En adelante, el emulador será el dispositivo predeterminado, las compilaciones debug usarán `http://10.0.2.2:8000/` por defecto y las pruebas automatizadas de cada etapa se ejecutarán desde Codex. La configuración USB opcional se conserva. Solo se requerirá un dispositivo físico para hardware real o recepción física de notificaciones. Se evitarán ejecuciones redundantes de suites no afectadas, manteniendo las comprobaciones de seguridad, integración y regresión pertinentes. La fidelidad visual integral continúa sin acreditarse; esta decisión no declara cumplimiento global.

## R3.3.4.1 · Validación USB completada

Indicador de Rutinas elevado fuera de Content; indicadores coaching acotados al recurso correspondiente. Filtros de fecha/atleta se aplican localmente sobre la lista autorizada completa de E13, sin filtrado remoto; su estado local se conserva durante recarga. La aceptación manual del flujo completo con filtros permanece pendiente.

Samsung SM-S711B/API36 autorizado: compilación consolidada USB satisfactoria, 80 unitarias PASS/0 FAIL/0 SKIP y lint 0 errores/22 advertencias. AndroidJUnitRunner confirmó OK (27 tests) en las tres clases afectadas: calendario selecciona 29-11-2026 desde 28-11, confirma/limpia/cancela; conversión UTC civil; gesto genera una lectura; username copiado y UUID oculto; recuperación/reconciliación conservadas. Selectores obsoletos de icono y fecha completa se corrigieron tras fallos iniciales; no se suman reejecuciones. Prueba TCP desde teléfono obtuvo HTTP200 en health/OpenAPI y verificó E32, usando BuildConfig y ADB Reverse. Sin concesión de ACCESS_LOCAL_NETWORK en API36. Backend no se volvió a probar.

Ambos APK instalados con -r, sin borrar datos, con fittrack.debugApiBaseUrl=http://127.0.0.1:8000/. Aceptación manual y fidelidad integral pendientes; no acreditar cumplimiento global.

## R3.3.4 · 28-11-2026

R3.3.4: ajustes focalizados de búsqueda/identificación, calendario de filtro y actualización por gesto; aceptación manual pendiente. Pruebas focalizadas backend coaching/direct_fixes: 32 PASS; suite unitaria Android: 80 PASS/0 FAIL/0 SKIP; lint 0 errores/22 advertencias y APK/app de pruebas compilados para USB. La ejecución instrumentada e instalación final quedaron pendientes al desconectarse el Samsung de ADB. No acreditar TCP ni capturas nuevas de esta revisión hasta completarlas. USB debe compilarse siempre con fittrack.debugApiBaseUrl=http://127.0.0.1:8000/. No iniciar P02.C.

## R3.3.3 · Estabilización y validación · 28-11-2026

Corregidos reconciliación E09/E30 desde las tres pantallas, bloqueo de comprobaciones simultáneas, recargas ligadas a sesión/operación/perfil y respuestas tardías de paginación tras refresco. La navegación consume cada cambio de vínculo una vez; el ViewModel de coaching conserva operaciones al salir del destino mediante el propietario superior y limpia datos al cerrar sesión. No se promete persistencia tras muerte del proceso. Se conservaron backend, MainActivity, datos y vínculo Carlos–Luis.

Validación automatizada completada: 80 unitarias y 37 instrumentadas PASS, sin fallos u omisiones finales; lint 0 errores/22 advertencias, assembleDebug e instalación satisfactoria. La evidencia final y sus límites se registran en [cobertura](course-coverage.md) y [referencias visuales](design/mockup-inventory.md). Aceptación autenticada y fidelidad integral siguen pendientes. E32 proporciona total y valoraciones individuales, sin promedio global autorizado.

Aceptación manual pendiente: iniciar/cerrar sesión con ambos roles; consultar Mi entrenador, catálogo/filtros, perfil/cupos/ausencia de opiniones y elegibilidad; abrir y cancelar los diálogos de cambio y finalización; revisar atletas/capacidad/detalle/rutinas y opiniones del entrenador; comprobar selector y nivel precargado, error de red y recuperación. CRUD únicamente sobre una rutina QA nueva expresamente autorizada. Selección/cambio exitosos, cupo agotado y cancelación real necesitan datos QA controlados, sin modificar Carlos–Luis. Publicación/edición real de opiniones se validará conjuntamente con P02.C cuando el atleta pueda completar rutinas. No se inicia otra etapa.

## R3.3.2 · Presentación Android v6.1 · 28-11-2026

Implementados catálogo/filtros/cupos, selección directa, cambio atómico con vínculo esperado, finalización propia y opiniones elegibles. TRAINER usa Rutinas/Atletas/Opiniones, capacidad administrada de solo lectura y detalle sin desvinculación unilateral. Se retiraron tipos, UseCases, adaptadores y destinos de solicitudes. R3.1/R3.2 versionados en a543e97/4170f70; cambios Android acumulados sin commit.

Escrituras conservan operación incierta y bloqueo hasta reconciliación E09/E30 y revisión explícita; éxito confirmado se distingue de fallo de recarga. Selector de tres niveles, CANCELLED histórico y CRUD entrenador preservados. Suite unitaria 75 PASS/0 FAIL/0 SKIP; compilación de instrumentadas satisfactoria. [Cobertura](course-coverage.md) e [inventario visual](design/mockup-inventory.md) detallan evidencia.

R3.3.3 conserva ejecución instrumentada, lint, APK y comprobación visual/manual/HTTP desde Android como pendientes. No se acredita P01 v6.1 completo ni fidelidad integral. P02.C y aceptación conjunta siguen pendientes; ninguna etapa siguiente iniciada.

## Avance R3.2 · 28-11-2026

Backend opiniones implementado localmente: E29–E32 y agregados E01/E02, migración e604reviews01 en ambas bases. R3.1 versionado a543e97. Suite consolidada 163 PASS/0 FAIL/1 SKIP incluye 25 casos adicionales y TCP real de opiniones; no sumar reejecuciones. Detalle en [cobertura](course-coverage.md). Sin commit/push en R3.2. R3.3 Android, P02.C y fidelidad visual siguen pendientes; P01 v6.1 no completo.

## Cierre técnico R3.1.1 · 28-11-2026

Corregidos CHECK de cancelación, lecturas coherentes de capacidad/perfil y confirmación CLI tras commit. Head Alembic d603direct02; R3.1 acumulado listo para revisión/versionado sujeto a autoría confirmada. Suite consolidada 138 PASS/0 FAIL/1 SKIP; no Gradle. R3.2 opiniones, R3.3 Android y fidelidad visual permanecen pendientes.

## Avance R3.1 · 28-11-2026

Backend implementado localmente: cupos/CLI, asignación directa, cambio, finalización, cancelación y niveles. Migración d603direct01 aplicada tras respaldo y pruebas; revisión/versionado pendientes. No integrar en develop mientras Android use solicitudes v6.0. R3.2 opiniones, R3.3 Android/alineación visual y P02.C conservan secuencia; no iniciados automáticamente.

## Plan único vigente v6.1 · R3.0 · 28-11-2026

Este plan sustituye todas las secuencias/tablas anteriores incompatibles, conservadas como historial. Fecha límite **02-12-2026**. Mantener feat/daily-routines hasta integrar compatiblemente P01 v6.1/P02; no iniciar etapas por este documento.

Base acreditada: auth PR4, P01 v6.0 PR5 merge 50bf766; P02.A 98cd0d0 y P02.B 53b39f5 versionados localmente. Backend 125 PASS/0 FAIL/1 SKIP, HTTP TCP adicional 1 PASS; Android 54 unitarias/28 instrumentadas PASS, lint 0 errores/22 advertencias. Usuario reportó 12 comprobaciones manuales satisfactorias P02.B; fidelidad integral pendiente. Ninguna prueba nueva en R3.0.

| Orden | Entrega / dependencia | Responsable planificado (no autoría anticipada) |
|---|---|---|
| R3.0 | Formalización documental v6.1, revisión y versionado posterior | 253699-bot |
| R3.1 | Backend capacidad/CLI, selección/cambio, cancelación y niveles; migración segura y pruebas PostgreSQL | 253699-bot |
| R3.2 | Backend opiniones Must y agregados reales sobre R3.1 | 253699-bot |
| R3.3 | Android v6.1, Opiniones, selección/cambio, selector nivel y alineación visual | 253418-m |
| P02.C | Rutinas del atleta sobre contrato estable | 253418-m |
| P02.D | Validación conjunta e integración compatible P01/P02 | Ambos |
| P03.A | Backend de cuatro hábitos privados y racha diaria Should desde persistencia real | 253699-bot |
| P03.B | Hoy, hábitos y racha diaria Should; rutina independiente | 253418-m |
| Room | Caché rutinas privada, offline JWT vigente, limpieza y revalidación | 253418-m |
| Hardware | Pasos automáticos, vibración y biometría. El usuario confirmó la aceptación docente de la biometría el 01-12-2026 | 253418-m |
| Contactame | API persistente e Intent real, manejo sin app | 253699-bot y 253418-m |
| FCM | Instalación segura y al menos un evento real de negocio tras commit | Ambos |
| AWS/HTTPS | API/PostgreSQL, URL pública real en README, prueba TLS | 253699-bot |
| V01 | Fidelidad visual integral antes de validación y entrega final | Ambos |
| Aceptación final | Tres procesos, seguridad, accesibilidad, visual, evidencias y contribuciones reales | Ambos |

Preparación AWS/Firebase puede avanzar en paralelo por el otro integrante cuando proceda y exista autorización; no acredita despliegue ni integración. Priorizar Must; racha Should queda planificada en P03.A/P03.B. Calculadora, Deshacer, recordatorios y preferencias avanzadas podrán posponerse si comprometen fecha.

Refinamiento de invitaciones: 12 caracteres alfanuméricos en tres bloques (ejemplo ficticio K7MP-9X4R-T8NW), después del MVP y antes de aceptación final sujeto a tiempo; exige aleatoriedad criptográfica, alfabeto inequívoco, normalización, compatibilidad, hash seguro, rate limiting, vigencia/consumo y pruebas. No implementado.

Nivel predefinido: R3.0 formalizado; R3.1 dominio/API/persistencia con auditoría de valores existentes; R3.3 selector Material 3 conserva valor al editar. No corregir datos históricos sin decisión explícita. Detalles normativos en [decisiones](decisions.md), [modelo](data-model.md) y [contrato](api-contract.md).

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

Etapa 01 **completada y publicada** en GitHub con commit `16f05f788efcbd199278d0291d2e90f7b7974693`. Existen `main`, `develop` y `chore/project-bootstrap`; `main` es estable y `develop` integra etapas revisadas. La fase 02.1 (mockups) está completada; la fase 02.2 (sistema de diseño) tuvo validación local previa en `feat/design-system`. La revisión 02.3 aprobó compilación, 3 pruebas unitarias, lint y 11 pruebas instrumentadas actuales; el arranque se verificó en Pixel 10 Pro XL AVD. La etapa 02 se publicó e integró en `develop` mediante [PR #1](https://github.com/253418-m/FitTrack/pull/1), merge commit `581bc52523dace75d55b7cedee4c13c05064ef16`. La etapa 03 está implementada y validada localmente en `feat/backend-auth`: PostgreSQL 18.6, migración `bd7cce2c8602`, 48 pruebas iniciales aprobadas y flujo HTTP real comprobado. Fue revisada, publicada e integrada en `develop` por PR #2; no implica inicio de etapa 04. Las etapas 04–22 permanecen pendientes. Los commits deben representar contribuciones reales.

| Etapa | Responsable | Rama | Dependencias | Entrega | Criterio de aceptación | Estado |
|---|---|---|---|---|---|---|
| 01 Base | 253418-m | `chore/project-bootstrap` | Plantilla Android | Android/FastAPI base, MainActivity SRP y documentación v5.0 | Compilación, pruebas, lint, health y documentos verificados | Completada y publicada |
| 02 Diseño | 253699-bot | `feat/design-system` | 01; referencia visual | 24 vistas planificadas y sistema visual | Estados, accesibilidad e identidad revisados | Completada e integrada en develop por PR #1 |
| 03 Backend auth | 253699-bot | `feat/backend-auth` | 01 | PostgreSQL local, Alembic, usuarios y JWT | Registro, login, permisos y migraciones probados | Integrada en develop por PR #2 |
| 04 Android auth | 253418-m | `feat/android-auth` | 02, 03 | Retrofit, sesión, login y roles | Integración local, token protegido y navegación probados | Pendiente |
| 05 Backend coaching | 253418-m | `feat/backend-coaching` | 03 | Búsqueda, solicitudes, vínculos y permisos | Cardinalidad, autorización y concurrencia probadas | Pendiente |
| 06 Entrenador atletas | 253699-bot | `feat/trainer-athletes` | 04, 05 | Atletas y solicitudes recibidas | Aceptación, rechazo y desvinculación probados; rutinas esperan 08 | Pendiente |
| 07 Atleta coaching | 253418-m | `feat/athlete-coaching` | 06 | Búsqueda y vínculo desde atleta | Solicitud, cancelación, estados y abandono probados | Pendiente |
| 08 Backend rutinas | 253699-bot | `feat/backend-routines` | 05 | Migraciones y CRUD de rutinas | Propiedad, integridad y transacciones probadas | Pendiente |
| 09 Atleta rutinas | 253418-m | `feat/athlete-routines` | 07, 08 | Consulta y detalle de rutinas | Acceso de solo lectura y revocación probados | Pendiente |
| 10 Entrenador rutinas | 253699-bot | `feat/trainer-routines` | 06, 08, 09 | CRUD visual y detalle de atleta | Formularios, asignación y errores probados | Pendiente |
| 11 Hábitos | 253418-m | `feat/habits-streaks` | 04 | Plan histórico: DataStore, hábitos y rachas; sustituido por 11.A/11.B v5.1 | Fechas, progreso y aislamiento por usuario | Pendiente |
| 12 Calculadora | 253699-bot | `feat/calculator-integration` | 02, 04 | Calculadora compartida | Pruebas focalizadas y funcionamiento físico general confirmados | Integrada localmente |
| 13 Deshacer | 253699-bot | `feat/routine-delete-undo` | 08, 10; estrategia aprobada | Restauración de rutina | Mismo recurso, permisos y Snackbar probados | Pendiente |
| 14 Háptica | 253418-m | `feat/hardware-haptics` | 10, 11 | Actuador y eventos reales | API 26–30/31+, ausencia y cancelación probadas | Pendiente |
| 15 Biometría | 253699-bot | `feat/hardware-biometric` | 04 | Biometría y sesión criptográfica | Opción, cancelación, Keystore y JWT verificados | Pendiente |
| 16 Pasos | 253418-m | `feat/hardware-step-counter` | 11 | Sensor, permisos y DataStore | Sesiones, fecha, reinicio y alternativa manual probados | Pendiente |
| 17 Backend push | 253699-bot | `feat/backend-push-notifications` | 05, 08 | Instalaciones, outbox y Firebase Admin | Destinatarios, transacciones, reintentos e idempotencia probados | Pendiente |
| 18 Android push | 253418-m | `feat/android-push-notifications` | 04, 17 | FCM, canales y navegación segura | Permisos, recepción, logout y acceso protegido probados | Pendiente |
| 19 Recordatorios | 253699-bot | `feat/daily-reminders` | 11 | WorkManager y preferencias | Trabajo único, fecha, horario y cancelación probados | Pendiente |
| 20 Seguridad | 253418-m | `test/security-integration` | 03–19 | Auditoría e integración local | Roles, concurrencia, hardware y notificaciones probados | Pendiente |
| 21 AWS | 253699-bot | `chore/aws-deployment` | 20; laboratorio y autorización | EC2, PostgreSQL, HTTPS y presupuesto | Backend, FCM, outbox, Android y respaldo verificados | Pendiente |
| 22 Aceptación | 253418-m | `test/final-acceptance` | 21 | E2E, hardware físico, push y evidencia | Criterios oficiales y flujos completos comprobados | Pendiente |

Cada integrante tiene **11 etapas**. Ambos revisan e integran mediante operaciones Git autorizadas, sin atribuir contribuciones ajenas. El cambio de responsable tras etapa 01 fue autorizado. La etapa 03 fue integrada; el commit de implementación corresponde a 253699-bot. La etapa 04 corresponde a 253418-m y no inicia automáticamente.

## Revisión propuesta v5.1 · 27 de noviembre de 2026

Los párrafos anteriores describen el plan histórico v5.0. El estado vigente es: 01, 02 y 03 **cerradas**; PR #1 merge `581bc52523dace75d55b7cedee4c13c05064ef16`, PR #2 merge `12df7874276bece8e682a5540806238f2145fff1`. 03.R.1 fue auditoría de solo lectura; 03.R.2 es propuesta documental sin commit; 03.R.2.1 corrige trazabilidad y contratos sin commit; 03.R.3 registró y revisó la dirección visual base de 13 referencias nuevas; cobertura Must parcial. La etapa 04 sigue pendiente. P03 hábitos remotos está aprobado por D01.

| Etapa y rama | Objetivo y dependencia | Responsable planificado | HU y aceptación / pruebas y evidencia | Estado |
|---|---|---|---|---|
| 01 · chore/project-bootstrap | Base y arquitectura | Integrante 1 | Repositorio, compilación, pruebas iniciales | Cerrada |
| 02 · feat/design-system | Referencias y Material 3; 01 | Integrante 2 | Componentes, capturas, regresión | Cerrada |
| 03 · feat/backend-auth | PostgreSQL, JWT, Argon2id; 02 | Integrante 2 | HU01–02, componente backend; PostgreSQL, Alembic, 48 pruebas iniciales | Cerrada |
| 03.R.1 · sin rama | Auditar ambos PDF; 03 | Compartida por confirmar | Matriz de brechas y fuentes | Cerrada |
| 03.R.2 · docs/rubric-alignment | Procesos, HU, RF y trazabilidad; 03 | Por confirmar | Propuesta documental elaborada, pendiente de aprobación | Elaborada |
| 03.R.2.1 · docs/rubric-alignment | Corregir HU, RF, API y Room; 03.R.2 | Por confirmar | 56 RF y 32 HU tras HU32; enlaces y trazabilidad revisados | Corregida |
| 03.R.3 · docs/rubric-alignment | Inventariar 13 PNG/13 SVG y 25 vistas; 03.R.2.1 | Por confirmar | Diseño base revisado, 26 HU Must mapeadas; faltan estados obligatorios y aprobación | Registro completo; cobertura parcial |
| 04 · feat/android-auth | Sesión, Navigation, roles; integración 03.R.8 y revisión de wireframes Must | Integrante 1 | HU01–05,22; UseCase/ViewModel, 401 y logout | Pendiente |
| 04.B · feat/contact | P06.A API y P06.B pantalla e Intent de contacto | Integrante 2 aprobado | HU06–HU07, RF-47–RF-48 | P06.A, P06.A.1 y P06.B implementadas. P06.C pendiente |
| 05 · feat/backend-coaching | Solicitudes y vínculo; 03 | Integrante 1 | HU08–12; permisos, concurrencia y transacciones | Pendiente |
| 06 · feat/trainer-athletes | Bandeja y atletas; 05 | Integrante 2 | HU10,13; aceptación y lista | Pendiente |
| 07 · feat/athlete-coaching | Búsqueda y vínculo; 05–06 | Integrante 1 | HU08–12/HU31–HU32; P01 extremo a extremo | Pendiente |
| 08 · feat/backend-routines | Recursos y propiedad; 05 | Integrante 2 | HU14–16; CRUD y autorización PostgreSQL | Pendiente |
| 09 · feat/athlete-routines | Consulta de asignaciones; 08 | Integrante 1 | HU15; estados carga/vacío/error | Pendiente |
| 09.B · feat/routines-cache | Room y reconexión; 09 | Integrante 1 aprobado | HU17; DAO, aislamiento, revocación, offline | Aprobada; implementación pendiente |
| 10 · feat/trainer-routines | Creación, edición, borrado UI; 08 | Integrante 2 | HU13–16/HU30; P02 extremo a extremo | Pendiente |
| 11.A · feat/backend-habits | API y persistencia P03; aprobación | Integrante 2 aprobado | HU18–19/HU25; fecha, autorización, concurrencia | Aprobada; implementación pendiente |
| 11.B · feat/habits-streaks | Hoy y rachas remotas; 11.A | Integrante 1 aprobado | HU18–19/HU25; estados y cálculo consistente | Aprobada; implementación pendiente |
| 12 · feat/calculator-integration | Calculadora corporal | Integrante 2 | HU24; fórmulas y validaciones | Integrada localmente · Should |
| 13 · feat/routine-delete-undo | Deshacer eliminación; 10 | Integrante 2 | HU27; recuperación verificable | Pendiente · Should |
| 14 · feat/hardware-haptics | Confirmar meta guardada; 11.B | Integrante 1 | HU21; fake y dispositivo físico | Pendiente |
| 15 · feat/hardware-biometric | Desbloqueo voluntario; 04 | Integrante 2 | HU22; cancelación y fallback físico | Pendiente |
| 16 · feat/hardware-step-counter | Pasos observados; 11.B | Integrante 1 | HU20; permisos, baseline y dispositivo físico | Pendiente |
| 17 · feat/backend-push-notifications | Devices, Firebase Admin, eventos; 05 y 08 | Integrante 2 | HU23; dobles y entrega real | Pendiente |
| 18 · feat/android-push-notifications | FCM, canal, navegación; 17 | Integrante 1 | HU23; dos dispositivos y destino protegido | Pendiente |
| 19 · feat/daily-reminders | Recordatorios y preferencias; 11.B | Integrante 2 | HU26/HU29; reglas de fecha, permiso y cancelación | Pendiente · Should |
| 20 · test/security-integration | Seguridad y tres procesos; 04–19 | Integrante 1 | HU Must; 401/403, tres flujos, evidencias | Pendiente |
| 21 · chore/aws-deployment | EC2, PostgreSQL, Nginx HTTPS; 20 | Integrante 2 | URL real, TLS, backup, seguridad | Pendiente |
| 22 · test/final-acceptance | Nueve criterios; 21 | Integrante 1 | Historias Must, hardware físico, rúbrica | Pendiente |

Las asignaciones revisadas de las 22 etapas principales conservan la distribución original de la tabla histórica; 11.A/11.B desglosan la etapa 11 sin cambiar su responsable principal 253418-m. Las subetapas nuevas son propuestas sujetas a acuerdo del equipo. Cada PR de feature entra en `develop`. Se prevén integraciones controladas a `main` tras 07, 13, 19 y 22, condicionadas por pruebas y revisión; esos hitos no acreditan por sí solos el MVP. Ver [HU](user-stories.md), [procesos](business-processes.md) y [rúbrica](rubric-compliance.md).

**Cierre documental 03.R.3:** el registro visual y la inspección PNG están completos; la cobertura visual de las 26 HU Must es parcial y se resolverá antes de acreditar C01/C02. La aceptación general de estilo no cierra estados faltantes ni aprueba P03, política offline, medio de contacto o biometría docente. La etapa 04 no comenzó. No se generaron ni versionaron imágenes.

## Complemento documental 03.R.3.1

Registro de cuatro variantes completado: 03.E/03.F/03.G y 19.B. Se preservan 22 etapas principales y responsables; 01–03 cerradas. La etapa 03.R.3 tiene registro de 17 PNG/17 SVG y diseño base revisado, con cobertura complementaria parcial. Antes de acreditar cobertura completa deben resolverse las brechas del [inventario](design/mockup-inventory.md); no se requiere otra pantalla independiente por cada estado reutilizable. Sin nuevas funcionalidades ni inicio de etapa 04. Se mantienen 56 RF, 32 HU y 25 vistas únicas; las decisiones de alcance y distribución adicional siguen pendientes.

## Formalización 03.R.4 y secuencia posterior

03.R.4: alcance v5.1 y asignaciones aprobados por el usuario; documentación formalizada sin commit. 03.R.3 conserva registro completo y cobertura visual parcial. Las 22 asignaciones principales permanecen vigentes.

| Subetapa | Rama | Responsable aprobado |
|---|---|---|
| 04.B | feat/contact | 253699-bot |
| 09.B | feat/routines-cache | 253418-m |
| 11.A | feat/backend-habits | 253699-bot |
| 11.B | feat/habits-streaks | 253418-m |

La autoría Git se confirmará por contribuciones reales. Secuencia requerida: **03.R.5 auditoría/commit documental → 03.R.6 push → 03.R.7 PR hacia develop → 03.R.8 merge/sincronización → 04 autenticación Android**. La etapa 04 depende de integración documental previa y revisión de sus wireframes Must. Ninguna operación posterior queda ejecutada ni autorizada automáticamente por esta formalización.

## Avance 04.1 · 27-11-2026

La integración documental 03.R.8 cerró con merge `8e174fc44daa7fedbf26d40ca1e65c98c31c4855`. Se creó `feat/android-auth` desde esa base; responsable planificado 253418-m, sin atribuir todavía autoría de un commit.

04.1 implementada localmente: HU01–HU05 (RF-01–RF-05) en su componente de autenticación Android, UseCases/ViewModels, sesión cifrada, Navigation Compose por roles y logout local. HU03 no acredita biometría (etapa 15); HU04 no acredita limpieza Room, FCM, hardware o WorkManager, pendientes de sus etapas. No se modificaron backend ni migraciones.

Validación 04.1: assembleDebug, testDebugUnitTest y lintDebug (código 0; 25 pruebas unitarias aprobadas, cero fallos; 0 errores/22 advertencias lint); pruebas unitarias con fakes/MockWebServer y pruebas instrumentadas de cifrado/logout en emulador. El detalle de resultados se registra en [cobertura](course-coverage.md). 04.2 queda pendiente: HTTP real/E2E contra backend, ambos roles, expiración/reinicio/reintento, teclado/pantalla pequeña y comprobación visual de los destinos. La etapa 04 completa no está cerrada. Sin commit ni push de esta implementación.

## Plan inmediato v6.0 · entrega 02-12-2026

R1: alineación documental del gimnasio único, invitaciones y tres procesos actualizados. R2: autenticación backend/Android por invitación, migración incremental y CLI, preservando 04.1. Rama actual feat/android-auth, sin nueva rama, commit ni publicación. Las 22 etapas históricas y responsables se conservan para trazabilidad; las reglas incompatibles quedan sustituidas por v6.0.

Siguiente: autorizar migración fittrack_dev y validar E2E del registro invitado/login/me/logout en ambos roles. Después priorizar selección/vínculo, rutina diaria y cumplimiento, Room/Contactame, FCM/hardware/HTTPS con pruebas, según dependencias reales; pasos automáticos se implementan en su bloque posterior. Opiniones/puntuaciones Should tras núcleo. R1–R2 no acredita implementación de procesos, fecha de entrega no justifica saltar seguridad/pruebas.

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

### Refinamiento posterior al MVP obligatorio y previo a aceptación final
Sujeto al tiempo disponible: estudiar invitaciones de 12 caracteres alfanuméricos en tres bloques de cuatro (ejemplo ilustrativo K7MP-9X4R-T8NW). Requiere fuente criptográfica, alfabeto sin ambigüedades, normalización, compatibilidad con códigos anteriores, almacenamiento seguro, limitación de intentos, vigencia, consumo único, validaciones Android/backend y pruebas de seguridad. Debe revisarse su entropía frente a la política actual antes de aprobar su implementación. No se modifica generación, almacenamiento ni validación actuales.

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

## P05.B

P05.B.5 sustituye la comparación de relojes de E26 por una cabecera emitida tras el commit. Queda pendiente verificar que el usuario perciba el pulso en el Samsung.

P05.B integra vibración y configuración por cuenta. El usuario confirmó que las pruebas físicas de vibración y de los nuevos códigos de invitación funcionaron; esta es evidencia manual reportada por el usuario, no una comprobación física ejecutada por Codex. La biometría sigue pendiente.

## P05.B.9

El usuario confirmó en su dispositivo las comprobaciones manuales de P05.B.8. P05.B.9 mantiene visibles Hoy, Rutinas y Entrenador dentro de la navegación del atleta, separa actualización y carga inicial, y cambia automáticamente el contexto de hábitos al comenzar el día en Mérida. Sueño cambia a 8 horas y la meta diaria permanece en tres de cuatro.

## Convención permanente de UX Writing

Las etapas siguientes deben redactar mensajes visibles en español natural y claro, preferentemente de México. Comunicar el resultado real y el siguiente paso útil, evitar terminología técnica innecesaria y mantener distinción entre éxito confirmado, pendiente, error, modo sin conexión, permiso y hardware. No reemplazar términos en masa ni ocultar errores. Conservar códigos y terminología técnica dentro del código, registros y documentación para desarrolladores.

## P06.A · Backend de Contáctame

E19 se verificó con 100 pruebas aprobadas, 0 fallos y 1 omisión prevista de una prueba de migraciones históricas que requiere una base vacía. La cobertura incluye persistencia real, rechazo de suplantación, rollback y una solicitud autenticada sobre TCP. En `fittrack_test` pasó el descenso y ascenso de la migración de contacto sobre la tabla vacía. En `fittrack_dev` se aplicó `g606contact01` después de verificar un respaldo privado y la integridad de las 12 tablas preexistentes. Alembic no detectó cambios de esquema pendientes.

P06.B incorpora la pantalla compartida de ambos roles, con las referencias finales 25, 25.A, 25.F y 25.G. P06.C conserva pendientes la validación física, el E2E Android y la entrega de correo real.

## P05.C.2 · Persistencia de sesión activa

P05.C.2 responde al comportamiento observado en el dispositivo al retirar FitTrack de Recientes. Ambos roles restauran la sesión ACTIVE vigente sin otro diálogo biométrico. Cerrar sesión vuelve al login y permite recuperar una sesión REMEMBERED si sigue vigente. La recreación de la tarea puede reiniciar la navegación y, si Android finalizó el servicio de pasos, el seguimiento se reanuda cuando lo permiten las reglas y permisos existentes. P05.C, P05.C.1 y P05.C.2 están implementadas. El usuario confirmó el funcionamiento de la última versión en el celular.

La última validación técnica registró 72 pruebas unitarias aprobadas, 0 fallos y 0 omitidas. `lintDebug` reportó 0 errores y 26 advertencias. `assembleDebug` y `assembleDebugAndroidTest` finalizaron correctamente. Las pruebas instrumentadas y E2E siguen pendientes de ejecución.

## P06 · Validación reportada

El usuario confirmó el 01-12-2026 que las últimas pruebas físicas fueron satisfactorias. La consulta de solo lectura confirmó dos mensajes de Contactame en PostgreSQL. La evidencia automatizada registrada incluye 102 pruebas backend aprobadas y una omitida, 129 pruebas Android aprobadas en P06.R.1 y las suites focalizadas de contacto y pasos posteriores. Las pruebas instrumentadas recientes se compilaron y permanecen pendientes de ejecución. FCM y despliegue siguen pendientes.
