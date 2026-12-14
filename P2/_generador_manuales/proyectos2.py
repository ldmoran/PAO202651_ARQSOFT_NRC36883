"""Configuracion de TG1.2 (SOAP .NET), TG1.3 (REST Java) y TG1.1 (SOAP Java)."""
import os

from manualgen import archivo, bloque
from contenido import proyecto
from proyectos import (BIB_COMUN, PASOS_MYSQL, PASOS_SQL, _ev, _j, _uml, tg14)


def _comun_net(raiz, soap):
    cl = lambda *p: _j(raiz, *p)
    return dict(
        leng="NET", bd="SQL Server", servidor="04. SERVIDOR",
        cliente_bd="sqlcmd (herramientas de línea de comandos de SQL Server)",
        uml_arq=_uml(raiz, "05_ARQUITECTURA", "Arquitectura_EurekaBank.png"),
        uml_clases=_uml(raiz, "04_CLASES", "DiagramaClases_EurekaBank.png"),
        mer_fisico=cl("02. MER", "03. FISICO", "MER_Fisico_EurekaBank.png"),
        pasos_rds=PASOS_SQL, sql_base="01_CrearBaseYTablas.sql", sql_mashup="03_Mashup.sql", lib_qr="QRCoder",
        texto_consola="El cliente de consola es un menú numerado que usa la clase `" + ("SoapClient" if soap else "RestClient") + "` compartida con el escritorio y el móvil. No incluye el mashup. La dirección del servicio se toma del primer argumento, de la variable `EUREKA_URL` o del valor por defecto (`http://localhost:5081`).",
        texto_escritorio="El cliente de escritorio es una ventana WPF que aloja un `BlazorWebView` con la interfaz compartida `EurekaBankUI.Shared`. Usa el mismo servicio y no incluye el mashup: el menú extra solo se registra en los clientes web y móvil.",
        pie_web_mashup="Pantalla del mashup compartida por los clientes web y móvil (Mashup.razor)",
        ev_web_login=_ev(raiz, "Web_Login.png"), ev_web_cuentas=_ev(raiz, "Web_Cuentas.png"), ev_consola=None,
        ev_escritorio_login=None, ev_escritorio_cuentas=None, ev_movil_login=_ev(raiz, "Movil_Login.png"),
        texto_movil_permisos="La lectura de QR con la cámara y la ubicación del cliente dependen de los permisos que conceda el WebView del dispositivo. Si no se conceden, el pago se hace con la opción **Subir una foto del QR** y la ubicación se marca a mano en el mapa; ambas opciones funcionan siempre.",
        pie_movil_a="Registro de servicios y del menú del mashup en la aplicación móvil", pie_movil_b="Proyecto de la aplicación móvil (MAUI)",
    )


def tg12():
    raiz = proyecto("TG1.2")
    S = _j(raiz, "04. SERVIDOR", "WS_EurekaBank_SOAPDOTNET_GR07", "WS_EurekaBank_SOAPDOTNET_GR07")
    cl = lambda *p: _j(raiz, *p)
    sh = _j(raiz, "04. CLIESC", "EurekaBankUI.Shared")
    d = _comun_net(raiz, True)
    d.update(dict(
        tg="TG1.2", clave="TG1.2", estilo="SOAP", tema="EUREKABANK SOAP .NET CON BASE DE DATOS EN LA NUBE Y MASHUP",
        titulo_corto="EurekaBank SOAP en .NET con base de datos en la nube y mashup",
        herramientas=[
            [".NET SDK", "10.0.402 (servidor en net8.0; clientes en net10.0)"],
            ["Servidor SOAP", "CoreWCF 1.9.1 sobre ASP.NET Core (BasicHttpBinding, WSDL en ?wsdl)"],
            ["IDE", "Visual Studio Code / Visual Studio"],
            ["Pruebas", "xUnit y Microsoft.AspNetCore.Mvc.Testing (con SQL Server real y sobres SOAP reales)"],
            ["Bibliotecas", "Microsoft.Data.SqlClient 6.0.1 y QRCoder 1.6.0"],
            ["Cliente móvil", ".NET MAUI Blazor (Android API 36, carga de trabajo maui-android)"],
            ["Mapas y QR en el navegador", "Leaflet 1.9.4 y html5-qrcode 2.3.8 (copias locales)"],
        ],
        capas=[
            "**Contrato y servicio** (`WS/WSEurekaBank.cs`): interfaz `IWSEurekaBank` con `[ServiceContract]` y sus operaciones; publica el WSDL.",
            "**Servicios** (`Servicios/`): reglas de negocio (validaciones, hash de claves, reglas del pago con QR y de la conversión).",
            "**Datos** (`Datos/`): todo el SQL y las transacciones; recibe la conexión por la interfaz `IFuenteDatos`.",
            "**Integración** (`Integracion/`): cliente de Frankfurter y generación de códigos QR.",
            "**Modelos** (`Modelos/`): clases con `[DataContract]` que definen los elementos XML del contrato.",
        ],
        texto_crear_servidor="Se crea un proyecto **ASP.NET Core vacío** sobre .NET 8 y se agregan los paquetes de CoreWCF para publicar un servicio SOAP. El contrato usa el mismo espacio de nombres (`http://ws.eurekabank.monster.edu.ec/`) y los mismos nombres de operación que el servidor Java, de modo que cualquier cliente funciona con los dos.",
        arbol_servidor="04. SERVIDOR/\n  WS_EurekaBank_SOAPDOTNET_GR07/\n    WS_EurekaBank_SOAPDOTNET_GR07/\n      WS/            WSEurekaBank.cs (contrato y servicio SOAP)\n      Servicios/     ServicioEureka, ServicioMashup\n      Datos/         IFuenteDatos, EurekaRepositorio, MashupRepositorio\n"
                       "      Integracion/   Integracion.cs (Frankfurter y QRCoder)\n      Modelos/       Modelos.cs, Mashup.cs\n      Program.cs     configuración y arranque (puerto 5081)\n    WS_EurekaBank_SOAPDOTNET_GR07.Pruebas/   pruebas xUnit (44)",
        texto_dependencias="El proyecto usa `CoreWCF.Http` y `CoreWCF.Primitives` (servicio SOAP), `Microsoft.Data.SqlClient` (conexión a SQL Server) y `QRCoder` (imagen del código QR).",
        texto_conexion="La cadena de conexión **no contiene la contraseña**. La clase `ConexionSqlServer` toma primero la variable de entorno `EUREKA_DB_CONEXION` y, si no existe, la cadena de `appsettings.json`, que apunta al punto de enlace de RDS con la contraseña vacía.",
        texto_exposicion="El servicio publica el contrato SOAP con CoreWCF. Cada operación devuelve objetos con `[DataContract]` cuyos nombres de elemento coinciden con los del servidor Java. Los errores de negocio no se lanzan como fallas: se responden con `codigo = -1` y un `mensaje`.",
        tabla_ops=(["Operación SOAP", "Descripción"], [
            ["iniciarSesion", "Inicia sesión (usuario y contraseña); devuelve verdadero o falso"],
            ["traerCuentasConClientes", "Cuentas activas con el nombre del cliente"],
            ["traerMovimientos", "Movimientos de una cuenta o de todas"],
            ["tipoMovimientosPermitidos", "Tipos de movimiento permitidos"],
            ["regMovimiento", "Registra depósito, retiro o transferencia"],
            ["monedasConversion / convertirMoneda", "Monedas disponibles y conversión con la tasa de Frankfurter"],
            ["traerAgencias / traerEstablecimientos", "Agencias activas con coordenadas y comercios con QR vigente"],
            ["identificarQr / imagenQr", "Datos del comercio dueño del QR y su imagen PNG (base64)"],
            ["pagarQr / historialPagosQr", "Paga a un comercio con clave de idempotencia y consulta el historial"],
        ], [6.2, 8.8]),
        pie_servicio="Descripción WSDL del servicio SOAP publicada por CoreWCF",
        texto_pruebas_servidor="Las pruebas usan **SQL Server real**: cada prueba crea una base temporal con los mismos scripts de `03. BDD` y la elimina al terminar. Las pruebas del mashup reemplazan solo el proveedor de tasas por uno fijo; "
                               "las de extremo a extremo levantan el servidor completo y le envían sobres SOAP reales por HTTP.",
        tabla_pruebas=[
            ["ServicioEurekaPruebas", "Inicio de sesión (clave correcta, incorrecta, vacía, intentos y hash con sal), consultas, depósitos, retiros, transferencias y reglas de rechazo."],
            ["MashupPruebas", "Conversión con tasa fija, monedas inválidas, agencias activas, QR, pago en la misma moneda y entre monedas, idempotencia, saldo insuficiente, historial y PNG del QR."],
            ["MashupSoapPruebas", "El servidor SOAP completo: sobres reales de convertirMoneda, traerAgencias, identificarQr, imagenQr, pagarQr (con reintento) e historialPagosQr."],
        ],
        texto_web="El cliente web es una aplicación **Blazor Server**. El navegador nunca habla SOAP: cada llamada pasa por el circuito del usuario, que conserva la sesión. "
                  "La pantalla del mashup (`Mashup.razor`) vive en la librería compartida y traduce las rutas del mashup (conversion, agencias, qr, pagos-qr) a operaciones SOAP mediante la clase `MashupApi`; el archivo `mashup.js` arma la interfaz con Leaflet y html5-qrcode.",
        pie_web_puente="Traductor de las rutas del mashup a operaciones SOAP (MashupApi)",
        texto_movil="El cliente móvil es una aplicación **.NET MAUI Blazor** para Android que reutiliza la misma interfaz compartida y la misma pantalla del mashup. El menú inferior muestra las opciones Conversión, Pago QR y Agencias, que en el escritorio no existen. "
                    "Los códigos QR del comercio se muestran como imágenes incrustadas (data URL) porque en el teléfono no hay servidor web local.",
        limitaciones=[
            "La cámara para leer QR en un navegador de escritorio solo funciona en `localhost` o con HTTPS. En el móvil .NET MAUI depende del permiso del WebView; la opción de subir una foto siempre está disponible.",
            "Los tipos de cambio dependen de internet. Si Frankfurter no responde y hay una tasa guardada de menos de 24 horas, se usa marcada como obsoleta; si no, la operación responde con un mensaje claro.",
            "Los clientes escritos para el servidor Java envían los parámetros SOAP sin espacio de nombres; este servidor .NET los espera calificados. Cada cliente debe usarse con el servidor de su propia tecnología.",
            "No se incluyen la anulación de pagos ni el registro de clientes: la aplicación es operada por empleados.",
            "Los clientes de consola y escritorio no incluyen el mashup por requerimiento del docente.",
        ],
        conclusiones=[
            "CoreWCF permitió publicar un contrato SOAP idéntico al del servidor Java sobre ASP.NET Core moderno, sin depender de IIS ni de .NET Framework.",
            "Probar el servidor con sobres SOAP reales sobre SQL Server real detectó diferencias de formato (nombres de elementos y espacios de nombres) que las pruebas unitarias no habrían mostrado.",
            "Mantener todo el SQL en una sola capa con transacciones y bloqueos en orden fijo hizo atómicos los depósitos, retiros, transferencias y pagos con QR.",
            "La idempotencia en los pagos con QR evita cobros dobles por reintentos de red.",
            "Las contraseñas pasan por variables de entorno y por scripts que las piden en pantalla, de modo que la base en la nube se usa sin dejar secretos en el repositorio.",
        ],
        recomendaciones=[
            "Detener la instancia de RDS cuando no se use y programar un recordatorio, porque AWS la enciende sola a los siete días.",
            "Restringir el grupo de seguridad a la IP real del equipo y revisarlo si cambia la conexión a internet.",
            "Crear un usuario de base de datos con permisos limitados para la aplicación en lugar de usar `admin`.",
            "Publicar el servicio con HTTPS y agregar autenticación (por ejemplo WS-Security o un token) antes de exponerlo fuera del laboratorio.",
            "Guardar las tasas de cambio más recientes en una tabla propia como respaldo cuando falle el proveedor externo.",
        ],
        bibliografia=BIB_COMUN + [
            "Microsoft. (s. f.). *ASP.NET Core documentation*. https://learn.microsoft.com/aspnet/core",
            "CoreWCF. (s. f.). *CoreWCF: WCF for .NET Core and .NET 5+*. https://github.com/CoreWCF/CoreWCF",
            "World Wide Web Consortium. (2000). *Simple Object Access Protocol (SOAP) 1.1*. https://www.w3.org/TR/2000/NOTE-SOAP-20000508/",
            "Herrmann, R. (s. f.). *QRCoder*. https://github.com/codebude/QRCoder",
        ],
        cod=dict(
            dependencias=lambda: archivo(_j(S, "WS_EurekaBank_SOAPDOTNET_GR07.csproj")),
            conexion=lambda: archivo(_j(S, "Datos", "IFuenteDatos.cs"), 1, 49),
            config=lambda: archivo(_j(S, "appsettings.json")),
            transferir=lambda: bloque(_j(S, "Datos", "EurekaRepositorio.cs"), r"public void Transferir"),
            mover=lambda: bloque(_j(S, "Datos", "EurekaRepositorio.cs"), r"private void Mover"),
            registrar=lambda: bloque(_j(S, "Servicios", "ServicioEureka.cs"), r"public ResultadoOperacion Registrar", maximo=45),
            exposicion=[("ctl_mov", "Contrato SOAP: interfaz con las operaciones del servicio"), ("ctl_ses", "Arranque del servidor SOAP con CoreWCF"), ("ctl_mashup", "Operación pagarQr del mashup")],
            ctl_mov=lambda: bloque(_j(S, "WS", "WSEurekaBank.cs"), r"public interface IWSEurekaBank", maximo=60),
            ctl_ses=lambda: archivo(_j(S, "Program.cs"), 1, 45),
            ctl_mashup=lambda: bloque(_j(S, "WS", "WSEurekaBank.cs"), r"public ResultadoPago PagarQr", extra_antes=1),
            frankfurter=lambda: bloque(_j(S, "Integracion", "Integracion.cs"), r"public Tasa Obtener", maximo=30),
            convertir=lambda: bloque(_j(S, "Servicios", "ServicioMashup.cs"), r"public Conversion Convertir"),
            qr=lambda: archivo(_j(S, "Integracion", "Integracion.cs"), 86, 112),
            pagar_servicio=lambda: bloque(_j(S, "Servicios", "ServicioMashup.cs"), r"public ResultadoPago Pagar", maximo=50),
            pagar_repo=lambda: bloque(_j(S, "Datos", "MashupRepositorio.cs"), r"public Pago Pagar", maximo=70),
            agencias=lambda: bloque(_j(S, "Datos", "MashupRepositorio.cs"), r"public List<Agencia> Agencias"),
            consola=lambda: archivo(cl("04. CLICON", "ClienteConsola", "Program.cs"), 1, 60),
            escritorio=lambda: archivo(cl("04. CLIESC", "ClienteEscritorio", "MainWindow.xaml.cs")),
            web_mashup=lambda: archivo(_j(sh, "Vistas", "Mashup.razor"), 36, 105),
            web_puente=lambda: archivo(_j(sh, "Servicios", "MashupApi.cs"), 1, 75),
            movil_a=lambda: archivo(cl("04. CLIMOV", "ClienteMovil", "MauiProgram.cs")),
            movil_b=lambda: archivo(cl("04. CLIMOV", "ClienteMovil", "ClienteMovil.csproj")),
        ),
    ))
    return d


def _comun_java(raiz, soap):
    cl = lambda *p: _j(raiz, *p)
    return dict(
        leng="JAVA", bd="MySQL", servidor="04. SERVIDOR",
        cliente_bd="Cliente de línea de comandos mysql 8.0",
        uml_arq=_uml(raiz, "05_ARQUITECTURA", "Arquitectura_EurekaBank.png"),
        uml_clases=_uml(raiz, "04_CLASES", "DiagramaClases_EurekaBank.png"),
        mer_fisico=cl("02. MER", "03. FISICO", "MER_Fisico_EurekaBank.png"),
        pasos_rds=PASOS_MYSQL, sql_mashup="04_Mashup.sql", lib_qr="ZXing 3.5.3",
        ev_web_login=_ev(raiz, "Web_Login.png"), ev_web_cuentas=_ev(raiz, "Web_Cuentas.png"), ev_consola=None,
        ev_escritorio_login=_ev(raiz, "Escritorio_Login.png"), ev_escritorio_cuentas=_ev(raiz, "Escritorio_Cuentas.png"), ev_movil_login=_ev(raiz, "Movil_Login.png"),
        texto_movil_permisos="La aplicación pide los permisos de **cámara** y **ubicación** solo cuando se usan (leer un QR o presionar *Usar mi ubicación*). Si el usuario no los concede, el pago se hace con la opción **Subir una foto del QR** y la ubicación se marca a mano en el mapa.",
    )


JAVA_HERR = [
    ["JDK", "OpenJDK 21"],
    ["Maven", "3.9.16"],
    ["Servidor de aplicaciones", "Payara Server 6 (Jakarta EE 10)"],
    ["Pruebas", "JUnit 5, H2 en memoria para las pruebas de datos y servidores HTTP simulados"],
    ["Cliente móvil", "Android (compileSdk 34, Gradle 8.11.1, Android Gradle Plugin 8.9.1), Java 11"],
    ["Mapas y QR en el navegador", "Leaflet 1.9.4 y html5-qrcode 2.3.8 (copias locales)"],
]


def tg13():
    raiz = proyecto("TG1.3")
    S = _j(raiz, "04. SERVIDOR", "REST_EurekaBank_Java_GR07")
    J = _j(S, "src", "main", "java", "ec", "edu", "monster", "eureka")
    cl = lambda *p: _j(raiz, *p)
    cw = _j(raiz, "04. CLIWEB", "Cliente_Web", "src", "main", "java", "ec", "edu", "monster", "clienteweb")
    mv = _j(raiz, "04. CLIMOV", "ClienteMovil", "app", "src", "main", "java", "ec", "edu", "monster", "eurekamovil")
    d = _comun_java(raiz, False)
    d.update(dict(
        tg="TG1.3", clave="TG1.3", estilo="REST", tema="EUREKABANK RESTFUL JAVA CON BASE DE DATOS EN LA NUBE Y MASHUP",
        titulo_corto="EurekaBank RESTful en Java con base de datos en la nube y mashup", sql_base="02_CrearBaseYTablas.sql",
        herramientas=JAVA_HERR + [["Bibliotecas", "JAX-RS (Jersey) y JDBC con MySQL Connector/J, ZXing 3.5.3, Gson 2.11.0"], ["Cliente de escritorio", "Java Swing con WebView de JavaFX"]],
        capas=[
            "**Recursos** (`controladores/`): clases JAX-RS con `@Path` que reciben la petición HTTP y devuelven JSON con el estado correcto.",
            "**Servicios** (`servicios/`): reglas de negocio (validaciones, hash de claves, reglas del pago con QR y de la conversión).",
            "**Datos** (`datos/`): todo el SQL con JDBC y las transacciones; recibe la conexión por la interfaz `FuenteDatos`.",
            "**Integración** (`integracion/`): cliente de Frankfurter y generación de códigos QR con ZXing.",
            "**Modelos** (`modelos/`): clases de datos que se serializan a JSON.",
        ],
        texto_crear_servidor="Se crea un proyecto **Maven de aplicación web (WAR)** con Jakarta EE 10 y JAX-RS. No se usa un ORM: el acceso a datos es JDBC explícito para controlar las transacciones y los bloqueos de las operaciones de dinero. "
                             "La aplicación se publica bajo la ruta `/api` en Payara Server.",
        arbol_servidor="04. SERVIDOR/\n  REST_EurekaBank_Java_GR07/\n    pom.xml\n    src/main/java/ec/edu/monster/eureka/\n      controladores/  CuentaResource, MovimientoResource, SesionResource, MashupResource, RestApplication\n"
                       "      servicios/      ServicioEureka, ServicioMashup, Claves\n      datos/          FuenteDatos, ConexionMySql, EurekaRepositorio, MashupRepositorio\n      integracion/    FrankfurterClient, ProveedorTasas, QrGenerador\n      modelos/        DatosCuenta, MovimientoData, Mashup, ReglaNegocio\n"
                       "    src/main/resources/eureka.properties   punto de enlace de RDS sin contraseña\n    src/test/java/                           pruebas JUnit (27)",
        texto_dependencias="El `pom.xml` declara Jakarta EE 10 (proporcionada por Payara), el conector de MySQL, ZXing (`core` y `javase`) para el QR y, para las pruebas, JUnit 5 y H2.",
        texto_conexion="La clase `ConexionMySql` toma el punto de enlace, el usuario y la clave de, en este orden, propiedades del sistema, variables de entorno (`EUREKA_DB_URL`, `EUREKA_DB_USUARIO`, `EUREKA_DB_CLAVE`) y el archivo `eureka.properties`, que apunta a RDS con la clave vacía. **La contraseña nunca está en el código.**",
        texto_exposicion="Cada clase `Resource` expone un recurso con `@Path`. Los errores devuelven un JSON con `codigo` y `mensaje` y el estado HTTP correspondiente (400 datos inválidos, 422 regla de negocio, 503 servicio externo no disponible).",
        tabla_ops=(["Método y ruta (bajo /api)", "Descripción"], [
            ["POST /sesion/login", "Inicia sesión (usuario y contraseña)"],
            ["GET /cuentas", "Cuentas activas con el nombre del cliente"],
            ["GET /movimientos?cuenta=", "Movimientos de una cuenta o de todas"],
            ["GET /movimientos/tipos", "Tipos de movimiento permitidos"],
            ["POST /movimientos", "Registra depósito, retiro o transferencia"],
            ["GET /conversion/monedas  y  /conversion?de=&a=&monto=", "Monedas disponibles y conversión con la tasa de Frankfurter"],
            ["GET /agencias  y  /establecimientos", "Agencias activas con coordenadas y comercios con QR vigente"],
            ["GET /qr/{token}  y  /qr/{token}/png", "Datos del comercio y su imagen QR"],
            ["POST /pagos-qr  y  GET /pagos-qr?cuenta=", "Paga a un comercio con clave de idempotencia y consulta el historial"],
        ], [7.0, 8.0]),
        pie_servicio="Respuesta del servicio REST de cuentas en el navegador",
        texto_pruebas_servidor="Las pruebas de datos usan **H2 en memoria** con los mismos scripts de `03. BDD` adaptados, y las del mashup reemplazan solo el proveedor de tasas por uno fijo. Las de extremo a extremo levantan un servidor HTTP real y lo consumen por JSON.",
        tabla_pruebas=[
            ["Pruebas del servicio base (13)", "Inicio de sesión, consultas, depósitos, retiros, transferencias, reglas de rechazo y el recurso REST completo."],
            ["MashupPruebasTest (14)", "Conversión con tasa fija, agencias activas, QR, pago en la misma moneda y entre monedas, idempotencia, saldo insuficiente, historial y PNG del QR."],
        ],
        texto_consola="El cliente de consola es una aplicación Java con menú numerado que usa `RestClient` (HttpURLConnection y Gson). No incluye el mashup. La dirección del servicio se pasa como argumento.",
        texto_escritorio="El cliente de escritorio es una ventana **Java Swing** que aloja un **WebView de JavaFX** con la misma interfaz HTML del cliente web, conectada al servicio mediante un puente nativo (`ApiLocal`). No incluye el mashup.",
        texto_web="El cliente web es una aplicación Java (WAR) con un **servlet** `ApiServlet` bajo `/api/*` que hace de intermediario: el navegador nunca habla con el servicio REST, solo con el servidor web, que guarda la sesión. "
                  "Las rutas del mashup (conversión, agencias, QR y pagos) se reenvían al servicio mediante una lista blanca; la interfaz (`mashup.js`) usa Leaflet y html5-qrcode.",
        pie_web_mashup="Servlet del cliente web con la lista blanca de rutas del mashup", pie_web_puente="Reenvío de una llamada al servicio REST (RestClient.reenviar)",
        texto_movil="El cliente móvil es una aplicación **Android nativa en Java** que muestra, dentro de un `WebView`, la misma interfaz web de EurekaBank. Las llamadas al servicio salen por un puente (`EurekaNative`) que las atiende `ApiLocal`; "
                    "las rutas del mashup se reenvían al servicio REST con la sesión del usuario. La interfaz se sirve desde `https://appassets.androidplatform.net` (sitio seguro) para poder usar la cámara y la ubicación.",
        pie_movil_a="Actividad principal con el WebView, los permisos y el puente", pie_movil_b="Reenvío de las rutas del mashup al servicio REST (ApiLocal)",
        limitaciones=[
            "La cámara para leer QR en un navegador de escritorio solo funciona en `localhost` o con HTTPS. En la aplicación Android se sirve desde un origen seguro propio y la opción de subir una foto siempre está disponible.",
            "Los tipos de cambio dependen de internet. Si Frankfurter no responde y hay una tasa guardada de menos de 24 horas, se usa marcada como obsoleta; si no, el servicio responde 503 con un mensaje claro.",
            "No se incluyen la anulación de pagos ni el registro de clientes: la aplicación es operada por empleados.",
            "La sesión no usa tokens firmados ni HTTPS. Para un entorno real se recomienda JWT y TLS entre clientes y servicio.",
            "Los clientes de consola y escritorio no incluyen el mashup por requerimiento del docente.",
        ],
        conclusiones=[
            "JDBC con transacciones explícitas y bloqueos en orden fijo permitió que los depósitos, retiros, transferencias y pagos con QR sean atómicos sin necesidad de un ORM.",
            "Separar el proveedor de tasas detrás de una interfaz hizo posible probar la conversión y los pagos entre monedas sin internet y, a la vez, usar la API pública real en producción.",
            "La idempotencia en los pagos con QR evita cobros dobles por reintentos de red, un problema real en aplicaciones móviles.",
            "Pasar la contraseña por variable de entorno y por scripts que la piden en pantalla permitió usar la base en la nube sin dejar secretos en el repositorio.",
            "Reutilizar la misma interfaz web en el navegador, el escritorio y el móvil garantizó que el mashup se comporte igual en todos los clientes que lo incluyen.",
        ],
        recomendaciones=[
            "Detener la instancia de RDS cuando no se use y programar un recordatorio, porque AWS la enciende sola a los siete días.",
            "Restringir el grupo de seguridad a la IP real del equipo y revisarlo si cambia la conexión a internet.",
            "Crear un usuario de MySQL con permisos limitados para la aplicación en lugar de usar `admin`.",
            "Incorporar HTTPS y autenticación con tokens antes de exponer el servicio fuera del laboratorio.",
            "Guardar las tasas de cambio más recientes en una tabla propia como respaldo cuando falle el proveedor externo.",
        ],
        bibliografia=BIB_COMUN + [
            "Eclipse Foundation. (s. f.). *Jakarta RESTful Web Services*. https://jakarta.ee/specifications/restfulws/",
            "Payara Foundation. (s. f.). *Payara Server documentation*. https://docs.payara.fish/",
            "ZXing Project. (s. f.). *ZXing: Zebra Crossing*. https://github.com/zxing/zxing",
            "Fielding, R. T. (2000). *Architectural Styles and the Design of Network-based Software Architectures* [Tesis doctoral]. University of California, Irvine.",
        ],
        cod=dict(
            dependencias=lambda: archivo(_j(S, "pom.xml")),
            conexion=lambda: archivo(_j(J, "datos", "ConexionMySql.java")),
            config=lambda: archivo(_j(S, "src", "main", "resources", "eureka.properties")),
            transferir=lambda: bloque(_j(J, "datos", "EurekaRepositorio.java"), r"public void transferir"),
            mover=lambda: bloque(_j(J, "datos", "EurekaRepositorio.java"), r"private void mover"),
            registrar=lambda: bloque(_j(J, "servicios", "ServicioEureka.java"), r"public ResultadoOperacion registrar", maximo=45),
            exposicion=[("ctl_mov", "Recurso de movimientos"), ("ctl_ses", "Recurso de sesión"), ("ctl_mashup", "Recurso de pago con QR del mashup")],
            ctl_mov=lambda: archivo(_j(J, "controladores", "MovimientoResource.java")),
            ctl_ses=lambda: archivo(_j(J, "controladores", "SesionResource.java")),
            ctl_mashup=lambda: bloque(_j(J, "controladores", "MashupResource.java"), r"public Response pagar\(", extra_antes=3),
            frankfurter=lambda: bloque(_j(J, "integracion", "FrankfurterClient.java"), r"public Tasa obtener", maximo=35),
            convertir=lambda: bloque(_j(J, "servicios", "ServicioMashup.java"), r"public Conversion convertir"),
            qr=lambda: archivo(_j(J, "integracion", "QrGenerador.java")),
            pagar_servicio=lambda: bloque(_j(J, "servicios", "ServicioMashup.java"), r"public ResultadoPago pagar", maximo=50),
            pagar_repo=lambda: bloque(_j(J, "datos", "MashupRepositorio.java"), r"public Pago pagar\(", maximo=75),
            agencias=lambda: bloque(_j(J, "datos", "MashupRepositorio.java"), r"public List<Agencia> agencias"),
            consola=lambda: archivo(cl("04. CLICON", "ClienteConsola", "src", "main", "java", "ec", "edu", "monster", "clienteconsola", "ClienteConsola.java"), 1, 60),
            escritorio=lambda: archivo(cl("04. CLIESC", "ClienteEscritorio", "src", "main", "java", "ec", "edu", "monster", "clienteescritorio", "vista", "VentanaEureka.java"), 1, 60),
            web_mashup=lambda: archivo(_j(cw, "controlador", "ApiServlet.java"), 1, 70),
            web_puente=lambda: bloque(_j(cw, "modelo", "RestClient.java"), r"public Cruda reenviar"),
            movil_a=lambda: archivo(_j(mv, "vista", "MainActivity.java"), 1, 70),
            movil_b=lambda: bloque(_j(mv, "controlador", "ApiLocal.java"), r"private Respuesta mashup"),
        ),
    ))
    return d


def tg11():
    raiz = proyecto("TG1.1")
    S = _j(raiz, "04. SERVIDOR", "WS_EurekaBank_SOAPJAVA_GR07")
    J = _j(S, "src", "main", "java", "ec", "edu", "monster", "eureka")
    cl = lambda *p: _j(raiz, *p)
    cw = _j(raiz, "04. CLIWEB", "ClienteWeb", "src", "main", "java", "ec", "edu", "monster", "web")
    mv = _j(raiz, "04. CLIMOV", "ClienteMovil", "app", "src", "main", "java", "ec", "edu", "monster", "eurekabank", "movil")
    d = _comun_java(raiz, True)
    d.update(dict(
        tg="TG1.1", clave="TG1.1", estilo="SOAP", tema="EUREKABANK SOAP JAVA CON BASE DE DATOS EN LA NUBE Y MASHUP",
        titulo_corto="EurekaBank SOAP en Java con base de datos en la nube y mashup", sql_base="02_CrearTablas.sql",
        herramientas=JAVA_HERR + [["Servicio SOAP", "JAX-WS (Jakarta XML Web Services) con el contrato en el espacio http://ws.eurekabank.monster.edu.ec/"], ["Bibliotecas", "JDBC con MySQL Connector/J, ZXing 3.5.3 y org.json en el móvil"], ["Cliente de escritorio", "Java Swing"]],
        capas=[
            "**Servicio SOAP** (`ws/WSEurekaBank.java`): clase con `@WebService` cuyos métodos `@WebMethod` son las operaciones del contrato; Payara publica el WSDL.",
            "**Servicios** (`servicios/`): reglas de negocio (validaciones, hash de claves, reglas del pago con QR y de la conversión).",
            "**Repositorios** (`repositorios/`): todo el SQL con JDBC y las transacciones; recibe la conexión por la interfaz `FuenteDatos`.",
            "**Integración** (`integracion/`): cliente de Frankfurter y generación de códigos QR con ZXing.",
            "**Modelos** (`modelos/`): clases de datos que JAX-WS convierte en elementos XML.",
        ],
        texto_crear_servidor="Se crea un proyecto **Maven de aplicación web (WAR)** con Jakarta EE 10. La clase `WSEurekaBank` se anota con `@WebService` (espacio de nombres `http://ws.eurekabank.monster.edu.ec/`) y Payara genera el WSDL. "
                             "El acceso a datos es JDBC explícito para controlar las transacciones de las operaciones de dinero.",
        arbol_servidor="04. SERVIDOR/\n  WS_EurekaBank_SOAPJAVA_GR07/\n    pom.xml\n    src/main/java/ec/edu/monster/eureka/\n      ws/             WSEurekaBank (contrato y operaciones SOAP)\n      servicios/      ServicioEureka, ServicioMashup, Claves\n"
                       "      repositorios/   EurekaRepositorio, MashupRepositorio\n      db/             FuenteDatos, ConexionMySql\n      integracion/    FrankfurterClient, ProveedorTasas, QrGenerador\n      modelos/        DatosCuenta, MovimientoData, Mashup, ResultadoOperacion\n"
                       "    src/test/java/                           pruebas JUnit (45)",
        texto_dependencias="El `pom.xml` declara Jakarta EE 10 y las bibliotecas de servicios web (proporcionadas por Payara), el conector de MySQL, ZXing (`core` y `javase`) para el QR y, para las pruebas, JUnit 5, H2 y las clases de JAX-WS.",
        texto_conexion="La clase `ConexionMySql` toma el punto de enlace, el usuario y la clave de, en este orden, propiedades del sistema, variables de entorno (`EUREKA_DB_URL`, `EUREKA_DB_USUARIO`, `EUREKA_DB_CLAVE`) y el archivo `eureka.properties`, que apunta a RDS con la clave vacía. **La contraseña nunca está en el código.**",
        texto_exposicion="Cada método `@WebMethod` es una operación del contrato. Los resultados de negocio se devuelven en un objeto con `codigo` (1 éxito, -1 error) y `mensaje`; las listas se devuelven como elementos repetidos.",
        tabla_ops=(["Operación SOAP", "Descripción"], [
            ["iniciarSesion", "Inicia sesión (usuario y contraseña); devuelve verdadero o falso"],
            ["traerCuentasConClientes", "Cuentas activas con el nombre del cliente"],
            ["traerMovimientos", "Movimientos de una cuenta o de todas"],
            ["tipoMovimientosPermitidos", "Tipos de movimiento permitidos"],
            ["regMovimiento", "Registra depósito, retiro o transferencia"],
            ["monedasConversion / convertirMoneda", "Monedas disponibles y conversión con la tasa de Frankfurter"],
            ["traerAgencias / traerEstablecimientos", "Agencias activas con coordenadas y comercios con QR vigente"],
            ["identificarQr / imagenQr", "Datos del comercio dueño del QR y su imagen PNG (base64)"],
            ["pagarQr / historialPagosQr", "Paga a un comercio con clave de idempotencia y consulta el historial"],
        ], [6.2, 8.8]),
        pie_servicio="Descripción WSDL del servicio SOAP publicada por Payara",
        texto_pruebas_servidor="Las pruebas de datos usan **H2 en memoria** con los mismos scripts de `03. BDD` adaptados, y las del mashup reemplazan solo el proveedor de tasas por uno fijo. Las de extremo a extremo publican el servicio SOAP y le envían sobres reales por HTTP.",
        tabla_pruebas=[
            ["ServicioEurekaTest (22)", "Inicio de sesión, consultas, depósitos, retiros, transferencias y todas las reglas de rechazo."],
            ["SoapExtremoAExtremoTest (5)", "El servicio SOAP base publicado y consumido con sobres reales."],
            ["MashupPruebasTest (13)", "Conversión con tasa fija, agencias activas, QR, pago en la misma moneda y entre monedas, idempotencia, saldo insuficiente, historial y PNG del QR."],
            ["SoapMashupExtremoAExtremoTest (5)", "Las operaciones del mashup por SOAP: convertirMoneda, traerAgencias, identificarQr, imagenQr y pagarQr con reintento."],
        ],
        texto_consola="El cliente de consola es una aplicación Java con menú numerado que usa `EurekaSoap` (HttpURLConnection y DOM), clase compartida por todos los clientes Java. No incluye el mashup.",
        texto_escritorio="El cliente de escritorio es una aplicación **Java Swing** con el patrón MVC (`VentanaPrincipal`, `ControladorEscritorio`) que usa `EurekaSoap`. No incluye el mashup.",
        texto_web="El cliente web es una aplicación Java (WAR) con servlets que generan las páginas. El navegador nunca habla SOAP: el servlet `MashupApiServlet` (ruta `/mashup/*`) exige sesión, traduce cada ruta del mashup a una operación SOAP con `MashupSoapJson` y devuelve JSON. "
                  "La interfaz (`mashup.js`) usa Leaflet y html5-qrcode y es la misma que en los demás proyectos.",
        pie_web_mashup="Servlet que atiende las rutas del mashup en el cliente web", pie_web_puente="Traductor de las rutas del mashup a operaciones SOAP (MashupSoapJson)",
        texto_movil="El cliente móvil es una aplicación **Android nativa en Java**. Las pantallas de cuentas, movimientos y operaciones usan componentes nativos; las tres opciones nuevas del menú (Conversión, Pago QR y Agencias) abren `MashupActivity`, que muestra la interfaz del mashup en un `WebView` servido desde `https://appassets.androidplatform.net` "
                    "(sitio seguro, necesario para la cámara y la ubicación). Las llamadas pasan por un puente que las traduce a operaciones SOAP con `MashupSoapJson`.",
        pie_movil_a="Actividad del mashup: WebView, permisos y puente nativo", pie_movil_b="Traductor de rutas del mashup a operaciones SOAP en el móvil",
        limitaciones=[
            "La cámara para leer QR en un navegador de escritorio solo funciona en `localhost` o con HTTPS. En la aplicación Android se sirve desde un origen seguro propio y la opción de subir una foto siempre está disponible.",
            "Los tipos de cambio dependen de internet. Si Frankfurter no responde y hay una tasa guardada de menos de 24 horas, se usa marcada como obsoleta; si no, la operación responde con un mensaje claro.",
            "Los clientes escritos para este servidor Java envían los parámetros SOAP sin espacio de nombres; el servidor .NET los espera calificados. Cada cliente debe usarse con el servidor de su propia tecnología.",
            "No se incluyen la anulación de pagos ni el registro de clientes: la aplicación es operada por empleados.",
            "Los clientes de consola y escritorio no incluyen el mashup por requerimiento del docente.",
        ],
        conclusiones=[
            "JAX-WS permitió publicar el contrato SOAP con anotaciones y generar el WSDL automáticamente, lo que facilitó mantener el mismo contrato que el servidor .NET.",
            "Probar el servicio con sobres SOAP reales detectó diferencias de formato (nombres de elementos y de listas) que las pruebas unitarias no habrían mostrado.",
            "JDBC con transacciones explícitas y bloqueos en orden fijo hizo atómicos los depósitos, retiros, transferencias y pagos con QR.",
            "La idempotencia en los pagos con QR evita cobros dobles por reintentos de red.",
            "Pasar la contraseña por variable de entorno y por scripts que la piden en pantalla permitió usar la base en la nube sin dejar secretos en el repositorio.",
        ],
        recomendaciones=[
            "Detener la instancia de RDS cuando no se use y programar un recordatorio, porque AWS la enciende sola a los siete días.",
            "Restringir el grupo de seguridad a la IP real del equipo y revisarlo si cambia la conexión a internet.",
            "Crear un usuario de MySQL con permisos limitados para la aplicación en lugar de usar `admin`.",
            "Publicar el servicio con HTTPS y agregar autenticación (WS-Security o un token) antes de exponerlo fuera del laboratorio.",
            "Guardar las tasas de cambio más recientes en una tabla propia como respaldo cuando falle el proveedor externo.",
        ],
        bibliografia=BIB_COMUN + [
            "Eclipse Foundation. (s. f.). *Jakarta XML Web Services*. https://jakarta.ee/specifications/xml-web-services/",
            "Payara Foundation. (s. f.). *Payara Server documentation*. https://docs.payara.fish/",
            "World Wide Web Consortium. (2000). *Simple Object Access Protocol (SOAP) 1.1*. https://www.w3.org/TR/2000/NOTE-SOAP-20000508/",
            "ZXing Project. (s. f.). *ZXing: Zebra Crossing*. https://github.com/zxing/zxing",
        ],
        cod=dict(
            dependencias=lambda: archivo(_j(S, "pom.xml")),
            conexion=lambda: archivo(_j(J, "db", "ConexionMySql.java")),
            config=lambda: archivo(_j(S, "src", "main", "resources", "eureka.properties")),
            transferir=lambda: bloque(_j(J, "repositorios", "EurekaRepositorio.java"), r"public void transferir"),
            mover=lambda: bloque(_j(J, "repositorios", "EurekaRepositorio.java"), r"private void mover"),
            registrar=lambda: bloque(_j(J, "servicios", "ServicioEureka.java"), r"public ResultadoOperacion registrar", maximo=45),
            exposicion=[("ctl_mov", "Servicio SOAP: clase del contrato y primeras operaciones"), ("ctl_ses", "Operación iniciarSesion"), ("ctl_mashup", "Operación pagarQr del mashup")],
            ctl_mov=lambda: archivo(_j(J, "ws", "WSEurekaBank.java"), 27, 66),
            ctl_ses=lambda: bloque(_j(J, "ws", "WSEurekaBank.java"), r"public boolean iniciarSesion", extra_antes=2),
            ctl_mashup=lambda: bloque(_j(J, "ws", "WSEurekaBank.java"), r"public Mashup.ResultadoPago pagarQr", extra_antes=3),
            frankfurter=lambda: bloque(_j(J, "integracion", "FrankfurterClient.java"), r"public Tasa obtener", maximo=35),
            convertir=lambda: bloque(_j(J, "servicios", "ServicioMashup.java"), r"public Conversion convertir"),
            qr=lambda: archivo(_j(J, "integracion", "QrGenerador.java")),
            pagar_servicio=lambda: bloque(_j(J, "servicios", "ServicioMashup.java"), r"public ResultadoPago pagar", maximo=50),
            pagar_repo=lambda: bloque(_j(J, "repositorios", "MashupRepositorio.java"), r"public Pago pagar\(", maximo=75),
            agencias=lambda: bloque(_j(J, "repositorios", "MashupRepositorio.java"), r"public List<Agencia> agencias"),
            consola=lambda: archivo(cl("04. CLICON", "ClienteConsola", "src", "main", "java", "ec", "edu", "monster", "consola", "Main.java"), 1, 60),
            escritorio=lambda: archivo(cl("04. CLIESC", "ClienteEscritorio", "src", "main", "java", "ec", "edu", "monster", "escritorio", "vista", "VentanaPrincipal.java"), 1, 60),
            web_mashup=lambda: archivo(_j(cw, "MashupApiServlet.java"), 1, 70),
            web_puente=lambda: archivo(_j(cw, "MashupSoapJson.java"), 28, 100),
            movil_a=lambda: archivo(_j(mv, "vista", "MashupActivity.java"), 1, 70),
            movil_b=lambda: bloque(_j(mv, "controlador", "MashupSoapJson.java"), r"public static Respuesta atender", maximo=50),
        ),
    ))
    return d
