<#
  Arranca el entorno local en un solo paso (docs/PUESTA_EN_MARCHA.md, sección 1).

  1. Crea .env a partir de .env.example si no existe.
  2. Base de datos según DB_PORT en .env:
     - 5433 u otro (lo normal): PostgreSQL de Docker. Abre Docker Desktop si está cerrado y levanta compose.yaml.
     - 5432: PostgreSQL instalado en Windows. Crea la base DB_NAME si no existe.
  3. Arranca la aplicación con el perfil dev en http://localhost:8080, con los datos de demostración.

  Uso, desde la carpeta del proyecto en PowerShell:
    powershell -ExecutionPolicy Bypass -File scripts\iniciar-local.ps1
#>
$ErrorActionPreference = 'Continue'
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

function Stop-ConError([string] $mensaje) {
    Write-Host "Error: $mensaje" -ForegroundColor Red
    exit 1
}

function Get-ValorEnv([string] $nombre, [string] $porDefecto) {
    $linea = Select-String -Path (Join-Path $raiz '.env') -Pattern "^\s*$nombre\s*=(.*)$" | Select-Object -First 1
    if ($linea -and $linea.Matches[0].Groups[1].Value.Trim()) { return $linea.Matches[0].Groups[1].Value.Trim() }
    return $porDefecto
}

function Test-MotorDocker {
    $null = & docker info 2>$null
    return ($LASTEXITCODE -eq 0)
}

if (-not (Test-Path (Join-Path $raiz '.env'))) {
    Copy-Item (Join-Path $raiz '.env.example') (Join-Path $raiz '.env')
    Write-Host 'Se creó .env a partir de .env.example. Cambia las claves cuando quieras.' -ForegroundColor Yellow
}

$puerto = Get-ValorEnv 'DB_PORT' '5433'
$base = Get-ValorEnv 'DB_NAME' 'inventario'
$usuario = Get-ValorEnv 'DB_USER' 'inventario'
if ($base -notmatch '^[a-z_][a-z0-9_]*$') { Stop-ConError "DB_NAME debe usar minúsculas, números y _ (ahora: $base)." }

if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
    Stop-ConError 'El puerto 8080 ya está en uso: probablemente la aplicación ya está corriendo en http://localhost:8080.'
}

if ($puerto -eq '5432') {
    Write-Host "Usando el PostgreSQL instalado en Windows (puerto 5432), base '$base'."
    $psql = Get-ChildItem "$env:ProgramFiles\PostgreSQL\*\bin\psql.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int]($_.Directory.Parent.Name -replace '\D', '') } -Descending | Select-Object -First 1
    if (-not $psql) {
        Write-Warning "No se encontró psql: si la base '$base' no existe, créala en pgAdmin antes de seguir."
    } else {
        $env:PGPASSWORD = Get-ValorEnv 'DB_PASSWORD' ''
        $existe = & $psql.FullName -h localhost -p $puerto -U $usuario -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$base'"
        if ($LASTEXITCODE -ne 0) {
            Remove-Item Env:PGPASSWORD
            Stop-ConError 'No se pudo entrar al PostgreSQL de Windows: revisa DB_USER y DB_PASSWORD en .env.'
        }
        if ("$existe".Trim() -ne '1') {
            & $psql.FullName -h localhost -p $puerto -U $usuario -d postgres -c "CREATE DATABASE $base" | Out-Null
            Write-Host "Se creó la base '$base'."
        }
        Remove-Item Env:PGPASSWORD
    }
} else {
    $binDocker = Join-Path $env:LOCALAPPDATA 'Programs\DockerDesktop\resources\bin'
    if (-not (Get-Command docker -ErrorAction SilentlyContinue) -and (Test-Path $binDocker)) { $env:Path += ";$binDocker" }
    if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
        Stop-ConError 'No se encontró Docker. Instala Docker Desktop o usa el PostgreSQL de Windows (DB_PORT=5432 en .env).'
    }
    if (-not (Test-MotorDocker)) {
        $docker = @("$env:ProgramFiles\Docker\Docker\Docker Desktop.exe",
                    "$env:LOCALAPPDATA\Programs\DockerDesktop\Docker Desktop.exe") |
            Where-Object { Test-Path $_ } | Select-Object -First 1
        if (-not $docker) { Stop-ConError 'No se encontró Docker Desktop.' }
        Write-Host 'Abriendo Docker Desktop (puede tardar un par de minutos)...'
        Start-Process -FilePath $docker
        $limite = (Get-Date).AddMinutes(4)
        while (-not (Test-MotorDocker)) {
            if ((Get-Date) -gt $limite) {
                Stop-ConError 'Docker Desktop no terminó de arrancar. Ábrelo, revisa si muestra un error (docs/PUESTA_EN_MARCHA.md, problemas frecuentes) y vuelve a ejecutar este script.'
            }
            Start-Sleep -Seconds 3
        }
    }
    Write-Host "Levantando PostgreSQL en Docker (puerto $puerto)..."
    & docker compose up -d --wait
    if ($LASTEXITCODE -ne 0) { Stop-ConError 'No se pudo levantar PostgreSQL con docker compose.' }
}

Write-Host ''
Write-Host 'Arrancando la aplicación en http://localhost:8080 (Ctrl+C para detenerla)...' -ForegroundColor Green
Write-Host 'Usuarios de demostración: lperez (administrador), dmorales y cruiz (operadores); contraseña Tienda2026.'
Write-Host ''
& (Join-Path $raiz 'mvnw.cmd') spring-boot:run
