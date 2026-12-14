"""Actualiza el Manual Tecnico y el Manual de Usuario de un proyecto (TG1.1 a TG1.4) con la nube y el mashup.
Parte de doc_base\\<TG>\\Manual*.docx y escribe sobre los archivos del proyecto. Uso: python genera_manuales_uso.py TG1.3"""
import copy
import glob
import os
import sys

import docx
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
P2 = os.path.dirname(AQUI)
tg = sys.argv[1]
SOAP = tg in ("TG1.1", "TG1.2")
JAVA = tg in ("TG1.1", "TG1.3")
MOTOR = "MySQL" if JAVA else "SQL Server"
RDS = "eurekabank-mysql" if JAVA else "eurekabank-sqlserver"
raiz = glob.glob(os.path.join(P2, tg + ".*"))[0]
base = os.path.join(AQUI, "doc_base", tg)
CAP = os.path.join(AQUI, "capturas", tg)
EV = os.path.join(P2, "PR2.1. CREAR_BDD_MySQL_AWS_GR07" if JAVA else "PR2.2. CREAR_BDD_SQL_AWS_GR07", "EVIDENCIAS")
DISP = "15_Instancias_disponibles.png" if JAVA else "09_Instancias_disponibles.png"
PSH = "18_PowerShell_crear_base_tablas_datos.png" if JAVA else "10_PowerShell_sqlcmd.png"
if SOAP:
    SERV = "WSEurekaBank (WSDL)"
    OPS = "convertirMoneda, identificarQr, pagarQr, historialPagosQr, traerAgencias"
else:
    SERV = "API REST (JSON)"
    OPS = "GET /api/conversion, GET /api/qr/{token}, POST /api/pagos-qr, GET /api/agencias"
RECURSO = {"TG1.1": "WSEurekaBank", "TG1.2": "WSEurekaBank", "TG1.3": "MashupResource", "TG1.4": "MashupController"}[tg]
EXT = ".java" if JAVA else ".cs"


def cap_pp(d, rotulo, texto):
    p = d.add_paragraph(style="Caption")
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.add_run(rotulo + " ")
    f = OxmlElement("w:fldSimple")
    f.set(qn("w:instr"), f" SEQ {rotulo} \\* ARABIC ")
    r = OxmlElement("w:r")
    t = OxmlElement("w:t")
    t.text = "1"
    r.append(t)
    f.append(r)
    p._p.append(f)
    p.add_run(". " + texto)


def figura(d, ruta, texto, ancho=14.0, alto_max=11.5, rotulo="Ilustración"):
    if not ruta or not os.path.exists(ruta):
        return
    w, h = Image.open(ruta).size
    a = ancho
    if a * h / w > alto_max:
        a = alto_max * w / h
    p = d.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.add_run().add_picture(ruta, width=Cm(a))
    cap_pp(d, rotulo, texto)


def parrafo(d, texto):
    return d.add_paragraph(texto)


def lista(d, items):
    for it in items:
        try:
            d.add_paragraph(it, style="List Bullet")
        except KeyError:
            d.add_paragraph("• " + it)


def tabla(d, cab, filas, modelo):
    t = d.add_table(rows=1, cols=len(cab))
    try:
        t.style = modelo.style
    except Exception:
        t.style = "Table Grid"
    for c, h in zip(t.rows[0].cells, cab):
        c.text = h
        for r in c.paragraphs[0].runs:
            r.bold = True
    for fila in filas:
        cs = t.add_row().cells
        for c, v in zip(cs, fila):
            c.text = v
    d.add_paragraph()


def titulo_portada(d):
    W = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"
    for p in d.element.body.iter(qn("w:p")):
        if p.findall(".//" + W + "p"):
            continue
        ts = list(p.iter(qn("w:t")))
        txt = "".join(t.text or "" for t in ts)
        nuevo = txt.replace("BDD LOCAL", "BDD NUBE Y MASHUP").replace("27/10/2026", "05/12/2026").replace("05/11/2026", "05/12/2026")
        if nuevo != txt and ts:
            ts[0].text = nuevo
            for t in ts[1:]:
                t.text = ""


def reemplazos(d):
    for t in d.tables:
        for r in t.rows:
            for c in r.cells:
                for pp in c.paragraphs:
                    if pp.text.strip() == "Base de datos local":
                        for run in pp.runs:
                            run.text = run.text.replace("Base de datos local", "Base de datos en la nube (Amazon RDS)")
    for p in d.paragraphs:
        for viejo, nuevo in (("base de datos local", f"base de datos {MOTOR} en Amazon RDS (nube)"),):
            if viejo in p.text:
                for r in p.runs:
                    r.text = r.text.replace(viejo, nuevo)


def tecnico():
    arch = glob.glob(os.path.join(base, "ManualTecnico*.docx"))[0]
    destino = glob.glob(os.path.join(raiz, "05. DOCUMENTACION", "02. MANUAL TECNICO", "*.docx"))[0]
    d = docx.Document(arch)
    titulo_portada(d)
    reemplazos(d)
    modelo = d.tables[0] if d.tables else None
    d.add_heading("Base de datos en la nube (Amazon RDS)", level=1)
    parrafo(d, f"La base eurekabank ({MOTOR}) se alojó en Amazon RDS, región us-east-2 (Ohio), con la capa gratuita: instancia {RDS}, usuario maestro admin y acceso público limitado a la dirección IP del equipo del grupo. El servidor se conecta con la variable de entorno {'EUREKA_DB_URL, EUREKA_DB_USUARIO y EUREKA_DB_CLAVE' if JAVA else 'EUREKA_DB_CONEXION'}; la clave no se guarda en ningún archivo.")
    parrafo(d, "Los scripts de la carpeta 03. BDD (tablas, datos y mashup) se cargan con instalar-bd-nube.ps1, que pide la clave una sola vez. El servidor se inicia con ejecutar-servidor-nube.ps1. Mientras la instancia está encendida consume crédito de la cuenta: se detiene con Acciones, Detener temporalmente cuando no se usa.")
    figura(d, os.path.join(EV, DISP), "Instancia de Amazon RDS disponible")
    figura(d, os.path.join(EV, PSH), "Creación de la base y de las tablas desde PowerShell")
    figura(d, os.path.join(CAP, "01_instalar_bd_nube.png"), "instalar-bd-nube.ps1 cargando las tablas del mashup")
    d.add_heading("Mashup: conversión de moneda, pago con QR y agencias", level=1)
    parrafo(d, f"Además de las operaciones del banco, el servidor ofrece tres funciones nuevas a través de {SERV}: {OPS}.")
    tabla(d, ["Pieza", "Qué hace"], [
        [RECURSO + EXT, "Publica las operaciones del mashup y traduce las respuestas."],
        ["ServicioMashup" + EXT, "Reglas: valida el QR, convierte la moneda, aplica el pago en una sola transacción y evita cobrar dos veces con la clave de idempotencia."],
        ["MashupRepositorio" + EXT, "SQL del mashup: agencias, establecimientos, códigos QR y pagos."],
        [("ProveedorTasas" if JAVA else "IProveedorTasas") + " y FrankfurterClient", "Consulta la tasa del día a Frankfurter, la guarda 15 minutos y, si el servicio falla, usa la última tasa de menos de 24 horas."],
    ], modelo)
    parrafo(d, "Nuevas tablas: agencia, establecimiento, codigo_qr y pago_qr (ver diccionario de datos). El mapa y las rutas usan OpenStreetMap y OSRM desde los clientes web y móvil.")
    figura(d, os.path.join(CAP, "03_servicio_prueba.png"), "Servicio publicado")
    figura(d, os.path.join(CAP, "04_pruebas_servidor.png"), "Pruebas automatizadas del servidor")
    figura(d, os.path.join(CAP, "05_servidor_en_nube.png"), "Servidor en ejecución con la base de la nube")
    d.add_heading("Pruebas contra la nube", level=1)
    parrafo(d, "El 5 de diciembre de 2026 se probaron contra la base de AWS: inicio de sesión, consulta de cuentas, conversión con la tasa real de Frankfurter, pago con QR en la misma moneda y agencias con rutas, desde la web, el móvil y la consola. Quedan por ejecutar en AWS los casos de transferencia, retiro mayor al saldo, pago entre monedas, pago repetido y saldo insuficiente, que ya pasan en las pruebas automatizadas.")
    figura(d, os.path.join(CAP, "40_prueba_nube_cuentas.png"), "Consulta de cuentas con la base de AWS")
    figura(d, os.path.join(CAP, "41_prueba_nube_pago.png"), "Pago con QR guardado en la base de AWS")
    d.save(destino)
    print("Tecnico ok", os.path.basename(destino))


def usuario():
    arch = glob.glob(os.path.join(base, "ManualDeUsuario*.docx"))[0]
    destino = glob.glob(os.path.join(raiz, "05. DOCUMENTACION", "03. MANUAL DE USUARIO", "*.docx"))[0]
    d = docx.Document(arch)
    titulo_portada(d)
    reemplazos(d)
    d.add_heading("Conversión de moneda, pago con QR y agencias", level=1)
    parrafo(d, "Estas opciones aparecen en el menú de la web y del celular, junto a Cuentas, Movimientos y Operar.")
    d.add_heading("Convertir moneda", level=2)
    lista(d, ["Entre a Conversión.", "Escriba el monto, o elija una cuenta para tomar su saldo.", "Elija la moneda de origen y la de destino y presione Convertir.", "Verá el resultado, la tasa del día, la fecha y la fuente (Frankfurter)."])
    figura(d, os.path.join(CAP, "22_web_conversion.png"), "Conversión de moneda en la web")
    d.add_heading("Pagar con código QR", level=2)
    lista(d, ["Entre a Pago QR.", "Lea el código del comercio con la cámara, suba una foto del QR o elija un comercio de demostración con Usar este QR.", "Elija la cuenta desde la que paga y el monto en la moneda del comercio.", "Presione Revisar pago y luego Confirmar y pagar.", "Se muestra el comprobante. Si repite el mismo pago por error, no se cobra dos veces."])
    figura(d, os.path.join(CAP, "23_web_pago_qr.png"), "Pantalla de pago con QR", alto_max=12)
    figura(d, os.path.join(CAP, "24_web_comprobante.png"), "Comprobante del pago", alto_max=12)
    d.add_heading("Agencias y rutas", level=2)
    lista(d, ["Entre a Agencias para ver las agencias en el mapa y en la lista; puede buscar por nombre o ciudad.", "Presione Usar mi ubicación (o Marcar en el mapa) y elija una agencia.", "Se dibujan hasta dos rutas, la más rápida y la más corta, con su distancia y tiempo."])
    figura(d, os.path.join(CAP, "25_web_agencias.png"), "Agencias y rutas en la web")
    d.add_heading("En el celular", level=2)
    parrafo(d, "En el celular las opciones son las mismas. Si la aplicación no tiene permiso para la cámara o la ubicación, use Subir una foto del QR y Marcar en el mapa.")
    figura(d, os.path.join(CAP, "31_movil_menu.png"), "Menú del celular", ancho=6.5, alto_max=11)
    figura(d, os.path.join(CAP, "32_movil_pago.png"), "Pago con QR en el celular", ancho=6.5, alto_max=11)
    figura(d, os.path.join(CAP, "33_movil_agencias.png"), "Agencias en el celular", ancho=6.5, alto_max=11)
    d.add_heading("Servidor en la nube", level=2)
    parrafo(d, f"El sistema ahora guarda sus datos en una base {MOTOR} en Amazon RDS. Si ve el mensaje No se pudo conectar con el servidor, verifique que el servidor esté encendido y que la dirección del campo Servidor sea la correcta; si el servidor está bien, la base de la nube puede estar apagada.")
    d.save(destino)
    print("Usuario ok", os.path.basename(destino))


for f in (tecnico, usuario):
    try:
        f()
    except Exception:
        import traceback
        traceback.print_exc()
