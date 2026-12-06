# Backend local de FitTrack

## P10.B.1 · Progreso de ejercicios

En el clúster aislado autorizado, aplicar `alembic upgrade head` antes de iniciar la API. La verificación de arranque exige `p10b1_exercises`, posterior a `p09b01_admin`. Con ambos APK y ADB reverse en el emulador de pruebas, `FITTRACK_ANDROID_QA=1` habilita `tests/test_p02d_android_e2e.py`, que comprueba el progreso de Hoy y los efectos persistidos. [Contrato](../docs/api-contract.md)

## Validación P09.H

Ejecutar `pytest -q -ra` con PostgreSQL aislado y las variables de conexión de pruebas. Para repetir los recorridos UI, reservar HTTP 8000, abrir ADB reverse solo para el emulador y habilitar `FITTRACK_ANDROID_QA`, `FITTRACK_ANDROID_HABITS_QA`, `FITTRACK_ANDROID_OFFLINE_QA` y `FITTRACK_ANDROID_STEPS_QA` con valor `1`. `FITTRACK_P09G_ADB` habilita activación y ADMIN con los APK de prueba. Los circuitos administran sus propios servidores secuencialmente. El ensayo de restauración requiere `FITTRACK_P09_RESTORE_URL` hacia la base aislada de restauración y `FITTRACK_P09_PG_BIN` hacia las utilidades PostgreSQL. La prueba de downgrade se omite en una base poblada. [Resultados y límites](../docs/p09-final-validation.md)

## P09.G · Alta pública retirada

`POST /api/v1/auth/register` conserva una respuesta fija HTTP 410 `FEATURE_RETIRED` para APK antiguas, sin interpretar el cuerpo ni abrir una sesión de base de datos. La CLI `invite` falla con el mismo código y sin conexión. `list` conserva la consulta histórica y `regularize-membership` sigue disponible como operación privada y auditada. El alta nueva comienza en E36 y termina con E42–E44.

Para el circuito local, instalar ambos APK debug con `fittrack.debugApiBaseUrl=http://127.0.0.1:8000/`, verificar el clúster PostgreSQL aislado y habilitar temporalmente `adb reverse tcp:8000 tcp:8000` en el emulador. Con `FITTRACK_P09G_ADB` y el serial de prueba, ejecutar `pytest tests/test_p09g_android.py`. La fixture administra el backend HTTP local, SMTP sintético y mensajes en memoria. Retirar el puente y detener el clúster al finalizar. [Procedimiento futuro de corte](../docs/development-plan.md)

## P09.D · Ensayo local de activación

El backend de la rama P09 requiere el PostgreSQL aislado autorizado de 127.0.0.1:55419, rol fittrack_p09_runner, clúster fittrack_p09c_isolated y revisión p09b01_admin. Usar SCRAM, APP_ENV=test, P09_ISOLATED=true y FCM_ENABLED=false. Los valores de conexión y JWT deben suministrarse temporalmente en el proceso de pruebas. El worktree anterior conserva su propio entorno.

Para ensayar: aprovisionar un ADMIN sintético con `python -m app.gym_admin provision-admin`, iniciar Uvicorn con `python -m uvicorn app.main:app --host 127.0.0.1 --port 8119 --no-proxy-headers`, entrar con Login, registrar mediante E36 y usar un buzón SMTP local sintético. Configurar como origen de pruebas `http://127.0.0.1:8119` con ACTIVATION_ALLOW_HTTP_LOOPBACK=true. E42 presenta la página, E43 activa y E44 confirma. La persona inicia sesión manualmente después.

| Variable | Requisito o valor predeterminado |
|---|---|
| ACTIVATION_PUBLIC_ORIGIN | Origen explícito sin ruta ni consulta. HTTPS para uso público. HTTP en 127.0.0.1 o ::1 solo en modo test aislado con ACTIVATION_ALLOW_HTTP_LOOPBACK=true. |
| ACTIVATION_MAIL_ENABLED | false. Habilitar solo para un servidor SMTP autorizado. |
| ACTIVATION_MAIL_FROM, ACTIVATION_SMTP_HOST | Remitente y host obligatorios al habilitar el correo. |
| ACTIVATION_SMTP_PORT, ACTIVATION_SMTP_TIMEOUT_SECONDS | 587 y 5 segundos. El timeout es por operación de socket. |
| ACTIVATION_SMTP_USERNAME, ACTIVATION_SMTP_PASSWORD | Par opcional según el relay. Inyectar credenciales temporalmente o mediante almacenamiento autorizado. |
| ACTIVATION_SMTP_TLS | starttls por defecto. Usar implicit para un servidor que establece TLS desde la conexión. |
| ACTIVATION_SMTP_PLAINTEXT_LOOPBACK | false. Solo para un SMTP sintético en loopback y sin credenciales. |
| ACTIVATION_RESEND_SECONDS | 60. Intervalo mínimo por cuenta, respetado por E39. |

Para ejecutar `python -m pytest tests/test_p09d_postgres.py` desde backend, especificar FITTRACK_P09_DATABASE_URL hacia fittrack_p09_test en el clúster indicado. FITTRACK_P09_BROWSER puede apuntar a un ejecutable Chromium instalado para comprobar el layout responsive. Las pruebas levantan servidores efímeros HTTP/SMTP en loopback y una CA sintética para la prueba TLS. No usar destinatarios de producción. El SMTP local acredita aceptación, no entrega externa. HTTPS público y el proveedor se habilitarán únicamente en la operación autorizada.

## Operación R3.1.1 · 28-11-2026

Head Alembic d603direct02. trainer-capacity UUID --set N imprime resultado solo después del commit; un fallo SQL/commit devuelve salida de error sin anunciar éxito. getpass.getuser() identifica la cuenta reportada por el entorno del operador privado: no es autenticación independiente ni identidad infalsificable. El acceso privado al servidor sigue siendo el control de acceso. Comandos CLI de R3.1 y contratos se conservan.

## CLI v6.1 · R3.1

Desde backend con entorno privado configurado:
- python -m app.gym_admin trainer-capacities
- python -m app.gym_admin trainer-capacity <trainer_uuid>
- python -m app.gym_admin trainer-capacity <trainer_uuid> --set 10
- python -m app.gym_admin end-relationship <relationship_uuid> --reason "Motivo administrativo"

Operador de finalización deriva de la cuenta real del sistema operativo; auditoría persistente. CLI exige acceso privado al servidor; sin ADMIN móvil/API administrativa. Capacidad individual no puede bajar de ocupación. Los comandos globales capacity/invite/list/revoke/deactivate permanecen. Las rutas E03–E08 ahora responden 410 tras autorización: APK v6.0 requiere R3.3 para compatibilidad. Ver [contrato operativo](../docs/api-contract.md).


**Estado vigente R1–R2 · FitTrack Gym v6.0 (27-11-2026):** alcance aprobado por el usuario y aclaraciones docentes aportadas por él. Sustituye expresamente las reglas incompatibles v5.1 de registro libre/selección de rol, cinco hábitos/meta 3 de 5 y cumplimiento manual de pasos. Las secciones previas incompatibles se conservan como evidencia histórica, sin vigencia normativa. No se atribuye una inspección nueva de material docente. Implementación actual: autenticación e invitaciones; procesos de negocio, Room, FCM, hardware, Contactame y HTTPS siguen pendientes.

**Estado vigente 03.R.4 (27-11-2026):** alcance v5.1 aprobado expresamente por el usuario mediante D01–D11, registradas en [decisiones](../docs/decisions.md). Las menciones anteriores a aprobación pendiente de esas decisiones son históricas y quedan sustituidas por este registro. Funcionalidades futuras: PLANNED; aprobación de alcance no acredita implementación, pruebas ni aprobación docente. Cobertura visual global parcial; verificaciones externas pendientes.

**Estado de etapa 03:** backend implementado, validado localmente e integrado en `develop` mediante PR #2. `GET /health` sigue comprobando solo el proceso. Las rutas de autenticación y la migración se validaron sobre PostgreSQL 18.6.

## Requisitos e instalación

Python 3.11 o posterior; en esta revisión se utilizó 3.13.14. El servidor PostgreSQL 18.6 se verificó mediante conexión SQL (no solo por el cliente psql). Usar exclusivamente `backend/.venv`.

Desde `backend/` en PowerShell:

```powershell
py -3.13 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.lock
.\.venv\Scripts\python.exe -m pip install -e ".[test]" --no-deps
.\.venv\Scripts\python.exe -m pip check
```

El lock registra la resolución observada en Windows/Python 3.13.14. `pyproject.toml` fija las dependencias directas. FastAPI y Uvicorn conservan sus versiones existentes. Las pruebas usan `httpx2`, recomendado por Starlette para `TestClient`.

## PostgreSQL local seguro

Crear dos bases **exclusivas**: `fittrack_dev` y `fittrack_test`. Crear roles separados, sin SUPERUSER, CREATEDB ni CREATEROLE, con permisos solo en su base. La administración debe realizarse con una cuenta local autorizada; no reutilizar credenciales de otros proyectos. No crear ni borrar bases existentes sin verificar su pertenencia. No abrir el puerto 5432 al público.

Ejemplo orientativo para un administrador PostgreSQL, **solo si los nombres no existen y las bases son nuevas** (sustituir secretos mediante un mecanismo local seguro, nunca en Git ni en el chat):

```sql
CREATE ROLE fittrack_dev_user LOGIN PASSWORD '<secreto-local-generado>';
CREATE ROLE fittrack_test_user LOGIN PASSWORD '<otro-secreto-local-generado>';
CREATE DATABASE fittrack_dev OWNER fittrack_dev_user;
CREATE DATABASE fittrack_test OWNER fittrack_test_user;
```

En esta validación `fittrack_dev_user` y `fittrack_test_user` fueron propietarios de sus bases respectivas, sin SUPERUSER, CREATEDB, CREATEROLE, REPLICATION ni BYPASSRLS. Cada rol pudo crear en su esquema y no tuvo CONNECT sobre la otra base. Las pruebas verifican motor PostgreSQL, host local, base `fittrack_test`, propietario y rol no superusuario antes de migrar o limpiar datos propios. El servidor escuchaba en `*` (0.0.0.0 y ::); no se pudo consultar el firewall sin privilegios de administrador ni `pg_hba_file_rules` con estos roles. No se comprobó exposición externa y no se modificó la configuración global.

Copiar `.env.example` a `.env` en `backend/` y configurar localmente `DATABASE_URL`, `TEST_DATABASE_URL` y `JWT_SECRET_KEY` con al menos 32 bytes aleatorios. `.env` está ignorado por Git. `APP_ENV` puede ser `development`; `JWT_ACCESS_TOKEN_EXPIRE_MINUTES` inicia en 30. No imprimir la configuración efectiva ni secretos. El esquema esperado es `postgresql+psycopg://...`. La aplicación falla de forma segura si falta configuración para autenticación; `/health` permanece disponible.

## Migraciones

Desde `backend/`, una vez verificada la base de desarrollo:

```powershell
.\.venv\Scripts\python.exe -m alembic heads
.\.venv\Scripts\python.exe -m alembic current
.\.venv\Scripts\python.exe -m alembic history
.\.venv\Scripts\python.exe -m alembic upgrade head
.\.venv\Scripts\python.exe -m alembic check
```

La revisión inicial `bd7cce2c8602` creó exclusivamente `users` en `fittrack_dev` y `fittrack_test`; `alembic current` quedó en head y `alembic check` no detectó operaciones nuevas. El primer roundtrip upgrade/downgrade/upgrade se ejecutó solo en `fittrack_test` inicialmente vacía. No se ejecutan migraciones al importar la aplicación; nunca hacer downgrade en desarrollo con usuarios.

## API y comprobación

```powershell
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-proxy-headers
```

Rutas de referencia de la etapa anterior. Consultar arriba el estado de alta y Login en P09.G. Documentación automática: `/docs` y `/openapi.json`. Ver [contrato REST](../docs/api-contract.md).

```powershell
.\.venv\Scripts\python.exe -m pytest -q
.\.venv\Scripts\python.exe -m pip check
.\.venv\Scripts\python.exe -m compileall app
```

La primera ejecución sobre `fittrack_test` vacía aprobó 48 pruebas, incluido upgrade/downgrade/upgrade; la repetición aprobó 47 y omitió deliberadamente el segundo downgrade porque la base ya tenía tablas. Si falta `TEST_DATABASE_URL`, las pruebas de integración se omiten y un resultado verde **no valida PostgreSQL**. No usar SQLite. Se conservan las dos pruebas de `/health`.

## Seguridad

Contraseñas Argon2id (19 MiB, 2 iteraciones, paralelismo 1), JWT HS256 con `sub` UUID, `iat`, `exp`, `iss` y `aud`. Registro y login limitan la contraseña a 128 caracteres sin truncarla ni normalizarla; SQLAlchemy oculta parámetros en sus errores. `PublicUser` incluye email solo para usuario autenticado: los futuros perfiles públicos necesitan otro esquema sin email. La clave se obtiene del entorno, nunca del repositorio. Los JWT duran 30 minutos por defecto; no hay refresh ni revocación inmediata. El cliente debe volver a autenticarse al expirar. La API no expone hashes, tokens en URL ni trazas. Se necesita protección frente a intentos repetidos de login antes del despliegue. Las pruebas HTTP reales validaron 201, 200, 409, 422 y 401; dos usuarios ficticios `example.com` permanecen en `fittrack_dev` como datos de demostración. No se borraron usuarios existentes.

La evidencia técnica redactada se guardó localmente en el directorio hermano `FitTrack-references/evidence/stage-03/validation.txt`, fuera del repositorio. El despliegue en EC2 corresponde a la etapa 21. No hay recursos AWS/Firebase creados.

## Estado de integración y alcance documental v5.1

La etapa 03 quedó integrada en `develop` mediante [PR #2](https://github.com/253418-m/FitTrack/pull/2), merge `12df7874276bece8e682a5540806238f2145fff1`. El backend implementado conserva solo `GET /health`, `POST /api/v1/auth/register`, `POST /api/v1/auth/login` y `GET /api/v1/users/me`. Las rutas de [contrato futuro](../docs/api-contract.md) están etiquetadas como planificadas o propuestas y no aparecen aún en Swagger. Room será una copia local Android de rutinas, con PostgreSQL como fuente de verdad; no requiere cambios en el backend de autenticación ya validado. Esta actualización documental no ejecutó pruebas nuevas ni despliegue.

## FitTrack Gym v6.0 · invitaciones y operador (histórico)

Migración nueva a600invites01 sobre bd7cce2c8602. Aplicada solo en fittrack_test; fittrack_dev permanece sin migrar y requiere autorización posterior antes de usar registro v6.0. Mantener copia de seguridad y revisar despliegue antes de migrar desarrollo. No ejecutar downgrade destructivo sobre datos existentes.

Comandos de consulta y mantenimiento de esa etapa. La documentación vigente de P09.G figura arriba.
```powershell
.\.venv\Scripts\python.exe -m app.gym_admin capacity --role ATHLETE
.\.venv\Scripts\python.exe -m app.gym_admin capacity --role TRAINER
.\.venv\Scripts\python.exe -m app.gym_admin list
.\.venv\Scripts\python.exe -m app.gym_admin legacy-users
.\.venv\Scripts\python.exe -m app.gym_admin revoke <UUID>
.\.venv\Scripts\python.exe -m app.gym_admin deactivate <UUID>
```
Las invitaciones nuevas se muestran como `XXXX-XXXX-XXXX`: 12 símbolos de un alfabeto de 32 caracteres sin I, O, 0 ni 1. La generación criptográfica aporta 60 bits. Se guarda únicamente el hash SHA-256 del código canónico. Se aceptan minúsculas, el código sin guiones y espacios exteriores para el formato nuevo. Los códigos anteriores requieren coincidencia exacta y conservan estado y vigencia.

El POST de registro admite 12 intentos en una ventana móvil de 60 segundos por conexión de origen y 240 totales por proceso. Las solicitudes con cabeceras de reenvío también comparten un límite conjunto de 12; cambiar esas cabeceras no crea cupos. Al agotar el límite responde HTTP 429 y `Retry-After`. Ejecutar Uvicorn con `--no-proxy-headers` para usar la dirección de la conexión. Detrás de un proxy, los clientes pueden compartir cupo. Los contadores se reinician al reiniciar el proceso y no comparten estado entre workers o instancias. En un despliegue distribuido, aplicar el límite compartido en el proxy de entrada.

Los UUID son marcadores; no ejecutar literalmente. invite muestra el código real una sola vez al operador después del commit: no capturarlo en logs compartidos. list muestra identificadores/rol/fechas de estado, nunca códigos ni hashes. Proteger acceso al servidor, entorno y salida del terminal. No hay contraseña o token nuevo versionado. Variables privadas opcionales: GYM_ATHLETE_LIMIT=100, GYM_TRAINER_LIMIT=10, INVITATION_EXPIRE_HOURS=48. La herramienta usa DATABASE_URL: no usarla en desarrollo hasta autorizar/aplicar migración. legacy-users identifica cuentas sin invitación consumida para revisión manual; no las modifica.

Consulta de solo lectura confirmó desarrollo en bd7cce2c8602 con dos cuentas previas (1 ATHLETE y 1 TRAINER). No se desactivaron ni migraron. La nueva columna tendrá DEFAULT true para preservar acceso; esas cuentas cuentan contra capacidad. Desactivar no borra datos ni revoca criptográficamente JWT, pero /me y dependencias vuelven a consultar is_active y bloquean sus recursos privados. Futuras relaciones/rutinas deben filtrar inactivos y definir retiro de acceso/retención antes de implementar.

## Estado vigente R2.1 · 28-11-2026

Se autorizó y aplicó a600invites01 en fittrack_dev tras respaldo pg_dump verificado y restringido, sin alterar los dos usuarios previos. Las menciones R1–R2 a migración de desarrollo pendiente son históricas. HTTP y CLI reales pasaron; E2E Android permanece bloqueado por superficie negra en emulator-5554. Ver [evidencia R2.1](../docs/course-coverage.md). No se declara listo para versionado.

## Contáctame

E19 conserva los mensajes en PostgreSQL. SMTP fue descartado por ajuste al requerimiento docente. El Intent de correo es independiente. Los límites por cuenta se configuran con `CONTACT_LIMIT_10_MINUTES` (5) y `CONTACT_LIMIT_24_HOURS` (20).
