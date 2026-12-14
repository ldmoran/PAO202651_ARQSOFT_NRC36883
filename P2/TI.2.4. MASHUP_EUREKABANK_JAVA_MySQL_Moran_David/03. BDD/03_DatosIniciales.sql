-- Datos de demostración. Contraseñas de prueba: admin = Admin2026!   jperez y mgomez = Eureka2026!
-- (se guardan como hash BCrypt; cámbielas antes de usar la aplicación con usuarios reales)
USE eurekabank_db;

INSERT INTO clientes (identificacion, nombre, apellido, correo, telefono) VALUES
 ('1700000001',    'Administrador', 'EurekaBank', 'admin@eurekabank.com', '022345600'),
 ('1712345678',    'Juan',  'Pérez', 'juan@gmail.com',  '0991234567'),
 ('1723456789',    'María', 'Gómez', 'maria@gmail.com', '0987654321'),
 ('1799999999001', 'Supermercado Los Andes', '(Comercio)', 'pagos@losandes.example', '022345678'),
 ('1790000000001', 'Cafetería Monster',      '(Comercio)', 'hola@cafemonster.example', '022999000');

INSERT INTO usuarios (id_cliente, username, password_hash, rol)
SELECT id_cliente, 'admin',  '$2a$12$E/dN4KWLxi9b0XJCJRJC5OtfMT1uBXP9HKP1f.FtaHMDeykA0IQAC', 'ADMIN'   FROM clientes WHERE identificacion = '1700000001';
INSERT INTO usuarios (id_cliente, username, password_hash, rol)
SELECT id_cliente, 'jperez', '$2a$12$aHs9iefSroshmseldZ69zedD/lkr7UM6BNrmMxVYRu9dbYk4rVuTS', 'CLIENTE' FROM clientes WHERE identificacion = '1712345678';
INSERT INTO usuarios (id_cliente, username, password_hash, rol)
SELECT id_cliente, 'mgomez', '$2a$12$aHs9iefSroshmseldZ69zedD/lkr7UM6BNrmMxVYRu9dbYk4rVuTS', 'CLIENTE' FROM clientes WHERE identificacion = '1723456789';

INSERT INTO cuentas (id_cliente, numero_cuenta, tipo, saldo, moneda)
SELECT id_cliente, '22000000001', 'CORRIENTE', 0.00,    'USD' FROM clientes WHERE identificacion = '1700000001';
INSERT INTO cuentas (id_cliente, numero_cuenta, tipo, saldo, moneda)
SELECT id_cliente, '22000012345', 'AHORROS',   2500.00, 'USD' FROM clientes WHERE identificacion = '1712345678';
INSERT INTO cuentas (id_cliente, numero_cuenta, tipo, saldo, moneda)
SELECT id_cliente, '22000012346', 'CORRIENTE', 500.00,  'USD' FROM clientes WHERE identificacion = '1712345678';
INSERT INTO cuentas (id_cliente, numero_cuenta, tipo, saldo, moneda)
SELECT id_cliente, '22000012347', 'AHORROS',   300.00,  'EUR' FROM clientes WHERE identificacion = '1712345678';
INSERT INTO cuentas (id_cliente, numero_cuenta, tipo, saldo, moneda)
SELECT id_cliente, '22000054321', 'AHORROS',   800.00,  'USD' FROM clientes WHERE identificacion = '1723456789';
INSERT INTO cuentas (id_cliente, numero_cuenta, tipo, saldo, moneda)
SELECT id_cliente, '99000012345', 'CORRIENTE', 1000.00, 'USD' FROM clientes WHERE identificacion = '1799999999001';
INSERT INTO cuentas (id_cliente, numero_cuenta, tipo, saldo, moneda)
SELECT id_cliente, '99000012346', 'CORRIENTE', 0.00,    'USD' FROM clientes WHERE identificacion = '1790000000001';

-- Un depósito inicial por cada cuenta con saldo, para que el historial cuadre con el saldo.
INSERT INTO movimientos (id_cuenta, tipo, valor, descripcion, saldo_resultante)
SELECT id_cuenta, 'DEPOSITO', saldo, 'Depósito inicial de prueba', saldo FROM cuentas WHERE saldo > 0;

INSERT INTO establecimientos (nombre, ruc, direccion, telefono, correo, id_cuenta_receptora)
SELECT 'Supermercado Los Andes', '1799999999001', 'Av. Amazonas N24-15, Quito', '022345678', 'pagos@losandes.example', id_cuenta
FROM cuentas WHERE numero_cuenta = '99000012345';
INSERT INTO establecimientos (nombre, ruc, direccion, telefono, correo, id_cuenta_receptora)
SELECT 'Cafetería Monster', '1790000000001', 'Plaza Foch, Quito', '022999000', 'hola@cafemonster.example', id_cuenta
FROM cuentas WHERE numero_cuenta = '99000012346';

INSERT INTO codigos_qr (id_establecimiento, token, fecha_expiracion)
SELECT id_establecimiento, 'a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0', DATE_ADD(NOW(), INTERVAL 1 YEAR) FROM establecimientos WHERE ruc = '1799999999001';
INSERT INTO codigos_qr (id_establecimiento, token, fecha_expiracion)
SELECT id_establecimiento, '7f3c2b1a-5d4e-4a69-8b21-0c9e8d7f6a55', DATE_ADD(NOW(), INTERVAL 1 YEAR) FROM establecimientos WHERE ruc = '1790000000001';

INSERT INTO agencias (codigo, nombre, direccion, ciudad, provincia, telefono, correo, latitud, longitud, horario, servicios, estado) VALUES
 ('AGE001', 'Agencia EurekaBank Centro',   'Centro de Quito',                 'Quito',     'Pichincha', '022345678', 'centro@eurekabank.com',    -0.2201640, -78.5123270, 'Lunes a viernes 09:00-17:00', 'Cajeros, depósitos, retiros, créditos', 'ACTIVA'),
 ('AGE002', 'Agencia EurekaBank Norte',    'Sector norte de Quito',           'Quito',     'Pichincha', '022345679', 'norte@eurekabank.com',     -0.1518200, -78.4841200, 'Lunes a viernes 09:00-17:00', 'Cajeros, depósitos, retiros, atención al cliente', 'ACTIVA'),
 ('AGE003', 'Agencia EurekaBank Valle',    'Sector del Valle de Los Chillos', 'Quito',     'Pichincha', '022345680', 'valle@eurekabank.com',     -0.2920000, -78.4590000, 'Lunes a viernes 09:00-17:00', 'Cajeros, depósitos, retiros, créditos', 'ACTIVA'),
 ('AGE004', 'Agencia EurekaBank Sur',      'Quitumbe, sur de Quito',          'Quito',     'Pichincha', '022345681', 'sur@eurekabank.com',       -0.2985000, -78.5493000, 'Lunes a viernes 09:00-17:00', 'Cajeros, depósitos, retiros', 'ACTIVA'),
 ('AGE005', 'Agencia EurekaBank Cumbayá',  'Cumbayá, Quito',                  'Quito',     'Pichincha', '022345682', 'cumbaya@eurekabank.com',   -0.2003000, -78.4263000, 'Lunes a sábado 09:00-18:00',  'Cajeros, depósitos, retiros, créditos, inversiones', 'ACTIVA'),
 ('AGE006', 'Agencia EurekaBank Guayaquil','Centro de Guayaquil',             'Guayaquil', 'Guayas',    '042345600', 'guayaquil@eurekabank.com', -2.1894000, -79.8891000, 'Lunes a viernes 09:00-17:00', 'Cajeros, depósitos, retiros', 'ACTIVA'),
 ('AGE007', 'Agencia EurekaBank Cuenca (cerrada)', 'Centro histórico de Cuenca', 'Cuenca', 'Azuay',     '072345600', 'cuenca@eurekabank.com',    -2.9001000, -79.0059000, 'Cerrada temporalmente',       '—', 'INACTIVA');
