"""Uso: python genera.py TG1.4   ->  crea el manual Word en <proyecto>/05. DOCUMENTACION/ y lista las capturas pendientes."""
import os
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from contenido import construir, proyecto  # noqa: E402
from proyectos import CONFIGS  # noqa: E402

tg = sys.argv[1]
cfg = CONFIGS[tg]()
m = construir(cfg)
raiz = proyecto(tg)
nombre = {"TG1.1": "SOAP_JAVA", "TG1.2": "SOAP_DOTNET", "TG1.3": "RESTFUL_JAVA", "TG1.4": "RESTFUL_DOTNET"}[tg]
destino = os.path.join(raiz, "05. DOCUMENTACION", f"MANUAL_EUREKABANK_{nombre}_NUBE_MASHUP_GR07.docx")
m.guardar(destino)
ps = os.path.join(os.path.dirname(os.path.abspath(__file__)), "actualiza_y_pdf.ps1")
if "--sin-word" not in sys.argv:
    print(subprocess.run(["powershell", "-NoProfile", "-File", ps, "-Docx", destino], capture_output=True, text=True).stdout.strip())
print("Word:", destino)
print("Figuras:", m.nfig, "Tablas:", m.ntab, "Capturas pendientes:", len(m.pendientes))
for n, pie, ruta in m.pendientes:
    print("  - Figura", n, "->", os.path.basename(ruta) if ruta else "(sin ruta)", "|", pie)
