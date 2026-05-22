-- ============================================================
-- V1__init_schema.sql
-- Schéma initial — gestionsoutenance
-- MySQL 8.x, ENGINE=InnoDB, CHARSET=utf8mb4
-- ============================================================

-- ------------------------------------------------------------
-- 1. departement
-- ------------------------------------------------------------
CREATE TABLE departement (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    nom                  VARCHAR(255) NOT NULL,
    chef_departement_id  BIGINT       NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ------------------------------------------------------------
-- 2. user
-- (chef_departement_id FK added after user table exists)
-- ------------------------------------------------------------
CREATE TABLE `user` (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    nom                   VARCHAR(255) NULL,
    prenom                VARCHAR(255) NULL,
    email                 VARCHAR(255) NOT NULL,
    password_hash         VARCHAR(255) NULL,
    role                  VARCHAR(50)  NULL,
    departement_id        BIGINT       NULL,
    nb_etudiants_encadres INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE INDEX uq_user_email (email),
    CONSTRAINT fk_user_departement
        FOREIGN KEY (departement_id) REFERENCES departement (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Back-reference: departement.chef_departement_id → user.id
ALTER TABLE departement
    ADD CONSTRAINT fk_departement_chef
        FOREIGN KEY (chef_departement_id) REFERENCES `user` (id)
        ON DELETE SET NULL ON UPDATE CASCADE;

-- ------------------------------------------------------------
-- 3. demande_encadrement
-- ------------------------------------------------------------
CREATE TABLE demande_encadrement (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    etudiant_id           BIGINT       NOT NULL,
    enseignant_id         BIGINT       NOT NULL,
    nom_binome1           VARCHAR(255) NULL,
    nom_binome2           VARCHAR(255) NULL,
    titre_projet          VARCHAR(500) NULL,
    description_projet    TEXT         NULL,
    photo_url             VARCHAR(500) NULL,
    lettre_motivation_url VARCHAR(500) NULL,
    statut                VARCHAR(50)  NULL,
    created_at            DATETIME     NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_demande_etudiant
        FOREIGN KEY (etudiant_id) REFERENCES `user` (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_demande_enseignant
        FOREIGN KEY (enseignant_id) REFERENCES `user` (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ------------------------------------------------------------
-- 4. soutenance
-- ------------------------------------------------------------
CREATE TABLE soutenance (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    demande_id        BIGINT       NOT NULL,
    type              VARCHAR(50)  NULL,
    date              DATE         NULL,
    heure_debut       TIME         NULL,
    heure_fin         TIME         NULL,
    salle             VARCHAR(255) NULL,
    rapporteur_id     BIGINT       NULL,
    president_jury_id BIGINT       NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_soutenance_demande
        FOREIGN KEY (demande_id) REFERENCES demande_encadrement (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_soutenance_rapporteur
        FOREIGN KEY (rapporteur_id) REFERENCES `user` (id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT fk_soutenance_president
        FOREIGN KEY (president_jury_id) REFERENCES `user` (id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    INDEX idx_soutenance_date_salle      (date, salle),
    INDEX idx_soutenance_date_rapporteur (date, rapporteur_id),
    INDEX idx_soutenance_date_president  (date, president_jury_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ------------------------------------------------------------
-- 5. auth_log
-- ------------------------------------------------------------
CREATE TABLE auth_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    timestamp  DATETIME     NULL,
    ip_address VARCHAR(100) NULL,
    user_id    BIGINT       NULL,
    statut     VARCHAR(50)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_auth_log_user
        FOREIGN KEY (user_id) REFERENCES `user` (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
