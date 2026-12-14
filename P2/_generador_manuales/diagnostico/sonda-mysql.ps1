<# Compila y ejecuta Sonda.java con las clases del servidor TG1.1 (ConexionMySql) y con CADA conector de MySQL (incluido el que trae el WAR) para ver por que falla la conexion a RDS.
   Pide la clave una vez; no la guarda. #>
$ErrorActionPreference = "Stop"
$P2 = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$t11 = (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "TG1.1*" }).FullName
$clases = Join-Path $t11 "04. SERVIDOR\WS_EurekaBank_SOAPJAVA_GR07\target\classes"
$war = Join-Path $t11 "04. SERVIDOR\WS_EurekaBank_SOAPJAVA_GR07\target\WS_EurekaBank_SOAPJAVA_GR07.war"
$salida = Join-Path $env:TEMP "sonda-eureka"
Remove-Item $salida -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force (Join-Path $salida "jars") | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead($war)
foreach ($e in $zip.Entries | Where-Object { $_.FullName -like "WEB-INF/lib/mysql-connector*" }) { [System.IO.Compression.ZipFileExtensions]::ExtractToFile($e, (Join-Path $salida ("jars\war-" + $e.Name)), $true) }
$zip.Dispose()
$jars = @(Get-ChildItem (Join-Path $salida "jars") -Filter "*.jar") + @(Get-ChildItem "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j" -Recurse -Filter "mysql-connector-j-*.jar")
$seg = Read-Host "Clave de 'admin' en eurekabank-mysql" -AsSecureString
$env:EUREKA_DB_CLAVE = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seg))
try {
    javac -cp "$clases" -d $salida (Join-Path $PSScriptRoot "Sonda.java")
    foreach ($j in $jars) {
        Write-Host ""
        Write-Host "=== Conector: $($j.Name)"
        java -cp "$salida;$clases;$($j.FullName)" Sonda
    }
}
finally { Remove-Item Env:\EUREKA_DB_CLAVE -ErrorAction SilentlyContinue }
