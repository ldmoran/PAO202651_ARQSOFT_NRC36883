# Inicia la aplicacion contra el MySQL local (base eurekabank_db). Pide la clave de eureka_app por teclado.
# Uso: powershell -ExecutionPolicy Bypass -File ejecutar-mysql.ps1
$aqui = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $aqui

if (-not (Test-Path 'target\eurekabank.war') -or -not (Test-Path 'target\payara\payara-micro.jar')) {
    Write-Host 'Compilando (la primera vez tarda unos minutos)...'
    mvn -q -B -Pdemo package -DskipTests
}

$clave = Read-Host 'Contrasena de eureka_app' -AsSecureString
$env:MASHUP_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($clave))
$env:MASHUP_DB_URL  = 'jdbc:mysql://localhost:3306/eurekabank_db?useSSL=false&serverTimezone=America/Guayaquil&allowPublicKeyRetrieval=true'
$env:MASHUP_DB_USER = 'eureka_app'
$env:MASHUP_DB_DDL  = 'validate'
$env:MASHUP_DEMO    = 'false'

Write-Host 'Abra http://localhost:8095/eurekabank   (Ctrl+C para detener)'
java -jar target\payara\payara-micro.jar --deploy target\eurekabank.war --port 8095 --contextroot eurekabank
