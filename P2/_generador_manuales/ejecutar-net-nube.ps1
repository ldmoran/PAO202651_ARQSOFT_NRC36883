<#
  Levanta los proyectos .NET (TG1.4 REST y TG1.2 SOAP) con la base SQL Server de AMAZON RDS (nube): carga las tablas del mashup y arranca servidores y clientes web.
  Pide la clave de 'admin' de eurekabank-sqlserver una sola vez; vive solo en esta ventana y no se guarda en ningun archivo.

    TG1.4 REST .NET : http://localhost:5081   web: http://localhost:5090
    TG1.2 SOAP .NET : http://localhost:5082/WSEurekaBank   web: http://localhost:5091

  Requisitos: eurekabank-sqlserver en estado "Disponible" y los proyectos compilados. Para detener todo: Enter en esta ventana.
#>
$ErrorActionPreference = "Stop"
$P2 = Split-Path $PSScriptRoot -Parent
function Proy($pref) { (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "$pref*" }).FullName }
function Plano($seg) { [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seg)) }
$t12 = Proy "TG1.2"; $t14 = Proy "TG1.4"
$host_sql = "eurekabank-sqlserver.czw0u884uh5u.us-east-2.rds.amazonaws.com,1433"
$procesos = @()

$clave = Plano (Read-Host "Clave de 'admin' en eurekabank-sqlserver" -AsSecureString)
$env:EUREKA_DB_CLAVE = $clave
$env:EUREKA_DB_CONEXION = "Server=$host_sql;Database=eurekabank;User Id=admin;Password=$clave;TrustServerCertificate=True"
try {
    Write-Host "== Cargando las tablas del mashup en RDS SQL Server (se puede repetir sin problema)"
    foreach ($t in @($t14, $t12)) {
        Write-Host ""
        Write-Host ("PS " + (Split-Path $t -Leaf).Substring(0, 5) + "> .\instalar-bd-nube.ps1")
        & (Join-Path $t "instalar-bd-nube.ps1")
    }
    Write-Host ""
    Write-Host "== Servidores .NET (TG1.4 y TG1.2)"
    $logs = Join-Path $env:TEMP "eureka-nube"
    New-Item -ItemType Directory -Force $logs | Out-Null
    function Lanza($nombre, $proyecto, $urls, $eurekaUrl) {
        $env:EUREKA_URL = $eurekaUrl
        $env:ASPNETCORE_URLS = $urls
        $script:procesos += Start-Process dotnet -ArgumentList "run", "--no-build", "--no-launch-profile", "--project", "`"$proyecto`"" -WindowStyle Hidden -PassThru `
            -RedirectStandardOutput (Join-Path $logs "$nombre.log") -RedirectStandardError (Join-Path $logs "$nombre.err")
    }
    Lanza "srv-TG1.4" (Join-Path $t14 "04. SERVIDOR\API_EurekaBank_RESTDOTNET_GR07\API_EurekaBank_RESTDOTNET_GR07.csproj") "http://0.0.0.0:5081" ""
    Lanza "srv-TG1.2" (Join-Path $t12 "04. SERVIDOR\WS_EurekaBank_SOAPDOTNET_GR07\WS_EurekaBank_SOAPDOTNET_GR07\WS_EurekaBank_SOAPDOTNET_GR07.csproj") "http://0.0.0.0:5082" ""
    Lanza "web-TG1.4" (Join-Path $t14 "04. CLIWEB\ClienteWeb\ClienteWeb.csproj") "http://localhost:5090" "http://localhost:5081"
    Lanza "web-TG1.2" (Join-Path $t12 "04. CLIWEB\ClienteWeb\ClienteWeb.csproj") "http://localhost:5091" "http://localhost:5082/WSEurekaBank"
    Start-Sleep 20
    Write-Host ""
    Write-Host "TODO LISTO (.NET). Avise en el chat; no cierre esta ventana. Para detener, presione Enter aqui."
    [void](Read-Host)
}
finally {
    foreach ($p in $procesos) { try { Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue } catch { } }
    Get-NetTCPConnection -LocalPort 5081, 5082, 5090, 5091 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
    Remove-Item Env:\EUREKA_DB_CLAVE, Env:\EUREKA_DB_CONEXION, Env:\EUREKA_URL, Env:\ASPNETCORE_URLS -ErrorAction SilentlyContinue
    Write-Host "Detenido."
}
