# Crea (o RECREA desde cero) la base eurekabank_db, el usuario eureka_app, las tablas y los datos de prueba en el MySQL local.
# Pide las contrasenas por teclado: no se guardan en ningun archivo. Si la base ya existe, la borra y la vuelve a crear.
$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if (-not (Test-Path $mysql)) { $mysql = 'mysql' }
$aqui = Split-Path -Parent $MyInvocation.MyCommand.Path

$root = Read-Host 'Contrasena de root de MySQL' -AsSecureString
$app  = Read-Host 'Contrasena para el usuario eureka_app (elija una y recuerdela)' -AsSecureString
$app2 = Read-Host 'Repita la contrasena de eureka_app' -AsSecureString
$f = { param($s) [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)) }
$rootTxt = & $f $root; $appTxt = & $f $app
if ($appTxt -ne (& $f $app2)) { throw 'Las dos contrasenas de eureka_app no son iguales.' }
if ($appTxt -match "['\\]") { throw 'La contrasena de eureka_app no debe llevar comillas simples ni barras invertidas.' }

# Los scripts se copian a una carpeta sin espacios y se ejecutan con "source": asi se conservan las tildes (UTF-8).
$tmp = Join-Path $env:TEMP 'eureka_sql'
New-Item -ItemType Directory -Force $tmp | Out-Null
$s1 = (Get-Content "$aqui\01_CrearBaseYUsuario.sql" -Raw -Encoding UTF8).Replace('CLAVE_AQUI', $appTxt)
[IO.File]::WriteAllText("$tmp\01.sql", "DROP DATABASE IF EXISTS eurekabank_db;`n" + $s1, (New-Object Text.UTF8Encoding($false)))
Copy-Item "$aqui\02_CrearTablas.sql" "$tmp\02.sql" -Force
Copy-Item "$aqui\03_DatosIniciales.sql" "$tmp\03.sql" -Force

$env:MYSQL_PWD = $rootTxt
foreach ($n in '01','02','03') {
    $ruta = ("$tmp\$n.sql") -replace '\\','/'
    & $mysql --default-character-set=utf8mb4 -u root -e "source $ruta"
    if ($LASTEXITCODE -ne 0) { Remove-Item Env:\MYSQL_PWD; Remove-Item "$tmp\*.sql"; throw "Fallo el script $n" }
}
Remove-Item Env:\MYSQL_PWD
Remove-Item "$tmp\*.sql"

$env:MYSQL_PWD = $appTxt
$r = & $mysql --default-character-set=utf8mb4 -u eureka_app -D eurekabank_db -N -e "select concat(nombre,' ',apellido) from clientes where identificacion='1712345678'" 2>&1
Remove-Item Env:\MYSQL_PWD
Write-Host ''
Write-Host "Prueba con eureka_app: cliente = $r   (debe decir: Juan Pérez)"
Write-Host 'Listo. Ahora inicie la aplicacion con ejecutar-mysql.ps1 y use la misma contrasena de eureka_app.'
