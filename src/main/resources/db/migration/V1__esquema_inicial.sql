-- V1: Esquema inicial del modelo existente (organizador, evento, participante)

CREATE SEQUENCE organizador_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE evento_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE sequence_participante START WITH 1 INCREMENT BY 1;

CREATE TABLE organizador (
    id BIGINT NOT NULL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    CONSTRAINT uk_organizador_nombre UNIQUE (nombre)
);

CREATE TABLE evento (
    id BIGINT NOT NULL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    descripcion VARCHAR(255) NOT NULL,
    organizador_id BIGINT NULL,
    tipo VARCHAR(50) NOT NULL,
    fecha_inicio TIMESTAMP NULL,
    fecha_fin TIMESTAMP NULL,
    CONSTRAINT uk_evento_nombre UNIQUE (nombre),
    CONSTRAINT fk_evento_organizador FOREIGN KEY (organizador_id) REFERENCES organizador (id)
);

CREATE TABLE participante (
    id BIGINT NOT NULL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    usuario VARCHAR(255) NOT NULL,
    contrasenia VARCHAR(255) NOT NULL,
    evento_id BIGINT NOT NULL,
    CONSTRAINT uk_participante_usuario UNIQUE (usuario),
    CONSTRAINT fk_participante_evento FOREIGN KEY (evento_id) REFERENCES evento (id)
);

CREATE INDEX idx_evento_organizador ON evento (organizador_id);
CREATE INDEX idx_participante_evento ON participante (evento_id);
