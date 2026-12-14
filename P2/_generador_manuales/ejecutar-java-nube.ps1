<#
  Levanta los proyectos JAVA (TG1.3 REST y TG1.1 SOAP) con la base MySQL de AMAZON RDS (nube): carga las tablas del mashup y publica en Payara.
  Pide la clave de 'admin' de eurekabank-mysql una sola vez; vive solo en esta ventana y no se guarda en ningun archivo.

    TG1.3 REST Java : http://localhost:8080/REST_EurekaBank_Java_GR07/api/        web: http://localhost:8080/Cliente_Web_EurekaBank_GR07/
    TG1.1 SOAP Java : http://localhost:8080/WS_EurekaBank_SOAPJAVA_GR07/WSEurekaBank   web: http://localhost:8080/Cliente_Web_SOAP_GR07/

  Requisitos: eurekabank-mysql en estado "Disponible" y los WAR compilados (target/*.war). Para detener todo: Enter en esta ventana.
#>
$ErrorActionPreference = "Stop"
$P2 = Split-Path $PSScriptRoot -Parent
function Proy($pref) { (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "$pref*" }).FullName }
function Plano($seg) { [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seg)) }
$t11 = Proy "TG1.1"; $t13 = Proy "TG1.3"
$asadmin = "C:\Users\User\Payara_Server\bin\asadmin.bat"

$env:EUREKA_DB_CLAVE = Plano (Read-Host "Clave de 'admin' en eurekabank-mysql" -AsSecureString)
try {
    Write-Host "== Cargando las tablas del mashup en RDS MySQL (se puede repetir sin problema)"
    foreach ($t in @($t13, $t11)) {
        Write-Host ""
        Write-Host ("PS " + (Split-Path $t -Leaf).Substring(0, 5) + "> .\instalar-bd-nube.ps1")
        & (Join-Path $t "instalar-bd-nube.ps1")
    }
    Write-Host ""
    Write-Host "== Payara (TG1.3 y TG1.1)"
    & $asadmin stop-domain domain1 | Out-Null
    # La practica local dejo en Payara la opcion -Deureka.db.clave (clave de la base local) y esa gana sobre la variable de entorno:
    # se quita mientras se prueba con la nube y se devuelve al terminar.
    $opcionLocal = "-Deureka.db.clave=Eureka2026!"
    $teniaOpcion = Select-String -Path "C:\Users\User\Payara_Server\glassfish\domains\domain1\config\domain.xml" -Pattern "eureka.db.clave" -Quiet
    if ($teniaOpcion) { & $asadmin delete-jvm-options $opcionLocal | Out-Null }
    & $asadmin start-domain domain1
    & $asadmin deploy --force=true --name REST_EurekaBank_Java_GR07 (Join-Path $t13 "04. SERVIDOR\REST_EurekaBank_Java_GR07\target\REST_EurekaBank_Java_GR07.war")
    & $asadmin deploy --force=true --name WS_EurekaBank_SOAPJAVA_GR07 (Join-Path $t11 "04. SERVIDOR\WS_EurekaBank_SOAPJAVA_GR07\target\WS_EurekaBank_SOAPJAVA_GR07.war")
    & $asadmin deploy --force=true --name Cliente_Web_EurekaBank_GR07 (Join-Path $t13 "04. CLIWEB\Cliente_Web\target\Cliente_Web_EurekaBank_GR07.war")
    & $asadmin deploy --force=true --name Cliente_Web_SOAP_GR07 --contextroot Cliente_Web_SOAP_GR07 (Join-Path $t11 "04. CLIWEB\ClienteWeb\target\ClienteWeb.war")
    Write-Host ""
    Write-Host "TODO LISTO (Java). Avise en el chat; no cierre esta ventana. Para detener, presione Enter aqui."
    [void](Read-Host)
}
finally {
    & $asadmin stop-domain domain1 | Out-Null
    if ($teniaOpcion) { & $asadmin create-jvm-options $opcionLocal | Out-Null }
    Remove-Item Env:\EUREKA_DB_CLAVE -ErrorAction SilentlyContinue
    Write-Host "Detenido."
}
