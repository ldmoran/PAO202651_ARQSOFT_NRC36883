# Crea la base aerolineas_condor en MySQL de la nube (AWS RDS) y carga los datos. La clave se pide al ejecutar.
#   .\instalar-bd-nube.ps1                 -> primera vez (crea tablas y datos)
#   .\instalar-bd-nube.ps1 -SoloDatos      -> vuelve a cargar los datos (fechas de vuelos nuevas, borra las ventas)
param(
    [string]$Servidor = "eurekabank-mysql.czw0u884uh5u.us-east-2.rds.amazonaws.com",
    [string]$Usuario = "admin",
    [switch]$SoloDatos
)
$ErrorActionPreference = "Stop"
$mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
if (-not (Test-Path $mysql)) { $mysql = (Get-Command mysql.exe).Source }
$segura = Read-Host "Clave del usuario '$Usuario' de la base en la nube" -AsSecureString
$env:MYSQL_PWD = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
try {
    $archivos = if ($SoloDatos) { @("02_CargaDatos.sql") } else { @("01_CrearBaseYTablas.sql", "02_CargaDatos.sql") }
    foreach ($a in $archivos) {
        Write-Host "-> $a"
        $ruta = (Join-Path $PSScriptRoot "03. BDD\$a") -replace '\\', '/'
        & $mysql -h $Servidor -u $Usuario --default-character-set=utf8mb4 -e "source $ruta"
        if ($LASTEXITCODE -ne 0) { throw "Fallo $a. Revise la clave y que el grupo de seguridad permita su IP (puerto 3306)." }
    }
    Write-Host "Listo: base aerolineas_condor cargada." -ForegroundColor Green
} finally { Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue }
