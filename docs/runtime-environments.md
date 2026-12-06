# Perfiles de ejecución de FitTrack

`P09_ISOLATED=true` exige `APP_ENV=test`, FCM deshabilitado, el rol y las bases permitidas del clúster P09. La API y la CLI verifican identidad y revisión antes de trabajar. Alembic verifica identidad antes de aplicar cambios en ese perfil.

`P09_ISOLATED=false` admite `APP_ENV=development` o `production` con un PostgreSQL explícito. Producción exige `sslmode=verify-full`. API y CLI comprueban el esquema `p10b1_exercises`. Activación requiere origen HTTPS y una petición HTTPS, incluido el esquema comunicado por un proxy de confianza. El control de acceso de ADMIN y las reglas de activación siguen aplicándose.

## A · Comprobar el clúster histórico de P09

Usar solo si se reconoce el directorio y se dispone de las credenciales autorizadas. Si pertenece a otra prueba en curso, coordinar su uso. Los comandos siguientes solo comprueban identidad.

```powershell
$pg = 'C:\Program Files\PostgreSQL\18\bin'
$p09 = Join-Path $env:TEMP 'FitTrack-P09B-24239a1'
& "$pg\pg_ctl.exe" -D $p09 status
# Solo si está detenido y se reconoce la configuración SCRAM de este clúster:
& "$pg\pg_ctl.exe" -D $p09 -l "$p09\p10-manual.log" -o "-h 127.0.0.1 -p 55419 -c cluster_name=fittrack_p09c_isolated -c hba_file=$p09/p09c_scram.conf" -w start
& "$pg\psql.exe" -X -W -h 127.0.0.1 -p 55419 -U fittrack_p09_runner -d fittrack_p09_test -c "SELECT current_database(), current_user, inet_server_port(), current_setting('cluster_name'); SELECT version_num FROM public.alembic_version;"
```

## B–G · Base desechable y prueba de activación local

El perfil de QA local con SMTP sin TLS necesita su propio clúster en el puerto 55419. Si el clúster anterior está en uso, esperar. Si se inició únicamente para A, detenerlo con `pg_ctl -D $p09 -m fast -w stop` antes de continuar. Ejecutar desde `backend` del worktree nuevo con `$py` apuntando al Python que tiene las dependencias del backend.

```powershell
$ErrorActionPreference = 'Stop'
$py = (Resolve-Path '.\.venv\Scripts\python.exe').Path
$pg = 'C:\Program Files\PostgreSQL\18\bin'
if (Get-NetTCPConnection -State Listen -LocalPort 55419,8000,1025 -ErrorAction SilentlyContinue) {
    throw 'Puerto ocupado. Identifique el proceso antes de continuar.'
}
$qa = Join-Path $env:TEMP ('FitTrack-Manual-' + [guid]::NewGuid())
New-Item $qa -ItemType Directory | Out-Null
$pw = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
Set-Content "$qa\bootstrap" $pw -Encoding Ascii
try {
    & "$pg\initdb.exe" -D "$qa\data" -U bootstrap -A scram-sha-256 "--pwfile=$qa\bootstrap" --no-locale -E UTF8
    if ($LASTEXITCODE) { throw 'Falló initdb' }
} finally { Remove-Item "$qa\bootstrap" }
& "$pg\pg_ctl.exe" -D "$qa\data" -l "$qa\server.log" -o '-h 127.0.0.1 -p 55419 -c cluster_name=fittrack_p09c_isolated' -w start
if ($LASTEXITCODE) { throw 'Falló el arranque de PostgreSQL' }
$env:PGPASSWORD = $pw
try {
    $psql = @('-X','-v','ON_ERROR_STOP=1','-h','127.0.0.1','-p','55419','-U','bootstrap')
    $id = & "$pg\psql.exe" @psql -d postgres -Atqc "SELECT current_database(), current_user, current_setting('cluster_name'), current_setting('data_directory')"
    if ($LASTEXITCODE -or ($id -replace '\\','/') -cne "postgres|bootstrap|fittrack_p09c_isolated|$($qa.Replace('\','/'))/data") { throw 'Clúster inesperado' }
    "CREATE ROLE fittrack_p09_runner LOGIN PASSWORD '$pw'; CREATE DATABASE fittrack_p09_empty OWNER fittrack_p09_runner;" | & "$pg\psql.exe" @psql -d postgres
    if ($LASTEXITCODE) { throw 'Falló la creación de la base desechable' }
} finally { Remove-Item Env:PGPASSWORD }
$env:DATABASE_URL = "postgresql+psycopg://fittrack_p09_runner:${pw}@127.0.0.1:55419/fittrack_p09_empty"
$env:JWT_SECRET_KEY = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
$env:APP_ENV = 'test'
$env:P09_ISOLATED = 'true'
$env:FCM_ENABLED = 'false'
$env:ACTIVATION_PUBLIC_ORIGIN = 'http://127.0.0.1:8000'
$env:ACTIVATION_ALLOW_HTTP_LOOPBACK = 'true'
$env:ACTIVATION_MAIL_ENABLED = 'true'
$env:ACTIVATION_MAIL_FROM = 'fittrack@example.com'
$env:ACTIVATION_SMTP_HOST = '127.0.0.1'
$env:ACTIVATION_SMTP_PORT = '1025'
Remove-Item Env:ACTIVATION_SMTP_USERNAME,Env:ACTIVATION_SMTP_PASSWORD -ErrorAction SilentlyContinue
$env:ACTIVATION_SMTP_PLAINTEXT_LOOPBACK = 'true'
& $py -m alembic upgrade head
if ($LASTEXITCODE) { throw 'Falló Alembic' }
& $py -m alembic current
& $py -m alembic check
if ($LASTEXITCODE) { throw 'El esquema diverge' }
& $py -m app.gym_admin provision-admin
if ($LASTEXITCODE) { throw 'Falló el aprovisionamiento ADMIN' }
# Requiere Mailpit local y autorizado, sin relay configurado.
$mail = Start-Process (Get-Command mailpit.exe -ErrorAction Stop).Source -ArgumentList '--smtp','127.0.0.1:1025','--listen','127.0.0.1:8025' -PassThru
try {
    Start-Process 'http://127.0.0.1:8025'
    & $py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-proxy-headers
} finally {
    Stop-Process -Id $mail.Id -ErrorAction SilentlyContinue
    & "$pg\pg_ctl.exe" -D "$qa\data" -m fast -w stop
}
```

Mientras corre FastAPI, entrar como ADMIN desde Android, registrar un usuario sintético con dirección `@example.com`, abrir el enlace capturado por Mailpit, activar la cuenta y verificar el login desde Android. La segunda visita al enlace debe devolver 404. Al terminar, cerrar la consola para descartar secretos del proceso.

## H · FCM real y AWS

Usar un PostgreSQL independiente autorizado con el mismo head. En el entorno operativo configurar `APP_ENV=production`, `P09_ISOLATED=false`, `FCM_ENABLED=true` y `DATABASE_URL` con `sslmode=verify-full` y el certificado raíz correspondiente. Proporcionar ADC legítimo para el proyecto Firebase del APK, preferiblemente una identidad de servicio administrada, y otorgarle solo permisos de envío. Mantener HTTPS público y configurar Uvicorn con `--proxy-headers --forwarded-allow-ips=<IP_DEL_PROXY>` cuando un proxy de confianza termine TLS. Si no se va a probar correo externo, usar `ACTIVATION_MAIL_ENABLED=false`. Para SMTP autorizado, usar STARTTLS o TLS implícito con certificados válidos. Usar una cuenta deportiva sintética y un dispositivo con permiso de notificaciones. Confirmar recepción y destino con una rutina asignada y verificar que ADMIN no registra dispositivos. Este circuito es independiente de la prueba HTTP/SMTP loopback.

## Validación local P10.D.0

49 pruebas focalizadas de backend aprobadas, 11 fuera de la selección. Circuito operativo con PostgreSQL independiente y rol sin superusuario, CLI ADMIN, E35–E44, JWT, permisos y HTTP 410. El cliente ASGI comprobó el esquema HTTPS y rechazó el acceso directo por HTTP. El correo usó un transporte simulado. Un clúster P09 desechable verificó SCRAM, identidad y esquema. Alembic no detectó divergencias en ninguno. Pendientes TLS real de extremo a extremo, el relay SMTP autorizado y la recepción Firebase con ADC y hardware reales.
