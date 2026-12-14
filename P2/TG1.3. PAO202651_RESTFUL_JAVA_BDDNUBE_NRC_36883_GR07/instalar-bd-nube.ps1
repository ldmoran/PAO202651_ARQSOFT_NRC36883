<#
  Carga la base de EurekaBank en AMAZON RDS (MySQL) para probar el proyecto en la nube.
  La clave de RDS se escribe aqui al ejecutar (no se guarda en ningun archivo). Si ya existe la variable de entorno EUREKA_DB_CLAVE en esta ventana, se usa esa y no se pregunta.

  Uso (PowerShell, dentro de esta carpeta):
     .\instalar-bd-nube.ps1              # SOLO agrega las tablas y datos del mashup (04_Mashup.sql). No borra nada.
     .\instalar-bd-nube.ps1 -Reiniciar   # borra los DATOS y los vuelve a cargar con tildes correctas (no toca las tablas).
     .\instalar-bd-nube.ps1 -Completo    # base completa: crea la base, BORRA y recrea las tablas, carga datos y agrega el mashup.
#>
param(
    [switch]$Completo,
    [switch]$Reiniciar,
    [string]$Servidor = "eurekabank-mysql.czw0u884uh5u.us-east-2.rds.amazonaws.com",
    [string]$Usuario = "admin"
)
$ErrorActionPreference = "Stop"
$bdd = Join-Path $PSScriptRoot "03. BDD"
$mysql = (Get-Command mysql.exe -ErrorAction SilentlyContinue).Source
if (-not $mysql) { $mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" }
if (-not (Test-Path $mysql)) { throw "No encuentro mysql.exe (instale MySQL Client o agreguelo al PATH)." }

if ($env:EUREKA_DB_CLAVE) { $env:MYSQL_PWD = $env:EUREKA_DB_CLAVE } else {
    $segura = Read-Host "Clave del usuario '$Usuario' de RDS" -AsSecureString
    $env:MYSQL_PWD = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
}
try {
    function Ejecutar([string]$archivo) {
        Write-Host "-> $archivo"
        # el archivo se lee directo con 'source' (por una tuberia de PowerShell las tildes se danan)
        $ruta = (Join-Path $bdd $archivo) -replace '\\', '/'
        & $mysql -h $Servidor -P 3306 -u $Usuario --default-character-set=utf8mb4 --ssl-mode=REQUIRED -e "source $ruta"
        if ($LASTEXITCODE -ne 0) { throw "Fallo $archivo" }
    }
    if ($Completo) {
        Write-Host "Creando la base eurekabank (si no existe)..."
        "CREATE DATABASE IF NOT EXISTS eurekabank CHARACTER SET utf8mb4;" | & $mysql -h $Servidor -P 3306 -u $Usuario --ssl-mode=REQUIRED
        if ($LASTEXITCODE -ne 0) { throw "No se pudo conectar a RDS (revise la clave, que la instancia este Disponible y el grupo de seguridad)." }
        foreach ($a in @("02_CrearBaseYTablas.sql", "03_CargaDatos.sql")) { Ejecutar $a }
    }
    if ($Reiniciar) {
        Write-Host "Reiniciando los datos de la base (se borran y se vuelven a cargar con tildes correctas)..."
        foreach ($a in @("05_ReiniciarDatos.sql", "03_CargaDatos.sql")) { Ejecutar $a }
    }
    Ejecutar "04_Mashup.sql"
    Write-Host "Listo: la base de la nube tiene el mashup."
} finally {
    Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
}
