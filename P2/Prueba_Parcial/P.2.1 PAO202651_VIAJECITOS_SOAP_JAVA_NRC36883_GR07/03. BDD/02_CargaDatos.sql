-- Datos de demostracion. Ejecutar despues de 01_CrearBaseYTablas.sql.
-- Los vuelos se crean para los proximos 14 dias, asi la demostracion siempre tiene fechas validas.
USE aerolineas_condor;
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE movimiento; TRUNCATE pago_qr; TRUNCATE cuota; TRUNCATE factura; TRUNCATE boleto; TRUNCATE compra;
TRUNCATE vuelo; TRUNCATE avion; TRUNCATE agencia; TRUNCATE aeropuerto; TRUNCATE usuario;
SET FOREIGN_KEY_CHECKS = 1;

-- Usuarios de demostracion, clave Condor2026!  (hash = SHA-256 de sal + clave)
INSERT INTO usuario (usuario, nombre, rol, sal, clave_hash) VALUES
('dmoran','David Moran','ADMIN','s4ldm0r4n2026abc', SHA2(CONCAT('s4ldm0r4n2026abc','Condor2026!'),256)),
('amiranda','Alison Miranda','AGENTE','s4lm1r4nda2026ab', SHA2(CONCAT('s4lm1r4nda2026ab','Condor2026!'),256)),
('gvivanco','Gabriel Vivanco','AGENTE','s4lv1v4nco2026ab', SHA2(CONCAT('s4lv1v4nco2026ab','Condor2026!'),256));

INSERT INTO aeropuerto VALUES
('UIO','Quito','Aeropuerto Internacional Mariscal Sucre','Ecuador',-0.129167,-78.357500),
('GYE','Guayaquil','Aeropuerto Internacional Jose Joaquin de Olmedo','Ecuador',-2.157400,-79.883600),
('CUE','Cuenca','Aeropuerto Mariscal Lamar','Ecuador',-2.889500,-78.984400),
('GPS','Galapagos','Aeropuerto Seymour (Baltra)','Ecuador',-0.453800,-90.265900),
('BOG','Bogota','Aeropuerto Internacional El Dorado','Colombia',4.701600,-74.146900),
('LIM','Lima','Aeropuerto Internacional Jorge Chavez','Peru',-12.021900,-77.114300),
('MIA','Miami','Aeropuerto Internacional de Miami','Estados Unidos',25.795900,-80.287000),
('MAD','Madrid','Aeropuerto Adolfo Suarez Madrid-Barajas','Espana',40.493600,-3.566800);

INSERT INTO avion (matricula, modelo, filas, columnas) VALUES
('HC-CDA','Airbus A320',25,'ABCDEF'),
('HC-CDB','Boeing 737-800',28,'ABCDEF'),
('HC-CDC','Embraer 190',20,'ABCD'),
('HC-CDD','ATR 72-600',16,'ABCD'),
('HC-CDE','Airbus A330',32,'ABCDEF');

DROP TEMPORARY TABLE IF EXISTS plantilla;
CREATE TEMPORARY TABLE plantilla (num VARCHAR(8), o VARCHAR(3), d VARCHAR(3), valor NUMERIC(7,2), hora TIME, avion INT);
INSERT INTO plantilla VALUES
('CO101','UIO','GYE',200.00,'14:00',1), ('CO102','UIO','GYE',120.50,'08:30',3), ('CO103','UIO','GYE',98.00,'18:45',4),
('CO104','GYE','UIO',145.00,'16:30',2), ('CO105','GYE','UIO',99.90,'20:15',3),
('CO201','UIO','CUE',200.00,'17:30',4), ('CO202','UIO','CUE',85.00,'09:00',3), ('CO203','CUE','UIO',84.00,'10:30',4),
('CO204','CUE','UIO',90.00,'19:00',3), ('CO205','GYE','CUE',79.99,'11:00',4), ('CO206','CUE','GYE',81.50,'15:20',4),
('CO301','UIO','GPS',389.00,'07:30',1), ('CO302','GYE','GPS',365.50,'09:15',2), ('CO303','GPS','UIO',372.00,'12:40',1), ('CO304','GPS','GYE',355.00,'13:10',2),
('CO401','UIO','BOG',245.00,'13:20',1), ('CO402','BOG','UIO',238.50,'09:50',1), ('CO403','UIO','LIM',268.30,'15:10',2), ('CO404','LIM','UIO',259.00,'11:05',2),
('CO501','UIO','MIA',412.00,'23:55',5), ('CO502','MIA','UIO',405.75,'07:25',5), ('CO503','UIO','MAD',894.00,'21:40',5), ('CO504','MAD','UIO',870.00,'13:30',5);

INSERT INTO vuelo (numero_vuelo, ciudad_origen, ciudad_destino, valor, hora_salida, id_avion)
WITH RECURSIVE dias(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM dias WHERE n < 14)
SELECT num, o, d, valor, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL n DAY), hora), avion FROM plantilla CROSS JOIN dias;
DROP TEMPORARY TABLE plantilla;

INSERT INTO agencia VALUES
('AG0001','Viajecitos Quito Amazonas','Av. Amazonas N35-17 y Japón','Quito','022345001','Lunes a viernes 09:00-18:00; sábados 10:00-14:00',-0.176000,-78.480800),
('AG0002','Viajecitos Quito Centro Histórico','Calle Venezuela y Chile','Quito','022345002','Lunes a viernes 09:00-17:00',-0.220200,-78.512000),
('AG0003','Viajecitos Guayaquil Malecón','Malecón Simón Bolívar y Loja','Guayaquil','042345003','Lunes a sábado 09:00-19:00',-2.194600,-79.882600),
('AG0004','Viajecitos Guayaquil Urdesa','Víctor Emilio Estrada 120 y Higueras','Guayaquil','042345004','Lunes a viernes 09:00-18:00',-2.171800,-79.904500),
('AG0005','Viajecitos Cuenca Parque Calderón','Benigno Malo 5-45 y Sucre','Cuenca','072345005','Lunes a viernes 09:00-18:00',-2.897500,-79.004500),
('AG0006','Viajecitos Puerto Ayora','Av. Charles Darwin y Berlanga','Galápagos','052345006','Todos los días 08:00-17:00',-0.742500,-90.313300),
('AG0007','Viajecitos Manta','Malecón Escénico y Calle 24','Manta','052345007','Lunes a viernes 09:00-17:00',-0.953700,-80.709000),
('AG0008','Viajecitos Loja (cerrada)','Av. Universitaria y Mercadillo','Loja','072345008','Cerrada temporalmente',-3.993100,-79.204200);
