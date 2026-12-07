# Firma y distribución Android por APK

La variante release optimizada usa `https://fittrack-gym.duckdns.org/`, `com.upchiapas.fittrack`, Android mínimo 26, target 37, versionCode 2 y versionName 1.0. Gradle genera el APK release sin firmar. Android SDK Build Tools aplica la firma de distribución fuera de Gradle, con la ruta privada y el alias configurados en el proceso. La contraseña se introduce únicamente en el aviso interactivo. [Documentación oficial de apksigner](https://developer.android.com/tools/apksigner)

## Artefacto verificado

`FitTrack-Gym-v1.0-build2.apk`, 4 912 605 bytes, SHA-256 `13FB63C385DBEAE60D9BD376C4D2B17B1A2FB3068826CE6E4BCB4CF31E973F71`. `apksigner verify --verbose --print-certs` confirmó RSA 3072 bits, firma v2 y v3 y SHA-256 público del certificado `648e24f198482e4ca42a99a3202aec3d6e10c0ed654e39dceddc57d907d41ec8`. Se verificó el arranque; la evidencia de etapas anteriores no constituye una regresión completa de Build 2. Distribuir el APK por el canal de entrega autorizado. Los comandos siguientes quedan como procedimiento de reproducción.

## Crear la clave una sola vez

Si ya existe una clave de distribución autorizada para este applicationId, reutilizarla. Si falta, ejecutar en una consola PowerShell interactiva. Guardar un respaldo cifrado de la clave fuera de Git, mantener la contraseña en un gestor seguro y comprobar que se puede recuperar el respaldo antes de distribuir. Una actualización debe conservar la identidad de firma.

```powershell
$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.11'
$private = Join-Path $env:USERPROFILE 'FitTrack-secrets'
New-Item -ItemType Directory -Force -Path $private | Out-Null
$env:FITTRACK_RELEASE_KEYSTORE = Join-Path $private 'fittrack-release.p12'
$env:FITTRACK_RELEASE_KEY_ALIAS = 'fittrack-release'
if (Test-Path -LiteralPath $env:FITTRACK_RELEASE_KEYSTORE) {
    throw 'La clave ya existe. Verifique su procedencia y utilícela si está autorizada.'
}
& "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -storetype PKCS12 -keystore $env:FITTRACK_RELEASE_KEYSTORE -alias $env:FITTRACK_RELEASE_KEY_ALIAS -keyalg RSA -keysize 3072 -validity 10000
if ($LASTEXITCODE) { throw 'No se creó la clave' }
```

## Compilar, firmar y verificar

Conservar `app/google-services.json` autorizado del proyecto `fittrack-gym-62dcb`. FCM por sí solo no exige registrar una huella de firma para esta integración. Verificar después la recepción en el APK firmado. [Preguntas frecuentes de Firebase para Android](https://firebase.google.com/docs/android/troubleshooting-faq)

En la misma consola, o tras configurar `FITTRACK_RELEASE_KEYSTORE` y `FITTRACK_RELEASE_KEY_ALIAS` para la clave autorizada:

```powershell
$ErrorActionPreference = 'Stop'
Set-Location 'C:\Users\migue\AndroidStudioProjects\FitTrack-Runtime'
if (!$env:FITTRACK_RELEASE_KEY_ALIAS -or !(Test-Path -LiteralPath $env:FITTRACK_RELEASE_KEYSTORE -PathType Leaf)) {
    throw 'Configure la ruta privada y el alias antes de compilar'
}
$bt = Join-Path $env:ANDROID_HOME 'build-tools\37.0.0'
$debug = 'app/build/outputs/apk/debug/app-debug.apk'
$debugHash = (Get-FileHash -LiteralPath $debug -Algorithm SHA256).Hash
.\gradlew.bat :app:lintRelease :app:assembleRelease --console=plain
if ($LASTEXITCODE) { throw 'Falló la compilación o lint' }

$unsigned = 'app/build/outputs/apk/release/app-release-unsigned.apk'
& "$bt\zipalign.exe" -c -P 16 4 $unsigned
if ($LASTEXITCODE) { throw 'El APK sin firma no está alineado' }
$outDir = Join-Path $env:USERPROFILE 'AndroidStudioProjects\FitTrack-references\distribution\p10d5'
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$apk = Join-Path $outDir 'FitTrack-Gym-v1.0-build2.apk'
if (Test-Path -LiteralPath $apk) { throw 'Ya existe un APK con ese nombre' }
$candidate = Join-Path $outDir ("qa-" + [guid]::NewGuid() + ".apk")
& "$bt\apksigner.bat" sign --ks $env:FITTRACK_RELEASE_KEYSTORE --ks-type PKCS12 --ks-key-alias $env:FITTRACK_RELEASE_KEY_ALIAS --out $candidate $unsigned
if ($LASTEXITCODE) { throw 'No se firmó el APK' }
& "$bt\apksigner.bat" verify --verbose --print-certs $candidate
if ($LASTEXITCODE) { throw 'Firma no válida' }
& "$bt\aapt2.exe" dump badging $candidate | Select-String '^package:|^minSdkVersion:|^targetSdkVersion:'
$manifest = & "$bt\aapt2.exe" dump xmltree --file AndroidManifest.xml $candidate
if ($LASTEXITCODE -or !($manifest -match 'usesCleartextTraffic.*=false') -or
    ($manifest -match 'debuggable.*=true|networkSecurityConfig')) { throw 'Manifiesto release inesperado' }
if ((Get-FileHash -LiteralPath $debug -Algorithm SHA256).Hash -ne $debugHash) { throw 'El APK debug cambió' }
Move-Item -LiteralPath $candidate -Destination $apk
Get-Item -LiteralPath $apk | Select-Object FullName,Length
Get-FileHash -LiteralPath $apk -Algorithm SHA256
```

Revisar la huella pública de certificado que imprime `apksigner` y conservarla junto con el SHA-256 del APK. Antes de distribuir, comprobar la conectividad HTTPS y FCM desde un dispositivo de prueba con la firma release.

## Instalación y actualizaciones

En Android 8 o posterior, autorizar la instalación de APK solo para la app que abre el archivo e instalarlo primero en un dispositivo que no tenga FitTrack con otra firma. El APK debug y el release usan el mismo applicationId y certificados distintos; Android rechaza actualizar directamente entre ellos. Usar un dispositivo de prueba separado para preservar la instalación debug y sus datos. Las actualizaciones posteriores deben conservar `com.upchiapas.fittrack`, la misma clave y un `versionCode` mayor. No compartir el keystore.
