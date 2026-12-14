"""Actualiza la presentacion de cada proyecto (TG1.1 a TG1.4) con la base en la nube y el mashup.
Respeta el formato institucional de la presentacion original (se clonan sus diapositivas, con el menu lateral y la tipografia).
Uso: python genera_ppt.py TG1.3
La presentacion original se guarda una sola vez en ppt_base\\<TG>.pptx y siempre se parte de esa copia (se puede repetir sin acumular diapositivas)."""
import copy
import glob
import os
import re
import shutil
import sys

from PIL import Image
from pptx import Presentation
from pptx.util import Emu

AQUI = os.path.dirname(os.path.abspath(__file__))
P2 = os.path.dirname(AQUI)
CAP = os.path.join(AQUI, "capturas")
PR_MYSQL = os.path.join(P2, "PR2.1. CREAR_BDD_MySQL_AWS_GR07", "EVIDENCIAS")
PR_SQL = os.path.join(P2, "PR2.2. CREAR_BDD_SQL_AWS_GR07", "EVIDENCIAS")

CFG = {
    "TG1.1": dict(tit="SOAP JAVA CON BDD EN AWS Y MASHUP", motor="MySQL", rds="eurekabank-mysql", java=True, soap=True,
                  que="un servicio SOAP en Java (Jakarta EE 10, JAX-WS) desplegado en Payara", nombre="SOAP Java",
                  nuevo="EurekaBank SOAP Java con BDD NUBE y MASHUP GR07"),
    "TG1.2": dict(tit="SOAP .NET CON BDD EN AWS Y MASHUP", motor="SQL Server", rds="eurekabank-sqlserver", java=False, soap=True,
                  que="un servicio SOAP en .NET 8 (CoreWCF)", nombre="SOAP .NET", nuevo="EurekaBank SOAP .NET con BDD NUBE y MASHUP GR07"),
    "TG1.3": dict(tit="REST JAVA CON BDD EN AWS Y MASHUP", motor="MySQL", rds="eurekabank-mysql", java=True, soap=False,
                  que="una API RESTful en Java (Jakarta EE 10, Jakarta REST) desplegada en Payara", nombre="RESTful Java",
                  nuevo="EurekaBank RESTful Java con BDD NUBE y MASHUP GR07"),
    "TG1.4": dict(tit="REST .NET CON BDD EN AWS Y MASHUP", motor="SQL Server", rds="eurekabank-sqlserver", java=False, soap=False,
                  que="una API REST en .NET (ASP.NET Core Web API)", nombre="RESTful .NET", nuevo="EurekaBank RESTful .NET con BDD NUBE y MASHUP GR07"),
}

tg = sys.argv[1]
c = CFG[tg]
raiz = glob.glob(os.path.join(P2, tg + ".*"))[0]
docdir = os.path.join(raiz, "05. DOCUMENTACION")
base_dir = os.path.join(AQUI, "ppt_base")
os.makedirs(base_dir, exist_ok=True)
base = os.path.join(base_dir, tg + ".pptx")
if not os.path.exists(base):
    shutil.copy(glob.glob(os.path.join(docdir, "PRESENTACION*BDD LOCAL*.pptx"))[0], base)
prs = Presentation(base)
slides = list(prs.slides)


def cap(nombre):
    r = os.path.join(CAP, tg, nombre)
    return r if os.path.exists(r) else None


def titulo(s):
    for sh in s.shapes:
        if sh.has_text_frame and sh.text_frame.text.strip():
            return sh.text_frame.text.split("\n")[0]
    return ""


def buscar(prefijo, contiene=""):
    for s in slides:
        t = titulo(s)
        if t.startswith(prefijo) and contiene in t:
            return s
    raise KeyError(prefijo)


def caja_texto(s):
    for sh in s.shapes:
        if sh.has_text_frame and sh.text_frame.text.strip():
            return sh
    return None


def fijar_texto(p, texto):
    runs = p._p.findall("{http://schemas.openxmlformats.org/drawingml/2006/main}r")
    for r in runs[1:]:
        p._p.remove(r)
    for b in p._p.findall("{http://schemas.openxmlformats.org/drawingml/2006/main}br"):
        p._p.remove(b)
    runs[0].find("{http://schemas.openxmlformats.org/drawingml/2006/main}t").text = texto


def rellenar(s, encabezado, bullets):
    """Deja en la caja de texto el encabezado, una linea en blanco y los bullets (con el formato de los existentes)."""
    sh = caja_texto(s)
    ps = sh.text_frame.paragraphs
    cuerpo = None
    for p in ps[1:]:
        if p.text.strip():
            cuerpo = copy.deepcopy(p._p)
            break
    blanco = ps[1]._p
    cab = ps[0]
    fijar_texto(cab, encabezado)
    tx = sh.text_frame._txBody
    for p in list(ps[2:]):
        tx.remove(p._p)
    for b in bullets:
        n = copy.deepcopy(cuerpo)
        fijar_texto_xml(n, b)
        tx.append(n)


def fijar_texto_xml(p_el, texto):
    A = "{http://schemas.openxmlformats.org/drawingml/2006/main}"
    runs = p_el.findall(A + "r")
    for r in runs[1:]:
        p_el.remove(r)
    runs[0].find(A + "t").text = texto


def clonar(src, despues):
    """Copia la diapositiva src (sin imagenes) y la coloca justo despues de la diapositiva 'despues'."""
    nueva = prs.slides.add_slide(src.slide_layout)
    for sh in list(nueva.shapes):
        sh._element.getparent().remove(sh._element)
    for sh in src.shapes:
        if sh.shape_type == 13:
            continue
        el = copy.deepcopy(sh._element)
        # las imagenes de los grupos (franjas, logos) apuntan a relaciones de la diapositiva original: se recrean en la nueva
        for e in el.iter():
            for atr in list(e.attrib):
                if atr.startswith("{http://schemas.openxmlformats.org/officeDocument/2006/relationships}"):
                    rid = e.attrib[atr]
                    if rid in src.part.rels:
                        rel = src.part.rels[rid]
                        e.attrib[atr] = nueva.part.relate_to(rel.target_part, rel.reltype) if not rel.is_external else nueva.part.relate_to(rel.target_ref, rel.reltype, is_external=True)
        nueva.shapes._spTree.append(el)
    lista = prs.slides._sldIdLst
    ids = list(lista)
    nuevo_id = ids[-1]
    lista.remove(nuevo_id)
    ref = [i for i, s in zip(ids, prs.slides) if False]
    # posicion de 'despues'
    pos = None
    for k, sid in enumerate(list(lista)):
        if prs.part.related_part(sid.rId) is despues.part:
            pos = k
            break
    lista.insert(pos + 1, nuevo_id)
    return nueva


def poner_imagen(s, ruta, x0=900000, y0=3550000, x1=13800000, y1=9950000):
    w, h = Image.open(ruta).size
    ancho, alto = x1 - x0, y1 - y0
    esc = min(ancho / w, alto / h)
    ww, hh = int(w * esc), int(h * esc)
    s.shapes.add_picture(ruta, x0 + (ancho - ww) // 2, y0 + (alto - hh) // 2, ww, hh)


def poner_dos(s, r1, r2):
    mitad = (13800000 - 900000) // 2
    poner_imagen(s, r1, 900000, 3800000, 900000 + mitad - 150000, 9950000)
    poner_imagen(s, r2, 900000 + mitad + 150000, 3800000, 13800000, 9950000)


def texto_slide(plantilla, despues, encabezado, bullets):
    s = clonar(plantilla, despues)
    rellenar(s, encabezado, bullets)
    return s


def imagen_slide(plantilla, despues, encabezado, ruta, ruta2=None):
    if not ruta or (ruta2 is not None and not os.path.exists(ruta2)):
        return despues
    s = clonar(plantilla, despues)
    sh = caja_texto(s)
    tx = sh.text_frame._txBody
    ps = sh.text_frame.paragraphs
    fijar_texto(ps[0], encabezado)
    for p in list(ps[1:]):
        tx.remove(p._p)
    if ruta2:
        poner_dos(s, ruta, ruta2)
    else:
        poner_imagen(s, ruta)
    return s


# ---------------------------------------------------------------- portada y objetivo
def recorrer(shapes):
    for sh in shapes:
        yield sh
        if sh.shape_type == 6:
            yield from recorrer(sh.shapes)


portada = slides[0]
for sh in recorrer(portada.shapes):
    if sh.has_text_frame:
        for p in sh.text_frame.paragraphs:
            if "BDD LOCAL" in p.text:
                fijar_texto(p, c["tit"])
            if p.text.strip().startswith("FECHA"):
                fijar_texto(p, "FECHA:  05/12/2026")
obj = buscar("1.1")
rellenar(obj, "1.1 \tOBJETIVO", [
    f"Desarrollar EurekaBank como {c['que']}, que guarda su información en una base de datos {c['motor']} alojada en Amazon RDS (región us-east-2) y se consume desde cuatro clientes: consola, escritorio, web y móvil.",
    "Agregar un mashup que combina el servicio propio con APIs externas: conversión de moneda (Frankfurter), pago con código QR entre cuentas y agencias con rutas en mapa (OpenStreetMap y OSRM).",
    "Probar todo contra la base de la nube y documentar el procedimiento.",
])

# ---------------------------------------------------------------- diagramas actualizados con el mashup
def reemplazar_imagen(slide, ruta):
    pics = [sh for sh in slide.shapes if sh.shape_type == 13]
    if not pics or not ruta or not os.path.exists(ruta):
        return
    for pic in pics:
        pic._element.getparent().remove(pic._element)
    poner_imagen(slide, ruta)


def uml(*partes):
    return os.path.join(raiz, "01. UML", "03. DIAGRAMAS", *partes)


def mer(*partes):
    return os.path.join(raiz, "02. MER", *partes)


reemplazar_imagen(buscar("1.2.1", "Diagrama de casos"), uml("01_CASOS_DE_USO", "CasosDeUso_EurekaBank.png"))
reemplazar_imagen(buscar("1.2.2", "Modelo conceptual"), mer("01. CONCEPTUAL", "MER_Conceptual_EurekaBank.png"))
reemplazar_imagen(buscar("1.2.2", "Modelo l"), mer("02. LOGICO", "MER_Logico_EurekaBank.png"))
reemplazar_imagen(buscar("1.2.2", "Modelo f"), mer("03. FISICO", "MER_Fisico_EurekaBank.png"))
reemplazar_imagen(buscar("1.2.4"), uml("04_CLASES", "DiagramaClases_EurekaBank.png"))

# ---------------------------------------------------------------- base de datos en la nube
pl_bd = buscar("1.2.2", "Base de datos")
ultimo_bd = buscar("1.2.5", "registrar una transferencia")
ultimo_bd = [s for s in slides if titulo(s).startswith("1.2.5")][-1]
ultimo_bd = imagen_slide(pl_bd, ultimo_bd, "1.2.5 	Secuencia: pagar con código QR", uml("03_SECUENCIA", "Secuencia_PagoQR.png"))
s = texto_slide(pl_bd, ultimo_bd, "1.2.6 \tBase de datos en la nube (Amazon RDS)", [
    f"La base eurekabank se creó en Amazon RDS (región us-east-2, Ohio) con la capa gratuita: instancia {c['rds']} ({c['motor']}), usuario maestro admin y acceso público limitado a la IP del equipo del grupo.",
    "Los scripts de 03. BDD (tablas, datos y mashup) se cargan con instalar-bd-nube.ps1, que pide la clave una sola vez y no la guarda en ningún archivo.",
    "Las instancias se detienen cuando no se usan porque consumen el crédito de la cuenta.",
])
ev = PR_MYSQL if c["motor"] == "MySQL" else PR_SQL
disp = "15_Instancias_disponibles.png" if c["motor"] == "MySQL" else "09_Instancias_disponibles.png"
ps_img = "18_PowerShell_crear_base_tablas_datos.png" if c["motor"] == "MySQL" else "10_PowerShell_sqlcmd.png"
s = imagen_slide(pl_bd, s, "1.2.6 \tInstancia en Amazon RDS disponible", os.path.join(ev, disp))
s = imagen_slide(pl_bd, s, "1.2.6 \tCarga de la base desde PowerShell", os.path.join(ev, ps_img))
s = imagen_slide(pl_bd, s, "1.2.6 \tinstalar-bd-nube.ps1 con el mashup", cap("01_instalar_bd_nube.png"))
s = texto_slide(pl_bd, s, "1.2.7 \tTablas del mashup", [
    "Se agregaron cuatro tablas: establecimiento (comercios con su cuenta y la moneda en que cobran), codigo_qr (código que identifica al comercio), pago_qr (pagos con clave de idempotencia única para no cobrar dos veces) y agencia (coordenadas, horario y estado).",
    "La conversión de moneda no guarda tasas: se consulta Frankfurter en cada operación y se muestra la fuente y la fecha de la tasa.",
])

# ---------------------------------------------------------------- servidor
pl_sv = buscar("1.3.1")
h14 = buscar("1.4")
ult_sv = slides[slides.index(h14) - 1]
s = texto_slide(pl_sv, ult_sv, "1.3.4 \tMashup en el servidor", [
    "Tres módulos nuevos: conversión de moneda (tasa del día de Frankfurter), pagos con QR (valida el comercio, convierte si las monedas difieren, debita y acredita en una sola transacción) y agencias (consulta y estado).",
    "El pago es idempotente: repetir la misma clave devuelve el pago ya hecho y no cobra de nuevo. Con saldo insuficiente se rechaza sin dejar movimientos.",
])
s = imagen_slide(pl_sv, s, "1.3.4 \tServicio publicado" + (" (WSDL)" if c["soap"] else " (API)"), cap("03_servicio_prueba.png"))
s = imagen_slide(pl_sv, s, "1.3.4 \tPruebas automatizadas del servidor", cap("04_pruebas_servidor.png"))
s = imagen_slide(pl_sv, s, "1.3.4 \tServidor en ejecución con la base de la nube", cap("05_servidor_en_nube.png"))
s = texto_slide(pl_sv, s, "1.3.5 \tPruebas contra la nube", [
    "Aprobados en AWS el 05/12/2026: inicio de sesión, consulta de cuentas, conversión con la tasa real de Frankfurter, pago con QR en la misma moneda y agencias con rutas, desde la web, el móvil y la consola.",
    "Quedan por ejecutar en AWS (ya pasan en pruebas automatizadas): transferencias, retiro mayor al saldo, pago entre monedas, pago repetido y pago con saldo insuficiente.",
])
s = imagen_slide(pl_sv, s, "1.3.5 \tConsulta de cuentas con la base de AWS", cap("40_prueba_nube_cuentas.png"))
s = imagen_slide(pl_sv, s, "1.3.5 \tPago con QR guardado en la base de AWS", cap("41_prueba_nube_pago.png"))

# ---------------------------------------------------------------- consola
pl_con = buscar("1.4")
ult = slides[slides.index(buscar("1.5")) - 1]
imagen_slide(pl_con, ult, "1.4 \tCliente de consola con la base de la nube", cap("10_consola.png"))

# ---------------------------------------------------------------- escritorio (solo .NET: los de Java ya tienen sus capturas)
if not c["java"]:
    pl_es = buscar("1.5")
    ult = slides[slides.index(buscar("1.6")) - 1]
    s = imagen_slide(pl_es, ult, "1.5 \tCliente de escritorio: inicio de sesión (nube)", cap("11_escritorio_login.png"))
    imagen_slide(pl_es, s, "1.5 \tCliente de escritorio: cuentas (nube)", cap("12_escritorio_cuentas.png"))

# ---------------------------------------------------------------- web
pl_web = buscar("1.6")
ult = slides[slides.index(buscar("1.7")) - 1]
s = texto_slide(pl_web, ult, "1.6 \tCliente web con el mashup", [
    "El cliente web agrega tres opciones al menú: Conversión de moneda, Pago QR (con cámara o foto del código) y Agencias con mapa y rutas.",
    "Todas las pantallas leen y escriben en la base de datos de la nube a través del servicio.",
])
for nombre, tit in (("21_web_cuentas.png", "Cuentas"), ("22_web_conversion.png", "Conversión de moneda"), ("23_web_pago_qr.png", "Pago con QR"),
                    ("24_web_comprobante.png", "Comprobante del pago"), ("25_web_agencias.png", "Agencias y rutas")):
    s = imagen_slide(pl_web, s, "1.6 \tWeb: " + tit, cap(nombre))

# ---------------------------------------------------------------- movil
pl_mov = buscar("1.7")
ult = slides[-3]  # ultima diapositiva antes de CONCLUSIONES (las dos finales son conclusiones y recomendaciones)
if titulo(slides[-2]) != "CONCLUSIONES" and not titulo(slides[-2]).strip():
    ult = slides[-3]
s = texto_slide(pl_mov, ult, "1.7 \tCliente móvil con el mashup", [
    "La aplicación Android muestra el mismo diseño que la web y usa el servicio de la nube. La lectura de QR con la cámara y la ubicación dependen de los permisos del dispositivo; si no se conceden, se usa Subir una foto del QR y Marcar en el mapa.",
])
s = imagen_slide(pl_mov, s, "1.7 \tMóvil: inicio de sesión y cuentas", cap("30_movil_login.png"), cap("31_movil_menu.png"))
s = imagen_slide(pl_mov, s, "1.7 \tMóvil: pago con QR y agencias", cap("32_movil_pago.png"), cap("33_movil_agencias.png"))

# ---------------------------------------------------------------- conclusiones y recomendaciones (se agrega un punto)
def agregar_punto(slide, texto):
    for sh in slide.shapes:
        if sh.shape_type == 6:
            for h in sh.shapes:
                if h.has_text_frame and len(h.text_frame.paragraphs) >= 2 and h.text_frame.paragraphs[0].text.strip() not in ("DESARROLLO", "CONCLUSIONES", "RECOMENDACIONES"):
                    ps = [p for p in h.text_frame.paragraphs if p.text.strip()]
                    nuevo = copy.deepcopy(ps[-1]._p)
                    fijar_texto_xml(nuevo, texto)
                    if len(ps) > 3:
                        h.text_frame._txBody.remove(ps[1]._p)
                    ps[-1]._p.addnext(nuevo)
                    return
        elif sh.has_text_frame and len(sh.text_frame.paragraphs) >= 2 and sh.text_frame.paragraphs[0].text.strip() not in ("DESARROLLO", "CONCLUSIONES", "RECOMENDACIONES"):
            ps = [p for p in sh.text_frame.paragraphs if p.text.strip()]
            nuevo = copy.deepcopy(ps[-1]._p)
            fijar_texto_xml(nuevo, texto)
            ps[-1]._p.addnext(nuevo)
            return


concl = [s for s in prs.slides if titulo(s).strip() == "" or True]
for s in prs.slides:
    for sh in s.shapes:
        pass


def buscar_texto(slide, rotulo):
    def rec(shapes):
        for sh in shapes:
            if sh.shape_type == 6:
                r = rec(sh.shapes)
                if r is not None:
                    return r
            elif sh.has_text_frame and sh.text_frame.text.strip() == rotulo:
                return True
        return None
    return rec(slide.shapes)


def caja_cuerpo(slide):
    def rec(shapes):
        for sh in shapes:
            if sh.shape_type == 6:
                r = rec(sh.shapes)
                if r is not None:
                    return r
            elif sh.has_text_frame and len(sh.text_frame.paragraphs) >= 3 and sh.text_frame.paragraphs[0].text.strip() not in ("DESARROLLO",) and sh.name != "TextBox 18":
                return sh
        return None
    return rec(slide.shapes)


for s in prs.slides:
    if buscar_texto(s, "CONCLUSIONES") and caja_cuerpo(s) is not None and not titulo(s).startswith("1."):
        cuerpo = caja_cuerpo(s)
        if any("Guardar" in p.text or "Exponer" in p.text or "Pasar" in p.text for p in cuerpo.text_frame.paragraphs):
            ps = [p for p in cuerpo.text_frame.paragraphs if p.text.strip()]
            nuevo = copy.deepcopy(ps[-1]._p)
            fijar_texto_xml(nuevo, f"Llevar la base a Amazon RDS ({c['motor']}) no cambió el código del servicio, solo la conexión; el mashup mostró cómo combinar el servicio propio con APIs externas (tasas, mapas y rutas) y guardar los pagos de forma idempotente.")
            ps[-1]._p.addnext(nuevo)
            ps[-1]._p.addnext(copy.deepcopy(cuerpo.text_frame.paragraphs[1]._p))
    if buscar_texto(s, "RECOMENDACIONES") and caja_cuerpo(s) is not None and not titulo(s).startswith("1."):
        cuerpo = caja_cuerpo(s)
        if any("HTTPS" in p.text for p in cuerpo.text_frame.paragraphs):
            ps = [p for p in cuerpo.text_frame.paragraphs if p.text.strip()]
            nuevo = copy.deepcopy(ps[-1]._p)
            fijar_texto_xml(nuevo, "Detener las instancias de RDS al terminar las pruebas, cambiar la clave maestra y limitar el firewall a las IP necesarias; usar un respaldo y HTTPS antes de un uso real.")
            ps[-1]._p.addnext(nuevo)
            ps[-1]._p.addnext(copy.deepcopy(cuerpo.text_frame.paragraphs[1]._p))

salida = os.path.join(docdir, f"PRESENTACION {tg} {c['nuevo']}.pptx")
prs.save(salida)
print("guardado", salida, "diapositivas:", len(prs.slides))
