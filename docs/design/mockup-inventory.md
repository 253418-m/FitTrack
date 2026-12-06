# Inventario de mockups aprobados v5.0 y FitTrack v6.1

## P09.H · Contraste con las referencias aprobadas

Se revisaron las exportaciones de Figma y las capturas conservadas de AUTH-01, ADMIN-01 a ADMIN-08, WEB-01 a WEB-04 y EMAIL-01. Inicio y el formulario conservan las acciones de alta; Usuarios conserva navegación, búsqueda y filtros. El resumen informa ambos cupos y el detalle muestra acciones por estado. Las variaciones del formulario web y de reactivación siguen las decisiones registradas en la [especificación visual](p09-admin-ui-spec.md). La revisión de correo se limita a render web y transporte de pruebas. La revisión física con tamaño de fuente ampliado y lector de pantalla queda registrada aparte. [Informe final](../p09-final-validation.md)

## P09.G · AUTH-01 sin alta pública

Android conserva el logotipo, los campos de correo y contraseña, visibilidad de contraseña y los estados de Login y recuperación. El flujo público ya no tiene acción Crear cuenta, pantalla de invitación ni ruta de registro. Las antiguas referencias de registro por invitación quedan como historial. [Referencia AUTH-01](p09-admin-ui-spec.md)

## P09.F · Pantallas Android ADMIN

ADMIN-01 a ADMIN-08 se implementaron con el sistema Material 3 y los componentes FitTrack. Los cupos se muestran por rol y consumen `capacity_by_role`. El listado conserva búsqueda y filtros, con el alta accesible desde Inicio y Registrar. En Detalle, las acciones se derivan del estado devuelto por la API. El Login mantiene la acción pública histórica durante P09.F. [Mapa de pantallas y referencias](p09-admin-ui-spec.md)

## P09.E · Referencias actualizadas

Se inspeccionaron 19 PNG nuevos y cinco componentes con exportación solo SVG. La [especificación P09.E](p09-admin-ui-spec.md) contiene las rutas locales y los nodos exactos de ADMIN-01 a ADMIN-03 y WEB-01 a WEB-04. P09.E.1 verificó en Figma AUTH-01, las tres variantes de ADMIN-04, ADMIN-05 a ADMIN-08 y EMAIL-01. La especificación incluye los nueve enlaces directos. El Login histórico conserva su valor como referencia de marca.

## P09.A.1 · Inventario visual objetivo de PN04

Referencias funcionales aprobadas para diseño en P09.E. Las cuatro imágenes nuevas quedan pendientes de verificación. El ZIP y los frames históricos revisados en P09.0 sirven como referencia de componentes, estilos y estados; la lógica vigente prevalece. Las cifras ilustrativas de los mockups no alimentan datos reales.

| Vista | Contenido, estados y componentes | Historia y contrato |
|---|---|---|
| AUTH-01 | Login común, correo y contraseña, errores y recuperación según rol. Retirar entrada pública a Register en G. | HU02–HU05 · Login/users/me |
| ADMIN-01 | Marca FitTrack, bienvenida, Ajustes, tarjetas de atletas, entrenadores, activos y pendientes, botón Registrar y recientes con nombre, rol y estado. Resumen de API con carga, vacío y reintento. | HU47 · E35 |
| ADMIN-02 | Lista, búsqueda por nombre/correo/folio, filtros de rol y estado, paginación, acceso al detalle y vacío diferenciado. | HU48 · E37 |
| ADMIN-03 | Nombre, correo, selector Atleta/Entrenador, aviso y botón Registrar y enviar correo. Validaciones y resultado real de alta/envío; sin motivo, credenciales, código de invitación ni folio editable. | HU01 · E36 |
| ADMIN-04 | Nombre, identidad mínima, folio, rol, estado y último intento de correo. Acciones según estado, sin datos deportivos privados. | HU49 · E38 |
| ADMIN-05 | Confirmación cancelable de reenvío, explica revocación del enlace anterior y muestra resultado de intento. | HU50 · E39 |
| ADMIN-06 | Confirmación cancelable de baja con motivo obligatorio y efectos sobre sesión, cupo y vínculos. | HU51 · E40 |
| ADMIN-07 | Confirmación cancelable de reactivación con motivo obligatorio y explicación de estado destino. Reenvío separado si vuelve a pendiente. | HU52 · E41 |
| ADMIN-08 | Ajustes con identidad, Contáctame (formulario e Intents) y confirmación de cierre de sesión. | HU03/HU04/HU06/HU07 · users/me, E19 y logout local |
| WEB-01 | Marca y bienvenida con token válido, correo de solo lectura, username, contraseña y confirmación. Activar cuenta con estado de procesamiento. Responsive. | HU53 · E42/E43 |
| WEB-02 | Confirmación solo con comprobante poscommit. Indicar login manual en Android. Visita directa sin comprobante presenta un estado neutro. | HU53 · E44 |
| WEB-03 | Enlace inválido, expirado, usado, revocado o cuenta no elegible. Mensaje público genérico sin identidad, con orientación para contactar al gimnasio. | HU54 · E42/E43 |
| WEB-04 | Errores de campo, username ocupado, contraseña distinta y error recuperable. HTML comprensible, foco accesible y reintento cuando corresponda. | HU53/HU54 · E42/E43 |
| EMAIL-01 | Asunto «Activa tu cuenta de FitTrack Gym». Marca, bienvenida, alta por el gimnasio, botón «Activar mi cuenta», vigencia 24 h, uso único y guía de Login Android. Sin rastreo de clics. | HU01/HU50 · efecto de E36/E39 |

Reusar Scaffold, barras, campos, tarjetas, botones, diálogos y feedback según [sistema de diseño](design-system.md). La navegación ADMIN es **Inicio, Usuarios, Registrar**. Mantener navegación deportiva y reglas vigentes: cuatro hábitos, ocho horas de sueño, sin reinicio manual, America/Merida y destinos FCM existentes. [Historias](../user-stories.md) · [API](../api-contract.md)

## Vigencia de las referencias V01

Las decisiones autorizadas y las reglas y requisitos vigentes prevalecen sobre los mockups. Los archivos originales conservan el diseño de referencia.

- **03 y 24, adaptados.** Se muestran un total diario y su progreso. La separación técnica entre pasos registrados localmente y pasos recibidos por el servidor queda en la sincronización interna. **03.G, excluido** por representar el restablecimiento manual retirado.
- **13 y 15, adaptados.** El formulario se abre con Escribir opinión o Editar opinión. La opinión confirmada vuelve a la tarjeta y el aviso dura lo que permite el Snackbar. Los borradores se conservan ante errores o resultados inciertos.
- **07, 08 y 16, adaptados.** La barra conserva las cuatro pestañas autorizadas del entrenador. El detalle 17 conserva el acceso a rutinas vinculadas.
- **25, adaptado.** Contáctame recibe consultas, comentarios y sugerencias y conserva el acceso de correo independiente.

Las referencias definitivas 04 y 04.A guían la calculadora. Como ajuste autorizado posterior, la barra del entrenador incluye Calculadora en segunda posición.


## Referencia visual vigente

`FitTrack-references/mockups-final/png` y `FitTrack-references/mockups-final/svg` son la fuente visual vigente. Las rutas de entregas anteriores se conservan como historial. La vibración se sitúa en Configuración para atleta y entrenador (19, 19.B, 19.C y 19.C.1). Las vistas de Preferencias de notificaciones (20 y 20.A) gestionan avisos. El refinamiento global queda para V01.

## P05.A.5 · Seguimiento automático

El mockup 24 guía la tarjeta principal de Seguimiento de pasos. El anillo y los pasos restantes se detienen visualmente en la meta, mientras el número central muestra el total real. El estado de sincronización aparece cuando requiere atención.

P05.A.5.2 cubre 0, 90 sin conexión, 5,420 y 8,120 pasos con capturas sintéticas de Compose en `FitTrack-references/evidence/p05a-automatic/`. El conteo y la latencia del sensor físico quedan pendientes de comprobación.

Las referencias 24, 03 y 19 guían el anillo, el resumen de Hoy y los controles de seguimiento. El interruptor sustituye los botones permanentes. El contador separa observados, pendientes y confirmados. V01 conserva el refinamiento visual.

## P05.A · Seguimiento de pasos
PNG finales 24 Seguimiento de pasos y 03 Hoy inspeccionados y comparados con capturas renderizadas. Se conservan encabezado/Atrás, tarjeta oscura, anillo de progreso limitado al 100%, total observado sin truncar, restantes, control iniciar/detener y navegación inferior. La marca manual antigua se sustituye por confirmados, pendientes y estado E34; Hoy conserva cuatro hábitos/meta3/4 y rachas reales. Permiso denegado/sensor ausente tienen explicación y seguimiento bloqueado; sin datos ficticios en producción.
Evidencia externa: evidence/p05a/validated-final, diez PNG. Seis fixtures identificadas active/stopped/partial/goal/permission/no-sensor; cuatro capturas e2e-fake-sensor-7999/goal/today/after-reset corresponden a UI autenticada con FastAPI/PostgreSQL reales y lecturas sintéticas de prueba. No acreditan sensor físico. Anillo, jerarquía, cifras, contraste oscuro, scroll y controles legibles comprobados; sin identificadores privados ni credenciales en capturas. Se adaptan tarjetas informativas y se conserva navegación de tres destinos; proporciones, iconografía, color de estado activo y barras claras de sistema quedan para V01. Sin fidelidad integral ni aceptación manual acreditadas.


## P04.A · Variantes offline
Se reutilizan PNG finales 05.A–D y 06.A de mockups-v5.1/png: copia local con fecha, ausencia de caché, actualización real, revocación sin detalles y consulta de ejercicios de solo lectura. Se adaptan navegación vigente y datos v6.1, sin calculadora, fotos/RPE/cargas ficticios ni soporte inexistente. Capturas autenticadas p04a-real-cached/detail/revoked/no-cache y fixtures p04a-fixture-* externas en evidence/p04a/validated-final (nueve PNG: cuatro reales y cinco fixtures), comparadas con PNG/SVG 05.A–D y 06.A. Tarjetas oscuras, jerarquía, fecha de sincronización, datos públicos, dos ejercicios ordenados, aviso de solo lectura, limpieza y navegación inferior comprobados. Actualización transitoria se acredita con fixture, sin demora artificial. Sin imagen de ejercicio ficticia. Proporciones, iconografía, barras claras de sistema y pluralización fina reservadas a V01; refinamiento integral V01 conservado.


## P03.B · Adaptación renderizada
Referencias 03 Hoy, 03.E Error de guardado, 03.F Conflicto, 03.G Restablecer y 24 Pasos inspeccionadas en mockups-v5.1/png y reutilizadas. Hoy conserva tarjetas de racha actual/mejor, semana y progreso; adapta cinco hábitos a cuatro, tres editables y pasos confirmados de solo lectura. Guardar distingue borrador de confirmación; conflicto bloquea edición hasta lectura/revisión y reset usa diálogo existente del design system. La rutina mantiene carga/error propios en la misma composición desplazable y navegación inferior. Capturas de fixtures y E2E se guardan diferenciadas fuera del repositorio en evidence/p03b. Comparación renderizada realizada con siete capturas externas en evidence/p03b/validated-final: real-empty, real-goal, real-reset-dialog y real-after-reset corresponden a interfaz autenticada QA; fixture-save-error, fixture-conflict y fixture-reset-dialog son estados de prueba (todos con prefijo p03b-). Se comprueban tarjetas, jerarquía, semana/progreso, tres casillas y pasos de solo lectura, navegación y diálogo legible. Se corrigió pluralización de un día y la captura de ventanas/diálogos; el host de fixtures respeta zonas seguras. Se conserva desplazamiento para contenido que no cabe simultáneamente. Refinamiento integral, iconografía, proporciones, barras de sistema claras, contraste medido y escalado quedan para V01; sin fidelidad integral ni aceptación manual acreditadas.

## P03.A · Contrato visual/backend
Inspección directa de los cinco PNG finales disponibles en mockups-v5.1/png: 03 Hoy, 03.E Error de guardado, 03.F Conflicto de actualización, 03.G Restablecer y 24 Seguimiento de pasos. Requieren fecha civil, racha actual/mejor, semana con estados, progreso, marcas confirmadas, pasos y precondición UUID/revisión. E24 proporciona resumen coherente, E22 reconcilia y E25 restablece. Las cinco casillas y marca manual de pasos antiguas se adaptarán a cuatro hábitos y pasos derivados del sensor. P03.B debe distinguir observado local de confirmado remoto, conservar borrador ante error, bloquear conflictos y confirmar DELETE/reinicio de referencia del sensor. No se modifica Android ni se acredita fidelidad renderizada en esta etapa; V01 pendiente.

## P02.D · Validación conjunta · 28-11-2026

Inspeccionadas referencias 08/10/15 y trazabilidad vigente 03/05/06/07–17; se conservan adaptaciones v6.1 (elección directa, opiniones, username, nivel, calendario y refresco). Capturas reales autenticadas QA inspeccionadas fuera del repositorio en FitTrack-references/evidence/p02d: p02d-real-today.png, p02d-real-completed.png, p02d-real-review.png y p02d-real-received-review.png. Muestran rutina del día, ejercicios/cumplimiento persistido, opinión publicada y lectura del entrenador; son cuentas QA temporales, diferenciadas de fixtures de Screen anteriores.

Se verificaron composición renderizada, superficies oscuras, tarjetas y navegación inferior. Sin rediseño: V01 debe ajustar iconografía, proporciones, zonas de sistema claras, espaciados y pluralización de opiniones, y medir contraste/escalado. La captura de opinión muestra contenido desplazado, no toda la pantalla simultáneamente. E32 conserva cantidad real y ratings individuales, sin promedio global calculado desde una página. No se acredita fidelidad integral ni aceptación manual.

## P02.C.1 · Estabilización · 28-11-2026

Se conserva la composición 03/05/06 de P02.C. Atrás de Android vuelve del detalle al listado y las consultas del detalle se cancelan al cerrarlo; operaciones pendientes permanecen en el ViewModel autenticado. Sin rediseño ni referencias nuevas. Se mantienen las capturas de fixtures y las diferencias visuales abiertas para V01.

## P02.C · Referencias y adaptación · 28-11-2026

Inspección directa de PNG 03 Hoy en mockups-v5.1 y 05 Mis rutinas/06 Detalle en mockups/png. SVG corregidos y PDF original disponibles; las referencias PNG pertinentes son legibles. Se conservan encabezados, tarjetas, jerarquía nombre/datos/entrenador y ejercicios numerados, superficies y tema existentes. Hoy adapta el diseño a rutina independiente sin métricas ficticias de hábitos/racha; Calculadora queda fuera de navegación funcional hasta su etapa. 05 incorpora calendario remoto y estados de fecha/ausencia/error; 06 agrega confirmación voluntaria y estado de cumplimiento servidor, sin acciones TRAINER.

05.A–D y 06.A permanecen reservadas para Room. Capturas Compose finales con fixtures inspeccionadas en FitTrack-references/evidence/p02c: today-final-fixture.png, list-final-fixture.png y detail-final-fixture.png. Se verifican fondo oscuro, tarjetas, legibilidad y desplazamiento a escala predeterminada; no equivalen a datos reales ni integración autenticada. Las capturas de Screen no incluyen la barra inferior de la Route. No se acredita su fidelidad renderizada completa en esta evidencia. V01 debe revisar iconografía final, chips, proporciones, escalado, contraste medido y navegación frente al diseño completo. No se acredita fidelidad integral ni se crean referencias gráficas nuevas.

## R3.3.4.1 · Validación USB completada

Indicador de Rutinas elevado fuera de Content; indicadores coaching acotados al recurso correspondiente. Filtros de fecha/atleta se aplican localmente sobre la lista autorizada completa de E13, sin filtrado remoto; su estado local se conserva durante recarga. La aceptación manual del flujo completo con filtros permanece pendiente.

Samsung SM-S711B/API36 autorizado: compilación consolidada USB satisfactoria, 80 unitarias PASS/0 FAIL/0 SKIP y lint 0 errores/22 advertencias. AndroidJUnitRunner confirmó OK (27 tests) en las tres clases afectadas: calendario selecciona 29-11-2026 desde 28-11, confirma/limpia/cancela; conversión UTC civil; gesto genera una lectura; username copiado y UUID oculto; recuperación/reconciliación conservadas. Selectores obsoletos de icono y fecha completa se corrigieron tras fallos iniciales; no se suman reejecuciones. Prueba TCP desde teléfono obtuvo HTTP200 en health/OpenAPI y verificó E32, usando BuildConfig y ADB Reverse. Sin concesión de ACCESS_LOCAL_NETWORK en API36. Backend no se volvió a probar.

Ambos APK instalados con -r, sin borrar datos, con fittrack.debugApiBaseUrl=http://127.0.0.1:8000/. Aceptación manual y fidelidad integral pendientes; no acreditar cumplimiento global.

## R3.3.4 · 28-11-2026

R3.3.4: 07 añade calendario de consulta, Todas las fechas y quitar filtro; 08/12/16 añaden refresco por gesto; detalles usan acción accesible de actualización. Identificación sustituye UUID visible por username copiable. Se conservan referencias existentes; no se crean imágenes ni se acredita fidelidad integral.

## Comprobación focalizada R3.3.3 · 28-11-2026

Se complementa la inspección R3.3.2 de 07–12/14–17 y variantes 07–10/11–16: MockupsFitTrack.pdf existe y tiene 27 páginas. Se intentó renderizar la página 26 solicitada para 13, pero las salidas WinRT/Edge no mostraron contenido legible. Sí se localizó el perfil del entrenador en el PNG de exportación genérica Html…Body-1 dentro de mockups/png: identidad centrada, avatar rojo y acción principal completa. La ausencia de prefijo 13 no implica ausencia de diseño. No se agregan referencias ni imágenes nuevas al inventario.

Correcciones concretas: acciones principales de ancho completo, textos singulares de cupos/opiniones/atletas, distribución flexible de capacidad y etiquetas accesibles de 1 a 5 estrellas. Las capturas del emulador obtenidas por pruebas Compose usan fixtures, no datos reales: perfil/opinión, atletas/capacidad y formulario con nivel precargado. Se comparan jerarquía, superficies oscuras, avatar, tarjetas, acento y acciones con referencias existentes. Previews devolvieron también una versión antigua; no se acredita esa salida como pantalla instalada. Evidencia externa final en FitTrack-references/evidence/r333/validated-device-final: profile-top.png, profile-review.png, athletes.png y routine-form.png; smoke-login.png registra el arranque instalado sin sesión. No se incorpora al repositorio. Capturas revisadas sin desbordamiento visible de textos a escala predeterminada; formulario desplazable y selector Intermedio precargado verificados por Compose.

La comprobación parcial a escala predeterminada no acredita fidelidad de todas las vistas, contraste medido, todas las escalas de fuente ni comportamiento completo con teclado. Aceptación visual integral y pantallas autenticadas reales pendientes.

## Adaptación R3.3.2 · 28-11-2026

Inspeccionados PNG reales de mockups/png: 07,08,09,10,11,12,14,15,16,17; y variantes mockups-v5.1/png 07–10 y 11–16. No se encontró archivo independiente con prefijo 13 en las referencias; perfil adaptado según especificación vigente y composición de identidad de 12/15. No se generaron imágenes ni se incrementó inventario.

Se conservan tarjetas oscuras, avatar de iniciales, jerarquía de nombre/usuario/fecha, separación entre datos y acciones, tema/tokens FitTrack y navegación inferior. Adaptaciones: 08 muestra ocupación y capacidad; 11 elección directa sin pendientes; 12 incorpora tres filtros y disponibilidad/valoraciones reales; perfil incluye elegibilidad/opiniones; 14 se sustituye por confirmación y resultado de selección/cambio; 15 agrega perfil/cambio/valoración y fin propio; 16 se convierte en opiniones recibidas; 17 conserva identidad/rutinas y retira desvinculación unilateral. Variante sin atletas ofrece Mis atletas/identificación, sin solicitudes ni compartir ficticio. 10 conserva selector exacto y 09 cancelación explícita de solo lectura.

Previews de atleta/entrenador actualizadas para contenido, vacío, sin cupos, elegibilidad, opiniones, carga/error e incertidumbre. No se renderizaron en esta etapa; comparación con emulador y fidelidad integral pendientes R3.3.3. Las composiciones nuevas son Compose, no referencias gráficas aprobadas adicionales.

## Inventario y especificación objetivo v6.1 · R3.0 · 28-11-2026

Los PNG/PDF/variantes enumerados en el inventario histórico son referencias reales previamente registradas; esta etapa no abre ni audita de nuevo esos recursos y no genera imágenes. Las siguientes son especificaciones para R3.3, **no nuevos mockups existentes ni Compose implementado**. Cobertura visual integral pendiente aun con aprobación funcional manual.

| Referencia real previa | Conservar | Retirar/adaptar/nuevo objetivo |
|---|---|---|
| 07 Rutinas y variante 07–10 | Tarjetas jerárquicas oscuras, navegación y acciones rojas | Estado CANCELLED con texto/motivo; historial propio y fecha diaria |
| 08 Mis atletas | Identidad pública, tarjetas y acceso al detalle | Sustituir contador solicitudes por capacidad total/ocupada/disponible administrada por gimnasio |
| 09 Detalle rutina | Encabezado, ejercicios ordenados, bloques de datos | Nivel exacto, cancelación explícita y acciones bloqueadas según vínculo/revisión |
| 10 Formulario y variante sin atletas | Distribución de campos y tarjetas de ejercicios | Selector Material 3 de tres niveles; conservar selección al editar. Sin atletas: identificación y orientación a selección directa, retirar Ver solicitudes |
| 11 Mi entrenador sin vínculo | Vacío ilustrado/contextual y CTA | Buscar/seleccionar entrenador, sin solicitud pendiente |
| 12 Buscar entrenador | Búsqueda, tarjetas y vacío sin resultados | Capacidad disponible/total, filtro Con cupos, orden por valoración, sin opiniones explícito |
| 13 Perfil público | Identidad, jerarquía y acción principal | Agregados reales, lista opiniones; Seleccionar deshabilitado sin cupo, Cambiar con vínculo actual |
| 14 Estado solicitud | Estructura de confirmación y feedback | Sustituir por asignación confirmada, cupo agotado y resultado del cambio; retirar estados PENDING/ACCEPTED de solicitudes |
| 15 Entrenador activo | Identidad, fecha y acciones confirmadas | Cambiar entrenador y finalizar propio con consecuencias; historial independiente |
| 16 Solicitudes recibidas | Estructura lista/tarjetas y encabezado | Sustituir por Opiniones recibidas: rating, comentario opcional, autor público y fecha; vacío Sin opiniones, sin aceptar/rechazar |
| 17 Detalle atleta | Carga explícita, identidad y rutinas | Capacidad contextual si útil; retirar finalización unilateral del entrenador y solicitudes |

Composiciones pendientes de dibujar/implementar: valoración (selector 1–5 accesible y comentario con contador 500, publicar voluntario y elegibilidad explicada); sin opiniones (sin estrellas/promedio ficticio); sin cupos (perfil legible, acción bloqueada); confirmar cambio (entrenador actual/destino y cancelación de rutinas pendientes); cambio fallido (anterior conservado, Actualizar); resultado ambiguo (sin éxito, reconciliar GET). Opinión propia editable solo si elegible.

Navegación TRAINER objetivo Rutinas/Atletas/Opiniones, Configuración e identificación accesibles; ATHLETE Hoy/Mi entrenador. Notificaciones objetivo de asignación/cambio/rutina sustituyen aceptación/rechazo. Mantener fondo oscuro, rojo y texto blanco de acción, tipografía/espaciado/tarjetas FitTrack; etiquetas además del color, táctiles 48dp, carga/vacío/error separados, contraste y fuentes escalables. Especificaciones no acreditan accesibilidad ni fidelidad global.

Trazabilidad: HU08/HU38/HU42→12/13; HU39/HU40→11/14/15; HU44→16; HU45→10; HU46→09/15/17; HU37/HU41 CLI sin vista móvil. Variante 11–16 previa acredita solo búsqueda sin resultados, no sustituye todas estas composiciones.

## Archivo histórico de implementación y decisiones previas

Los apartados siguientes conservan evidencias fechadas. Sus reglas y estados incompatibles quedan sustituidos por el apartado vigente v6.1 anterior; no constituyen planes simultáneos.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](../decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

Referencia principal local (fuera del repositorio): `MockupsFitTrack.pdf` en el directorio hermano `FitTrack-references`. Contiene **27 páginas**, **24 vistas únicas**, dos variantes adicionales (páginas 1 y 5) y una página de cinco ejemplos de notificaciones (página 25). Las exportaciones `mockups/svg/` y `mockups/png/` están disponibles en el mismo directorio. Estos archivos no se versionan ni se usan como pantallas de producción.

| Vista | Página principal | Rol | Referencia |
|---|---:|---|---|
| 01 Inicio de sesión | 2 | Ambos | `mockups/svg/01. Inicio de sesión.svg`; PNG homónimo |
| 02 Registro | 3 | Ambos | `mockups/png/02. Registro.png` |
| 03 Hoy | 4 | Atleta | `mockups/svg/03. Hoy - Atleta.svg`; PNG homónimo |
| 04 Calculadora corporal | 6 | Ambos | `mockups/png/04. Calculadora corporal.png` |
| 05 Mis rutinas | 7 | Atleta | `mockups/png/05. Mis rutinas - Atleta.png` |
| 06 Detalle de rutina | 8 | Atleta | `mockups/png/06. Detalle de rutina - Atleta.png` |
| 07 Mis rutinas | 9 | Entrenador | `mockups/png/07. Mis rutinas - Entrenador.png` |
| 08 Mis atletas | 10 | Entrenador | `mockups/png/08. Mis atletas - Entrenador.png` |
| 09 Detalle de rutina | 11 | Entrenador | `mockups/png/09. Detalle de rutina - Entrenador.png` |
| 10 Formulario de rutina | 12 | Entrenador | `mockups/png/10. Formulario de rutina.png` |
| 11 Mi entrenador sin vínculo | 13 | Atleta | `mockups/png/11. Mi entrenador - Sin vínculo.png` |
| 12 Buscar entrenador | 14 | Atleta | `mockups/png/12. Buscar entrenador.png` |
| 13 Perfil público del entrenador | 26 | Atleta | Exportación `Html → Body.png` (exportación PNG inspeccionada) |
| 14 Estado de solicitud | 15 | Atleta | `mockups/png/14. Estado de solicitud.png` |
| 15 Mi entrenador activo | 16 | Atleta | `mockups/png/15. Mi entrenador - Vínculo activo.png` |
| 16 Solicitudes recibidas | 17 | Entrenador | `mockups/png/16. Solicitudes recibidas.png` |
| 17 Detalle de atleta vinculado | 18 | Entrenador | `mockups/png/17. Detalle de atleta vinculado.png` |
| 18 Identidad del entrenador | 27 | Entrenador | Exportación `Html → Body-1.png` (exportación PNG inspeccionada) |
| 19 Configuración general | 19 | Ambos | `mockups/png/19. Configuración general.png` |
| 20 Preferencias de notificaciones | 20 | Ambos | `mockups/svg/20. Preferencias de notificaciones.svg`; PNG homónimo |
| 21 Recordatorio diario | 21 | Atleta | `mockups-final/png/21 · Configurar recordatorio diario.png` y `mockups-final/svg/21 · Configurar recordatorio diario.svg` |
| 22 Configuración biométrica | 22 | Ambos | `mockups/png/22. Configuración biométrica.png` |
| 23 Desbloqueo biométrico | 23 | Ambos | `mockups/png/23. Desbloqueo biométrico.png` |
| 24 Seguimiento de pasos | 24 | Atleta | `mockups/png/24. Seguimiento de pasos.png` |

La página 5 (`03. Hoy - Atleta-1.png`) es variante de navegación inferior; la página 4 define el contenido principal de Hoy. La página 1 (`20. Preferencias de notificaciones-1.png`) es variante; la página 20 es principal. La página 25 (`Ejemplos de notificaciones Android.png`) ilustra nueva solicitud, aceptación, rechazo, rutina asignada y recordatorio local; no es una pantalla adicional.

## Correcciones para las futuras pantallas

- Hoy: un solo encabezado; cinco hábitos binarios y meta de tres. El podómetro muestra pasos observados en sesiones activas y conserva alternativa manual. No se incorporan vasos, sueño, calorías o distancia como registros individuales.
- Buscar entrenador: resultados reales únicamente por username o UUID. Los identificadores cortos y resultados no coincidentes del mockup son ilustrativos.
- Preferencias: el rol procede de la sesión; retirar selector de rol y simuladores. Mostrar categorías correspondientes al rol y mantener permisos Android separados de preferencias.
- Biometría: disponible solo después de una sesión inicial habilitada; usar diálogo real del sistema. Las contraseñas de ejemplo no son datos de producción.
- Rutinas y vínculo: acciones solo según autorización y vínculo activo. No presentar estados vacíos junto con datos ni acciones inexistentes.
- Notificaciones: cuatro eventos remotos FCM y recordatorio local condicionado a meta pendiente; no prometer puntualidad ni mostrar información privada en pantalla bloqueada.

La etapa 02.2 implementa **componentes base**, no las 24 pantallas. Las capturas contienen datos ilustrativos y no definen nuevas reglas de negocio.

## Plan previo a la inspección 03.R.3

Se conservan las **24 referencias únicas** aprobadas; los elementos siguientes no son mockups existentes. [Historias Must](../user-stories.md) y [procesos](../business-processes.md) definen los wireframes faltantes. El sistema [Material 3](design-system.md) permanece sin cambios.

| Referencia | Acción para 03.R.3 | Tipo |
|---|---|---|
| Login, Registro, Ajustes | Añadir acceso Contactame desde Ajustes y errores servidor; Login público no aprobado | Modificación/variante |
| Rutinas atleta y detalle | Estado offline con última sincronización y reintento; estado sin cache separado de lista vacía | Variantes de 2 vistas existentes |
| Hoy y pasos | Distinguir dato observado, cambio pendiente y persistencia confirmada; fallo al guardar con reintento | Variantes existentes |
| Contactame | Formulario, carga, éxito, error e Intent disponible/no disponible | **Vista nueva propuesta** |
| Solicitudes y entrenador, editor de rutinas, notificaciones, biometría | Confirmar correspondencia con HU Must y estados vacío/error/permisos | Revisar referencias existentes; no contar nuevas hasta inspección |

La propuesta mínima aumenta el inventario de vistas únicas de 24 a **25** al aprobarse Contactame como pantalla independiente (D05); offline y errores son variantes, no vistas nuevas. En Stitch o Figma: duplicar la referencia oscura correspondiente, usar fondo oscuro, rojo acento y tipografía existente; componentes Material 3, contraste accesible y objetivos táctiles ≥48dp. Anotar en cada frame HU, estado, origen de datos, acción principal, error y reintento; enlazar frames de P01–P03 y exportar referencia para revisión. No marcar wireframe Must como completo antes de crear y revisar el frame real. No se generan mockups en 03.R.2.

## Matriz preliminar HU Must → referencia visual · revisión 03.R.2.1

La columna «base» identifica referencias existentes por número de la tabla anterior; **no acredita** que todos sus estados y criterios ya estén dibujados. «Pendiente» exige crear/revisar wireframe en 03.R.3. Las referencias 04 Calculadora, 18 Identidad, 20 Preferencias y 21 Recordatorio siguen disponibles para historias Should/Could.

| HU Must | Base existente | Variante o vista requerida | Aprobación del wireframe requerido |
|---|---|---|---|
| HU01 Registro | 02 | 422/409 y rol confirmado | Pendiente |
| HU02 Login | 01 | 401, carga, error y reintento | Pendiente |
| HU03 Sesión | 01, 03/07 | Restauración, expiración y red | Pendiente |
| HU04 Logout | 19 | Confirmación, limpieza y retorno sin Atrás | Pendiente |
| HU05 Destinos por rol | 03, 07 | Transición y 403 | Pendiente |
| HU06 Contáctame | ninguna | **Vista nueva**: formulario, carga, éxito, error | Pendiente |
| HU07 Intent contacto | 19 y nueva Contáctame | Canal autorizado o ausencia de app | Pendiente |
| HU08 Buscar entrenador | 12, 13 | Vacío, error y perfil privado minimizado | Pendiente |
| HU09 Solicitar vínculo | 13, 14 | PENDING/409, carga y fallo | Pendiente |
| HU10 Resolver solicitud | 16 | Aceptar/rechazar, 409 y vacío | Pendiente |
| HU11 Cancelar solicitud | 14 | Cancelación confirmada y error | Pendiente |
| HU12 Terminar vínculo | 15, 17 | Confirmación, revocación y error | Pendiente |
| HU13 Mis atletas | 08, 17 | Vacío, carga, 403 y error | Pendiente |
| HU14 Crear/asignar rutina | 10, 17 | Validación, guardado, vínculo vencido | Pendiente |
| HU15 Rutina atleta | 05, 06 | Vacío, carga, acceso revocado | Pendiente |
| HU16 Editar/eliminar | 09, 10 | Confirmación borrar y conflicto | Pendiente |
| HU17 Room offline | 05, 06 | Offline lista/detalle; sin caché; sesión offline expirada; reconexión | Pendiente |
| HU18 Registrar/corregir hábito | 03 | Persistencia remota, 409, error al guardar | Pendiente |
| HU19 Progreso diario | 03 | Día sin registro, confirmado y fallo API | Pendiente |
| HU20 Pasos | 24, 03 | Adaptados a un contador diario, progreso y permiso. Conciliación interna. | Comparación integral pendiente |
| HU21 Háptica | 03 | Confirmación visual tras guardado; vibración se verifica físicamente | Pendiente |
| HU22 Biometría | 22, 23 | JWT expirado, cancelación y alternativa | Pendiente |
| HU23 FCM | pág. 25, 14, 16, 05 | Permiso/canal, sesión expirada y destino protegido | Pendiente |
| HU30 Rutinas propias | 07, 09 | Lista vacía, error, detalle y propiedad | Pendiente |
| HU31 Entrenador activo | 11, 14, 15 | Sin vínculo, pendiente, rechazado, expiración | Pendiente |

**Inventario exacto propuesto:** una vista independiente nueva (Contáctame) y variantes de vistas existentes; 24 vistas actuales, 25 solo si se aprueba y dibuja Contáctame. No se cuentan estados como pantallas adicionales. Las bases 01–24 se mapearon por el inventario; en esta corrección no se inspeccionaron visualmente las 24 imágenes una por una. La etapa 03.R.3 debe cotejar cada frame real con esta matriz y registrar aprobación.

**Instrucción para Stitch/Figma:** crear frame Contáctame con identidad autenticada precargada no editable, asunto, mensaje, botón Enviar y correo ACTION_SENDTO solo tras disponer de dirección autorizada; duplicar 19 para acceso desde Ajustes. Duplicar 05/06 para offline con última sincronización, sin caché y JWT expirado (bloqueo); duplicar 03 para guardado pendiente/confirmado/409; duplicar 24 para pasos observados. En cada variante anotar HU, fuente API/Room, acción, error y reintento, usando Material 3 oscuro, rojo existente, contraste y controles ≥48 dp. No declarar aprobación hasta revisión del frame exportado.

## Inspección visual 03.R.3

Se inspeccionaron visualmente los 13 PNG v5.1 y las 24 vistas PNG originales, además de dos variantes y la lámina de notificaciones. Existen 13 SVG homónimos v5.1 localizados, sin renderizado individual. La dirección visual base fue aceptada con ajustes; la cobertura de HU Must sigue parcial. Las tablas preliminares anteriores expresan necesidades previas a recibir estas imágenes; el resultado observado y sus límites se registran a continuación. Los archivos gráficos permanecen fuera del repositorio.

### Trece referencias actualizadas inspeccionadas

Ruta externa: `FitTrack-references/mockups-v5.1/`. Cada nombre siguiente existe en `png/` y tiene SVG homónimo en `svg/`. «Revisada con ajustes» significa aceptación general de la dirección visual, no aprobación de todos los estados.

| ID · nombre real del archivo PNG | Vista y rol | HU / RF / proceso | Estado y ajuste de implementación |
|---|---|---|---|
| 01 · `01. Variantes - Autenticación y Acceso.png` | Login, carga; ambos | HU02–03; RF-02–03; transversal | Revisada con ajustes: conservar marca original, texto blanco en botón, un indicador de carga; faltan 401, red y expiración. |
| 03 · `03. Hoy - Atleta.png` | Hoy; atleta | HU18–19/HU21/HU25; RF-08–09/RF-40/RF-53–55; P03 | Revisada con ajustes: cinco hábitos y 3/5; separar manual/sensor/API. Faltan guardar/error/409/día ausente y confirmar restablecimiento. |
| 05.A · `05.A Mis rutinas sin conexión (con caché).png` | Lista offline; atleta | HU17; RF-49–52; P02 | Revisada con ajustes: cambiar «Sincronizado» por «Guardado localmente», última actualización real; quitar descansos no contratados. |
| 05.B · `05.B Sin conexión y sin caché.png` | Sin copia; atleta | HU17; RF-50/RF-56; P02 | Revisada con ajustes: Reintentar sí; quitar diagnóstico y controles Wi-Fi/modo avión; distinguir lista vacía válida y sesión expirada. |
| 05.C · `05.C Actualizando rutinas.png` | Reconexión; atleta | HU17; RF-51/RF-56; P02 | Revisada con ajustes: identificar tarjetas previas como caché; sin porcentaje ficticio ni éxito antes de respuesta. |
| 05.D · `05.D Acceso revocado.png` | Recurso retirado; atleta | HU12/HU17; RF-27–28/RF-52; P01/P02 | Revisada con ajustes: ocultar contenido revocado; quitar cargas/notas ajenas al contrato; limpiar copia cuando se conoce revocación. |
| 06.A · `06.A Detalle de rutina offline.png` | Detalle solo lectura; atleta | HU15/HU17; RF-10–11/RF-49–52; P02 | Revisada con ajustes: fecha real y sin edición; foto decorativa no implica almacenamiento multimedia; revisar iconos de candado. |
| 07-10 · `07-10. Variantes - Rutinas y Atletas.png` | **Solo** vacío al crear rutina sin atletas; entrenador | HU13–14/HU28/HU32; RF-14/RF-17/RF-30; P01/P02 | Revisada con ajustes: no acredita cuatro vistas. Copiar UUID completo Must; Compartir perfil Could, no acción principal. Sin QR, plantillas ni certificaciones. |
| 11-16 · `11-16. Variantes - Vinculación Atleta-Entrenador.png` | **Solo** búsqueda sin resultados; atleta | HU08/HU31; RF-19–20/RF-26; P01 | Revisada con ajustes: no acredita demás estados; definir normalización de @username, buscar solo username/UUID. |
| 19 · `19. Configuración general (Atleta y Entrenador).png` | Imagen visible **solo de atleta** | HU04/HU06–07/HU22–23/HU26/HU29; RF-04/RF-37/RF-41–42/RF-47–48; transversal | Revisada con ajustes: Contactame aparece; variante entrenador no comprobada; recordatorio/pasos solo atleta, rol inmutable. |
| 20-23 · `20-23. Variantes - Biometría y Notificaciones.png` | **Solo** biometría no disponible; ambos | HU22–23; RF-38–39/RF-41–42; transversal | Revisada con ajustes: no acredita FCM. Separar sensor ausente, temporal y sin configurar; diálogo nativo y contraseña de cuenta como alternativa. |
| 24 · `24. Seguimiento de pasos.png` | Seguimiento activo; atleta | HU18/HU20; RF-43–45/RF-53–55; P03 | Revisada con ajustes: meta 8000 y opción manual; faltan permiso rechazado, sensor ausente, detenido y guardado pendiente/confirmado. |
| 25 · `25. Contáctame.png` | **Vista independiente nueva**; ambos | HU06–07; RF-47–48; transversal | Revisada con ajustes: identidad solo lectura y límites 120/2000; quitar versión de app y promesa 24–48 h; faltan validación, carga/201/error y medio autorizado. |

**Conteo de vistas:** 24 originales preservadas + Contáctame = **25 únicas**. Los otros 12 PNG nuevos son variantes o láminas compuestas, no pantallas adicionales. Los SVG solo se localizaron; la inspección visual y las observaciones proceden de PNG. Los mockups son referencias: API/RF prevalecen ante contenido ilustrativo añadido por Stitch.

### Cobertura de las 26 HU Must tras inspección

`BASE_REVIEWED` = existe base principal inspeccionada; `PARTIAL` = faltan estados relevantes; `REUSABLE_COMPONENT` = un componente existente puede comunicar el resultado sin nuevo frame; `MISSING` = falta referencia suficiente; `NOT_VERIFIED` = no se pudo inspeccionar. Ninguno de estos estados implica funcionalidad implementada.

| HU | Base original / v5.1 | Estado visual | Brecha o componente aplicable |
|---|---|---|---|
| HU01 | 02 | PARTIAL | Registro: respuesta 409/422 y carga mediante error/formulario reutilizable. |
| HU02 | 01 / 01 | PARTIAL | Carga vista; 401 y red mediante error reutilizable. |
| HU03 | 01, 03, 07 / 01 | MISSING | Sesión expirada **sin conexión** y retorno seguro. |
| HU04 | 19 / 19 | PARTIAL | Diálogo de logout y limpieza de back stack. |
| HU05 | 03, 07 | BASE_REVIEWED | Destinos por rol; 403 mediante error protegido reutilizable. |
| HU06 | 19 / 19, 25 | PARTIAL | Formulario visto; carga, 201 y error con reintento. |
| HU07 | 25 | PARTIAL | Estado sin app visto; falta dirección autorizada e Intent real. |
| HU08 | 12, 13 / 11-16 | PARTIAL | Búsqueda vacía vista; normalización @username y error. |
| HU09 | 13, 14 | PARTIAL | Envío y pendiente; 409 y red mediante mensaje reutilizable. |
| HU10 | 16 | PARTIAL | Aceptar/rechazar; faltan confirmación y conflicto. |
| HU11 | 14 | PARTIAL | Cancelar visible; falta confirmación/resultados. |
| HU12 | 15, 17 / 05.D | PARTIAL | Fin visible; falta confirmación y revocación del vínculo. |
| HU13 | 08 / 07-10 | PARTIAL | Lista original; nueva imagen solo vacío de creación, no vacío de Mis atletas. |
| HU14 | 10 / 07-10 | PARTIAL | Formulario original; falta vínculo vencido y resultado guardado. |
| HU15 | 05, 06 / 06.A | BASE_REVIEWED | Lista/detalle; vacío y error con componentes existentes, autorización se prueba aparte. |
| HU16 | 07, 09, 10 | PARTIAL | Editar/borrar; falta confirmación de eliminación. |
| HU17 | 05, 06 / 05.A–D, 06.A | PARTIAL | Variantes offline vistas; **falta expiración JWT offline** y etiquetas corregidas. |
| HU18 | 03 / 03, 24 | MISSING | El restablecimiento manual está excluido. Aplican los estados de guardado, error y conflicto. |
| HU19 | 03 / 03 | PARTIAL | Progreso base; falta día sin registro y error API. |
| HU20 | 24 / 24 | PARTIAL | Activo visto; faltan permiso rechazado, sensor ausente y detenido. |
| HU21 | 03 / 03 | REUSABLE_COMPONENT | Éxito confirmado reutilizable; vibración se demuestra en dispositivo físico. |
| HU22 | 22, 23 / 20-23 | PARTIAL | No disponible visto; faltan no configurado, temporal, cancelar y éxito. |
| HU23 | 20 y lámina pág. 25 / 20-23 | PARTIAL | Cuatro eventos en lámina original; nueva imagen no muestra FCM; falta permiso y destino protegido. |
| HU30 | 07, 09 | BASE_REVIEWED | Lista/detalle propios; vacío/error reutilizables. |
| HU31 | 11, 14, 15 / 11-16 | PARTIAL | Bases de vínculo; nueva imagen solo búsqueda vacía; error/expiración pendientes. |
| HU32 | 18 / 07-10 | PARTIAL | Identidad y Copiar visibles; comprobar UUID completo al copiar; Compartir es HU28 Could. |

**Wireframes obligatorios aún insuficientes:** expiración offline (HU03/HU17); fallo/409 de hábitos (HU18); configuración de entrenador (HU04/HU06/HU22/HU23); permiso/sensor de pasos (HU20); separación de estados biométricos (HU22); contacto carga/éxito/error (HU06); solicitud y fin con confirmación (HU10–HU12); permiso FCM y destino protegido (HU23). No hace falta un frame por código HTTP: error, reintento, confirmación y carga pueden reutilizar componentes del sistema de diseño si el wireframe muestra el comportamiento relevante. La cobertura visual **permanece parcial**; la dirección de diseño base está revisada y las 13 referencias están registradas.

## Complemento visual 03.R.3.1

Se inspeccionaron únicamente los cuatro PNG nuevos. Inventario recursivo: **17 PNG y 17 SVG**, con nombres base correspondientes, sin versiones duplicadas u obsoletas identificadas en la carpeta. Los SVG se localizaron, sin renderizado individual. Se mantienen **25 vistas únicas**: estas cuatro referencias son variantes.

| Referencia y nombre real PNG (SVG homónimo) | Rol / proceso / trazabilidad | Resultado |
|---|---|---|
| 03.E · `03.E Hábitos - Error de guardado.png` | Atleta / P03 / HU18, RF-08/RF-53/RF-55/RF-56 | Aceptada: cinco hábitos, meta 3/5, 2/5 confirmados y cambio fallido separado; Reintentar/Descartar. No incrementar progreso ni encolar escrituras offline automáticamente. |
| 03.F · `03.F Hábitos - Conflicto de actualización.png` | Atleta / P03 / HU18, RF-55/RF-56 | Aceptada: cinco hábitos, Progreso desactualizado, Recargar progreso y bloqueo temporal. Representa 409; etiquetar cifras como última información conocida y nunca sobrescribir concurrentemente. |
| 03.G · `03.G Hábitos - Restablecer registro diario.png` | Atleta / P03 / HU18, RF-55 | **Obsoleto y excluido en V01.** El cambio de día es automático según America/Merida y conserva historial y rachas. |
| 19.B · `19.B Configuración - Entrenador.png` | Entrenador / transversal / HU04/HU06/HU22/HU23, RF-04/RF-37/RF-41/RF-47 | Aceptada con ajustes: cambiar Detalle De Rutina por Configuración, Rol asignado verificado por Rol de la cuenta y retirar versión. No muestra recordatorio ni pasos. No se solicita rediseño. |

03.E y 03.F corresponden a las versiones corregidas observadas: mantienen los cinco hábitos originales y distinguen error/409 del progreso confirmado. No se encontraron alternativas obsoletas con esos IDs en el inventario actual.

### Actualización de cobertura (prevalece sobre brechas anteriores)

Las 26 HU Must siguen mapeadas. HU18 pasa de MISSING a **PARTIAL**: ya existen referencias de error y conflicto de guardado; faltan guardado en progreso y resultado del día sin registro. La configuración de entrenador pasa de no comprobada a **BASE_REVIEWED** con ajustes 19.B. Esto mejora HU04/HU06/HU22/HU23 sin demostrar sus operaciones.

| Caso restante | Estado | Evidencia y acción mínima |
|---|---|---|
| Sesión expirada offline · HU03/HU17 | MISSING | Falta referencia que bloquee lectura y ofrezca login/conexión. |
| Permiso de actividad rechazado/sensor ausente · HU20 | PARTIAL | 24 se adapta al seguimiento voluntario por sensor, con Ajustes cuando procede. La alternativa manual está excluida. |
| Contactame carga/éxito/error · HU06 | REUSABLE_COMPONENT | Formulario 25 más carga, error/reintento y confirmación existentes pueden representar estados; texto de éxito debe decir Mensaje registrado correctamente. Falta cotejo visual de composición, sin nueva pantalla independiente. |
| Confirmaciones de solicitudes/fin · HU10–HU12 | REUSABLE_COMPONENT | Reutilizar el diálogo compartido con texto específico en operaciones vigentes. |
| Estados biométricos · HU22 | PARTIAL | 22/23 y 20-23 cubren base/no disponible; diferenciar temporal, sin configurar, cancelación y éxito mediante interfaz nativa. |
| Permiso FCM y destino protegido · HU23 | PARTIAL | Lámina original cubre cuatro eventos; falta referencia de permiso y sesión expirada al abrir destino. |

La cobertura visual global permanece **PARCIAL**. Los componentes reutilizables resuelven forma de presentación, no acreditan ejecución ni sustituyen las pruebas de autorización, persistencia o hardware.

## Aplicación de referencias a 04.1 · 27-11-2026

Se consultaron visualmente solo estos PNG externos: `mockups/png/01. Inicio de sesión.png`, `02. Registro.png`, `03. Hoy - Atleta.png`, `07. Mis rutinas - Entrenador.png`, `19. Configuración general.png`; y `mockups-v5.1/png/01. Variantes - Autenticación y Acceso.png`, `19.B Configuración - Entrenador.png`. No se copiaron al repositorio ni se reabrieron otras referencias.

Composiciones en AuthScreens: Login inicial/carga/error, Registro 409/422, restauración, conexión/reintento, expiración offline y confirmación de logout. Se renderizaron e inspeccionaron previews de todos esos estados salvo LogoutPreview, cuyo renderizador no produjo imagen. El diálogo se verificó mediante prueba instrumentada de navegación en emulador; su inspección visual final queda para 04.2. Los formularios son desplazables y usan componentes existentes; la aceptación en dispositivo pequeño/teclado sigue pendiente.

Los destinos Hoy/Rutinas/Configuración son contenedores iniciales con identidad real: no representan hábitos, rutinas ni preferencias implementados. Se omite biometría y recuperación de contraseña operativas. Ajustes conserva únicamente identidad/rol y logout de esta etapa. Se mantiene la cobertura visual global parcial, las 25 vistas únicas y los 17 pares externos; previews no incrementan ese inventario.

## Brechas v6.0 R1–R2

No se reinspeccionaron los 25 mockups. Se renderizó la nueva GymRegisterPreview basada en componentes existentes: marca FitTrack Gym, campo invitación y ausencia de selector de rol. El contrato prevalece sobre referencias antiguas con selección libre. Errores invitación/cupo reutilizan el componente de error; validación visual completa en dispositivo pendiente.

Referencias futuras necesarias: catálogo activo del gimnasio; Hoy con rutina diaria y cuatro hábitos/meta 3/4; cumplimiento independiente de rutina; historial del entrenador; pasos sin entrada manual y estados sensor/permiso/observación pendiente/confirmado. Son cambios/variantes por diseñar, no nuevas pantallas ya disponibles. Inventario histórico de 25 vistas y 17 pares no acredita estas brechas ni se incrementa por la preview.

## Evidencia R2.1 · 28-11-2026

APK real en emulator-5554: jerarquía de Login presente, capturas negras y navegación de entrada sin respuesta observada. Las imágenes externas 01-login.png y diagnostico-login-negro.png son diagnóstico, no referencias funcionales aprobadas. No se obtuvieron capturas válidas de registro, destinos por rol, error o logout. Cobertura visual parcial preservada; las previews R2 no sustituyen el E2E bloqueado. Causa app/emulador pendiente de diagnóstico, sin cambios especulativos al sistema visual. Ver [matriz E01–E12](../course-coverage.md).

## R2.2 — Validación de autenticación (2026-11-28)

El usuario reportó como satisfactorios los registros de Carlos (atleta) y Luis (entrenador), destinos Hoy/Mis rutinas, login de ambos roles, restauración de sesión vigente, logout con protección del back stack, logout sin conexión y aislamiento entre cuentas. Es evidencia manual reportada por el usuario, no una ejecución automatizada. R2.1.1 verificó HTTP Android 401/201/200 y confirmó el bloqueo de red local de Android 17 mediante revocación/concesión controlada del permiso debug.

Pendientes: errores E2E restantes, regresión instrumentada del manifiesto final, 403 en recursos de negocio, limpieza futura Room/FCM/hardware, biometría, HTTPS AWS, revisión de cuentas anteriores a invitaciones y seguridad/integración final. La cobertura visual global permanece parcial; las previews nuevas no se consideran inspeccionadas.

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
