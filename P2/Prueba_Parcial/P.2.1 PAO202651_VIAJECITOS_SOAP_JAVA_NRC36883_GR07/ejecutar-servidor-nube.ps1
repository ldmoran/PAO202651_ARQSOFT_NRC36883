# Compila y despliega el Web Service SOAP en Payara usando la base de la nube. La clave se pide al ejecutar.
param(
    [string]$Servidor = "eurekabank-mysql.czw0u884uh5u.us-east-2.rds.amazonaws.com",
    [string]$Usuario = "admin"
)
$ErrorActionPreference = "Stop"
$payara = if ($env:PAYARA_HOME) { $env:PAYARA_HOME } else { "C:\Users\User\Payara_Server" }
$asadmin = Join-Path $payara "bin\asadmin.bat"
$segura = Read-Host "Clave del usuario '$Usuario' de la base en la nube" -AsSecureString
$env:AEROLINEA_DB_URL = "jdbc:mysql://$($Servidor):3306/aerolineas_condor?allowPublicKeyRetrieval=true&sslMode=REQUIRED&connectTimeout=10000&connectionTimeZone=-05:00&forceConnectionTimeZoneToSession=true"
$env:AEROLINEA_DB_USUARIO = $Usuario
$env:AEROLINEA_DB_CLAVE = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
Push-Location (Join-Path $PSScriptRoot "04. SERVIDOR\WS_Aerolineas_SOAPJAVA_GR07")
try {
    mvn -q clean package
    if ($LASTEXITCODE -ne 0) { throw "Fallo la compilacion" }
    # Se quitan antes de reiniciar: si no, Payara puede quedar con "Virtual server already has a web module" (error 404)
    $ErrorActionPreference = "Continue"
    & $asadmin start-domain domain1 | Out-Null    # undeploy necesita el dominio encendido
    & $asadmin undeploy CLIWEB_Aerolineas_SOAPJAVA_GR07 | Out-Null
    & $asadmin undeploy WS_Aerolineas_SOAPJAVA_GR07 | Out-Null
    & $asadmin stop-domain domain1 | Out-Null    # reinicia para que Payara tome las variables de esta ventana
    $ErrorActionPreference = "Stop"
    & $asadmin start-domain domain1
    & $asadmin deploy --force=true --name WS_Aerolineas_SOAPJAVA_GR07 "target\WS_Aerolineas_SOAPJAVA_GR07.war"
    if ($LASTEXITCODE -ne 0) { throw "Fallo el despliegue" }
    Write-Host "`nWSDL: http://localhost:8080/WS_Aerolineas_SOAPJAVA_GR07/WSAerolineas?wsdl" -ForegroundColor Green
    Write-Host "Desde otro equipo o el celular use la IP de este PC (ipconfig) en lugar de localhost."
} finally {
    Pop-Location
    Remove-Item Env:\AEROLINEA_DB_URL, Env:\AEROLINEA_DB_USUARIO, Env:\AEROLINEA_DB_CLAVE -ErrorAction SilentlyContinue
}
