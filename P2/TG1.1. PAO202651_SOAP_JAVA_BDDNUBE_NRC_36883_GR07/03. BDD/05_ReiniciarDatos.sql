-- Borra TODOS los datos de EurekaBank (no las tablas) para volver a cargar los datos de demostracion desde cero.
-- Sirve para corregir datos mal guardados (acentos) o para dejar la base limpia antes de una prueba.
-- Orden de uso: 05_ReiniciarDatos.sql, 03_CargaDatos.sql y 04_Mashup.sql (lo hace instalar-bd-nube.ps1 -Reiniciar).
USE eurekabank;
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE pago_qr;
TRUNCATE TABLE codigo_qr;
TRUNCATE TABLE establecimiento;
TRUNCATE TABLE agencia;
TRUNCATE TABLE movimiento;
TRUNCATE TABLE cuenta;
TRUNCATE TABLE cliente;
TRUNCATE TABLE usuario;
TRUNCATE TABLE empleado;
TRUNCATE TABLE sucursal;
TRUNCATE TABLE tipo_movimiento;
TRUNCATE TABLE moneda;
TRUNCATE TABLE intento_acceso;
SET FOREIGN_KEY_CHECKS = 1;
