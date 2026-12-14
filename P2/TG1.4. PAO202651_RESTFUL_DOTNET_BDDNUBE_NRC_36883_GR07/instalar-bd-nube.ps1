<#
  Carga la base de EurekaBank en AMAZON RDS (SQL Server) para probar el proyecto en la nube.
  La clave de RDS se escribe aqui al ejecutar (no se guarda en ningun archivo). Si ya existe la variable de entorno EUREKA_DB_CLAVE en esta ventana, se usa esa y no se pregunta.

  Uso (PowerShell, dentro de esta carpeta):
     .\instalar-bd-nube.ps1              # SOLO agrega las tablas y datos del mashup (03_Mashup.sql). No borra nada.
     .\instalar-bd-nube.ps1 -Completo    # base completa: crea la base y tablas, carga datos y agrega el mashup.
#>
param(
    [switch]$Completo,
    [string]$Servidor = "eurekabank-sqlserver.czw0u884uh5u.us-east-2.rds.amazonaws.com,1433",
    [string]$Usuario = "admin"
)
$ErrorActionPreference = "Stop"
$bdd = Join-Path $PSScriptRoot "03. BDD"
if (-not (Get-Command sqlcmd.exe -ErrorAction SilentlyContinue)) { throw "No encuentro sqlcmd.exe (instale las herramientas de SQL Server)." }

if ($env:EUREKA_DB_CLAVE) { $env:SQLCMDPASSWORD = $env:EUREKA_DB_CLAVE } else {
    $segura = Read-Host "Clave del usuario '$Usuario' de RDS" -AsSecureString
    $env:SQLCMDPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
}
try {
    function Ejecutar([string]$archivo) {
        Write-Host "-> $archivo"
        sqlcmd -S $Servidor -U $Usuario -C -f 65001 -b -i (Join-Path $bdd $archivo)
        if ($LASTEXITCODE -ne 0) { throw "Fallo $archivo (revise la clave, que la instancia este Disponible y el grupo de seguridad)." }
    }
    if ($Completo) {
        Ejecutar "01_CrearBaseYTablas.sql"
        Ejecutar "02_CargaDatos.sql"
    }
    Ejecutar "03_Mashup.sql"
    Write-Host "Listo: la base de la nube tiene el mashup."
} finally {
    Remove-Item Env:\SQLCMDPASSWORD -ErrorAction SilentlyContinue
}
