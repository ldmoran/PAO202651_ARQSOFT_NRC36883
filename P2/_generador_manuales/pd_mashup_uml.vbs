' Agrega el mashup a los diagramas UML de EurekaBank (PowerDesigner 16): casos de uso, clases y secuencia del pago con QR.
' Uso: cscript //nologo pd_mashup_uml.vbs <carpeta 03. DIAGRAMAS> <estilo: java|net> <rest|soap>
Option Explicit
Dim app, args, base, net, soap, fso
Set args = WScript.Arguments
base = args(0): net = (args(1) = "net"): soap = (args(2) = "soap")
Set app = CreateObject("PowerDesigner.Application")
Set fso = CreateObject("Scripting.FileSystemObject")

Function N(javaName, netName)
  If net Then N = netName Else N = javaName
End Function

' ------------------------------------------------------------------ casos de uso
Sub CasosDeUso()
  Dim f, mdl, d, s, r, actor, ext1, ext2, uc(3), nombres, k, y, a, obj
  f = base & "\01_CASOS_DE_USO\CasosDeUso_EurekaBank.oom"
  Set mdl = app.OpenModel(f, 1)
  Set d = mdl.DefaultDiagram
  For Each obj In mdl.Actors
    If InStr(obj.Name, "Empleado") > 0 Then Set actor = obj
  Next
  nombres = Array("Convertir moneda", "Pagar con codigo QR", "Consultar agencias", "Calcular ruta a una agencia")
  y = -52000
  For k = 0 To 3
    Set uc(k) = mdl.UseCases.CreateNew()
    uc(k).Name = nombres(k): uc(k).Code = Replace(nombres(k), " ", "_")
    Set s = d.AttachObject(uc(k))
    Set r = s.Rect
    r.Left = 0: r.Top = y: r.Right = 12000: r.Bottom = y - 5400
    y = y - 8400
    Set a = mdl.UseCaseAssociations.CreateNew()
    a.Object1 = actor: a.Object2 = uc(k)
    d.AttachLinkObject a, actor, uc(k)
  Next
  Set ext1 = mdl.Actors.CreateNew()
  ext1.Name = "Frankfurter (tasas de cambio)": ext1.Code = "Frankfurter"
  Set s = d.AttachObject(ext1)
  Set r = s.Rect: r.Left = 30000: r.Top = -56000: r.Right = 34800: r.Bottom = -59600
  Set ext2 = mdl.Actors.CreateNew()
  ext2.Name = "OpenStreetMap y OSRM (mapa y rutas)": ext2.Code = "OSM_OSRM"
  Set s = d.AttachObject(ext2)
  Set r = s.Rect: r.Left = 30000: r.Top = -72000: r.Right = 34800: r.Bottom = -75600
  Dim pares, p
  pares = Array(Array(0, ext1), Array(1, ext1), Array(2, ext2), Array(3, ext2))
  For Each p In pares
    Set a = mdl.UseCaseAssociations.CreateNew()
    a.Object1 = p(1): a.Object2 = uc(p(0))
    d.AttachLinkObject a, p(1), uc(p(0))
  Next
  mdl.Save
  d.ExportImage base & "\01_CASOS_DE_USO\CasosDeUso_EurekaBank.png"
  mdl.Close
End Sub

' ------------------------------------------------------------------ clases
Function Clase(mdl, d, nombre, estereotipo, x, y, ops)
  Dim c, s, r, o, op
  Set c = mdl.Classes.CreateNew()
  c.Name = nombre: c.Code = nombre
  If estereotipo <> "" Then c.Stereotype = estereotipo
  For Each op In ops
    Set o = c.Operations.CreateNew()
    o.Name = op(0): o.ReturnType = op(1)
  Next
  Set s = d.AttachObject(c)
  Set r = s.Rect
  r.Left = x: r.Top = y: r.Right = x + 19000: r.Bottom = y - 9000
  Set Clase = c
End Function

Sub Clases()
  Dim f, mdl, d, rec, sm, rp, pv, fk, a, obj, nm
  f = base & "\04_CLASES\DiagramaClases_EurekaBank.oom"
  Set mdl = app.OpenModel(f, 1)
  Set d = mdl.DefaultDiagram
  Set sm = Clase(mdl, d, N("ServicioMashup", "ServicioMashup"), "", 60000, 0, Array( _
     Array(N("convertir", "Convertir"), "Conversion"), Array(N("pagar", "Pagar"), "ResultadoPago"), _
     Array(N("agencias", "Agencias"), "List"), Array(N("identificar", "Identificar"), "Establecimiento"), Array(N("historial", "Historial"), "List")))
  Set rp = Clase(mdl, d, "MashupRepositorio", "", 60000, -22000, Array( _
     Array(N("agencias", "Agencias"), "List"), Array(N("pagoPorClave", "PagoPorClave"), "Pago"), _
     Array(N("pagar", "Pagar"), "Pago"), Array(N("historial", "Historial"), "List")))
  Set pv = Clase(mdl, d, N("ProveedorTasas", "IProveedorTasas"), "interface", 85000, 0, Array(Array(N("obtener", "Obtener"), "Tasa")))
  Set fk = Clase(mdl, d, "FrankfurterClient", "", 85000, -14000, Array(Array(N("obtener", "Obtener"), "Tasa")))
  For Each obj In mdl.Classes
    nm = obj.Name
    If nm = "RecursosREST" Or nm = "ServicioEureka" Then Set rec = obj
  Next
  Dim pares, p
  pares = Array(Array(sm, rp), Array(sm, pv))
  For Each p In pares
    Set a = mdl.Associations.CreateNew()
    a.Object1 = p(0): a.Object2 = p(1)
    d.AttachLinkObject a, p(0), p(1)
  Next
  Set a = mdl.Dependencies.CreateNew()
  a.Object1 = fk: a.Object2 = pv
  d.AttachLinkObject a, fk, pv
  mdl.Save
  d.ExportImage base & "\04_CLASES\DiagramaClases_EurekaBank.png"
  mdl.Close
End Sub

' ------------------------------------------------------------------ secuencia: pago con QR (copia de la de transferencia)
Sub Secuencia()
  Dim src, dst, mdl, d, m, ruta
  src = base & "\03_SECUENCIA\Secuencia_Transferencia.oom"
  dst = base & "\03_SECUENCIA\Secuencia_PagoQR.oom"
  fso.CopyFile src, dst, True
  Set mdl = app.OpenModel(dst, 1)
  Set d = mdl.DefaultDiagram
  If soap Then ruta = "pagarQr (token, cuentaOrigen, monto, clave)" Else ruta = "POST /api/pagos-qr (token, cuentaOrigen, monto, clave)"
  Dim textos, k
  textos = Array("1: elige el comercio, la cuenta y el monto", "2: " & ruta, "3: inicia la transaccion, busca el pago por clave y bloquea las cuentas", _
                 "4: consulta la tasa del dia a Frankfurter si las monedas difieren; debita, acredita y guarda el pago", "5: confirma (commit)", "6: comprobante con el numero de pago (repetido = falso)", "7: muestra el comprobante")
  For Each m In mdl.Messages
    k = CInt(Left(m.Name, 1)) - 1
    m.Name = textos(k)
  Next
  mdl.Name = "Secuencia - Pago con QR"
  d.Name = "Secuencia - Pago con QR"
  mdl.Save
  d.ExportImage base & "\03_SECUENCIA\Secuencia_PagoQR.png"
  mdl.Close
End Sub

On Error Resume Next
CasosDeUso
If Err.Number <> 0 Then WScript.Echo "casos de uso: " & Err.Description: Err.Clear
Clases
If Err.Number <> 0 Then WScript.Echo "clases: " & Err.Description: Err.Clear
Secuencia
If Err.Number <> 0 Then WScript.Echo "secuencia: " & Err.Description: Err.Clear
WScript.Echo "fin"
