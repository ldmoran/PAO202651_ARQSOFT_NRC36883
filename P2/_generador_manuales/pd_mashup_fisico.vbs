' Agrega al modelo FISICO de EurekaBank (PowerDesigner 16) las cuatro tablas del mashup y exporta el diagrama a PNG.
' Uso: cscript //nologo pd_mashup_fisico.vbs <archivo.pdm> <mysql|sqlserver> <salida.png>
Option Explicit
Dim app, mdl, d, args, motor, png
Set args = WScript.Arguments
motor = LCase(args(1)): png = args(2)
Set app = CreateObject("PowerDesigner.Application")
Set mdl = app.OpenModel(args(0), 1)
Set d = mdl.DefaultDiagram

Function Tipo(base)
  If motor = "sqlserver" Then
    Tipo = Replace(Replace(base, "DATETIME", "datetime"), "NVARCHAR", "nvarchar")
  Else
    Tipo = base
  End If
End Function

Function Col(t, nombre, tipoDato, pk, oblig)
  Dim c
  Set c = t.Columns.CreateNew()
  c.Name = nombre: c.Code = nombre: c.DataType = tipoDato
  c.Primary = pk
  c.Mandatory = oblig Or pk
  Set Col = c
End Function

Function Tabla(nombre, x, y)
  Dim t, s, r
  Set t = mdl.Tables.CreateNew()
  t.Name = nombre: t.Code = nombre
  Set s = d.AttachObject(t)
  Set r = s.Rect
  r.Left = x: r.Top = y: r.Right = x + 14000: r.Bottom = y - 8000
  Set Tabla = t
End Function

Sub Ref(nombre, padre, hijo, colPadre, colHijo)
  Dim r, j, cp, ch, c
  Set r = mdl.References.CreateNew()
  r.Name = nombre: r.Code = nombre
  r.ParentTable = padre: r.ChildTable = hijo
  Do While r.Joins.Count > 0
    r.Joins.Remove r.Joins.Item(0)
  Loop
  For Each c In padre.Columns
    If c.Name = colPadre Then Set cp = c
  Next
  For Each c In hijo.Columns
    If c.Name = colHijo Then Set ch = c
  Next
  Set j = r.Joins.CreateNew()
  j.ParentTableColumn = cp: j.ChildTableColumn = ch
  d.AttachLinkObject r, padre, hijo
End Sub

Dim cuenta, empleado, c, t
For Each t In mdl.Tables
  If t.Name = "CUENTA" Then Set cuenta = t
  If t.Name = "EMPLEADO" Then Set empleado = t
Next

Dim vc, vv, nv, idt
If motor = "sqlserver" Then
  nv = "nvarchar": idt = "int identity"
Else
  nv = "varchar": idt = "int"
End If

Dim ag, es, qr, pg
Set ag = Tabla("AGENCIA", 70000, 12000)
Col ag, "cod_agencia", "char(6)", True, True
Col ag, "nombre", nv & "(80)", False, True
Col ag, "direccion", nv & "(120)", False, True
Col ag, "ciudad", nv & "(40)", False, True
Col ag, "telefono", nv & "(20)", False, False
Col ag, "horario", nv & "(80)", False, False
Col ag, "servicios", nv & "(200)", False, False
Col ag, "latitud", "decimal(9,6)", False, True
Col ag, "longitud", "decimal(9,6)", False, True
Col ag, "estado", nv & "(15)", False, True

Set es = Tabla("ESTABLECIMIENTO", 2000, 24000)
Col es, "cod_establecimiento", "char(4)", True, True
Col es, "nombre", nv & "(80)", False, True
Col es, "cod_cuenta", "char(8)", False, True
Col es, "estado", nv & "(15)", False, True

Set qr = Tabla("CODIGO_QR", 54000, 24000)
Col qr, "token", "char(36)", True, True
Col qr, "cod_establecimiento", "char(4)", False, True
Col qr, "estado", nv & "(15)", False, True
Col qr, "fecha_creacion", "date", False, True

Set pg = Tabla("PAGO_QR", 27000, 46000)
Col pg, "id_pago", idt, True, True
Col pg, "clave_idempotencia", nv & "(64)", False, True
Col pg, "token", "char(36)", False, True
Col pg, "cod_establecimiento", "char(4)", False, True
Col pg, "cuenta_origen", "char(8)", False, True
Col pg, "cuenta_destino", "char(8)", False, True
Col pg, "importe_origen", "decimal(12,2)", False, True
Col pg, "moneda_origen", "char(3)", False, True
Col pg, "importe_destino", "decimal(12,2)", False, True
Col pg, "moneda_destino", "char(3)", False, True
Col pg, "tasa", "decimal(18,8)", False, True
Col pg, "cod_empleado", "char(4)", False, True
Col pg, "fecha_hora", "datetime", False, True
Col pg, "estado", nv & "(15)", False, True

Ref "fk_establecimiento_cuenta", cuenta, es, "cod_cuenta", "cod_cuenta"
Ref "fk_codigo_qr_establecimiento", es, qr, "cod_establecimiento", "cod_establecimiento"
Ref "fk_pago_qr_codigo_qr", qr, pg, "token", "token"
Ref "fk_pago_qr_establecimiento", es, pg, "cod_establecimiento", "cod_establecimiento"
Ref "fk_pago_qr_cuenta_origen", cuenta, pg, "cod_cuenta", "cuenta_origen"
Ref "fk_pago_qr_cuenta_destino", cuenta, pg, "cod_cuenta", "cuenta_destino"
Ref "fk_pago_qr_empleado", empleado, pg, "cod_empleado", "cod_empleado"

Dim k
For k = pg.Columns.Count - 1 To 0 Step -1
  If pg.Columns.Item(k).Name = "cod_cuenta" Or pg.Columns.Item(k).Name = "CUE_cod_cuenta" Then pg.Columns.Remove pg.Columns.Item(k)
Next
mdl.Save
d.ExportImage png
WScript.Echo "ok tablas=" & mdl.Tables.Count & " refs=" & mdl.References.Count
mdl.Close
