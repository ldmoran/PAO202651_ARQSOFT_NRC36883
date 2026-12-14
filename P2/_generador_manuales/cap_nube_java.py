import subprocess, json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from imagenes import texto_a_imagen
B = "http://localhost:8080/REST_EurekaBank_Java_GR07/api/"
def get(u): return json.loads(subprocess.run(["curl","-s",B+u],capture_output=True).stdout.decode("utf-8"))
c = get("cuentas"); p = get("pagos-qr")
L = ["PS> curl " + B + "cuentas   (servidor conectado a Amazon RDS MySQL)", ""]
L += [f'{x["codigo"]}  {x["nombreCliente"]:<28} {x["moneda"]:<8} {x["saldo"]:>10.2f}  {x["estado"]}' for x in c]
L2 = ["PS> curl " + B + "pagos-qr   (pagos guardados en Amazon RDS MySQL)", ""]
L2 += [f'#{x["id"]}  {x["fecha"]}  {x["cuentaOrigen"]} -> {x["cuentaDestino"]}  {x["importeOrigen"]:.2f} {x["monedaOrigen"]}  {x["estado"]}  {x["establecimiento"]}' for x in p]
for tg in ("TG1.3","TG1.1"):
    d = os.path.join(os.path.dirname(os.path.abspath(__file__)),"capturas",tg)
    texto_a_imagen(L, os.path.join(d,"40_prueba_nube_cuentas.png"))
    texto_a_imagen(L2, os.path.join(d,"41_prueba_nube_pago.png"))
print("ok")
