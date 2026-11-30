<#
.SYNOPSIS
    Compila la web PWA, sincroniza Capacitor, genera el APK Debug de Android,
    lo instala vía ADB y abre GymLog en el dispositivo conectado.

.EXAMPLE
    .\scripts\deploy-android.ps1
.EXAMPLE
    .\scripts\deploy-android.ps1 -SkipChecks -Screenshot
.EXAMPLE
    .\scripts\deploy-android.ps1 -Clean -ClearAppData
#>

[CmdletBinding()]
param(
    [switch]$SkipChecks,
    [switch]$Clean,
    [switch]$ClearAppData,
    [switch]$Screenshot
)

$ErrorActionPreference = "Stop"
$PackageName = "com.franvi.gymlog.fitbody"
$ApkPath = "android\app\build\outputs\apk\debug\app-debug.apk"
$Stopwatch = [System.Diagnostics.Stopwatch]::StartNew()

function Write-Step {
    param([string]$Message)
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}

function Invoke-CheckedCommand {
    param(
        [string]$Command,
        [string]$ErrorMessage
    )
    Invoke-Expression $Command
    if ($LASTEXITCODE -ne 0) {
        throw "$ErrorMessage (Exit code: $LASTEXITCODE)"
    }
}

try {
    # 0. Verificar que estamos en la raíz del proyecto
    if (-not (Test-Path "package.json") -or -not (Test-Path "android\gradlew.bat")) {
        throw "Ejecuta este script desde la raíz del proyecto (donde están package.json y android\)."
    }

    # 1. Verificar dispositivo ADB conectado antes de compilar
    Write-Step "1/6 Verificando dispositivo Android conectado (ADB)..."
    $adbOutput = adb devices | Select-String "\tdevice$"
    if (-not $adbOutput) {
        throw "No hay ningún dispositivo o emulador Android conectado y autorizado. Revisa 'adb devices' o la depuración USB."
    }
    Write-Host "Dispositivo detectado: $($adbOutput.Line)" -ForegroundColor Green

    # 2. Limpieza opcional
    if ($Clean) {
        Write-Step "Limpiando caché de build web y Gradle..."
        if (Test-Path "dist") { Remove-Item -Recurse -Force "dist" }
        Push-Location "android"
        try {
            Invoke-CheckedCommand ".\gradlew.bat clean --no-daemon" "Error limpiando Gradle"
        } finally {
            Pop-Location
        }
    }

    # 3. Verificación de tipos y lint
    if (-not $SkipChecks) {
        Write-Step "2/6 Ejecutando type-check y lint..."
        Invoke-CheckedCommand "npm run type-check" "Falló npm run type-check"
        Invoke-CheckedCommand "npm run lint" "Falló npm run lint"
    } else {
        Write-Step "2/6 Saltando type-check y lint (-SkipChecks activado)"
    }

    # 4. Build web + sincronización Capacitor
    Write-Step "3/6 Compilando aplicación web (npm run build)..."
    Invoke-CheckedCommand "npm run build" "Falló npm run build"

    Write-Step "4/6 Sincronizando plugins y assets con Android (npx cap sync android)..."
    Invoke-CheckedCommand "npx cap sync android" "Falló npx cap sync android"

    # 5. Compilar APK Debug con Gradle
    Write-Step "5/6 Compilando APK Debug..."
    Push-Location "android"
    try {
        Invoke-CheckedCommand ".\gradlew.bat :app:assembleDebug --no-daemon" "Falló la compilación del APK en Gradle"
    } finally {
        Pop-Location
    }

    if (-not (Test-Path $ApkPath)) {
        throw "No se encontró el APK generado en $ApkPath"
    }

    # 6. Limpiar caché opcional, instalar APK y abrir la app
    Write-Step "6/6 Instalando APK y lanzando $PackageName..."
    if ($ClearAppData) {
        Write-Host "Limpiando datos locales y caché de Service Worker..." -ForegroundColor Yellow
        adb shell pm clear $PackageName | Out-Null
    }

    Invoke-CheckedCommand "adb install -r `"$ApkPath`"" "Falló adb install"

    adb shell am force-stop $PackageName | Out-Null
    adb shell monkey -p $PackageName -c android.intent.category.LAUNCHER 1 | Out-Null

    $Stopwatch.Stop()
    $elapsed = [math]::Round($Stopwatch.Elapsed.TotalSeconds, 1)
    Write-Host "`n[OK] GymLog desplegado y abierto en el dispositivo en ${elapsed}s." -ForegroundColor Green

    # 7. Captura de pantalla automática opcional
    if ($Screenshot) {
        Write-Host "Esperando 3 segundos para tomar captura de pantalla..." -ForegroundColor Yellow
        Start-Sleep -Seconds 3
        $timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
        $destFile = "$env:USERPROFILE\Desktop\gymlog_$timestamp.png"
        adb shell screencap -p /sdcard/gymlog_tmp.png
        adb pull /sdcard/gymlog_tmp.png "$destFile" | Out-Null
        adb shell rm /sdcard/gymlog_tmp.png
        Write-Host "Captura guardada en: $destFile" -ForegroundColor Green
        Start-Process "$destFile"
    }

} catch {
    $Stopwatch.Stop()
    Write-Host "`n[ERROR] $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}