-- EurekaBank (MySQL 8): tablas y datos del MASHUP (conversion de moneda, pagos con QR y agencias con mapa).
-- Ejecutar DESPUES de 02_CrearBaseYTablas.sql y 03_CargaDatos.sql, con un usuario que pueda crear tablas (root o admin de RDS):
--   mysql -u root -p eurekabank < 04_Mashup.sql
-- No modifica ninguna tabla existente. Se puede ejecutar mas de una vez.
USE eurekabank;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS agencia (
    cod_agencia CHAR(6) NOT NULL PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    direccion VARCHAR(120) NOT NULL,
    ciudad VARCHAR(40) NOT NULL,
    telefono VARCHAR(20) NULL,
    horario VARCHAR(80) NULL,
    servicios VARCHAR(200) NULL,
    latitud DECIMAL(9,6) NOT NULL,
    longitud DECIMAL(9,6) NOT NULL,
    estado VARCHAR(15) NOT NULL DEFAULT 'ACTIVA',
    CHECK (latitud BETWEEN -90 AND 90),
    CHECK (longitud BETWEEN -180 AND 180)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS establecimiento (
    cod_establecimiento CHAR(4) NOT NULL PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    cod_cuenta CHAR(8) NOT NULL,
    estado VARCHAR(15) NOT NULL DEFAULT 'ACTIVO',
    FOREIGN KEY (cod_cuenta) REFERENCES cuenta (cod_cuenta)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS codigo_qr (
    token CHAR(36) NOT NULL PRIMARY KEY,
    cod_establecimiento CHAR(4) NOT NULL,
    estado VARCHAR(15) NOT NULL DEFAULT 'ACTIVO',
    fecha_creacion DATE NOT NULL,
    FOREIGN KEY (cod_establecimiento) REFERENCES establecimiento (cod_establecimiento)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS pago_qr (
    id_pago INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    clave_idempotencia VARCHAR(64) NOT NULL,
    token CHAR(36) NOT NULL,
    cod_establecimiento CHAR(4) NOT NULL,
    cuenta_origen CHAR(8) NOT NULL,
    cuenta_destino CHAR(8) NOT NULL,
    importe_origen DECIMAL(12,2) NOT NULL,
    moneda_origen CHAR(3) NOT NULL,
    importe_destino DECIMAL(12,2) NOT NULL,
    moneda_destino CHAR(3) NOT NULL,
    tasa DECIMAL(18,8) NOT NULL,
    cod_empleado CHAR(4) NOT NULL,
    fecha_hora DATETIME NOT NULL,
    estado VARCHAR(15) NOT NULL DEFAULT 'EXITOSO',
    CONSTRAINT uq_pago_clave UNIQUE (clave_idempotencia),
    CHECK (importe_origen > 0),
    CHECK (importe_destino > 0),
    FOREIGN KEY (token) REFERENCES codigo_qr (token),
    FOREIGN KEY (cuenta_origen) REFERENCES cuenta (cod_cuenta),
    FOREIGN KEY (cuenta_destino) REFERENCES cuenta (cod_cuenta),
    FOREIGN KEY (cod_empleado) REFERENCES empleado (cod_empleado)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Datos de demostracion (solo si aun no existen)
INSERT IGNORE INTO cliente (cod_cliente, apellido_paterno, apellido_materno, nombre, cedula, ciudad, direccion, telefono, email) VALUES
('00007','Los Andes','','Supermercado','78901234','Quito','Av. De los Shyris N35-20','022000001','ventas@losandes.ec'),
('00008','Monster','','Cafetería','89012345','Quito','Av. Amazonas N24-60','022000002','hola@cafemonster.ec');

INSERT IGNORE INTO cuenta (cod_cuenta, cod_moneda, cod_sucursal, cod_empleado_crea, cod_cliente, saldo, fecha_creacion, estado, contador_mov) VALUES
('00100005','01','001','0001','00007',1500.00,'2026-01-11','ACTIVO',0),
('00200003','02','001','0001','00008',800.00,'2026-01-12','ACTIVO',0);

INSERT IGNORE INTO establecimiento (cod_establecimiento, nombre, cod_cuenta, estado) VALUES
('E001','Supermercado Los Andes','00100005','ACTIVO'),
('E002','Cafetería Monster','00200003','ACTIVO');

INSERT IGNORE INTO codigo_qr (token, cod_establecimiento, estado, fecha_creacion) VALUES
('a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0','E001','ACTIVO','2026-01-11'),
('7f3c2b1a-5d4e-4a69-8b21-0c9e8d7f6a55','E002','ACTIVO','2026-01-12');

INSERT IGNORE INTO agencia (cod_agencia, nombre, direccion, ciudad, telefono, horario, servicios, latitud, longitud, estado) VALUES
('AGE001','Agencia EurekaBank Centro','Centro de Quito','Quito','022345678','Lunes a viernes 09:00-17:00','Cajeros, depósitos, retiros, créditos',-0.220164,-78.512327,'ACTIVA'),
('AGE002','Agencia EurekaBank Norte','Sector norte de Quito','Quito','022345679','Lunes a viernes 09:00-17:00','Cajeros, depósitos, retiros, atención al cliente',-0.151820,-78.484120,'ACTIVA'),
('AGE003','Agencia EurekaBank Valle','Valle de Los Chillos','Sangolquí','022345680','Lunes a viernes 09:00-17:00','Cajeros, depósitos, retiros, créditos',-0.292000,-78.459000,'ACTIVA'),
('AGE004','Agencia EurekaBank Sur','Quitumbe, sur de Quito','Quito','022345681','Lunes a viernes 09:00-17:00','Cajeros, depósitos, retiros',-0.298500,-78.549300,'ACTIVA'),
('AGE005','Agencia EurekaBank Cumbayá','Cumbayá, Quito','Cumbayá','022345682','Lunes a sábado 09:00-18:00','Cajeros, depósitos, retiros, créditos, inversiones',-0.200300,-78.426300,'ACTIVA'),
('AGE006','Agencia EurekaBank Guayaquil','Centro de Guayaquil','Guayaquil','042345600','Lunes a viernes 09:00-17:00','Cajeros, depósitos, retiros',-2.189400,-79.889100,'ACTIVA'),
('AGE007','Agencia EurekaBank Cuenca (cerrada)','Centro histórico de Cuenca','Cuenca','072345600','Cerrada temporalmente','—',-2.900100,-79.005900,'INACTIVA');
