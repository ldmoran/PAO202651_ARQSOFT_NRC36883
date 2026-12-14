"""Crea plantilla_manual.docx a partir del Word del grupo 20: conserva solo la portada (con su borde y el estilo) y los estilos."""
import glob
import os
import sys

import docx
from docx.oxml.ns import qn

origen = sys.argv[1] if len(sys.argv) > 1 else glob.glob(
    r"C:\Users\User\AppData\Local\Temp\claude\3d7b6f1ad712f7ed\a76c07fa-4df6-4882-8be3-d6f3be42bcb9\scratchpad\gr01\*\04. DOCUMENTACI*\*.docx")[0]
destino = os.path.join(os.path.dirname(os.path.abspath(__file__)), "plantilla_manual.docx")
d = docx.Document(origen)
body = d.element.body
hijos = list(body)
sect = body.find(qn("w:sectPr"))
for h in hijos[1:]:
    if h is not sect:
        body.remove(h)
# quita las imagenes que ya no se usan (el Word original pesa 13 MB)
xml = body.xml
for rid, rel in list(d.part.rels.items()):
    if "image" in rel.reltype and f'"{rid}"' not in xml:
        d.part.drop_rel(rid)
d.save(destino)
print("plantilla:", destino, round(os.path.getsize(destino) / 1024), "KB")
