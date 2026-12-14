"""
Generador de manuales Word de EurekaBank (formato del grupo 20: portada con borde, indice de contenido, de tablas y de figuras,
figuras y tablas numeradas con campos SEQ, codigo en recuadros). Usa plantilla_manual.docx (portada + estilos) creada por
crea_plantilla.py.
"""
import copy
import os
import re

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
PLANTILLA = os.path.join(AQUI, "plantilla_manual.docx")
AZUL = RGBColor(0x1F, 0x49, 0x7D)


def _fld(par, instr, texto="1", negrita=False):
    """Campo complejo (SEQ, TOC...) dentro de un parrafo."""
    def run(tipo=None, instr_text=None, txt=None):
        r = OxmlElement("w:r")
        if negrita:
            rpr = OxmlElement("w:rPr")
            rpr.append(OxmlElement("w:b"))
            r.append(rpr)
        if tipo:
            c = OxmlElement("w:fldChar")
            c.set(qn("w:fldCharType"), tipo)
            r.append(c)
        if instr_text:
            i = OxmlElement("w:instrText")
            i.set(qn("xml:space"), "preserve")
            i.text = instr_text
            r.append(i)
        if txt is not None:
            t = OxmlElement("w:t")
            t.text = txt
            r.append(t)
        par._p.append(r)

    run("begin")
    run(instr_text=" " + instr + " ")
    run("separate")
    run(txt=texto)
    run("end")


def _sombrear(celda, color):
    tcpr = celda._tc.get_or_add_tcPr()
    sh = OxmlElement("w:shd")
    sh.set(qn("w:val"), "clear")
    sh.set(qn("w:color"), "auto")
    sh.set(qn("w:fill"), color)
    tcpr.append(sh)


def _sin_espacio(par, izquierda=True):
    pf = par.paragraph_format
    pf.space_before = Pt(0)
    pf.space_after = Pt(0)
    if izquierda:
        par.alignment = WD_ALIGN_PARAGRAPH.LEFT


class Manual:
    def __init__(self, tema, grupo, fecha, integrantes):
        self.doc = Document(PLANTILLA)
        self.nfig = 0
        self.ntab = 0
        self.pendientes = []
        self.integrantes = integrantes
        self._portada(tema, grupo, fecha)

    # ------------------------------------------------------------------ portada e indices
    def _portada(self, tema, grupo, fecha):
        body = self.doc.element.body
        cover = body[0]
        quitar = []
        for par in cover.iter(qn("w:p")):
            ts = list(par.iter(qn("w:t")))
            textos = [t.text or "" for t in ts]
            junto = "".join(textos).strip()
            if junto == "EUREKABANK SOAP DOTNET":
                ts[0].text = tema
                for t in ts[1:]:
                    t.text = ""
            elif junto == "EUREKABANK RESTFULL DOTNET":
                quitar.append(par)      # titulo suelto de la plantilla original
            elif junto == "GRUPO 1":
                ts[0].text = grupo
            elif junto == "11/":
                # la plantilla original mezclaba "11/" con un campo de fecha que cambia solo: se deja una fecha fija
                ts[0].text = fecha
                run0 = ts[0].getparent()
                sig = run0.getnext()
                while sig is not None:
                    nx = sig.getnext()
                    sig.getparent().remove(sig)
                    sig = nx
        for par in quitar:
            par.getparent().remove(par)

    def datos_generales(self, cfg):
        """Pagina de datos del trabajo (la portada de la plantilla no trae integrantes)."""
        self._titulo_indice("DATOS DEL TRABAJO")
        self.tabla(["Campo", "Detalle"], [
            ["Asignatura", "Arquitectura de Software (NRC 36883)"],
            ["Institución", "Universidad de las Fuerzas Armadas ESPE"],
            ["Grupo", "Grupo 7"],
            ["Integrantes", self.integrantes],
            ["Proyecto", cfg["clave"] + " - " + cfg["titulo_corto"]],
            ["Docente", "Ing. Eduardo Mauricio Campaña Ortega"],
            ["Fecha", "5 de diciembre de 2026"],
        ], "Datos generales del trabajo", anchos=[4, 11])
        self.salto()

    def indices(self):
        """Indice de contenido, de tablas y de figuras (campos que Word llena al actualizar)."""
        self._titulo_indice("ÍNDICE DE CONTENIDO")
        p = self.doc.add_paragraph()
        _fld(p, 'TOC \\o "1-3" \\h \\z \\u', "Actualice este campo (F9) para ver el índice.")
        self.salto()
        self._titulo_indice("ÍNDICE DE TABLAS")
        p = self.doc.add_paragraph()
        _fld(p, 'TOC \\h \\z \\c "Tabla"', "Actualice este campo (F9).")
        self.salto()
        self._titulo_indice("ÍNDICE DE FIGURAS")
        p = self.doc.add_paragraph()
        _fld(p, 'TOC \\h \\z \\c "Figura"', "Actualice este campo (F9).")
        self.salto()

    def _titulo_indice(self, texto):
        p = self.doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.LEFT
        r = p.add_run(texto)
        r.bold = True
        r.font.size = Pt(20)
        r.font.color.rgb = AZUL

    def salto(self):
        self.doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)

    # ------------------------------------------------------------------ texto
    def h1(self, t):
        self.doc.add_paragraph(t, style="Heading 1")

    def h2(self, t):
        self.doc.add_paragraph(t, style="Heading 2")

    def h3(self, t):
        self.doc.add_paragraph(t, style="Heading 3")

    def p(self, texto):
        """Parrafo justificado. Admite **negrita** y `codigo` en linea."""
        par = self.doc.add_paragraph()
        par.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        for trozo in re.split(r"(\*\*[^*]+\*\*|`[^`]+`)", texto):
            if not trozo:
                continue
            if trozo.startswith("**"):
                par.add_run(trozo[2:-2]).bold = True
            elif trozo.startswith("`"):
                r = par.add_run(trozo[1:-1])
                r.font.name = "Consolas"
                r.font.size = Pt(9.5)
            else:
                par.add_run(trozo)
        return par

    def lista(self, items):
        for it in items:
            par = self.p(it)
            par.style = self.doc.styles["List Paragraph"]
            par.paragraph_format.left_indent = Cm(1.0)
            par.paragraph_format.first_line_indent = Cm(-0.5)
            par.runs[0].text = "•  " + par.runs[0].text if par.runs else "•  "

    # ------------------------------------------------------------------ figuras
    def _pie_figura(self, pie):
        cap = self.doc.add_paragraph(style="Imagenes")
        cap.add_run("Figura ")
        self.nfig += 1
        _fld(cap, "SEQ Figura \\* ARABIC", str(self.nfig))
        cap.add_run(". " + pie)

    def figura(self, ruta, pie, ancho=13.5, alto_max=11.0):
        if not ruta or not os.path.exists(ruta):
            return self.pendiente(pie, ruta)
        with Image.open(ruta) as im:
            w, h = im.size
        ancho_cm = min(ancho, alto_max * w / h)
        par = self.doc.add_paragraph()
        par.alignment = WD_ALIGN_PARAGRAPH.CENTER
        par.paragraph_format.keep_with_next = True
        par.add_run().add_picture(ruta, width=Cm(ancho_cm))
        self._pie_figura(pie)

    def pendiente(self, pie, ruta=None):
        """Marcador amarillo de una captura que falta (se reemplaza al regenerar cuando exista el archivo)."""
        t = self.doc.add_table(rows=1, cols=1)
        t.style = self.doc.styles["Table Grid"]
        t.alignment = WD_TABLE_ALIGNMENT.CENTER
        c = t.rows[0].cells[0]
        _sombrear(c, "FFFF00")
        par = c.paragraphs[0]
        par.alignment = WD_ALIGN_PARAGRAPH.CENTER
        r = par.add_run("CAPTURA PENDIENTE: " + pie)
        r.bold = True
        r.font.size = Pt(10)
        r.font.color.rgb = RGBColor(0, 0, 0)
        c.paragraphs[0].paragraph_format.space_before = Pt(18)
        c.paragraphs[0].paragraph_format.space_after = Pt(18)
        self.doc.paragraphs[-1].paragraph_format.keep_with_next = True
        self.pendientes.append((self.nfig + 1, pie, ruta))
        self._pie_figura(pie)

    # ------------------------------------------------------------------ tablas
    def _pie_tabla(self, pie):
        cap = self.doc.add_paragraph(style="Tablas")
        cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
        cap.add_run("Tabla ")
        self.ntab += 1
        _fld(cap, "SEQ Tabla \\* ARABIC", str(self.ntab), negrita=True)
        cap.add_run(". " + pie)

    def codigo(self, texto, pie, maximo=90):
        """Codigo fuente en un recuadro de una celda, con pie 'Tabla N'."""
        lineas = [l.rstrip().replace("\t", "    ") for l in texto.strip("\n").split("\n")]
        if len(lineas) > maximo:
            lineas = lineas[:maximo] + ["    // ... (el archivo continúa; ver el código fuente completo en el proyecto)"]
        t = self.doc.add_table(rows=1, cols=1)
        t.style = self.doc.styles["Table Grid"]
        c = t.rows[0].cells[0]
        _sombrear(c, "F2F2F2")
        primero = True
        for l in lineas:
            par = c.paragraphs[0] if primero else c.add_paragraph()
            primero = False
            _sin_espacio(par)
            r = par.add_run(l if l else " ")
            r.font.name = "Consolas"
            r._element.rPr.rFonts.set(qn("w:eastAsia"), "Consolas")
            r.font.size = Pt(8)
            r.font.color.rgb = RGBColor(0x1F, 0x1F, 0x1F)
        self._pie_tabla(pie)

    def tabla(self, encabezados, filas, pie, anchos=None, amarillo=None):
        """Tabla de datos con encabezado azul. 'amarillo': conjunto de (fila, col) a resaltar como pendiente."""
        t = self.doc.add_table(rows=1, cols=len(encabezados))
        t.style = self.doc.styles["Table Grid"]
        t.alignment = WD_TABLE_ALIGNMENT.CENTER
        for i, e in enumerate(encabezados):
            c = t.rows[0].cells[i]
            _sombrear(c, "1F497D")
            par = c.paragraphs[0]
            _sin_espacio(par)
            r = par.add_run(e)
            r.bold = True
            r.font.size = Pt(9)
            r.font.color.rgb = RGBColor(255, 255, 255)
        for fi, fila in enumerate(filas):
            cells = t.add_row().cells
            for ci, v in enumerate(fila):
                par = cells[ci].paragraphs[0]
                _sin_espacio(par)
                r = par.add_run(str(v))
                r.font.size = Pt(9)
                r.font.color.rgb = RGBColor(0x1F, 0x1F, 0x1F)
                if amarillo and (fi, ci) in amarillo:
                    _sombrear(cells[ci], "FFFF00")
        if anchos:
            for row in t.rows:
                for i, a in enumerate(anchos):
                    row.cells[i].width = Cm(a)
        self._pie_tabla(pie)

    # ------------------------------------------------------------------ fin
    def guardar(self, ruta):
        os.makedirs(os.path.dirname(ruta), exist_ok=True)
        self.doc.save(ruta)


# ---------------------------------------------------------------------- utilidades de codigo
def archivo(ruta, desde=1, hasta=None):
    with open(ruta, encoding="utf-8-sig") as f:
        ls = f.read().replace("\r\n", "\n").split("\n")
    return "\n".join(ls[desde - 1:hasta])


def bloque(ruta, patron, extra_antes=0, maximo=60):
    """Desde la primera linea que cumple 'patron' hasta cerrar sus llaves (C#/Java/JS)."""
    with open(ruta, encoding="utf-8-sig") as f:
        ls = f.read().replace("\r\n", "\n").split("\n")
    rx = re.compile(patron)
    for i, l in enumerate(ls):
        if rx.search(l):
            ini = max(0, i - extra_antes)
            prof = 0
            vio = False
            fin = i
            for j in range(i, min(len(ls), i + maximo)):
                prof += ls[j].count("{") - ls[j].count("}")
                if "{" in ls[j]:
                    vio = True
                fin = j
                if vio and prof <= 0:
                    break
                if not vio and ls[j].rstrip().endswith(";"):
                    break
            return "\n".join(l.rstrip() for l in ls[ini:fin + 1])
    raise ValueError(f"No encontre /{patron}/ en {ruta}")


def _formatea_create(linea):
    """CREATE TABLE en una sola linea -> una columna por linea (solo para mostrar en el manual)."""
    i = linea.index("(")
    cabecera, cuerpo = linea[:i + 1], linea[i + 1:]
    cuerpo = cuerpo.rstrip().rstrip(";").rstrip()
    if cuerpo.endswith(")"):
        cuerpo = cuerpo[:-1]
    partes, prof, act = [], 0, ""
    for ch in cuerpo:
        if ch == "(":
            prof += 1
        elif ch == ")":
            prof -= 1
        if ch == "," and prof == 0:
            partes.append(act.strip())
            act = ""
        else:
            act += ch
    if act.strip():
        partes.append(act.strip())
    return cabecera + "\n" + ",\n".join("    " + p for p in partes) + "\n);"


def sql_tabla(ruta, nombre):
    """Sentencia CREATE TABLE de una tabla (acepta una sola linea o varias hasta ');')."""
    with open(ruta, encoding="utf-8-sig") as f:
        ls = f.read().replace("\r\n", "\n").split("\n")
    rx = re.compile(r"CREATE TABLE\s+(IF NOT EXISTS\s+)?[`\[]?%s[`\]]?\s*\(" % re.escape(nombre), re.I)
    for i, l in enumerate(ls):
        if rx.search(l):
            if re.search(r"\)\s*(ENGINE[^;]*)?;\s*$", l) and l.count("(") == l.count(")"):
                return _formatea_create(l.strip())
            for j in range(i, len(ls)):
                if re.match(r"^\s*\)[^;]*;", ls[j]):
                    return "\n".join(x.rstrip() for x in ls[i:j + 1])
    raise ValueError(f"tabla {nombre} no encontrada en {ruta}")
