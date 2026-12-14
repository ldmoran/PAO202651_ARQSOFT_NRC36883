<#
  Levanta el servidor .NET usando la base de AMAZON RDS (SQL Server, nube).
  La clave de RDS se escribe aqui al ejecutar: solo vive en esta ventana (variable de entorno del proceso), no se guarda.

  Uso (PowerShell, dentro de esta carpeta):   .\ejecutar-servidor-nube.ps1
  Requisitos: .NET SDK y la instancia RDS "Disponible". Escucha en toda la red (http://0.0.0.0:5081/WSEurekaBank?wsdl) para que lo vea el celular.
#>
param([string]$Servidor = "eurekabank-sqlserver.czw0u884uh5u.us-east-2.rds.amazonaws.com,1433", [string]$Usuario = "admin")
$ErrorActionPreference = "Stop"
$segura = Read-Host "Clave del usuario '$Usuario' de RDS" -AsSecureString
$clave = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
$env:EUREKA_DB_CONEXION = "Server=$Servidor;Database=eurekabank;User Id=$Usuario;Password=$clave;TrustServerCertificate=True"
try {
    $ip = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.*" } | Select-Object -First 1).IPAddress
    Write-Host "Servidor en http://localhost:5081  (desde el celular: http://${ip}:5081). Ctrl+C para detener."
    dotnet run --project (Join-Path $PSScriptRoot "04. SERVIDOR\WS_EurekaBank_SOAPDOTNET_GR07\WS_EurekaBank_SOAPDOTNET_GR07\WS_EurekaBank_SOAPDOTNET_GR07.csproj") --urls "http://0.0.0.0:5081"
} finally {
    Remove-Item Env:\EUREKA_DB_CONEXION -ErrorAction SilentlyContinue
}
