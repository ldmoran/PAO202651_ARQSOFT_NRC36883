<#
  Levanta los proyectos JAVA (TG1.3 REST y TG1.1 SOAP) con la base MySQL de AMAZON RDS (nube) usando PAYARA MICRO (un proceso propio):
  no toca el Payara instalado y el servidor hereda la clave por variable de entorno.
  Pide la clave de 'admin' de eurekabank-mysql una sola vez; vive solo en esta ventana y no se guarda en ningun archivo.

    TG1.3 REST Java : http://localhost:8080/REST_EurekaBank_Java_GR07/api/        web: http://localhost:8080/Cliente_Web_EurekaBank_GR07/
    TG1.1 SOAP Java : http://localhost:8080/WS_EurekaBank_SOAPJAVA_GR07/WSEurekaBank   web: http://localhost:8080/Cliente_Web_SOAP_GR07/

  Requisitos: eurekabank-mysql "Disponible", los WAR compilados y el puerto 8080 libre. Para detener todo: Enter en esta ventana.
#>
$ErrorActionPreference = "Stop"
$P2 = Split-Path $PSScriptRoot -Parent
function Proy($pref) { (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "$pref*" }).FullName }
function Plano($seg) { [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seg)) }
$t11 = Proy "TG1.1"; $t13 = Proy "TG1.3"
$micro = (Get-ChildItem "$env:USERPROFILE\.m2\repository\fish\payara\extras\payara-micro" -Recurse -Filter "payara-micro-*.jar" | Sort-Object FullName | Select-Object -Last 1).FullName
if (-not $micro) { throw "No encuentro payara-micro en .m2" }
if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { throw "El puerto 8080 esta ocupado (detenga el otro Payara primero)." }

$env:EUREKA_DB_CLAVE = Plano (Read-Host "Clave de 'admin' en eurekabank-mysql" -AsSecureString)
$proc = $null
try {
    Write-Host "== Cargando las tablas del mashup en RDS MySQL (se puede repetir sin problema)"
    foreach ($t in @($t13, $t11)) {
        Write-Host ""
        Write-Host ("PS " + (Split-Path $t -Leaf).Substring(0, 5) + "> .\instalar-bd-nube.ps1")
        & (Join-Path $t "instalar-bd-nube.ps1")
    }
    $wars = Join-Path $env:TEMP "eureka-wars"
    Remove-Item $wars -Recurse -Force -ErrorAction SilentlyContinue
    New-Item -ItemType Directory $wars | Out-Null
    Copy-Item (Join-Path $t13 "04. SERVIDOR\REST_EurekaBank_Java_GR07\target\REST_EurekaBank_Java_GR07.war") $wars
    Copy-Item (Join-Path $t11 "04. SERVIDOR\WS_EurekaBank_SOAPJAVA_GR07\target\WS_EurekaBank_SOAPJAVA_GR07.war") $wars
    Copy-Item (Join-Path $t13 "04. CLIWEB\Cliente_Web\target\Cliente_Web_EurekaBank_GR07.war") $wars
    Copy-Item (Join-Path $t11 "04. CLIWEB\ClienteWeb\target\ClienteWeb.war") (Join-Path $wars "Cliente_Web_SOAP_GR07.war")

    Write-Host ""
    Write-Host "== Payara Micro (TG1.3 y TG1.1)"
    $logs = Join-Path $env:TEMP "eureka-nube"
    New-Item -ItemType Directory -Force $logs | Out-Null
    $proc = Start-Process java -ArgumentList "-jar", "`"$micro`"", "--port", "8080", "--deploymentDir", "`"$wars`"" -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $logs "micro.log") -RedirectStandardError (Join-Path $logs "micro.err")
    $listo = $false
    for ($i = 0; $i -lt 90 -and -not $listo; $i++) {
        Start-Sleep 2
        try { $listo = (Invoke-WebRequest "http://localhost:8080/REST_EurekaBank_Java_GR07/api/conversion/monedas" -UseBasicParsing -TimeoutSec 5).StatusCode -eq 200 } catch { }
    }
    if (-not $listo) { Write-Host "AVISO: el servicio REST aun no responde; revise $logs\micro.log" }
    Write-Host ""
    Write-Host "TODO LISTO (Java). Avise en el chat; no cierre esta ventana. Para detener, presione Enter aqui."
    [void](Read-Host)
}
finally {
    if ($proc) { try { Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue } catch { } }
    Remove-Item Env:\EUREKA_DB_CLAVE -ErrorAction SilentlyContinue
    Write-Host "Detenido."
}
