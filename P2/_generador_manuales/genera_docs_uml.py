"""Actualiza ERS, ECUD y Diccionario de datos de un proyecto (TG1.1 a TG1.4) con el mashup y la base en la nube.
Parte siempre de doc_base\\<TG>\\ (copia de los originales) y escribe sobre los archivos del proyecto.
Uso: python genera_docs_uml.py TG1.3"""
import copy
import glob
import os
import re
import shutil
import sys

import docx
from docx.oxml.ns import qn
from docx.shared import Emu
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
P2 = os.path.dirname(AQUI)
tg = sys.argv[1]
SOAP = tg in ("TG1.1", "TG1.2")
MOTOR = "MySQL" if tg in ("TG1.1", "TG1.3") else "SQL Server"
raiz = glob.glob(os.path.join(P2, tg + ".*"))[0]
base = os.path.join(AQUI, "doc_base", tg)
FECHA = "5 de diciembre del 2026"

if SOAP:
    OP_CONV, OP_PAGO, OP_AG = "la operación convertirMoneda", "la operación pagarQr", "la operación traerAgencias"
else:
    OP_CONV, OP_PAGO, OP_AG = "GET /api/conversion", "POST /api/pagos-qr", "GET /api/agencias"


def cel(c, texto):
    """Pone texto en una celda conservando el formato del primer fragmento."""
    ps = c.paragraphs
    p = ps[0]
    for extra in ps[1:]:
        extra._p.getparent().remove(extra._p)
    runs = p.runs
    if runs:
        runs[0].text = texto
        for r in runs[1:]:
            r._r.getparent().remove(r._r)
    else:
        p.add_run(texto)


def agregar_fila(tabla, textos):
    fila = copy.deepcopy(tabla.rows[-1]._tr)
    tabla._tbl.append(fila)
    nueva = tabla.rows[-1]
    for c, t in zip(nueva.cells, textos):
        cel(c, t)


def reemplazar_en(d, viejo, nuevo):
    cuerpo = list(d.paragraphs)
    for t in d.tables:
        for r in t.rows:
            for c in r.cells:
                cuerpo.extend(c.paragraphs)
    for p in cuerpo:
        if viejo in p.text:
            for r in p.runs:
                if viejo in r.text:
                    r.text = r.text.replace(viejo, nuevo)
            if viejo in p.text:     # el texto estaba partido en varios fragmentos
                t = p.text.replace(viejo, nuevo)
                for r in p.runs[1:]:
                    r._r.getparent().remove(r._r)
                p.runs[0].text = t


def tabla_con(d, encabezado):
    for t in d.tables:
        if t.rows and t.rows[0].cells[0].text.strip() == encabezado:
            return t
    return None


def parrafo(d, texto, estilo=None):
    for p in d.paragraphs:
        if p.text.strip().startswith(texto) and (estilo is None or p.style.name == estilo):
            return p
    return None


def ruta_doc(patron):
    return glob.glob(os.path.join(raiz, patron))[0]



def portada_y_titulos(d):
    """Cambia 'BDD LOCAL' por 'BDD NUBE Y MASHUP' y la fecha de la portada, solo en los parrafos mas internos (tambien en cuadros de texto)."""
    W = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"
    for p in d.element.body.iter(qn("w:p")):
        if p.findall(".//" + W + "p"):          # contiene parrafos anidados (cuadro de texto): se procesan ellos
            continue
        ts = list(p.iter(qn("w:t")))
        txt = "".join(t.text or "" for t in ts)
        nuevo = txt.replace("BDD LOCAL", "BDD NUBE Y MASHUP").replace("27/10/2026", "05/12/2026").replace("05/11/2026", "05/12/2026")
        if nuevo != txt and ts:
            ts[0].text = nuevo
            for t in ts[1:]:
                t.text = ""


def imagen_primera(d, png):
    """Reemplaza la primera imagen PNG del cuerpo (el diagrama de casos de uso) por la actualizada y ajusta su alto."""
    w, h2 = Image.open(png).size
    for e in d.element.body.iter(qn("a:blip")):
        rid = e.get(qn("r:embed"))
        parte = d.part.related_parts[rid]
        if parte.content_type == "image/png":
            parte._blob = open(png, "rb").read()
            drawing = e.getparent().getparent().getparent()
            for ext in drawing.iter(qn("wp:extent")):
                cx = int(ext.get("cx")); ext.set("cy", str(int(cx * h2 / w)))
            for ext in drawing.iter(qn("a:ext")):
                if ext.get("cx"):
                    cx = int(ext.get("cx")); ext.set("cy", str(int(cx * h2 / w)))
            return


def png_uc():
    return os.path.join(raiz, "01. UML", "03. DIAGRAMAS", "01_CASOS_DE_USO", "CasosDeUso_EurekaBank.png")


# ----------------------------------------------------------------------------------------- ERS
def tabla_hdr(d, *cab):
    for t in d.tables:
        if t.rows and [c.text.strip() for c in t.rows[0].cells][:len(cab)] == list(cab):
            return t
    return None


def h3_con(d, prefijo):
    for p in d.paragraphs:
        if p.style.name == "Heading 3" and p.text.startswith(prefijo):
            return p
    return None


def bloque_hasta_encabezado(inicio_el, parent, niveles=("Heading 1", "Heading 2", "Heading 3")):
    """Elementos desde inicio_el hasta justo antes del siguiente encabezado (de los niveles dados)."""
    els = [inicio_el]
    el = inicio_el.getnext()
    while el is not None and el.tag != qn("w:sectPr"):
        if el.tag == qn("w:p") and docx.text.paragraph.Paragraph(el, parent).style.name in niveles:
            break
        els.append(el)
        el = el.getnext()
    return els


RF_RICOS = [
    ("RF-12 Convertir moneda", ["RF-12", "Convertir moneda", "El sistema debe convertir montos entre monedas con la tasa del día de un servicio externo (Frankfurter).",
        "Monto, moneda de origen y moneda de destino", "Resultado, tasa, fecha y fuente de la tasa", "Resultado = monto × tasa del día; la tasa se guarda 15 minutos.",
        "Tasa no disponible", "Se cumple cuando el sistema devuelve el monto convertido con la tasa del día.", "Media", "CU-12"]),
    ("RF-13 Pagar con código QR", ["RF-13", "Pagar con código QR", "El sistema debe permitir pagar a un comercio con un código QR, convirtiendo la moneda si es necesario y sin cobrar dos veces el mismo pago.",
        "Código QR, cuenta de origen, monto y clave de idempotencia", "Comprobante del pago", "Una sola transacción; la misma clave devuelve el mismo pago; sin saldo no se paga.",
        "Saldo insuficiente; Código QR no válido", "Se cumple cuando las dos cuentas quedan actualizadas y el pago queda registrado una sola vez.", "Alta", "CU-13"]),
    ("RF-14 Consultar agencias y rutas", ["RF-14", "Consultar agencias y rutas", "El sistema debe mostrar las agencias en un mapa y calcular las rutas hasta ellas desde la ubicación del cliente.",
        "Ubicación del cliente (opcional) y agencia elegida", "Lista y mapa de agencias; rutas con distancia y tiempo", "Solo agencias ACTIVAS; hasta dos rutas (más rápida y más corta).",
        "Sin agencias para mostrar; No se pudo calcular la ruta", "Se cumple cuando se ven las agencias en el mapa y al menos una ruta con su distancia y tiempo.", "Media", "CU-14, CU-15"]),
]


def ers_rico(d):
    h = h3_con(d, "RF-11")
    bloque = bloque_hasta_encabezado(h._p, h._parent)
    ultimo = bloque[-1]
    for titulo, fila in RF_RICOS:
        nuevos = [copy.deepcopy(e) for e in bloque]
        for e in nuevos:
            ultimo.addnext(e)
            ultimo = e
        hp = docx.text.paragraph.Paragraph(nuevos[0], h._parent)
        for r in hp.runs[1:]:
            r._r.getparent().remove(r._r)
        hp.runs[0].text = titulo
        for e in nuevos:
            if e.tag == qn("w:tbl"):
                tb = docx.table.Table(e, h._parent)
                for r_, t_ in zip(tb.rows, fila):
                    cel(r_.cells[1], t_)
            elif e.tag == qn("w:p"):
                pp = docx.text.paragraph.Paragraph(e, h._parent)
                if pp.style.name == "Caption":
                    for r in pp.runs:
                        if "RF-11" in r.text:
                            r.text = r.text.replace("RF-11", fila[0])
    t = tabla_hdr(d, "Código", "Categoría", "Requisito")
    if t is not None:
        for fila in t.rows:
            if "base de datos local" in fila.cells[2].text:
                cel(fila.cells[2], f"Toda la información se guarda en una base de datos {MOTOR} alojada en Amazon RDS (nube).")
        agregar_fila(t, ["RNF-10", "Nube", f"La base de datos está en Amazon RDS ({MOTOR}); la clave de acceso no se guarda en el código ni en los archivos."])
        agregar_fila(t, ["RNF-11", "Disponibilidad", "Si un servicio externo falla (tasas, mapa o rutas), las operaciones del banco siguen funcionando y se avisa del problema."])
    t = tabla_hdr(d, "Tabla", "Propósito")
    if t is not None:
        agregar_fila(t, ["agencia", "Agencias del banco que se muestran en el mapa."])
        agregar_fila(t, ["establecimiento", "Comercios que cobran con código QR."])
        agregar_fila(t, ["codigo_qr", "Código QR que identifica a un comercio."])
        agregar_fila(t, ["pago_qr", "Pagos hechos con QR, con la clave que evita cobrar dos veces."])
    t = tabla_hdr(d, "Requisito", "Caso de uso")
    if t is not None:
        agregar_fila(t, ["RF-12", "CU-12", "Conversión con la tasa de Frankfurter (prueba con tasa simulada y real)"])
        agregar_fila(t, ["RF-13", "CU-13", "Pago en la misma moneda y entre monedas, pago repetido y saldo insuficiente"])
        agregar_fila(t, ["RF-14", "CU-14, CU-15", "Agencias y rutas verificadas en navegador y emulador"])
    t = tabla_hdr(d, "Caso de uso", "Resumen")
    if t is not None:
        agregar_fila(t, ["CU-12. Convertir moneda", "Convierte un monto entre dos monedas con la tasa del día de Frankfurter."])
        agregar_fila(t, ["CU-13. Pagar con código QR", "Paga a un comercio leyendo su QR: debita al cliente, acredita al comercio y guarda el pago."])
        agregar_fila(t, ["CU-14. Consultar agencias", "Muestra las agencias activas en una lista y en un mapa."])
        agregar_fila(t, ["CU-15. Calcular ruta a una agencia", "Calcula las rutas más rápida y más corta desde la ubicación del cliente hasta una agencia."])
    t = tabla_hdr(d, "Interfaz", "Descripción")
    if t is not None:
        agregar_fila(t, ["Servicios externos", "Frankfurter (tasas de cambio), OpenStreetMap (mapa) y OSRM (rutas), por Internet."])
    t = tabla_hdr(d, "Regla", "Detalle")
    if t is not None:
        agregar_fila(t, ["Conversión", "Resultado = monto × tasa del día; se muestran la fecha y la fuente de la tasa."])
        agregar_fila(t, ["Pago QR", "Solo con código ACTIVO y cuenta de origen ACTIVA con saldo suficiente; se aplica en una sola transacción."])
        agregar_fila(t, ["Idempotencia", "Repetir un pago con la misma clave devuelve el pago ya registrado y no cobra de nuevo."])
        agregar_fila(t, ["Agencias", "Solo se muestran las agencias ACTIVAS; la ubicación del cliente es opcional."])


def ers():
    arch = glob.glob(os.path.join(base, "ERS_*.docx"))[0]
    destino = ruta_doc("01. UML/01. ERS/ERS_*.docx")
    d = docx.Document(arch)
    if h3_con(d, "RF-11") is not None:
        reemplazar_en(d, "la base de datos local", f"la base de datos {MOTOR} en Amazon RDS (nube)")
        ers_rico(d)
        portada_y_titulos(d)
        imagen_primera(d, png_uc())
        d.save(destino)
        print("ERS (completo) ok", os.path.basename(destino))
        return
    reemplazar_en(d, "la base de datos local", f"la base de datos {MOTOR} en Amazon RDS (nube)")
    reemplazar_en(d, "Toda la información debe guardarse en una base de datos local.", f"Toda la información debe guardarse en una base de datos {MOTOR} alojada en Amazon RDS.")
    t = tabla_con(d, "Código")
    if t is not None:
        agregar_fila(t, ["RF-08", "El sistema debe convertir montos entre monedas con la tasa del día de un servicio externo (Frankfurter)."])
        agregar_fila(t, ["RF-09", "El sistema debe permitir pagar a un comercio con un código QR, convirtiendo la moneda si es necesario, sin cobrar dos veces el mismo pago."])
        agregar_fila(t, ["RF-10", "El sistema debe mostrar las agencias en un mapa y calcular las rutas hasta ellas desde la ubicación del cliente."])
        agregar_fila(t, ["RNF-06", f"La base de datos debe estar en Amazon RDS ({MOTOR}); la clave de acceso no debe guardarse en el código ni en los archivos."])
        agregar_fila(t, ["RNF-07", "Si un servicio externo falla (tasas, mapa o rutas), las operaciones del banco deben seguir funcionando y el sistema debe avisar del problema."])
    t = tabla_con(d, "Caso de uso")
    if t is not None:
        agregar_fila(t, ["CU-07. Convertir moneda", "Convierte un monto entre dos monedas con la tasa del día de Frankfurter."])
        agregar_fila(t, ["CU-08. Pagar con código QR", "Paga a un comercio leyendo su QR: debita al cliente, acredita al comercio y guarda el pago."])
        agregar_fila(t, ["CU-09. Consultar agencias", "Muestra las agencias activas en una lista y en un mapa."])
        agregar_fila(t, ["CU-10. Calcular ruta a una agencia", "Calcula las rutas más rápida y más corta desde la ubicación del cliente hasta una agencia."])
    t = tabla_con(d, "Regla")
    if t is not None:
        agregar_fila(t, ["Conversión", "Resultado = monto × tasa del día; se muestran la fecha y la fuente de la tasa."])
        agregar_fila(t, ["Pago QR", "Solo con código ACTIVO y cuenta de origen ACTIVA con saldo suficiente; se aplica en una sola transacción."])
        agregar_fila(t, ["Idempotencia", "Repetir un pago con la misma clave devuelve el pago ya registrado y no cobra de nuevo."])
        agregar_fila(t, ["Agencias", "Solo se muestran las agencias ACTIVAS; la ubicación del cliente es opcional."])
    portada_y_titulos(d)
    imagen_primera(d, png_uc())
    d.save(destino)
    print("ERS ok", os.path.basename(destino))


# ----------------------------------------------------------------------------------------- ECUD
CU = [
    ("CU-07 Convertir moneda", "Convierte un monto de una moneda a otra con la tasa del día de Frankfurter.", "Frankfurter (servicio externo de tasas de cambio)",
     "Sesión iniciada y conexión a Internet.",
     f"1. El empleado elige el monto y las monedas de origen y destino (o toma el saldo de una cuenta). 2. El cliente llama a {OP_CONV}. 3. El servidor consulta la tasa a Frankfurter y la guarda 15 minutos. 4. Se muestra el resultado con la tasa, la fecha y la fuente.",
     "Si Frankfurter no responde, el servidor reintenta y usa la última tasa guardada si tiene menos de 24 horas, marcando la respuesta como desactualizada; si no hay tasa devuelve un mensaje de error.",
     "No se modifica ninguna cuenta."),
    ("CU-08 Pagar con código QR", "Paga a un comercio con su código QR: se debita la cuenta del cliente, se acredita la del comercio y se guarda el pago (con conversión de moneda si difieren).", "Frankfurter (servicio externo de tasas de cambio)",
     "Sesión iniciada, código QR ACTIVO y cuenta de origen ACTIVA con saldo suficiente.",
     f"1. El empleado lee el QR (cámara o foto) o elige un comercio de demostración. 2. Elige la cuenta de origen y el monto en la moneda del comercio. 3. El cliente llama a {OP_PAGO} con una clave de idempotencia. 4. El servidor busca un pago con esa clave; si existe, lo devuelve como repetido. 5. Convierte con la tasa del día si las monedas difieren. 6. En una sola transacción debita, acredita y guarda el pago. 7. Se muestra el comprobante.",
     "Saldo insuficiente, QR inactivo o cuentas iguales: se rechaza con un mensaje, sin cambios en las cuentas y sin registrar el pago.",
     "Las dos cuentas quedan actualizadas y el pago queda registrado en la tabla pago_qr."),
    ("CU-09 Consultar agencias", "Muestra las agencias activas con su dirección y horario, en una lista y en un mapa.", "OpenStreetMap (mapa)",
     "Sesión iniciada.",
     f"1. El empleado abre la sección Agencias. 2. El cliente llama a {OP_AG}. 3. Las agencias se dibujan en el mapa y en la lista, que se puede filtrar por nombre o ciudad.",
     "Si no hay agencias activas, la lista queda vacía.",
     "No se modifica ningún dato."),
    ("CU-10 Calcular ruta a una agencia", "Calcula las rutas más rápida y más corta desde la ubicación del cliente hasta una agencia.", "OSRM (cálculo de rutas) y OpenStreetMap (mapa)",
     "Sesión iniciada y una agencia elegida.",
     "1. El empleado usa su ubicación o la marca en el mapa. 2. Elige una agencia. 3. El cliente pide las rutas a OSRM. 4. Se dibujan hasta dos rutas con su distancia y tiempo.",
     "Sin permiso de ubicación, el punto se marca a mano en el mapa; si OSRM no responde se muestra la distancia en línea recta.",
     "No se modifica ningún dato."),
]


PASOS = {
    "CU-12": [("Empleado", "Elige el monto y las monedas (o toma el saldo de una cuenta)."), ("Cliente", f"Llama a {OP_CONV}."),
              ("Servidor", "Consulta la tasa del día a Frankfurter y la guarda 15 minutos."), ("Servidor", "Calcula monto × tasa y devuelve el resultado con la fecha y la fuente."),
              ("Cliente", "Muestra el resultado.")],
    "CU-13": [("Empleado", "Lee el QR con la cámara, sube su foto o elige un comercio de demostración."), ("Empleado", "Elige la cuenta de origen y el monto."),
              ("Cliente", f"Llama a {OP_PAGO} con una clave de idempotencia."), ("Servidor", "Busca un pago con la misma clave; si existe, lo devuelve marcado como repetido."),
              ("Servidor", "Convierte con la tasa del día si las monedas difieren."), ("Servidor", "En una sola transacción debita el origen, acredita al comercio y guarda el pago."),
              ("Cliente", "Muestra el comprobante.")],
    "CU-14": [("Empleado", "Abre la sección Agencias."), ("Cliente", f"Llama a {OP_AG}."), ("Servidor", "Devuelve las agencias activas con coordenadas, dirección y horario."),
              ("Cliente", "Dibuja las agencias en el mapa y en la lista; el empleado puede filtrarlas por nombre o ciudad.")],
    "CU-15": [("Empleado", "Usa su ubicación o la marca en el mapa."), ("Empleado", "Elige una agencia."), ("Cliente", "Pide las rutas a OSRM."),
              ("Cliente", "Dibuja hasta dos rutas (más rápida y más corta) con distancia y tiempo.")],
}
DATOS = {
    "CU-12": ["Monto, moneda de origen y moneda de destino", "Resultado, tasa, fecha y fuente de la tasa", "Resultado = monto × tasa del día; la tasa se guarda 15 minutos.", "Tasa no disponible", "RF-12, RNF-11", "Ninguna"],
    "CU-13": ["Código QR, cuenta de origen, monto y clave de idempotencia", "Comprobante del pago", "Una sola transacción; la misma clave devuelve el mismo pago; sin saldo no se paga.", "Saldo insuficiente; Código QR no válido", "RF-13, RNF-07, RNF-10", "establecimiento, codigo_qr, pago_qr, cuenta"],
    "CU-14": ["Sesión iniciada", "Lista de agencias activas", "Solo agencias ACTIVAS.", "Sin agencias para mostrar", "RF-14", "agencia"],
    "CU-15": ["Ubicación del cliente y agencia elegida", "Rutas con distancia y tiempo", "Hasta dos rutas; sin permiso de ubicación se marca a mano en el mapa.", "No se pudo calcular la ruta", "RF-14, RNF-11", "Ninguna"],
}


def ecud_rico(d):
    h = [p for p in d.paragraphs if p.style.name == "Heading 2" and p.text.startswith("CU-11")][0]
    bloque = bloque_hasta_encabezado(h._p, h._parent, niveles=("Heading 1", "Heading 2"))
    ultimo = bloque[-1]
    for k, (titulo, desc, sec, pre, flujo, alt, post) in enumerate(CU):
        codigo = f"CU-{12 + k}"
        titulo = f"{codigo} " + titulo.split(" ", 1)[1]
        nuevos = [copy.deepcopy(e) for e in bloque]
        for e in nuevos:
            ultimo.addnext(e)
            ultimo = e
        hp = docx.text.paragraph.Paragraph(nuevos[0], h._parent)
        for r in hp.runs[1:]:
            r._r.getparent().remove(r._r)
        hp.runs[0].text = titulo
        tablas = [e for e in nuevos if e.tag == qn("w:tbl")]
        tb = docx.table.Table(tablas[0], h._parent)
        datos = {"Nombre": titulo.split(" ", 1)[1], "Fecha": FECHA, "Descripción": desc, "Actor principal": "Empleado (cajero)",
                 "Actores secundarios": sec, "Precondiciones": pre, "Flujo normal": flujo, "Flujo alternativo": alt, "Postcondiciones": post}
        for fila in tb.rows:
            kk = fila.cells[0].text.strip()
            if kk in datos:
                cel(fila.cells[1], datos[kk])
        tp = docx.table.Table(tablas[1], h._parent)
        while len(tp.rows) > 2:
            tp._tbl.remove(tp.rows[-1]._tr)
        for _ in PASOS[codigo][1:]:
            tp._tbl.append(copy.deepcopy(tp.rows[1]._tr))
        for i, (quien, accion) in enumerate(PASOS[codigo]):
            cel(tp.rows[i + 1].cells[0], str(i + 1)); cel(tp.rows[i + 1].cells[1], quien); cel(tp.rows[i + 1].cells[2], accion)
        td = docx.table.Table(tablas[2], h._parent)
        for fila, valor in zip(td.rows[1:], DATOS[codigo]):
            cel(fila.cells[1], valor)
        for e in nuevos:
            if e.tag == qn("w:p"):
                pp = docx.text.paragraph.Paragraph(e, h._parent)
                if pp.style.name == "Caption":
                    for r in pp.runs:
                        if "CU-11" in r.text:
                            r.text = r.text.replace("CU-11", codigo)


def ecud():
    arch = glob.glob(os.path.join(base, "ECUD_*.docx"))[0]
    destino = ruta_doc("01. UML/02. ECUD/ECUD_*.docx")
    d = docx.Document(arch)
    cuerpo = d.element.body
    rico = any(p.style.name == "Heading 2" and p.text.startswith("CU-11") for p in d.paragraphs)
    # bloque del CU-06 (encabezado, 'Descripción Caso de Uso', tabla, párrafo vacío)
    h = [p for p in d.paragraphs if p.style.name == "Heading 2" and p.text.startswith("CU-06")][0]
    els = []
    el = h._p
    for _ in range(4):
        els.append(el)
        el = el.getnext()
    ultimo = els[-1]
    if rico:
        ecud_rico(d)
    for (titulo, desc, sec, pre, flujo, alt, post) in ([] if rico else CU):
        nuevos = [copy.deepcopy(e) for e in els]
        for e in nuevos:
            ultimo.addnext(e)
            ultimo = e
        hp = docx.text.paragraph.Paragraph(nuevos[0], h._parent)
        for r in hp.runs[1:]:
            r._r.getparent().remove(r._r)
        hp.runs[0].text = titulo
        tb = docx.table.Table(nuevos[2], h._parent)
        datos = {"Nombre": titulo.split(" ", 1)[1], "Fecha": FECHA, "Descripción": desc, "Actor principal": "Empleado (cajero)",
                 "Actores secundarios": sec, "Precondiciones": pre, "Flujo normal": flujo, "Flujo alternativo": alt, "Postcondiciones": post}
        for fila in tb.rows:
            k = fila.cells[0].text.strip()
            if k in datos:
                cel(fila.cells[1], datos[k])
    # secuencia del pago con QR (copia de la sección de la transferencia)
    hs = [p for p in d.paragraphs if p.style.name == "Heading 1" and p.text.startswith("Secuencia")][0]
    bloque = []
    el = hs._p
    while el is not None:
        bloque.append(el)
        sig = el.getnext()
        if sig is None or (sig.tag == qn("w:p") and docx.text.paragraph.Paragraph(sig, hs._parent).style.name == "Heading 1"):
            break
        el = sig
    ultimo_bloque = bloque[-1]
    png = os.path.join(raiz, "01. UML", "03. DIAGRAMAS", "03_SECUENCIA", "Secuencia_PagoQR.png")
    nuevos = [copy.deepcopy(e) for e in bloque]
    for e in nuevos:
        ultimo_bloque.addnext(e)
        ultimo_bloque = e
    ph = docx.text.paragraph.Paragraph(nuevos[0], hs._parent)
    ph.runs[0].text = "Secuencia de un pago con QR"
    for r in ph.runs[1:]:
        r._r.getparent().remove(r._r)
    for e in nuevos[1:]:
        p = docx.text.paragraph.Paragraph(e, hs._parent)
        if e.findall(".//" + qn("w:drawing")):
            rid, _img = d.part.get_or_add_image(png)
            for blip in e.iter(qn("a:blip")):
                blip.set(qn("r:embed"), rid)
            w, h2 = Image.open(png).size
            for ext in e.iter(qn("wp:extent")):
                cx = int(ext.get("cx")); ext.set("cy", str(int(cx * h2 / w)))
            for ext in e.iter(qn("a:ext")):
                if ext.get("cx"):
                    cx = int(ext.get("cx")); ext.set("cy", str(int(cx * h2 / w)))
        if p.style.name == "Caption":
            for r in p.runs:
                if "transferencia" in r.text:
                    r.text = r.text.replace("registrar una transferencia", "pagar con código QR")
    portada_y_titulos(d)
    imagen_primera(d, png_uc())
    d.save(destino)
    print("ECUD ok", os.path.basename(destino))


# ----------------------------------------------------------------------------------------- DICCIONARIO
def tipos():
    v = "NVARCHAR" if MOTOR == "SQL Server" else "VARCHAR"
    entero_pk = "INT IDENTITY" if MOTOR == "SQL Server" else "INT AUTO_INCREMENT"
    return v, entero_pk


def diccionario():
    arch = glob.glob(os.path.join(base, "Diccionario*.docx"))[0]
    destino = ruta_doc("05. DOCUMENTACION/01. DICCIONARIO DE DATOS/Diccionario*.docx")
    d = docx.Document(arch)
    v, ipk = tipos()
    tablas = [
        ("agencia", "Agencias del banco que se muestran en el mapa.", [
            ("cod_agencia", "CHAR(6)", "PK", "Código de la agencia"), ("nombre", f"{v}(80)", "", "Nombre de la agencia"),
            ("direccion", f"{v}(120)", "", "Dirección"), ("ciudad", f"{v}(40)", "", "Ciudad"), ("telefono", f"{v}(20)", "", "Teléfono (opcional)"),
            ("horario", f"{v}(80)", "", "Horario de atención (opcional)"), ("servicios", f"{v}(200)", "", "Servicios que ofrece (opcional)"),
            ("latitud", "DECIMAL(9,6)", "", "Latitud entre -90 y 90"), ("longitud", "DECIMAL(9,6)", "", "Longitud entre -180 y 180"),
            ("estado", f"{v}(15)", "", "ACTIVA o INACTIVA; solo las activas se muestran")]),
        ("establecimiento", "Comercios que cobran con código QR.", [
            ("cod_establecimiento", "CHAR(4)", "PK", "Código del comercio"), ("nombre", f"{v}(80)", "", "Nombre del comercio"),
            ("cod_cuenta", "CHAR(8)", "FK", "Cuenta donde el comercio recibe los pagos (cuenta.cod_cuenta)"), ("estado", f"{v}(15)", "", "ACTIVO o INACTIVO")]),
        ("codigo_qr", "Código QR que identifica a un comercio.", [
            ("token", "CHAR(36)", "PK", "Identificador único que se codifica en el QR"), ("cod_establecimiento", "CHAR(4)", "FK", "Comercio al que pertenece (establecimiento)"),
            ("estado", f"{v}(15)", "", "ACTIVO o INACTIVO"), ("fecha_creacion", "DATE", "", "Fecha en que se generó el código")]),
        ("pago_qr", "Pagos hechos con código QR, con la clave que evita cobrar dos veces.", [
            ("id_pago", ipk, "PK", "Número del pago"), ("clave_idempotencia", f"{v}(64)", "UQ", "Clave única: repetirla devuelve el pago ya hecho"),
            ("token", "CHAR(36)", "FK", "Código QR usado (codigo_qr)"), ("cod_establecimiento", "CHAR(4)", "FK", "Comercio que cobra (establecimiento)"),
            ("cuenta_origen", "CHAR(8)", "FK", "Cuenta que paga (cuenta)"), ("cuenta_destino", "CHAR(8)", "FK", "Cuenta que recibe (cuenta)"),
            ("importe_origen", "DECIMAL(12,2)", "", "Monto debitado en la moneda de la cuenta origen; mayor a 0"), ("moneda_origen", "CHAR(3)", "", "Moneda de la cuenta origen (ISO)"),
            ("importe_destino", "DECIMAL(12,2)", "", "Monto acreditado en la moneda de la cuenta destino; mayor a 0"), ("moneda_destino", "CHAR(3)", "", "Moneda de la cuenta destino (ISO)"),
            ("tasa", "DECIMAL(18,8)", "", "Tasa de cambio aplicada (1 si las monedas son iguales)"), ("cod_empleado", "CHAR(4)", "FK", "Empleado que registra el pago (empleado)"),
            ("fecha_hora", "DATETIME", "", "Fecha y hora del pago"), ("estado", f"{v}(15)", "", "EXITOSO u otro estado")]),
    ]
    # bloque modelo: encabezado 'Tabla moneda' + lo que sigue hasta el próximo encabezado 2
    hs = [p for p in d.paragraphs if p.style.name == "Heading 2" and p.text.strip() == "Tabla intento_acceso"][0]
    bloque = []
    el = hs._p
    while True:
        bloque.append(el)
        sig = el.getnext()
        if sig is None or sig.tag == qn("w:sectPr"):
            break
        if sig.tag == qn("w:p") and docx.text.paragraph.Paragraph(sig, hs._parent).style.name.startswith("Heading"):
            break
        el = sig
    ultimo = bloque[-1]
    for nombre, descr, filas in tablas:
        nuevos = [copy.deepcopy(e) for e in bloque]
        for e in nuevos:
            ultimo.addnext(e)
            ultimo = e
        hp = docx.text.paragraph.Paragraph(nuevos[0], hs._parent)
        for r in hp.runs[1:]:
            r._r.getparent().remove(r._r)
        hp.runs[0].text = f"Tabla {nombre}"
        for e in nuevos[1:]:
            if e.tag == qn("w:tbl"):
                tb = docx.table.Table(e, hs._parent)
                while len(tb.rows) > 2:
                    tb._tbl.remove(tb.rows[-1]._tr)
                for f in filas[1:]:
                    tb._tbl.append(copy.deepcopy(tb.rows[1]._tr))
                for i, f in enumerate(filas):
                    for c, t in zip(tb.rows[i + 1].cells, f):
                        cel(c, t)
            else:
                p = docx.text.paragraph.Paragraph(e, hs._parent)
                if p.style.name == "Caption":
                    for r in p.runs:
                        if "intento_acceso" in r.text:
                            r.text = r.text.replace("intento_acceso", nombre)
                if p.text.strip() and p.style.name == "Normal" and "intento" in p.text.lower():
                    for r in p.runs[1:]:
                        r._r.getparent().remove(r._r)
                    p.runs[0].text = descr
    # relaciones
    t = tabla_con(d, "Tabla hija") or tabla_con(d, "Tabla")
    rel = None
    for tb in d.tables:
        if tb.rows and len(tb.columns) in (3, 4) and "cuenta" in " ".join(c.text for c in tb.rows[1].cells).lower() and tb.rows[0].cells[0].text.strip().lower().startswith("tabla"):
            rel = tb
    if rel is not None:
        n = len(rel.columns)
        def fila(h, p_, col):
            return [h, p_, col] if n == 3 else [h, p_, col, "Muchos a uno"][:n]
        for h, p_, col in (("establecimiento", "cuenta", "cod_cuenta"), ("codigo_qr", "establecimiento", "cod_establecimiento"), ("pago_qr", "codigo_qr", "token"),
                           ("pago_qr", "establecimiento", "cod_establecimiento"), ("pago_qr", "cuenta", "cuenta_origen y cuenta_destino"), ("pago_qr", "empleado", "cod_empleado")):
            agregar_fila(rel, fila(h, p_, col))
    # imagen del modelo entidad-relación
    png = os.path.join(raiz, "02. MER", "03. FISICO", "MER_Fisico_EurekaBank.png")
    w, h2 = Image.open(png).size
    for e in d.element.body.iter(qn("a:blip")):
        rid = e.get(qn("r:embed"))
        parte = d.part.related_parts[rid]
        if parte.content_type == "image/png":
            parte._blob = open(png, "rb").read()
            drawing = e.getparent().getparent().getparent()
            for ext in drawing.iter(qn("wp:extent")):
                cx = int(ext.get("cx")); ext.set("cy", str(int(cx * h2 / w)))
            for ext in drawing.iter(qn("a:ext")):
                if ext.get("cx"):
                    cx = int(ext.get("cx")); ext.set("cy", str(int(cx * h2 / w)))
            break
    portada_y_titulos(d)
    d.save(destino)
    print("Diccionario ok", os.path.basename(destino))


for f in (ers, ecud, diccionario):
    try:
        f()
    except Exception as ex:
        import traceback
        traceback.print_exc()
