"""Ejecuta las pruebas automatizadas del servidor de un proyecto y guarda la salida real como captura 04_pruebas_servidor.png.
Uso: python captura_pruebas.py TG1.4"""
import glob
import os
import re
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from imagenes import texto_a_imagen  # noqa: E402

AQUI = os.path.dirname(os.path.abspath(__file__))
P2 = os.path.dirname(AQUI)
tg = sys.argv[1]
raiz = glob.glob(os.path.join(P2, tg + "*"))[0]

if tg == "TG1.4":
    cwd = os.path.join(raiz, "04. SERVIDOR", "API_EurekaBank_RESTDOTNET_GR07.Pruebas")
    cmd = ["dotnet", "test"]
elif tg == "TG1.2":
    cwd = os.path.join(raiz, "04. SERVIDOR", "WS_EurekaBank_SOAPDOTNET_GR07", "WS_EurekaBank_SOAPDOTNET_GR07.Pruebas")
    cmd = ["dotnet", "test"]
elif tg == "TG1.3":
    cwd = os.path.join(raiz, "04. SERVIDOR", "REST_EurekaBank_Java_GR07")
    cmd = ["cmd", "/c", "mvn", "test", "-B"]
else:
    cwd = os.path.join(raiz, "04. SERVIDOR", "WS_EurekaBank_SOAPJAVA_GR07")
    cmd = ["cmd", "/c", "mvn", "test", "-B"]

r = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=900)
salida = (r.stdout or "") + (r.stderr or "")
lineas = [l for l in salida.replace("\r", "").split("\n")]
if cmd[0] == "dotnet":
    util = [l for l in lineas if re.search(r"(Serie de pruebas|archivos de prueba|Correctas|Con error|Superado|Failed|Passed)", l)]
    util = [("Serie de pruebas para " + l.split(chr(92))[-1]) if "Serie de pruebas" in l else l for l in util]
    cabecera = "PS " + cwd.split("04. SERVIDOR\\")[1] + "> dotnet test"
else:
    util = [l for l in lineas if re.search(r"(Tests run:|BUILD|Total time|Running ec)", l)]
    util = [re.sub(r"\[INFO\] ", "", l) for l in util]
    cabecera = "PS " + cwd.split("04. SERVIDOR\\")[1] + "> mvn test"
if not util:
    util = lineas[-25:]
total = [l for l in util if "Tests run:" in l and "Failures" in l]
ruta = os.path.join(AQUI, "capturas", tg, "04_pruebas_servidor.png")
texto_a_imagen([cabecera, ""] + util, ruta, titulo="Pruebas automatizadas del servidor", max_lineas=45)
print(tg, "returncode", r.returncode, "->", ruta)
print("\n".join(util[-6:]))
