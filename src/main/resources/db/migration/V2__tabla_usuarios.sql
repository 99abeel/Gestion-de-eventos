-- V2: Tabla de usuarios para autenticacion JWT y autorizacion por roles

CREATE SEQUENCE usuario_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE usuario (
    id BIGINT NOT NULL PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(120) NOT NULL,
    password VARCHAR(255) NOT NULL,
    rol VARCHAR(30) NOT NULL,
    CONSTRAINT uk_usuario_username UNIQUE (username),
    CONSTRAINT uk_usuario_email UNIQUE (email)
);
