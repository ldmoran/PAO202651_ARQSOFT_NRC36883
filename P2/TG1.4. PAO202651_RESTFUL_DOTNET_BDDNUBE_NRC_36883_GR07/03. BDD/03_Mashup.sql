-- EurekaBank (SQL Server): tablas y datos del MASHUP (conversion de moneda, pagos con QR y agencias con mapa).
-- Ejecutar DESPUES de 01_CrearBaseYTablas.sql y 02_CargaDatos.sql:   sqlcmd -S localhost -E -C -f 65001 -i 03_Mashup.sql
-- (en Amazon RDS: sqlcmd -S <endpoint>,1433 -U admin -P <clave> -C -f 65001 -i 03_Mashup.sql)
-- No modifica ninguna tabla existente. Se puede ejecutar mas de una vez.
USE eurekabank;
GO
IF OBJECT_ID('agencia') IS NULL
CREATE TABLE agencia (
    cod_agencia CHAR(6) NOT NULL PRIMARY KEY,
    nombre NVARCHAR(80) NOT NULL,
    direccion NVARCHAR(120) NOT NULL,
    ciudad NVARCHAR(40) NOT NULL,
    telefono NVARCHAR(20) NULL,
    horario NVARCHAR(80) NULL,
    servicios NVARCHAR(200) NULL,
    latitud DECIMAL(9,6) NOT NULL CHECK (latitud BETWEEN -90 AND 90),
    longitud DECIMAL(9,6) NOT NULL CHECK (longitud BETWEEN -180 AND 180),
    estado NVARCHAR(15) NOT NULL DEFAULT 'ACTIVA'
);
GO
IF OBJECT_ID('establecimiento') IS NULL
CREATE TABLE establecimiento (
    cod_establecimiento CHAR(4) NOT NULL PRIMARY KEY,
    nombre NVARCHAR(80) NOT NULL,
    cod_cuenta CHAR(8) NOT NULL REFERENCES cuenta(cod_cuenta),
    estado NVARCHAR(15) NOT NULL DEFAULT 'ACTIVO'
);
GO
IF OBJECT_ID('codigo_qr') IS NULL
CREATE TABLE codigo_qr (
    token CHAR(36) NOT NULL PRIMARY KEY,
    cod_establecimiento CHAR(4) NOT NULL REFERENCES establecimiento(cod_establecimiento),
    estado NVARCHAR(15) NOT NULL DEFAULT 'ACTIVO',
    fecha_creacion DATE NOT NULL
);
GO
IF OBJECT_ID('pago_qr') IS NULL
CREATE TABLE pago_qr (
    id_pago INT IDENTITY PRIMARY KEY,
    clave_idempotencia NVARCHAR(64) NOT NULL CONSTRAINT uq_pago_clave UNIQUE,
    token CHAR(36) NOT NULL REFERENCES codigo_qr(token),
    cod_establecimiento CHAR(4) NOT NULL REFERENCES establecimiento(cod_establecimiento),
    cuenta_origen CHAR(8) NOT NULL REFERENCES cuenta(cod_cuenta),
    cuenta_destino CHAR(8) NOT NULL REFERENCES cuenta(cod_cuenta),
    importe_origen DECIMAL(12,2) NOT NULL CHECK (importe_origen > 0),
    moneda_origen CHAR(3) NOT NULL,
    importe_destino DECIMAL(12,2) NOT NULL CHECK (importe_destino > 0),
    moneda_destino CHAR(3) NOT NULL,
    tasa DECIMAL(18,8) NOT NULL,
    cod_empleado CHAR(4) NOT NULL REFERENCES empleado(cod_empleado),
    fecha_hora DATETIME NOT NULL,
    estado NVARCHAR(15) NOT NULL DEFAULT 'EXITOSO'
);
GO
-- Datos de demostracion (solo los que aun no existen)
INSERT INTO cliente (cod_cliente, apellido_paterno, apellido_materno, nombre, cedula, ciudad, direccion, telefono, email)
SELECT v.* FROM (VALUES
 ('00007', N'Los Andes', N'', N'Supermercado', '78901234', N'Quito', N'Av. De los Shyris N35-20', N'022000001', N'ventas@losandes.ec'),
 ('00008', N'Monster', N'', N'Cafetería', '89012345', N'Quito', N'Av. Amazonas N24-60', N'022000002', N'hola@cafemonster.ec')
) v(cod_cliente, apellido_paterno, apellido_materno, nombre, cedula, ciudad, direccion, telefono, email)
WHERE NOT EXISTS (SELECT 1 FROM cliente c WHERE c.cod_cliente = v.cod_cliente);
GO
INSERT INTO cuenta (cod_cuenta, cod_moneda, cod_sucursal, cod_empleado_crea, cod_cliente, saldo, fecha_creacion, estado, contador_mov)
SELECT v.* FROM (VALUES
 ('00100005', '01', '001', '0001', '00007', 1500.00, CAST('2026-01-11' AS DATE), N'ACTIVO', 0),
 ('00200003', '02', '001', '0001', '00008', 800.00, CAST('2026-01-12' AS DATE), N'ACTIVO', 0)
) v(cod_cuenta, cod_moneda, cod_sucursal, cod_empleado_crea, cod_cliente, saldo, fecha_creacion, estado, contador_mov)
WHERE NOT EXISTS (SELECT 1 FROM cuenta c WHERE c.cod_cuenta = v.cod_cuenta);
GO
INSERT INTO establecimiento (cod_establecimiento, nombre, cod_cuenta, estado)
SELECT v.* FROM (VALUES
 ('E001', N'Supermercado Los Andes', '00100005', N'ACTIVO'),
 ('E002', N'Cafetería Monster', '00200003', N'ACTIVO')
) v(cod_establecimiento, nombre, cod_cuenta, estado)
WHERE NOT EXISTS (SELECT 1 FROM establecimiento e WHERE e.cod_establecimiento = v.cod_establecimiento);
GO
INSERT INTO codigo_qr (token, cod_establecimiento, estado, fecha_creacion)
SELECT v.* FROM (VALUES
 ('a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0', 'E001', N'ACTIVO', CAST('2026-01-11' AS DATE)),
 ('7f3c2b1a-5d4e-4a69-8b21-0c9e8d7f6a55', 'E002', N'ACTIVO', CAST('2026-01-12' AS DATE))
) v(token, cod_establecimiento, estado, fecha_creacion)
WHERE NOT EXISTS (SELECT 1 FROM codigo_qr q WHERE q.token = v.token);
GO
INSERT INTO agencia (cod_agencia, nombre, direccion, ciudad, telefono, horario, servicios, latitud, longitud, estado)
SELECT v.* FROM (VALUES
 ('AGE001', N'Agencia EurekaBank Centro', N'Centro de Quito', N'Quito', N'022345678', N'Lunes a viernes 09:00-17:00', N'Cajeros, depósitos, retiros, créditos', -0.220164, -78.512327, N'ACTIVA'),
 ('AGE002', N'Agencia EurekaBank Norte', N'Sector norte de Quito', N'Quito', N'022345679', N'Lunes a viernes 09:00-17:00', N'Cajeros, depósitos, retiros, atención al cliente', -0.151820, -78.484120, N'ACTIVA'),
 ('AGE003', N'Agencia EurekaBank Valle', N'Valle de Los Chillos', N'Sangolquí', N'022345680', N'Lunes a viernes 09:00-17:00', N'Cajeros, depósitos, retiros, créditos', -0.292000, -78.459000, N'ACTIVA'),
 ('AGE004', N'Agencia EurekaBank Sur', N'Quitumbe, sur de Quito', N'Quito', N'022345681', N'Lunes a viernes 09:00-17:00', N'Cajeros, depósitos, retiros', -0.298500, -78.549300, N'ACTIVA'),
 ('AGE005', N'Agencia EurekaBank Cumbayá', N'Cumbayá, Quito', N'Cumbayá', N'022345682', N'Lunes a sábado 09:00-18:00', N'Cajeros, depósitos, retiros, créditos, inversiones', -0.200300, -78.426300, N'ACTIVA'),
 ('AGE006', N'Agencia EurekaBank Guayaquil', N'Centro de Guayaquil', N'Guayaquil', N'042345600', N'Lunes a viernes 09:00-17:00', N'Cajeros, depósitos, retiros', -2.189400, -79.889100, N'ACTIVA'),
 ('AGE007', N'Agencia EurekaBank Cuenca (cerrada)', N'Centro histórico de Cuenca', N'Cuenca', N'072345600', N'Cerrada temporalmente', N'—', -2.900100, -79.005900, N'INACTIVA')
) v(cod_agencia, nombre, direccion, ciudad, telefono, horario, servicios, latitud, longitud, estado)
WHERE NOT EXISTS (SELECT 1 FROM agencia a WHERE a.cod_agencia = v.cod_agencia);
GO
