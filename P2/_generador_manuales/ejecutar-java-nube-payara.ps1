<#
  Levanta los proyectos JAVA (TG1.3 REST y TG1.1 SOAP) con la base MySQL de AMAZON RDS usando el Payara instalado.
  Antes de arrancar, quita de la configuracion de Payara (domain.xml) la opcion local -Deureka.db.clave y cualquier registro viejo de estas 4 apps;
  al terminar deja domain.xml como estaba (con la opcion local y sin las apps). La clave de RDS se pide una vez y no se guarda en ningun archivo.

    TG1.3 REST Java : http://localhost:8080/REST_EurekaBank_Java_GR07/api/        web: http://localhost:8080/Cliente_Web_EurekaBank_GR07/
    TG1.1 SOAP Java : http://localhost:8080/WS_EurekaBank_SOAPJAVA_GR07/WSEurekaBank   web: http://localhost:8080/Cliente_Web_SOAP_GR07/
#>
$ErrorActionPreference = "Stop"
$P2 = Split-Path $PSScriptRoot -Parent
function Proy($pref) { (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "$pref*" }).FullName }
function Plano($seg) { [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seg)) }
$t11 = Proy "TG1.1"; $t13 = Proy "TG1.3"
$asadmin = "C:\Users\User\Payara_Server\bin\asadmin.bat"
$xml = "C:\Users\User\Payara_Server\glassfish\domains\domain1\config\domain.xml"
$apps = @("REST_EurekaBank_Java_GR07", "WS_EurekaBank_SOAPJAVA_GR07", "Cliente_Web_EurekaBank_GR07", "Cliente_Web_SOAP_GR07")

function SinNuestrasApps([string]$t) {
    foreach ($a in $apps) {
        $e = [regex]::Escape($a)
        $t = [regex]::Replace($t, "[ \t]*<application-ref [^>]*ref=`"$e`"[^>]*>\s*</application-ref>\r?\n", "")
        $t = [regex]::Replace($t, "(?s)[ \t]*<application [^>]*\bname=`"$e`"[^>]*>.*?</application>\r?\n", "")
    }
    return $t
}

if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { throw "El puerto 8080 esta ocupado (detenga el otro servidor primero)." }
& $asadmin stop-domain domain1 2>$null | Out-Null
$sinBom = New-Object System.Text.UTF8Encoding($false)      # Payara no lee el XML si tiene BOM
$original = [System.IO.File]::ReadAllText($xml, $sinBom)
$paraRestaurar = SinNuestrasApps $original            # tu configuracion, sin los registros de nuestras apps
$paraProbar = [regex]::Replace($paraRestaurar, "[ \t]*<jvm-options>-Deureka\.db\.clave=[^<]*</jvm-options>\r?\n", "")
[System.IO.File]::WriteAllText($xml, $paraProbar, $sinBom)
foreach ($a in $apps) { Remove-Item (Join-Path "C:\Users\User\Payara_Server\glassfish\domains\domain1\applications" $a) -Recurse -Force -ErrorAction SilentlyContinue }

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
    & $asadmin stop-domain domain1 2>$null | Out-Null
    [System.IO.File]::WriteAllText($xml, $paraRestaurar, $sinBom)
    foreach ($a in $apps) { Remove-Item (Join-Path "C:\Users\User\Payara_Server\glassfish\domains\domain1\applications" $a) -Recurse -Force -ErrorAction SilentlyContinue }
    Remove-Item Env:\EUREKA_DB_CLAVE -ErrorAction SilentlyContinue
    Write-Host "Detenido. Configuracion de Payara restaurada."
}
