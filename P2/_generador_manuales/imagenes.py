"""Convierte texto de consola (salida real de comandos) en una imagen estilo terminal para el manual."""
import os
import textwrap

from PIL import Image, ImageDraw, ImageFont

FUENTE = r"C:\Windows\Fonts\consola.ttf"


def texto_a_imagen(lineas, ruta, titulo="Windows PowerShell", ancho_car=118, max_lineas=60, tam=15):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    envueltas = []
    for l in lineas:
        l = l.replace("\t", "    ").rstrip()
        envueltas.extend(textwrap.wrap(l, ancho_car, replace_whitespace=False, drop_whitespace=False) or [""])
    if len(envueltas) > max_lineas:
        envueltas = envueltas[:max_lineas // 2] + ["  ..."] + envueltas[-(max_lineas // 2 - 1):]
    f = ImageFont.truetype(FUENTE, tam)
    alto_l = tam + 5
    ancho = int(ancho_car * (tam * 0.55)) + 40
    alto = alto_l * len(envueltas) + 80
    im = Image.new("RGB", (ancho, alto), (12, 12, 12))
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, ancho, 34], fill=(32, 32, 32))
    d.text((14, 8), titulo, font=ImageFont.truetype(FUENTE, 14), fill=(220, 220, 220))
    y = 50
    for l in envueltas:
        color = (204, 204, 204)
        bajo = l.lower()
        if "error" in bajo and "0 errores" not in bajo and "con error:     0" not in bajo and "failures: 0" not in bajo and "errors: 0" not in bajo:
            color = (241, 76, 76)
        elif any(k in bajo for k in ("correctas", "build success", "tests run:", "superado", "passed", "ok")):
            color = (78, 201, 111)
        d.text((20, y), l, font=f, fill=color)
        y += alto_l
    im.save(ruta)
    return ruta
