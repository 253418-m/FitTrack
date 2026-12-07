# FitTrack Gym · v6.1

[Auditoría final P09](docs/p09-final-validation.md) con resultados de backend y Android, trazabilidad de la rúbrica y comprobaciones para la integración.

## Registro y acceso

En la rama P09.G, ADMIN incorpora atletas y entrenadores desde Android. La cuenta queda pendiente hasta que la persona elige sus credenciales mediante el enlace de activación web. Login es común a los tres roles. Las APK antiguas reciben HTTP 410 si intentan el alta pública. El cambio se prepara en aislamiento y el despliegue operativo requiere un corte coordinado. [Contrato](docs/api-contract.md) · [Plan de corte](docs/development-plan.md)

La calculadora y las notificaciones están integradas. Una copia nueva requiere preparar los tres CSV oficiales locales antes de compilar: véase [growth/README.md](app/src/main/resources/growth/README.md). La redistribución de los datos OMS y del APK que los contiene permanece pendiente de aclaración.


Para compilar Android, los integrantes autorizados deben descargar desde Firebase Console el archivo de configuración del cliente correspondiente a `com.upchiapas.fittrack` y colocarlo en `app/google-services.json`. El archivo permanece local y está excluido de Git. La cuenta de servicio administrativa permanece fuera del repositorio. Véase [notificaciones](docs/push-notifications.md).

## P05.A · Seguimiento de pasos
TYPE_STEP_COUNTER integrado desde Hoy con permiso ACTIVITY_RECOGNITION (API ≥29). El seguimiento automático se activa por cuenta y continúa con un servicio en primer plano al usar otras apps o bloquear la pantalla. El sensor vuelve a establecer su referencia después de cada interrupción. Los nuevos JWT duran 24 horas por defecto. Pasos observados y confirmados se muestran separados: únicamente E34 confirma el hábito al alcanzar 8000. Persistencia privada por cuenta/fecha/generación de reset, sin suma entre dispositivos. E23/E25/E34 comparten coordinación de mutaciones y reconciliación antes de repetir resultados inciertos. Evidencia definitiva en [cobertura](docs/course-coverage.md). Validación física pendiente, aceptación manual pospuesta y V01 pendiente.


P04.A incorpora Room 2.8.5 para copias privadas de rutinas del atleta. Consulta offline de solo lectura durante sesión previamente autenticada y vigente; no permite login nuevo ni cumplimiento offline. La revocación desconocida se detecta al recuperar conexión. Room no implica cifrado automático; base excluida de backups y limpiada al cerrar sesión. Esquema exportado en app/schemas; cambios futuros requieren migración explícita, sin fallback destructivo. Evidencia definitiva en docs/course-coverage.md; V01 y aceptación manual pospuestos.


**R3.0 · 28-11-2026:** alcance objetivo aprobado por el usuario. [Decisiones normativas](docs/decisions.md), [plan único](docs/development-plan.md) y [contrato objetivo](docs/api-contract.md). Contrato operativo todavía v6.0: auth PR4, P01 PR5/50bf766, backend P02.A 98cd0d0 y Android entrenador P02.B 53b39f5. Selección directa/capacidad individual, opiniones Must, cambio atómico, cancelación y niveles predefinidos son objetivos pendientes R3.1–R3.3.

P02.B aprobado funcionalmente mediante 12 comprobaciones manuales reportadas por el usuario; fidelidad visual integral pendiente. P02.C, P03, Room, FCM, hardware, Contactame y HTTPS AWS siguen pendientes. En esa etapa aún no se había configurado el endpoint público.

## Archivo histórico

Estados y reglas anteriores incompatibles se conservan como evidencia histórica y quedan sustituidos por este resumen y documentos enlazados.

**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](docs/decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

Aplicación Android nativa en español y API REST propia para hábitos saludables, calculadora corporal y rutinas entre entrenadores y atletas. La etapa 01 está completada y publicada. La etapa 02 de diseño se completó e integró en `develop` mediante el PR #1 (merge commit `581bc52523dace75d55b7cedee4c13c05064ef16`). La etapa 03 implementó y validó localmente el backend de registro, login y usuario actual sobre PostgreSQL 18.6; la migración `users` y las pruebas de integración pasaron. La etapa quedó versionada e integrada en `develop` mediante PR #2, merge `12df7874276bece8e682a5540806238f2145fff1`. La autenticación Android se implementa localmente en 04.1, pendiente de validación real 04.2.

## Organización y alcance

- `app/`: Android Kotlin, Compose, Material 3 y base de Hilt/KSP. Un módulo Gradle.
- `backend/`: FastAPI con autenticación, usuario, PostgreSQL y Alembic validados localmente.
- `docs/`: requisitos y arquitectura objetivo. Sus endpoints, entidades y vistas son propuestas hasta que se implementen y prueben.

Ambos roles, `ATHLETE` y `TRAINER`, compartirán la aplicación, la API y PostgreSQL. Android solo accederá a los datos remotos por HTTPS a través de la API. La calculadora funcionará en memoria. La propuesta v5.1 traslada el seguimiento de hábitos a la API/PostgreSQL y exige Room para rutinas offline; DataStore conserva preferencias y datos auxiliares. Este alcance fue aprobado por D01–D03. RDS y servicios distribuidos siguen fuera del alcance.

## Entorno Android

Windows con Android Studio, JDK compatible con AGP 9.5.2 y SDK 37. Se reutiliza Gradle Wrapper 9.6.0. Abrir la raíz en Android Studio y sincronizar Gradle. Debug usa el emulador local por defecto y admite dos destinos adicionales mediante una lista cerrada. Release usa siempre `https://fittrack-gym.duckdns.org/`, sin propiedad adicional.

```powershell
# Debug local en emulador
.\gradlew.bat :app:assembleDebug
# Debug local mediante ADB reverse
.\gradlew.bat :app:assembleDebug "-Pfittrack.debugApiBaseUrl=http://127.0.0.1:8000/"
# Debug para probar AWS
.\gradlew.bat :app:assembleDebug "-Pfittrack.debugApiBaseUrl=https://fittrack-gym.duckdns.org/"
# Release para verificar el empaquetado
.\gradlew.bat :app:assembleRelease
```

El APK debug usa la firma de pruebas. El APK release generado sin configuración de firma queda sin firmar. La entrega requiere la firma definitiva autorizada. [Firma y distribución del APK release](docs/android-release-signing.md).

PowerShell, emulador:

```powershell
.\\gradlew.bat :app:assembleDebug --console=plain
$adb = "$env:LOCALAPPDATA\\Android\\Sdk\\platform-tools\\adb.exe"
& $adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
```

PowerShell, teléfono USB (sustituye el serial por el de `adb devices`):

```powershell
$adb = "$env:LOCALAPPDATA\\Android\\Sdk\\platform-tools\\adb.exe"
& $adb -s DEVICE_SERIAL reverse tcp:8000 tcp:8000
.\\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest '-Pfittrack.debugApiBaseUrl=http://127.0.0.1:8000/' --console=plain
& $adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
& $adb -s DEVICE_SERIAL install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

Para comprobar health/OpenAPI desde el dispositivo, ejecutar `debugHealthAndOpenApiUseConfiguredDeviceTcp` en el APK de pruebas. En API 37+ el permiso debug `ACCESS_LOCAL_NETWORK` puede requerir autorización según la configuración del dispositivo.

Para validar en PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
.\gradlew.bat :app:testDebugUnitTest --console=plain
.\gradlew.bat :app:lintDebug --console=plain
```

MainActivity aloja FitTrackApp, que muestra únicamente la identidad temporal de FitTrack. El tema oscuro y los componentes base de la etapa 02.2 aprobaron compilación, lint, pruebas unitarias e instrumentadas y arranque en la revisión 02.2 previa; tras los ajustes 02.3 aprobaron compilación, 3 pruebas unitarias, lint y 11 pruebas instrumentadas; el arranque actual se verificó en Pixel 10 Pro XL AVD; la navegación funcional y las pantallas por rol corresponden a etapas posteriores.

## Entorno backend

Consultar [backend/README.md](backend/README.md) para configurar bases y roles locales exclusivos, variables protegidas, entorno virtual, Alembic, FastAPI y Pytest. `GET /health` solo indica disponibilidad del proceso. El componente backend de RF-01 y RF-02 se validó contra PostgreSQL local; la autenticación y sesión Android corresponden a la etapa 04.

## Despliegue AWS

La API pública de FitTrack usa `https://fittrack-gym.duckdns.org/`. La prueba de Android en dispositivo y la recepción FCM se validan por separado. [Configuración de despliegue](docs/aws-deployment.md).

## Documentación

- [Requisitos](docs/requirements.md)
- [Arquitectura](docs/architecture.md)
- [Modelo de datos](docs/data-model.md)
- [Contrato API](docs/api-contract.md)
- [Inventario de mockups](docs/design/mockup-inventory.md)
- [Sistema de diseño](docs/design/design-system.md)
- [Plan de desarrollo](docs/development-plan.md)
- [Cobertura académica](docs/course-coverage.md)
- [Decisiones y pendientes](docs/decisions.md)
- [Integración de hardware planificada](docs/hardware-integration.md)
- [Notificaciones planificadas](docs/notifications.md)
- [Despliegue AWS previsto](docs/aws-deployment.md)

El PDF aprobado, las exportaciones SVG/PNG y el material docente están en el directorio local hermano `FitTrack-references` y permanecen fuera del repositorio. Su inspección efectiva se registra en la documentación de diseño.

## Contexto histórico v5.0 (sustituido por la propuesta v5.1)

Se planificaban 46 requisitos funcionales, 24 referencias de diseño y 22 etapas principales distribuidas entre 253418-m y 253699-bot. Son obligatorios el contador de pasos por SensorManager, biometría opcional por AndroidX Biometric, vibración háptica, push FCM con FastAPI/PostgreSQL como autoridad, y recordatorios locales WorkManager. Las funciones de hardware y notificaciones aún no están implementadas. Ver [requisitos](docs/requirements.md), [arquitectura](docs/architecture.md) y [plan](docs/development-plan.md).

## Propuesta de alcance v5.1 (27 de noviembre de 2026)

Las etapas 01, 02 y 03 están integradas en `develop`; la etapa 03 cerró con el [PR #2](https://github.com/253418-m/FitTrack/pull/2) y merge `12df7874276bece8e682a5540806238f2145fff1`. Esta rama documenta una **alcance aprobado por el usuario** de 56 RF y 32 HU, no una implementación adicional. La etapa 04 no ha comenzado.

La rúbrica de Unidad 4 exige tres procesos de negocio completos, Contactame, Room con acceso sin conexión, FCM, tres tipos de hardware y pruebas Android de casos de uso y ViewModels. [Procesos](docs/business-processes.md), [historias](docs/user-stories.md), [trazabilidad](docs/rubric-compliance.md) y [plan](docs/development-plan.md) son las fuentes rectoras. P03 de hábitos remotos, los campos de Contactame y la política de acceso offline están aprobados por D01–D05. La API HTTPS pública aún no existe.

## FitTrack Gym v6.0 · R1–R2

Gimnasio ficticio único, dos roles móviles (ATHLETE/TRAINER), administración mediante CLI privada. Cupos iniciales configurables: 100 atletas y 10 entrenadores activos; cada invitación vigente reserva una plaza por 48 horas configurables. El servidor asigna el rol; no existe ADMIN móvil ni registro libre. La CLI emite códigos de 12 caracteres en formato `XXXX-XXXX-XXXX`. Las invitaciones vigentes anteriores conservan su valor exacto. Consulta los [comandos de emisión y límites de registro](backend/README.md).

P01 selección de entrenador activo del catálogo y vinculación formal (máximo uno por atleta); P02 rutinas diarias (máximo una por atleta/fecha); P03 cumplimiento de rutina independiente y cuatro hábitos personales (agua, pasos, sueño, estiramiento), meta 3 de 4. Hoy agrupará rutina y hábitos. Pasos exclusivamente observados por hardware; sin marcado ni entrada manual. Opiniones/puntuaciones son Should posteriores al núcleo.

R1–R2 conserva Android 04.1, adapta registro y backend mediante invitaciones. La migración de desarrollo requiere autorización posterior: **no iniciar registro real v6.0 contra fittrack_dev antes de migrarla**. Ver [contrato](docs/api-contract.md), [CLI](backend/README.md) y [decisiones](docs/decisions.md). No se implementaron todavía los nuevos procesos.

## R2.2 — Validación de autenticación (2026-11-28)

El usuario reportó como satisfactorios los registros de Carlos (atleta) y Luis (entrenador), destinos Hoy/Mis rutinas, login de ambos roles, restauración de sesión vigente, logout con protección del back stack, logout sin conexión y aislamiento entre cuentas. Es evidencia manual reportada por el usuario, no una ejecución automatizada. R2.1.1 verificó HTTP Android 401/201/200 y confirmó el bloqueo de red local de Android 17 mediante revocación/concesión controlada del permiso debug.

Pendientes: errores E2E restantes, regresión instrumentada del manifiesto final, 403 en recursos de negocio, limpieza futura Room/FCM/hardware, biometría, HTTPS AWS, revisión de cuentas anteriores a invitaciones y seguridad/integración final. La cobertura visual global permanece parcial; las previews nuevas no se consideran inspeccionadas.

### API local en Android 17 (debug)

La API debug utiliza `http://10.0.2.2:8000/`. Una instalación nueva puede requerir conceder nuevamente el permiso de red local, declarado exclusivamente en debug:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" -s emulator-5554 shell pm grant com.upchiapas.fittrack android.permission.ACCESS_LOCAL_NETWORK
```

Sustituye `emulator-5554` por el identificador real de `adb devices`. Release conserva HTTPS obligatorio.

## P06.A · Backend de Contáctame

`POST /api/v1/contact` guarda mensajes de atletas y entrenadores autenticados y devuelve un recibo tras persistirlos. La pantalla está disponible para ambos roles y ofrece un Intent de correo independiente. SMTP fue descartado por ajuste al requerimiento docente. Consulta el [contrato de E19](docs/api-contract.md).

## P05.C.2 · Persistencia de sesión activa

Atletas y entrenadores pueden activar **Acceso biométrico** en Configuración. Cerrar FitTrack o retirarla de Recientes conserva la sesión activa vigente. Al volver a abrirla, FitTrack valida la sesión y abre el destino del usuario. **Cerrar sesión** regresa al login y ofrece **Acceder con biometría** si queda una sesión recordada vigente. **Olvidar cuenta en este dispositivo** elimina el acceso guardado. La biometría conserva la fecha de expiración original.

P05.C, P05.C.1 y P05.C.2 están implementadas. El usuario confirmó que la última versión funciona correctamente en su celular. Las pruebas instrumentadas y E2E siguen pendientes de ejecución.
