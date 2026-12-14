"""Contenido del manual de cada proyecto TG1.x (texto comun + diferencias por proyecto). Se ejecuta con genera.py."""
import glob
import os

from manualgen import Manual, archivo, bloque, sql_tabla

P2 = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CAP = os.path.join(os.path.dirname(os.path.abspath(__file__)), "capturas")
INTEGRANTES = "Miranda Alison, Morán Lenin y Vivanco Gabriel"


def proyecto(prefijo):
    return glob.glob(os.path.join(P2, prefijo + "*"))[0]


def img(*partes):
    """Ruta de una captura si existe (si no, devuelve la ruta esperada y el manual pone el marcador amarillo)."""
    return os.path.join(*partes)


def cap(tg, nombre):
    return os.path.join(CAP, tg, nombre)


PR_MYSQL = os.path.join(P2, "PR2.1. CREAR_BDD_MySQL_AWS_GR07", "EVIDENCIAS")
PR_SQL = os.path.join(P2, "PR2.2. CREAR_BDD_SQL_AWS_GR07", "EVIDENCIAS")


def construir(cfg):
    tg = cfg["tg"]
    raiz = proyecto(tg)
    soap = cfg["estilo"] == "SOAP"
    net = cfg["leng"] == "NET"
    sqlsrv = cfg["bd"] == "SQL Server"
    S = os.path.join(raiz, cfg["servidor"])           # carpeta del servidor
    bdd = os.path.join(raiz, "03. BDD")
    estilo_txt = "SOAP" if soap else "RESTful"
    leng_txt = ".NET" if net else "Java"

    m = Manual(cfg["tema"], "GRUPO 7", "05/12/2026", INTEGRANTES)
    m.datos_generales(cfg)
    m.indices()

    # ================================================================== INTRODUCCION Y OBJETIVOS
    m.h1("INTRODUCCIÓN")
    m.p(f"EurekaBank es una aplicación bancaria de práctica que permite iniciar sesión, consultar cuentas y movimientos y registrar "
        f"depósitos, retiros y transferencias. En esta versión ({cfg['clave']}) el servicio se construye con **{estilo_txt} sobre {leng_txt}**, "
        f"la base de datos vive en la nube (**Amazon RDS para {cfg['bd']}**) y se agrega un **mashup web** que integra tres fuentes "
        "externas: tasas de cambio (Frankfurter), códigos QR para pagar a establecimientos y mapas con rutas hacia las agencias (OpenStreetMap y OSRM).")
    m.p("El presente manual describe, paso a paso, cómo se creó la base de datos en AWS, cómo se programó el servidor, cómo se construyeron los cuatro "
        "clientes (consola, escritorio, web y móvil) y cómo se probó el conjunto. Los clientes de consola y de escritorio usan la nube sin el mashup; "
        "el mashup está disponible en los clientes web y móvil, como pidió el docente.")
    m.h1("OBJETIVOS")
    m.h2("OBJETIVO GENERAL")
    m.p(f"Desarrollar e implementar un servicio {estilo_txt} en {leng_txt} para EurekaBank que use una base de datos {cfg['bd']} alojada en Amazon RDS, "
        "con clientes de consola, escritorio, web y móvil, e incorporar un mashup de conversión de moneda, pagos con código QR y localización de agencias.")
    m.h2("OBJETIVOS ESPECÍFICOS")
    m.lista([
        f"Crear y configurar una instancia de {cfg['bd']} en Amazon RDS y cargar en ella el modelo de datos y los datos iniciales de EurekaBank.",
        f"Programar el servidor {estilo_txt} en {leng_txt} con capas de datos, reglas de negocio y exposición del servicio, sin guardar claves en el código.",
        "Integrar un proveedor externo de tipos de cambio y usarlo para convertir montos y para pagos entre cuentas de distinta moneda.",
        "Implementar pagos con código QR con idempotencia y transacciones ACID (débito, crédito y comprobante en una sola operación).",
        "Mostrar las agencias en un mapa, ubicar al cliente y calcular rutas alternativas con distancia y tiempo estimados.",
        "Construir los clientes de consola, escritorio, web y móvil sobre el mismo servicio y verificar su funcionamiento con pruebas automatizadas y manuales.",
    ])

    # ================================================================== MARCO TEORICO
    m.h1("MARCO TEÓRICO")
    if soap:
        m.h2("SERVICIOS WEB SOAP")
        m.p("SOAP (Simple Object Access Protocol) es un protocolo para intercambiar mensajes XML entre aplicaciones. El contrato del servicio se publica en un "
            "documento WSDL que describe las operaciones, los mensajes y el espacio de nombres. El cliente envía un sobre (`Envelope`) con un cuerpo (`Body`) "
            "que nombra la operación, y el servidor responde con otro sobre. Es más estricto y pesado que REST, pero ofrece un contrato formal y herramientas de generación de clientes.")
        m.p("En EurekaBank el espacio de nombres del contrato es `http://ws.eurekabank.monster.edu.ec/` y es el mismo en el servidor Java y en el .NET, de modo que los clientes sirven con ambos cambiando solo la dirección.")
    else:
        m.h2("SERVICIOS WEB RESTFUL")
        m.p("REST (Representational State Transfer) es un estilo de arquitectura que expone recursos mediante URL y los manipula con los verbos HTTP (GET, POST, PUT, DELETE). "
            "Los mensajes viajan casi siempre en JSON y el estado de la respuesta se indica con códigos HTTP (200, 400, 404, 422, 503...). Es ligero, fácil de consumir desde web y móvil y no exige un contrato formal.")
        m.p("En EurekaBank cada operación bancaria y cada función del mashup es un recurso bajo `/api`, por ejemplo `GET /api/cuentas` o `POST /api/pagos-qr`.")
    m.h2("AMAZON RDS")
    m.p(f"Amazon Relational Database Service (RDS) es un servicio administrado de bases de datos relacionales. AWS se ocupa de la instalación, los respaldos y el mantenimiento; "
        f"el equipo solo configura la instancia (motor, tamaño, almacenamiento, red y credenciales). En este proyecto se usa el motor **{cfg['bd']}** en la región us-east-2 (Ohio). "
        "La conexión se hace mediante un punto de enlace (endpoint) público protegido por un grupo de seguridad que solo permite las direcciones IP autorizadas.")
    m.h2("MASHUP WEB")
    m.p("Un mashup combina datos o funciones de varias fuentes en una sola aplicación. EurekaBank integra sus propios datos (cuentas, movimientos, agencias) con tres servicios externos: "
        "**Frankfurter** (tipos de cambio), **OpenStreetMap con Leaflet** (mapa) y **OSRM** (cálculo de rutas). Los códigos QR se generan en el servidor con una biblioteca estándar.")
    m.h2("TIPOS DE CAMBIO CON FRANKFURTER")
    m.p("Frankfurter es una API pública y gratuita de tipos de cambio publicados por bancos centrales. La consulta `GET https://api.frankfurter.dev/v2/rate/{de}/{a}` devuelve la fecha, "
        "la moneda base, la moneda destino y la tasa. Como depende de internet, el servidor guarda cada tasa 15 minutos, reintenta una vez si falla y, como último recurso, usa la última tasa guardada "
        "(máximo 24 horas) marcándola como obsoleta.")
    m.h2("CÓDIGOS QR Y PAGOS")
    m.p("El código QR de un establecimiento contiene el texto `EUREKABANK|PAY|<identificador>`. El QR solo identifica al comercio; no autoriza el pago por sí mismo. "
        "El cliente elige la cuenta desde la cual paga, revisa el monto y confirma. El servidor aplica el pago en una transacción única y usa una clave de idempotencia para que reintentar la misma solicitud no cobre dos veces.")
    m.h2("MAPAS Y RUTAS")
    m.p("Leaflet es una biblioteca JavaScript para mapas interactivos que muestra mosaicos de OpenStreetMap. OSRM (Open Source Routing Machine) calcula rutas por carretera entre dos puntos y puede devolver alternativas con "
        "distancia y duración. La ubicación del cliente se obtiene con la API de geolocalización del navegador o, si no se concede permiso, marcándola manualmente en el mapa.")

    # ================================================================== PARTE PRACTICA
    m.h1("PARTE PRÁCTICA")
    m.h2("HERRAMIENTAS Y VERSIONES")
    filas = [["Sistema operativo", "Windows 11 Pro"], ["Base de datos en la nube", f"Amazon RDS para {cfg['bd']} (us-east-2)"]]
    filas += cfg["herramientas"]
    filas += [["Cliente de base de datos", cfg["cliente_bd"]], ["Navegador", "Google Chrome / panel de navegador integrado"], ["Control de versiones", "Git"]]
    m.tabla(["Herramienta", "Detalle"], filas, "Herramientas y versiones usadas", anchos=[5, 10])

    m.h2("ARQUITECTURA DE LA SOLUCIÓN")
    m.p("El servidor es la única pieza que habla con la base de datos y con los servicios externos. Los cuatro clientes consumen el servicio por red; "
        "ninguno recibe claves de base de datos ni llama directamente a AWS.")
    m.figura(cfg["uml_arq"], "Arquitectura general de la solución")
    m.p("Capas del servidor:")
    m.lista(cfg["capas"])
    m.h2("MODELO DE DATOS")
    m.p("El modelo base tiene nueve tablas (moneda, sucursal, empleado, usuario, cliente, cuenta, tipo_movimiento, movimiento e intento_acceso). "
        "Para el mashup se agregan cuatro: `agencia`, `establecimiento`, `codigo_qr` y `pago_qr`. Se mantienen en scripts separados para no modificar lo ya existente.")
    m.figura(cfg["mer_fisico"], "Modelo entidad-relación físico de EurekaBank")
    m.figura(cfg["uml_clases"], "Diagrama de clases", ancho=14)

    # ------------------------------------------------------------------ BASE DE DATOS EN LA NUBE
    m.h2("BASE DE DATOS EN LA NUBE (AMAZON RDS)")
    m.h3("CREACIÓN DE LA INSTANCIA")
    pr = PR_SQL if sqlsrv else PR_MYSQL
    pasos = cfg["pasos_rds"]
    for archivo_img, texto, pie in pasos:
        m.p(texto)
        m.figura(os.path.join(pr, archivo_img), pie)
    m.h3("SEGURIDAD DE LA INSTANCIA")
    m.lista([
        "El **grupo de seguridad** solo permite la conexión entrante al puerto " + ("1433" if sqlsrv else "3306") + " desde la dirección IP del equipo de trabajo. Si cambia la IP pública hay que actualizar la regla.",
        "El usuario `admin` y su contraseña se definen al crear la instancia. **La contraseña no se guarda en ningún archivo del proyecto**: los programas la reciben por variable de entorno y los scripts la piden por pantalla.",
        "Mientras no se usa, la instancia se detiene desde la consola (*Acciones → Detener temporalmente*) para no consumir crédito. AWS la vuelve a encender sola a los siete días.",
    ])
    m.h3("CARGA DEL MODELO DE DATOS")
    m.p("Los scripts SQL del proyecto están en la carpeta `03. BDD`. A continuación se muestra la sentencia que crea la tabla de cuentas y la de movimientos, tal como se ejecutó en la nube.")
    for tabla, pie in (("cuenta", "Tabla cuenta"), ("movimiento", "Tabla movimiento")):
        try:
            m.codigo(sql_tabla(os.path.join(bdd, cfg["sql_base"]), tabla), f"Script de creación de la {pie.lower()}")
        except ValueError:
            pass
    if sqlsrv:
        m.figura(os.path.join(PR_SQL, "10_PowerShell_sqlcmd.png"), "Creación de tablas y datos en RDS con sqlcmd y verificación", ancho=14)
    else:
        m.figura(os.path.join(PR_MYSQL, "18_PowerShell_crear_base_tablas_datos.png"), "Creación de la base y las tablas en RDS con el cliente mysql", ancho=14)
        m.figura(os.path.join(PR_MYSQL, "19_PowerShell_verificacion.png"), "Verificación de tablas y datos en RDS", ancho=14)

    m.h3("TABLAS DEL MASHUP")
    m.p("El script del mashup crea cuatro tablas y carga datos de demostración: seis agencias activas y una inactiva en Quito y alrededores, dos clientes comerciantes con su cuenta (una en soles y otra en dólares), "
        "dos establecimientos y su código QR. Se puede ejecutar varias veces sin duplicar datos.")
    for tabla in ("agencia", "establecimiento", "codigo_qr", "pago_qr"):
        m.codigo(sql_tabla(os.path.join(bdd, cfg["sql_mashup"]), tabla), f"Script de creación de la tabla {tabla}")
    m.h3("SCRIPT DE CARGA PARA LA NUBE")
    m.p("Para no escribir los comandos a mano se incluyó en la raíz del proyecto el script `instalar-bd-nube.ps1`. Pide la clave por pantalla, la pasa al cliente de base de datos por una variable de entorno de ese proceso "
        "y la elimina al terminar.")
    m.codigo(archivo(os.path.join(raiz, "instalar-bd-nube.ps1"), 1, 60), "Script instalar-bd-nube.ps1", maximo=60)
    m.figura(cap(tg, "01_instalar_bd_nube.png"), "Ejecución de instalar-bd-nube.ps1 contra Amazon RDS")

    # ------------------------------------------------------------------ SERVIDOR
    m.h2("PROYECTO SERVIDOR")
    m.h3("CREACIÓN DEL PROYECTO")
    m.p(cfg["texto_crear_servidor"])
    m.h3("ESTRUCTURA")
    m.codigo(cfg["arbol_servidor"], "Estructura de carpetas del servidor")
    m.h3("DEPENDENCIAS")
    m.p(cfg["texto_dependencias"])
    m.codigo(cfg["cod"]["dependencias"](), "Archivo de dependencias del servidor", maximo=70)
    m.h3("CONEXIÓN A LA BASE DE DATOS")
    m.p(cfg["texto_conexion"])
    m.codigo(cfg["cod"]["conexion"](), "Clase de conexión a la base de datos")
    if cfg["cod"].get("config"):
        m.codigo(cfg["cod"]["config"](), "Configuración con el punto de enlace de RDS y sin contraseña", maximo=30)
    m.h3("ACCESO A DATOS Y TRANSACCIONES")
    m.p("Las operaciones que mueven dinero (depósito, retiro y transferencia) se ejecutan dentro de una sola transacción: se bloquean las cuentas en un orden fijo para evitar interbloqueos, "
        "se valida el saldo, se actualiza el saldo y se inserta el movimiento. Si algo falla, se revierte todo.")
    m.codigo(cfg["cod"]["transferir"](), "Transferencia entre cuentas en una transacción")
    m.codigo(cfg["cod"]["mover"](), "Aplicación de los pasos de una operación")
    m.h3("REGLAS DE NEGOCIO")
    m.p("La capa de servicio valida los datos antes de tocar la base: cuenta origen obligatoria, importe mayor a cero, tipo de movimiento permitido y, para transferencias, una cuenta destino distinta. "
        "También verifica las credenciales: la clave se guarda con sal y SHA-256, nunca en texto plano, y cada intento de acceso queda registrado.")
    m.codigo(cfg["cod"]["registrar"](), "Validación y registro de un movimiento")
    m.h3("EXPOSICIÓN DEL SERVICIO")
    m.p(cfg["texto_exposicion"])
    m.tabla(cfg["tabla_ops"][0], cfg["tabla_ops"][1], "Operaciones que expone el servicio", anchos=cfg["tabla_ops"][2])
    for cod_key, pie in cfg["cod"]["exposicion"]:
        m.codigo(cfg["cod"][cod_key](), pie)
    m.figura(cap(tg, "03_servicio_prueba.png"), cfg["pie_servicio"])

    m.h3("MÓDULO DE CONVERSIÓN DE MONEDA")
    m.p("El cliente HTTP de Frankfurter se oculta detrás de una interfaz (`IProveedorTasas` / `ProveedorTasas`). Así las pruebas automatizadas usan una tasa fija sin internet y el servicio real usa la API pública. "
        "La conversión valida las monedas contra una lista permitida (USD, PEN, EUR, GBP, COP, MXN, CAD, CHF, JPY, BRL, CLP y ARS) y limita el monto a 1 000 000.")
    m.codigo(cfg["cod"]["frankfurter"](), "Cliente de Frankfurter con caché, reintento y tasa obsoleta")
    m.codigo(cfg["cod"]["convertir"](), "Regla de negocio de la conversión")
    m.h3("MÓDULO DE PAGOS CON CÓDIGO QR")
    m.p("El código QR se genera en el servidor (biblioteca " + cfg["lib_qr"] + "). El pago sigue este flujo: se identifica al comercio por su token, se determina la moneda de la cuenta del cliente, "
        "si es distinta a la del comercio se convierte con la tasa del momento, y se ejecutan en una sola transacción el débito, el crédito y el registro del pago. "
        "Si llega otra solicitud con la misma clave de idempotencia, se devuelve el pago original marcado como repetido y no se mueve dinero.")
    m.codigo(cfg["cod"]["qr"](), "Generación del código QR y lectura de su contenido")
    m.codigo(cfg["cod"]["pagar_servicio"](), "Regla de negocio del pago con QR")
    m.codigo(cfg["cod"]["pagar_repo"](), "Transacción del pago con QR", maximo=70)
    m.h3("MÓDULO DE AGENCIAS")
    m.p("Las agencias activas se leen de la base de datos y se entregan con su dirección, teléfono, horario, servicios y coordenadas. El cálculo de rutas lo hace el cliente con OSRM, "
        "así el servidor no depende de ese servicio externo.")
    m.codigo(cfg["cod"]["agencias"](), "Consulta de agencias activas")

    m.h3("PRUEBAS AUTOMATIZADAS DEL SERVIDOR")
    m.p(cfg["texto_pruebas_servidor"])
    m.tabla(["Grupo de pruebas", "Qué verifican"], cfg["tabla_pruebas"], "Pruebas automatizadas del servidor", anchos=[5.5, 9.5])
    m.figura(cap(tg, "04_pruebas_servidor.png"), "Resultado de las pruebas automatizadas del servidor")
    m.h3("EJECUCIÓN DEL SERVIDOR CONTRA LA NUBE")
    m.p("El script `ejecutar-servidor-nube.ps1` pide la clave de RDS, la deja disponible solo para el proceso del servidor y lo inicia. En ningún momento se escribe la clave en un archivo.")
    m.codigo(archivo(os.path.join(raiz, "ejecutar-servidor-nube.ps1"), 1, 50), "Script ejecutar-servidor-nube.ps1", maximo=50)
    m.figura(cap(tg, "05_servidor_en_nube.png"), "Servidor en ejecución usando la base de Amazon RDS")

    # ------------------------------------------------------------------ CLIENTES
    m.h2("CLIENTE DE CONSOLA")
    m.p(cfg["texto_consola"])
    m.codigo(cfg["cod"]["consola"](), "Cliente de consola", maximo=60)
    m.figura(cfg.get("ev_consola") or cap(tg, "10_consola.png"), "Cliente de consola conectado al servicio en la nube")
    m.h2("CLIENTE DE ESCRITORIO")
    m.p(cfg["texto_escritorio"])
    m.codigo(cfg["cod"]["escritorio"](), "Cliente de escritorio", maximo=60)
    m.figura(cfg.get("ev_escritorio_login") or cap(tg, "11_escritorio_login.png"), "Cliente de escritorio: inicio de sesión")
    m.figura(cfg.get("ev_escritorio_cuentas") or cap(tg, "12_escritorio_cuentas.png"), "Cliente de escritorio: cuentas")

    m.h2("CLIENTE WEB (CON MASHUP)")
    m.p(cfg["texto_web"])
    m.codigo(cfg["cod"]["web_mashup"](), cfg["pie_web_mashup"], maximo=70)
    m.codigo(cfg["cod"]["web_puente"](), cfg["pie_web_puente"], maximo=70)
    m.figura(cfg.get("ev_web_login") or cap(tg, "20_web_login.png"), "Cliente web: inicio de sesión")
    m.figura(cfg.get("ev_web_cuentas") or cap(tg, "21_web_cuentas.png"), "Cliente web: cuentas")
    m.figura(cap(tg, "22_web_conversion.png"), "Cliente web: conversión de moneda con tasa de Frankfurter")
    m.figura(cap(tg, "23_web_pago_qr.png"), "Cliente web: lectura del QR y formulario de pago")
    m.figura(cap(tg, "24_web_comprobante.png"), "Cliente web: comprobante del pago e historial")
    m.figura(cap(tg, "25_web_agencias.png"), "Cliente web: agencias en el mapa y rutas alternativas")

    m.h2("CLIENTE MÓVIL (CON MASHUP)")
    m.p(cfg["texto_movil"])
    m.codigo(cfg["cod"]["movil_a"](), cfg["pie_movil_a"], maximo=70)
    m.codigo(cfg["cod"]["movil_b"](), cfg["pie_movil_b"], maximo=70)
    m.p(cfg["texto_movil_permisos"])
    m.figura(cfg.get("ev_movil_login") or cap(tg, "30_movil_login.png"), "Aplicación móvil: inicio de sesión", alto_max=11)
    m.figura(cap(tg, "31_movil_menu.png"), "Aplicación móvil: cuentas y menú con las opciones del mashup", alto_max=11)
    m.figura(cap(tg, "32_movil_pago.png"), "Aplicación móvil: pago con código QR", alto_max=11)
    m.figura(cap(tg, "33_movil_agencias.png"), "Aplicación móvil: agencias y mapa", alto_max=11)

    # ------------------------------------------------------------------ PRUEBAS
    m.h2("PRUEBAS INTEGRALES CONTRA LA NUBE")
    m.p("Con las dos piezas encendidas (instancia de RDS disponible y servidor iniciado con el script) se ejecuta la siguiente lista de casos. "
        "La columna Resultado indica lo comprobado hasta el momento; las celdas amarillas son pruebas contra AWS que todavía no se han ejecutado y se anotan en el momento de la sustentación.")
    casos = [
        ["CP-01", "Iniciar sesión con usuario válido", "Acceso concedido y registro del intento", "Aprobado en pruebas automatizadas", "Aprobado en AWS (05/12/2026)"],
        ["CP-02", "Iniciar sesión con clave incorrecta", "Acceso denegado y registro del intento", "Aprobado en pruebas automatizadas", "Pendiente en AWS"],
        ["CP-03", "Consultar cuentas y movimientos", "Listas completas con nombre del cliente", "Aprobado en pruebas automatizadas", "Aprobado en AWS (05/12/2026)"],
        ["CP-04", "Transferencia entre dos cuentas", "Débito, crédito y dos movimientos en una transacción", "Aprobado en pruebas automatizadas", "Pendiente en AWS"],
        ["CP-05", "Retiro mayor al saldo", "Rechazo con mensaje y sin cambios", "Aprobado en pruebas automatizadas", "Pendiente en AWS"],
        ["CP-06", "Convertir 10 USD a PEN", "Resultado = monto × tasa del día", "Aprobado con tasa simulada", "Aprobado con Frankfurter real y AWS (05/12/2026)"],
        ["CP-07", "Pago QR en la misma moneda", "Cuenta del cliente debitada y la del comercio acreditada", "Aprobado en pruebas automatizadas", "Aprobado en AWS (05/12/2026)"],
        ["CP-08", "Pago QR entre monedas distintas", "Se debita el equivalente con la tasa del momento", "Aprobado en pruebas automatizadas", "Pendiente en AWS"],
        ["CP-09", "Repetir el pago con la misma clave", "No se cobra dos veces; respuesta marcada como repetida", "Aprobado en pruebas automatizadas", "Pendiente en AWS"],
        ["CP-10", "Pago con saldo insuficiente", "Rechazo sin movimientos ni registro de pago", "Aprobado en pruebas automatizadas", "Pendiente en AWS"],
        ["CP-11", "Ver agencias y ubicar al cliente", "Siete marcadores visibles menos la agencia inactiva", "Aprobado en navegador y emulador", "Aprobado en AWS (05/12/2026)"],
        ["CP-12", "Calcular ruta más rápida y más corta", "Dos rutas con distancia y tiempo", "Aprobado en navegador y emulador", "No depende de AWS"],
    ]
    amarillos = {(i, 4) for i in range(len(casos))}
    for _i in (0, 2, 5, 6, 10, 11):
        amarillos.discard((_i, 4))
    m.tabla(["Código", "Caso de prueba", "Resultado esperado", "Resultado comprobado", "Contra la nube"], casos,
            "Casos de prueba del proyecto", anchos=[1.4, 4.2, 4.6, 3.1, 2.7], amarillo=amarillos)
    m.figura(cap(tg, "40_prueba_nube_cuentas.png"), "Consulta de cuentas desde un cliente usando la base de AWS")
    m.figura(cap(tg, "41_prueba_nube_pago.png"), "Pago con QR registrado en la base de AWS")

    # ------------------------------------------------------------------ CIERRE
    m.h2("LIMITACIONES CONOCIDAS")
    m.lista(cfg["limitaciones"])
    m.h2("CONCLUSIONES")
    m.lista(cfg["conclusiones"])
    m.h2("RECOMENDACIONES")
    m.lista(cfg["recomendaciones"])
    m.h2("BIBLIOGRAFÍA")
    m.lista(cfg["bibliografia"])
    m.h2("ANEXO A. GUÍA RÁPIDA PARA PROBAR CON LA NUBE")
    for i, t in enumerate([
        "Encender la instancia de RDS en la consola de AWS (*Acciones → Iniciar*) y esperar el estado **Disponible**.",
        "En la carpeta del proyecto ejecutar `.\\instalar-bd-nube.ps1` (una sola vez) y escribir la clave de `admin` cuando se pida.",
        "Ejecutar `.\\ejecutar-servidor-nube.ps1` y escribir la clave. El servidor queda activo en el puerto indicado.",
        "Abrir el cliente deseado (consola, escritorio, web o móvil) y entrar con un usuario de demostración (`lmoran`, `amiranda` o `gvivanco`).",
        "Al terminar, detener el servidor (Ctrl+C) y detener la instancia de RDS para no gastar crédito.",
    ], 1):
        m.p(f"**{i}.** {t}")
    return m
