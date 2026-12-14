# Pruebas del mashup contra la nube (AWS RDS)

Aplica a los 4 proyectos `TG1.x` (SOAP Java, SOAP .NET, REST Java, REST .NET). Cada uno trae, en su carpeta raíz,
dos scripts de PowerShell. **Las claves las escribe quien ejecuta; nunca quedan guardadas en un archivo.**

## 1. Prender la base en AWS
Consola de AWS → RDS → región **us-east-2** → seleccionar la instancia → *Actions → Start*.
- `eurekabank-mysql` → TG1.1 y TG1.3
- `eurekabank-sqlserver` → TG1.2 y TG1.4

Esperar a que el estado sea **Available**. Al terminar de probar, volver a detenerlas (o borrarlas para no gastar crédito).

## 2. Cargar las tablas del mashup en RDS
En la carpeta del proyecto:
```powershell
.\instalar-bd-nube.ps1              # solo agrega las tablas y datos del mashup (no borra nada)
.\instalar-bd-nube.ps1 -Completo    # si la base de la nube está vacía: crea todo (BORRA y recrea las tablas)
```
Pide la clave del usuario `admin` de RDS. Scripts SQL: `04_Mashup.sql` (MySQL) y `03_Mashup.sql` (SQL Server).

## 3. Levantar el servidor apuntando a la nube
```powershell
.\ejecutar-servidor-nube.ps1
```
- **TG1.1 / TG1.3 (Java):** compila y despliega en Payara (`C:\Users\User\Payara_Server`). Portada en `http://localhost:8080/...`.
- **TG1.2 / TG1.4 (.NET):** corre en `http://0.0.0.0:5081` (el celular lo ve con la IP del equipo).

## 4. Clientes
| Cliente | Mashup | Cómo probarlo |
|---|---|---|
| Consola y escritorio | No (a pedido del ingeniero; solo usan la nube) | como siempre, con la URL del servidor |
| Web | Sí (Conversión, Pago QR, Agencias) | TG1.1 `…/Cliente_Web…/`, TG1.3 igual, TG1.2/TG1.4 `dotnet run` en `04. CLIWEB/ClienteWeb` (puerto 5090) |
| Móvil (APK en `04. CLIMOV`) | Sí | instalar el APK; en el login poner `http://IP-DEL-EQUIPO:PUERTO/...` en "Servidor" |

Usuarios de demostración: `lmoran`, `amiranda`, `gvivanco` (clave `Eureka2026!`).
Cuentas para pagar con QR: `00100001` (PEN), `00200001` (USD). Comercios QR de prueba: Supermercado Los Andes (PEN) y Cafetería Monster (USD).

## Notas
- La conversión de moneda usa Frankfurter (internet) y el mapa usa OpenStreetMap/OSRM: el equipo y el celular necesitan internet.
- La cámara del QR en el celular pide permiso; la opción "Subir una foto del QR" funciona siempre.
- En un navegador de escritorio la cámara solo funciona en `localhost` o con HTTPS.
- Pagar con una cuenta de otra moneda que la del comercio debita el equivalente con la tasa del momento (la tasa se guarda en el comprobante).
