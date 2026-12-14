' Agrega las cuatro entidades del mashup a los modelos CONCEPTUAL (.cdm) y LOGICO (.ldm) de EurekaBank y exporta el diagrama a PNG.
' Uso: cscript //nologo pd_mashup_cdm_ldm.vbs <archivo.cdm|ldm> <salida.png>
Option Explicit
Dim app, mdl, d, ldm
Set app = CreateObject("PowerDesigner.Application")
Set mdl = app.OpenModel(WScript.Arguments(0), 1)
Set d = mdl.DefaultDiagram
ldm = (LCase(Right(WScript.Arguments(0), 3)) = "ldm")

Function Ent(nombre, codigo, x, y)
  Dim e, s, r
  Set e = mdl.Entities.CreateNew()
  e.Name = nombre: e.Code = codigo
  Set s = d.AttachObject(e)
  Set r = s.Rect
  r.Left = x: r.Top = y: r.Right = x + 20000: r.Bottom = y - 8000
  Set Ent = e
End Function

Function Atr(e, nombre, codigo, tipo, pk, oblig)
  Dim a
  Set a = e.Attributes.CreateNew()
  a.Name = nombre: a.Code = codigo: a.DataType = tipo
  If pk Then a.PrimaryIdentifier = True
  a.Mandatory = oblig Or pk
  Set Atr = a
End Function

Function Rel(nombre, padre, hijo, card12)
  Dim r
  Set r = mdl.Relationships.CreateNew()
  r.Name = nombre
  r.Entity1 = padre: r.Entity2 = hijo
  r.Entity1ToEntity2RoleCardinality = card12
  r.Entity2ToEntity1RoleCardinality = "1,1"
  d.AttachLinkObject r, padre, hijo
  Set Rel = r
End Function

Dim cuenta, empleado, e
For Each e In mdl.Entities
  If e.Name = "Cuenta" Then Set cuenta = e
  If e.Name = "Empleado" Then Set empleado = e
Next

Dim ag, es, qr, pg
Set ag = Ent("Agencia", "agencia", 80000, 6000)
Atr ag, "Cod agencia", "cod_agencia", "A6", True, True
Atr ag, "Nombre", "nombre", "VA80", False, True
Atr ag, "Direccion", "direccion", "VA120", False, True
Atr ag, "Ciudad", "ciudad", "VA40", False, True
Atr ag, "Telefono", "telefono", "VA20", False, False
Atr ag, "Horario", "horario", "VA80", False, False
Atr ag, "Servicios", "servicios", "VA200", False, False
Atr ag, "Latitud", "latitud", "N9,6", False, True
Atr ag, "Longitud", "longitud", "N9,6", False, True
Atr ag, "Estado", "estado", "VA15", False, True

Set es = Ent("Establecimiento", "establecimiento", 0, 24000)
Atr es, "Cod establecimiento", "cod_establecimiento", "A4", True, True
Atr es, "Nombre", "nombre", "VA80", False, True
Atr es, "Estado", "estado", "VA15", False, True

Set qr = Ent("Codigo qr", "codigo_qr", 54000, 24000)
Atr qr, "Token", "token", "A36", True, True
Atr qr, "Estado", "estado", "VA15", False, True
Atr qr, "Fecha creacion", "fecha_creacion", "D", False, True

Set pg = Ent("Pago qr", "pago_qr", 27000, 44000)
Atr pg, "Id pago", "id_pago", "I", True, True
Atr pg, "Clave idempotencia", "clave_idempotencia", "VA64", False, True
Atr pg, "Importe origen", "importe_origen", "N12,2", False, True
Atr pg, "Moneda origen", "moneda_origen", "A3", False, True
Atr pg, "Importe destino", "importe_destino", "N12,2", False, True
Atr pg, "Moneda destino", "moneda_destino", "A3", False, True
Atr pg, "Tasa", "tasa", "N18,8", False, True
Atr pg, "Fecha hora", "fecha_hora", "DT", False, True
Atr pg, "Estado", "estado", "VA15", False, True

Rel "cobra en", cuenta, es, "0,n"
Rel "emite", es, qr, "0,n"
Rel "se usa en", qr, pg, "0,n"
Rel "recibe pagos", es, pg, "0,n"
Rel "paga desde", cuenta, pg, "0,n"
Rel "acredita a", cuenta, pg, "0,n"
Rel "registra pago", empleado, pg, "0,n"

mdl.Save
d.ExportImage WScript.Arguments(1)
WScript.Echo "ok entidades=" & mdl.Entities.Count & " relaciones=" & mdl.Relationships.Count
mdl.Close
