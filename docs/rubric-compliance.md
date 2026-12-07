# Trazabilidad de la rúbrica · FitTrack Gym

La matriz vincula los criterios del material docente de Unidad 4 con la implementación y las evidencias registradas. La firma y el arranque corresponden a Build 2. Las pruebas de etapas anteriores conservan el alcance descrito en sus informes.

| Criterio docente | Requisito y funcionalidad | Evidencia registrada |
|---|---|---|
| C01 · Ingeniería de requerimientos | Negocio, roles, procesos, historias con aceptación, MoSCoW y wireframes. | [Ingeniería consolidada](ingenieria-de-requerimientos.md) · [Inventario de diseño](design/mockup-inventory.md) |
| C02 · Procesos del MVP | P01, P02 y P03 con API, roles y estados de interfaz. PN04 documenta administración y activación. | Los circuitos A–E de P09.H y las validaciones posteriores documentan vínculo, rutina, hábitos y alta. [Procesos](business-processes.md) · [Circuitos y alcance](p09-final-validation.md#circuitos-con-datos-sintéticos) |
| C03 · Autenticación, roles y Contáctame | Login común, registro desde ADMIN, JWT versionado, sesión, navegación por rol y Contáctame. | E19, E36 y E42–E44. El alta pública anterior devuelve 410. [Contrato](api-contract.md) · [Pruebas de sesión y acceso](p09-final-validation.md) |
| C04 · API REST y backend | FastAPI, PostgreSQL, HTTPS, JWT, autorización y códigos HTTP; documentación OpenAPI. | Health y OpenAPI respondieron HTTP 200 en P10.E.1. [Contrato](api-contract.md) · [AWS](aws-deployment.md) |
| C05 · Arquitectura e inyección | Compose, MVVM, Clean Architecture, Hilt, StateFlow, casos de uso y repositorios por capa. Algunos ViewModels coordinan también conectividad o estado offline. | Código y descripción de capas; verificación histórica de casos de uso y ViewModels. [Arquitectura](architecture.md) · [P09.H](p09-final-validation.md) |
| C06 · Red y persistencia local | Retrofit, Serialization y OkHttp con interceptor. Room conserva rutinas y pendientes. | P09.H incluye un circuito offline. P10.D.4.2 verificó migración 1 → 2, persistencia y aislamiento en un AVD. Las tres clases instrumentadas no ejercieron sincronización real al reconectar. [Offline](p10-offline-progress.md) |
| C07 · Push FCM | Registro y desasociación de instalación, envío desde el backend, permiso, canal y navegación según el evento. | P08.D registra recepción física y desasociación al cerrar sesión. Canal y destino tienen evidencia de implementación; el registro citado no acredita cada pulsación física. El recordatorio WorkManager tiene evidencia separada. [Notificaciones](push-notifications.md) |
| C08 · Hardware | Podómetro, biometría y vibración vinculados a procesos de uso. | Se reportó validación física de pasos, biometría y vibración. [Integración de hardware](hardware-integration.md) · [Cobertura](course-coverage.md) |
| C09 · Pruebas y trabajo en pareja | Casos de uso y ViewModels probados, repositorio con contribuciones de ambas cuentas, README y Version Catalog. | P10 registró 134 unitarias y 9 instrumentadas focalizadas. El historial en GitHub registra autores de ambos integrantes. [README](../README.md) · [Version Catalog](../gradle/libs.versions.toml) · [Plan](development-plan.md#cierre-documental-p10e1) |

## Evidencia histórica

Los resultados de P09.H, los hitos previos, la documentación técnica y los diseños permanecen disponibles en sus documentos y en Git. La matriz anterior permanece en el historial; se puede consultar con `git show e685508:docs/rubric-compliance.md`. [Validación P09.H](p09-final-validation.md) · [Plan e hitos](development-plan.md) · [Cobertura](course-coverage.md)
