<#
  Levanta el servidor WS_EurekaBank_SOAPJAVA_GR07 en Payara usando la base de AMAZON RDS (nube).
  La clave de RDS se escribe aqui al ejecutar: solo vive en esta ventana (variable de entorno del proceso), no se guarda.

  Uso (PowerShell, dentro de esta carpeta):   .\ejecutar-servidor-nube.ps1
  Requisitos: Payara en C:\Users\User\Payara_Server (o variable PAYARA_HOME), JDK 21, Maven y la instancia RDS "Disponible".
#>
$ErrorActionPreference = "Stop"
$payara = if ($env:PAYARA_HOME) { $env:PAYARA_HOME } else { "C:\Users\User\Payara_Server" }
$asadmin = Join-Path $payara "bin\asadmin.bat"
if (-not (Test-Path $asadmin)) { throw "No encuentro Payara en $payara (defina PAYARA_HOME)." }

$segura = Read-Host "Clave del usuario 'admin' de RDS" -AsSecureString
$env:EUREKA_DB_CLAVE = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))

Push-Location (Join-Path $PSScriptRoot "04. SERVIDOR\WS_EurekaBank_SOAPJAVA_GR07")
try {
    mvn -q clean package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw "Fallo la compilacion" }
    & $asadmin stop-domain domain1 | Out-Null          # reinicia el dominio para que tome la clave de esta ventana
    & $asadmin start-domain domain1
    & $asadmin deploy --force=true --name WS_EurekaBank_SOAPJAVA_GR07 "target\WS_EurekaBank_SOAPJAVA_GR07.war"
    Write-Host ""
    Write-Host "Servidor listo: http://localhost:8080/WS_EurekaBank_SOAPJAVA_GR07/WSEurekaBank?wsdl"
    Write-Host "Para un celular o el emulador use la IP del equipo en lugar de localhost (emulador: 10.0.2.2)."
} finally {
    Pop-Location
    Remove-Item Env:\EUREKA_DB_CLAVE -ErrorAction SilentlyContinue
}
