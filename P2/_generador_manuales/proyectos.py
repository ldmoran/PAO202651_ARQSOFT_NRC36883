"""Configuracion de cada manual (rutas del codigo, textos y listas que cambian entre TG1.1 a TG1.4)."""
import glob
import os

from manualgen import archivo, bloque
from contenido import P2, PR_MYSQL, PR_SQL, proyecto

TUTOR = "Ing. Eduardo Mauricio Campaña Ortega"


def _j(*p):
    return os.path.join(*p)


def _ev(raiz, nombre):
    r = _j(raiz, "05. DOCUMENTACION", "04. EVIDENCIAS", nombre)
    return r if os.path.exists(r) else None


def _uml(raiz, *partes):
    return _j(raiz, "01. UML", "03. DIAGRAMAS", *partes)


PASOS_SQL = [
    ("01_Menu_crear_base.png", "Se ingresa a la consola de AWS, al servicio Amazon RDS en la región us-east-2 (Ohio) y se selecciona la opción Crear base de datos.", "Menú de creación de bases de datos en Amazon RDS"),
    ("02_Motor_SQLServer_capa_gratuita.png", "Se elige el motor Microsoft SQL Server, edición Express, con la plantilla de capa gratuita.", "Selección del motor Microsoft SQL Server Express"),
    ("03_Identificador_sqlserver.png", "Se define el identificador de la instancia: `eurekabank-sqlserver`.", "Identificador de la instancia"),
    ("05_Credenciales.png", "Se configura el usuario maestro `admin` con credenciales autoadministradas. La contraseña se escribe solo en este formulario y no se guarda en el proyecto.", "Credenciales del usuario maestro"),
    ("04_Acceso_publico_y_firewall.png", "Se habilita el acceso público y se crea el grupo de seguridad que permite el puerto 1433 únicamente desde la IP del equipo de trabajo.", "Acceso público y grupo de seguridad"),
    ("07_Boton_crear.png", "Se revisa el resumen y se presiona Crear base de datos.", "Confirmación de la creación de la instancia"),
    ("08_Instancias_creando.png", "La instancia aparece en estado Creando; el proceso tarda varios minutos.", "Instancia en proceso de creación"),
    ("09_Instancias_disponibles.png", "Cuando el estado cambia a Disponible la instancia ya acepta conexiones. El punto de enlace (endpoint) se copia desde los detalles.", "Instancia disponible"),
    ("12_Instancias_deteniendose.png", "Al terminar el trabajo se detiene la instancia (Acciones, Detener temporalmente) para no consumir crédito.", "Instancia deteniéndose"),
]

PASOS_MYSQL = [
    ("01_Lista_bases_vacia.png", "Se ingresa a la consola de AWS, al servicio Amazon RDS en la región us-east-2 (Ohio). La lista de bases de datos está vacía.", "Lista de bases de datos de Amazon RDS"),
    ("02_Menu_crear_base.png", "Se selecciona la opción Crear base de datos.", "Menú de creación de bases de datos"),
    ("03_Motor_y_metodo.png", "Se elige el método de creación estándar y el motor MySQL.", "Selección del motor MySQL"),
    ("04_Plantilla_y_disponibilidad.png", "Se escoge la plantilla de capa gratuita, con una sola instancia.", "Plantilla y disponibilidad"),
    ("05_Identificador_mysql.png", "Se define el identificador de la instancia: `eurekabank-mysql`.", "Identificador de la instancia"),
    ("06_Credenciales.png", "Se configura el usuario maestro `admin` con credenciales autoadministradas. La contraseña se escribe solo en este formulario y no se guarda en el proyecto.", "Credenciales del usuario maestro"),
    ("08_Clase_y_almacenamiento.png", "Se selecciona una clase de instancia pequeña (db.t4g.micro) y el almacenamiento mínimo.", "Clase de instancia y almacenamiento"),
    ("09_Conectividad_VPC.png", "Se deja la red (VPC) por defecto de la cuenta.", "Conectividad y VPC"),
    ("10_Acceso_publico_y_firewall.png", "Se habilita el acceso público y el grupo de seguridad de la instancia.", "Acceso público y grupo de seguridad"),
    ("14_Instancia_creando.png", "La instancia aparece en estado Creando; el proceso tarda varios minutos.", "Instancia en proceso de creación"),
    ("15_Instancias_disponibles.png", "Cuando el estado cambia a Disponible la instancia ya acepta conexiones.", "Instancia disponible"),
    ("16_Detalles_conexion.png", "En los detalles de la instancia se copia el punto de enlace (endpoint) y el puerto 3306.", "Detalles de conexión de la instancia"),
    ("17_Regla_firewall.png", "Se agrega la regla de entrada del puerto 3306 para la IP del equipo.", "Regla de entrada del grupo de seguridad"),
    ("21_Instancias_deteniendose.png", "Al terminar el trabajo se detiene la instancia (Acciones, Detener temporalmente) para no consumir crédito.", "Instancia deteniéndose"),
]

BIB_COMUN = [
    "Frankfurter. (s. f.). *Frankfurter: Currency data API*. https://frankfurter.dev/",
    "Project OSRM. (s. f.). *Open Source Routing Machine*. https://project-osrm.org/",
    "Agafonkin, V. (s. f.). *Leaflet: an open-source JavaScript library for interactive maps*. https://leafletjs.com/",
    "OpenStreetMap contributors. (s. f.). *OpenStreetMap*. https://www.openstreetmap.org/copyright",
    "Amazon Web Services. (s. f.). *Amazon RDS: documentación*. https://docs.aws.amazon.com/rds/",
    "Minhaz, M. (s. f.). *html5-qrcode*. https://github.com/mebjas/html5-qrcode",
]


def tg14():
    raiz = proyecto("TG1.4")
    S = _j(raiz, "04. SERVIDOR", "API_EurekaBank_RESTDOTNET_GR07")  # contiene el csproj y las carpetas de codigo
    cl = lambda *p: _j(raiz, *p)
    sh = _j(raiz, "04. CLIESC", "EurekaBankUI.Shared")
    return dict(
        tg="TG1.4", clave="TG1.4", tema="EUREKABANK RESTFUL .NET CON BASE DE DATOS EN LA NUBE Y MASHUP",
        estilo="REST", leng="NET", bd="SQL Server", servidor="04. SERVIDOR",
        herramientas=[
            [".NET SDK", "10.0.402 (servidor en net8.0; clientes en net10.0)"],
            ["Servidor web", "Kestrel (ASP.NET Core 8) con documentación Swagger"],
            ["IDE", "Visual Studio Code / Visual Studio"],
            ["Pruebas", "xUnit y Microsoft.AspNetCore.Mvc.Testing (con SQL Server real)"],
            ["Bibliotecas", "Microsoft.Data.SqlClient 6.0.1, QRCoder 1.6.0, Swashbuckle"],
            ["Cliente móvil", ".NET MAUI Blazor (Android API 36, carga de trabajo maui-android)"],
            ["Mapas y QR en el navegador", "Leaflet 1.9.4 y html5-qrcode 2.3.8 (copias locales)"],
        ],
        cliente_bd="sqlcmd (herramientas de línea de comandos de SQL Server)",
        uml_arq=_uml(raiz, "05_ARQUITECTURA", "Arquitectura_EurekaBank_REST.png"),
        uml_clases=_uml(raiz, "04_CLASES", "DiagramaClases_EurekaBank.png"),
        mer_fisico=cl("02. MER", "03. FISICO", "MER_Fisico_EurekaBank.png"),
        capas=[
            "**Controladores** (`Controladores/`): reciben la petición HTTP, validan lo mínimo y devuelven JSON con el código de estado correcto.",
            "**Servicios** (`Servicios/`): reglas de negocio (validaciones, hash de claves, reglas del pago con QR y de la conversión).",
            "**Datos** (`Datos/`): todo el SQL y las transacciones; recibe la conexión por la interfaz `IFuenteDatos`.",
            "**Integración** (`Integracion/`): cliente de Frankfurter y generación de códigos QR.",
            "**Modelos** (`Modelos/`): clases de datos que se serializan a JSON.",
        ],
        pasos_rds=PASOS_SQL, sql_base="01_CrearBaseYTablas.sql", sql_mashup="03_Mashup.sql",
        texto_crear_servidor="Se crea un proyecto **ASP.NET Core Web API** sobre .NET 8 con controladores. No se usa Entity Framework: el acceso a datos es SQL explícito con ADO.NET para controlar las transacciones y los bloqueos de las operaciones de dinero. "
                             "Los controladores llevan la ruta base `api`.",
        arbol_servidor="04. SERVIDOR/\n  API_EurekaBank_RESTDOTNET_GR07/\n    Controladores/  SesionesController, CuentasController, MovimientosController, MashupController\n"
                       "    Servicios/      ServicioEureka, ServicioMashup\n    Datos/          IFuenteDatos, EurekaRepositorio, MashupRepositorio\n"
                       "    Integracion/    Integracion.cs (Frankfurter y QRCoder)\n    Modelos/        Modelos.cs, Mashup.cs\n    Program.cs      configuración y arranque\n"
                       "  API_EurekaBank_RESTDOTNET_GR07.Pruebas/   pruebas xUnit (55)",
        texto_dependencias="El proyecto usa tres paquetes: `Microsoft.Data.SqlClient` (conexión a SQL Server), `QRCoder` (imagen del código QR) y `Swashbuckle.AspNetCore` (documentación interactiva en `/swagger`).",
        texto_conexion="La cadena de conexión **no contiene la contraseña**. La clase `ConexionSqlServer` toma primero la variable de entorno `EUREKA_DB_CONEXION` y, si no existe, la cadena de `appsettings.json`, que apunta al punto de enlace de RDS con la contraseña vacía.",
        texto_exposicion="Cada controlador expone un recurso. Las respuestas de error devuelven un JSON con `codigo` y `mensaje` y el estado HTTP correspondiente (400 datos inválidos, 422 regla de negocio, 503 servicio externo no disponible).",
        tabla_ops=(["Método y ruta", "Descripción"], [
            ["POST /api/sesiones", "Inicia sesión (usuario y contraseña)"],
            ["GET /api/cuentas", "Cuentas activas con el nombre del cliente"],
            ["GET /api/movimientos?cuenta=", "Movimientos de una cuenta o de todas"],
            ["GET /api/movimientos/tipos", "Tipos de movimiento permitidos"],
            ["POST /api/movimientos", "Registra depósito, retiro o transferencia"],
            ["GET /api/conversion/monedas", "Monedas disponibles para convertir"],
            ["GET /api/conversion?de=&a=&monto=", "Convierte un monto con la tasa de Frankfurter"],
            ["GET /api/agencias", "Agencias activas con coordenadas"],
            ["GET /api/establecimientos", "Comercios con QR vigente"],
            ["GET /api/qr/{token}  y  /png", "Datos del comercio y su imagen QR"],
            ["POST /api/pagos-qr", "Paga a un comercio (con clave de idempotencia)"],
            ["GET /api/pagos-qr?cuenta=", "Historial de pagos con QR"],
        ], [6.2, 8.8]),
        pie_servicio="Documentación Swagger del servicio REST", titulo_corto="EurekaBank RESTful en .NET con base de datos en la nube y mashup",
        pie_web_mashup="Pantalla del mashup compartida por los clientes web y móvil (Mashup.razor)", pie_web_puente="Llamadas del mashup al servicio REST con la sesión del usuario",
        ev_escritorio_login=None, ev_escritorio_cuentas=None, ev_movil_login=_ev(raiz, "Movil_Login.png"),
        lib_qr="QRCoder",
        texto_pruebas_servidor="Las pruebas usan **SQL Server real**: cada prueba crea una base temporal con los mismos scripts de `03. BDD` y la elimina al terminar. Así se verifican de verdad las transacciones y los bloqueos. "
                               "Las pruebas del mashup reemplazan solo el proveedor de tasas por uno fijo para no depender de internet.",
        tabla_pruebas=[
            ["ServicioEurekaPruebas", "Inicio de sesión (clave correcta, incorrecta, vacía, intentos y hash con sal), consultas, depósitos, retiros, transferencias y todas las reglas de rechazo."],
            ["RestExtremoAExtremoPruebas", "La API completa levantada en memoria y consumida por HTTP/JSON sobre la base temporal."],
            ["MashupPruebas", "Conversión con tasa fija, monedas inválidas, agencias activas, QR, pago en la misma moneda y entre monedas, idempotencia, saldo insuficiente, historial y PNG del QR."],
            ["MashupRestPruebas", "Los recursos del mashup por HTTP: conversión, agencias, QR e imagen, pago con el texto del QR y reintento sin doble cobro."],
        ],
        texto_consola="El cliente de consola es un menú numerado que usa la clase `RestClient` compartida con el escritorio y el móvil. No incluye el mashup. La dirección del servicio se toma del primer argumento, de `EUREKA_URL` o de `http://localhost:5081`.",
        texto_escritorio="El cliente de escritorio es una ventana WPF que aloja un `BlazorWebView` con la interfaz compartida `EurekaBankUI.Shared`. Usa el mismo servicio y no incluye el mashup: el menú extra solo se registra en los clientes web y móvil.",
        texto_web="El cliente web es una aplicación **Blazor Server**. El navegador nunca habla con el servicio REST: cada llamada pasa por el circuito del usuario, que conserva la sesión. "
                  "La pantalla del mashup (`Mashup.razor`) vive en la librería compartida; carga las tres secciones (Conversión, Pago QR y Agencias) del archivo `mashup.js`, que arma la interfaz con Leaflet y html5-qrcode.",
        texto_movil="El cliente móvil es una aplicación **.NET MAUI Blazor** para Android que reutiliza la misma interfaz compartida y la misma pantalla del mashup. El menú inferior muestra las opciones Conversión, Pago QR y Agencias, que en el escritorio no existen. "
                    "Los códigos QR del comercio se muestran como imágenes incrustadas (data URL) porque en el teléfono no hay servidor web local.",
        texto_movil_permisos="La lectura de QR con la cámara y la ubicación del cliente dependen de los permisos que conceda el WebView del dispositivo. Si no se conceden, el pago se hace con la opción **Subir una foto del QR** y la ubicación se marca a mano en el mapa; ambas opciones funcionan siempre.",
        pie_movil_a="Registro de servicios y del menú del mashup en la aplicación móvil", pie_movil_b="Proyecto de la aplicación móvil (MAUI)",
        limitaciones=[
            "La cámara para leer QR en un navegador de escritorio solo funciona en `localhost` o con HTTPS. En el móvil .NET MAUI depende del permiso del WebView; la opción de subir una foto siempre está disponible.",
            "Los tipos de cambio dependen de internet. Si Frankfurter no responde y hay una tasa guardada de menos de 24 horas, se usa marcada como obsoleta; si no, el servicio responde 503 con un mensaje claro.",
            "No se incluyen la anulación de pagos ni el registro de clientes: la aplicación es operada por empleados.",
            "La sesión no usa tokens firmados ni HTTPS. Para un entorno real se recomienda JWT y TLS entre clientes y servicio.",
            "Los clientes de consola y escritorio no incluyen el mashup por requerimiento del docente.",
        ],
        conclusiones=[
            "Mantener todo el SQL en una sola capa con transacciones y bloqueos en orden fijo permitió que los depósitos, retiros, transferencias y pagos con QR sean atómicos sin importar el motor ni el cliente que los invoque.",
            "Separar el proveedor de tasas detrás de una interfaz hizo posible probar la conversión y los pagos entre monedas sin internet y, al mismo tiempo, usar la API pública real en producción.",
            "La idempotencia en los pagos con QR evita cobros dobles por reintentos de red, un problema real en aplicaciones móviles.",
            "Pasar las contraseñas por variables de entorno y por scripts que las piden en pantalla permitió usar la base en la nube sin dejar secretos en el repositorio.",
            "Reutilizar la misma interfaz Blazor en escritorio, web y móvil redujo el trabajo y garantizó que el mashup se vea y se comporte igual en web y móvil.",
        ],
        recomendaciones=[
            "Detener la instancia de RDS cuando no se use y programar un recordatorio, porque AWS la enciende sola a los siete días.",
            "Restringir el grupo de seguridad a la IP real del equipo y revisarlo si cambia la conexión a internet.",
            "Crear un usuario de base de datos con permisos limitados para la aplicación en lugar de usar `admin`.",
            "Incorporar HTTPS y autenticación con tokens antes de exponer el servicio fuera del laboratorio.",
            "Guardar las tasas de cambio más recientes en una tabla para tener un respaldo propio cuando el proveedor externo falle.",
        ],
        bibliografia=BIB_COMUN + [
            "Microsoft. (s. f.). *ASP.NET Core documentation*. https://learn.microsoft.com/aspnet/core",
            "Microsoft. (s. f.). *Documentación de SQL Server*. https://learn.microsoft.com/sql/sql-server",
            "Herrmann, R. (s. f.). *QRCoder*. https://github.com/codebude/QRCoder",
            "Fielding, R. T. (2000). *Architectural Styles and the Design of Network-based Software Architectures* [Tesis doctoral]. University of California, Irvine.",
        ],
        ev_web_login=_ev(raiz, "Web_Login.png"), ev_web_cuentas=_ev(raiz, "Web_Cuentas.png"), ev_consola=None,
        cod=dict(
            dependencias=lambda: archivo(_j(S, "API_EurekaBank_RESTDOTNET_GR07.csproj")),
            conexion=lambda: archivo(_j(S, "Datos", "IFuenteDatos.cs"), 1, 49),
            config=lambda: archivo(_j(S, "appsettings.json")),
            transferir=lambda: bloque(_j(S, "Datos", "EurekaRepositorio.cs"), r"public void Transferir"),
            mover=lambda: bloque(_j(S, "Datos", "EurekaRepositorio.cs"), r"private void Mover"),
            registrar=lambda: bloque(_j(S, "Servicios", "ServicioEureka.cs"), r"public ResultadoOperacion Registrar", maximo=45),
            exposicion=[("ctl_mov", "Controlador de movimientos"), ("ctl_ses", "Controlador de sesiones"), ("ctl_mashup", "Recurso de pago con QR del mashup")],
            ctl_mov=lambda: archivo(_j(S, "Controladores", "MovimientosController.cs")),
            ctl_ses=lambda: archivo(_j(S, "Controladores", "SesionesController.cs")),
            ctl_mashup=lambda: bloque(_j(S, "Controladores", "MashupController.cs"), r"public IActionResult Pagar\(\[FromBody\]", extra_antes=1),
            frankfurter=lambda: bloque(_j(S, "Integracion", "Integracion.cs"), r"public Tasa Obtener", maximo=30),
            convertir=lambda: bloque(_j(S, "Servicios", "ServicioMashup.cs"), r"public Conversion Convertir"),
            qr=lambda: archivo(_j(S, "Integracion", "Integracion.cs"), 86, 112),
            pagar_servicio=lambda: bloque(_j(S, "Servicios", "ServicioMashup.cs"), r"public ResultadoPago Pagar", maximo=50),
            pagar_repo=lambda: bloque(_j(S, "Datos", "MashupRepositorio.cs"), r"public Pago Pagar", maximo=70),
            agencias=lambda: bloque(_j(S, "Datos", "MashupRepositorio.cs"), r"public List<Agencia> Agencias"),
            consola=lambda: archivo(cl("04. CLICON", "ClienteConsola", "Program.cs"), 1, 60),
            escritorio=lambda: archivo(cl("04. CLIESC", "ClienteEscritorio", "MainWindow.xaml.cs")),
            web_mashup=lambda: archivo(_j(sh, "Vistas", "Mashup.razor"), 36, 105),
            web_puente=lambda: archivo(_j(sh, "Servicios", "MashupApi.cs")),
            movil_a=lambda: archivo(cl("04. CLIMOV", "ClienteMovil", "MauiProgram.cs")),
            movil_b=lambda: archivo(cl("04. CLIMOV", "ClienteMovil", "ClienteMovil.csproj")),
        ),
    )


def _otros():
    from proyectos2 import tg11, tg12, tg13
    return {"TG1.1": tg11, "TG1.2": tg12, "TG1.3": tg13}


CONFIGS = {"TG1.4": tg14}
try:
    CONFIGS.update(_otros())
except ImportError:
    pass
