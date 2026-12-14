<# Repara los datos de la base MySQL de RDS (tildes mal guardadas): borra los datos y los vuelve a cargar desde los scripts. Pide la clave una vez; no la guarda. #>
$ErrorActionPreference = "Stop"
$P2 = Split-Path $PSScriptRoot -Parent
function Proy($pref) { (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "$pref*" }).FullName }
$seg = Read-Host "Clave de 'admin' en eurekabank-mysql" -AsSecureString
$env:EUREKA_DB_CLAVE = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seg))
try {
    & (Join-Path (Proy "TG1.3") "instalar-bd-nube.ps1") -Reiniciar
    & (Join-Path (Proy "TG1.1") "instalar-bd-nube.ps1")
    $mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
    $env:MYSQL_PWD = $env:EUREKA_DB_CLAVE
    & $mysql -h eurekabank-mysql.czw0u884uh5u.us-east-2.rds.amazonaws.com -u admin --default-character-set=utf8mb4 --ssl-mode=REQUIRED -e "SELECT cod_cuenta, saldo FROM eurekabank.cuenta; SELECT nombre FROM eurekabank.establecimiento; SELECT apellido_paterno, nombre FROM eurekabank.cliente LIMIT 3;"
}
finally { Remove-Item Env:\EUREKA_DB_CLAVE, Env:\MYSQL_PWD -ErrorAction SilentlyContinue }
