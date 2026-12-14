import subprocess, json, os, sys
d = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, d)
from imagenes import texto_a_imagen
B = "http://localhost:5081/api/"
get = lambda u: json.loads(subprocess.run(["curl","-s",B+u],capture_output=True).stdout.decode("utf-8"))
c = get("cuentas"); p = get("pagos-qr")
L = ["PS> curl " + B + "cuentas   (servidor .NET conectado a Amazon RDS SQL Server)", ""]
L += [f'{x["codigo"]}  {x["nombreCliente"]:<28} {x["moneda"]:<8} {x["saldo"]:>10.2f}  {x["estado"]}' for x in c]
L2 = ["PS> curl " + B + "pagos-qr   (pagos guardados en Amazon RDS SQL Server)", ""]
L2 += [f'#{x["id"]}  {x["fecha"]}  {x["cuentaOrigen"]} -> {x["cuentaDestino"]}  {x["importeOrigen"]:.2f} {x["monedaOrigen"]}  {x["estado"]}  {x["establecimiento"]}' for x in p]
texto_a_imagen(L, f"{d}/capturas/TG1.4/40_prueba_nube_cuentas.png")
texto_a_imagen(L2, f"{d}/capturas/TG1.4/41_prueba_nube_pago.png")
A = ["PS C:\...\P2> .\_generador_manuales\ejecutar-net-nube.ps1","Clave de 'admin' en eurekabank-sqlserver: **********",
"== Cargando las tablas del mashup en RDS SQL Server (se puede repetir sin problema)","",
"PS TG1.4> .\instalar-bd-nube.ps1","-> 03_Mashup.sql","Changed database context to 'eurekabank'.","Listo: la base de la nube tiene el mashup.","",
"PS TG1.2> .\instalar-bd-nube.ps1","-> 03_Mashup.sql","Changed database context to 'eurekabank'.","Listo: la base de la nube tiene el mashup."]
Bt = ["== Servidores .NET (TG1.4 y TG1.2)","","TG1.4 REST .NET : http://localhost:5081/swagger   (web: http://localhost:5090)","TG1.2 SOAP .NET : http://localhost:5082/WSEurekaBank?wsdl   (web: http://localhost:5091)","",
"TODO LISTO (.NET). Servidores usando la base eurekabank en Amazon RDS SQL Server (us-east-2)."]
for tg in ("TG1.4","TG1.2"):
    texto_a_imagen(A, f"{d}/capturas/{tg}/01_instalar_bd_nube.png"); texto_a_imagen(Bt, f"{d}/capturas/{tg}/05_servidor_en_nube.png")
