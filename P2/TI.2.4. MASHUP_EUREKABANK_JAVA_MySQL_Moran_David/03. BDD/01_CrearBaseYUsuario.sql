-- Ejecutar como administrador de MySQL (root). Cambie CLAVE_AQUI por una contraseña propia antes de ejecutar.
CREATE DATABASE IF NOT EXISTS eurekabank_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'eureka_app'@'localhost' IDENTIFIED BY 'CLAVE_AQUI';
CREATE USER IF NOT EXISTS 'eureka_app'@'%'         IDENTIFIED BY 'CLAVE_AQUI';
ALTER USER 'eureka_app'@'localhost' IDENTIFIED BY 'CLAVE_AQUI';
ALTER USER 'eureka_app'@'%'         IDENTIFIED BY 'CLAVE_AQUI';

-- Solo los permisos que la aplicación necesita, y solo sobre su base.
GRANT SELECT, INSERT, UPDATE, DELETE ON eurekabank_db.* TO 'eureka_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON eurekabank_db.* TO 'eureka_app'@'%';
FLUSH PRIVILEGES;
