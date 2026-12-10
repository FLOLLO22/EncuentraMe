-- EncuentraMe: esquema inicial (una comunidad por despliegue)
CREATE TABLE community (
    id                   BIGINT PRIMARY KEY,
    name                 VARCHAR(120) NOT NULL,
    description          VARCHAR(500) NULL,
    allowed_domains      VARCHAR(500) NULL,
    auto_hide_threshold  INT          NOT NULL DEFAULT 3,
    created_at           DATETIME(6)  NOT NULL,
    updated_at           DATETIME(6)  NOT NULL,
    CONSTRAINT ck_community_single CHECK (id = 1),
    CONSTRAINT ck_community_threshold CHECK (auto_hide_threshold BETWEEN 1 AND 50)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO community (id, name, description, allowed_domains, auto_hide_threshold, created_at, updated_at)
VALUES (1, 'Mi comunidad', NULL, NULL, 3, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));

CREATE TABLE users (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    name              VARCHAR(120) NOT NULL,
    email             VARCHAR(160) NOT NULL,
    password_hash     VARCHAR(100) NOT NULL,
    role              VARCHAR(20)  NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    email_verified_at DATETIME(6)  NULL,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'MODERATOR', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE refresh_tokens (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_refresh_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE email_tokens (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    type       VARCHAR(20) NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at    DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_email_token UNIQUE (token_hash),
    CONSTRAINT fk_email_token_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_email_token_type CHECK (type IN ('VERIFY', 'RESET'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE categories (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(80) NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_categories_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE zones (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(80) NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_zones_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE posts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    author_id       BIGINT        NOT NULL,
    type            VARCHAR(10)   NOT NULL,
    title           VARCHAR(120)  NOT NULL,
    description     VARCHAR(2000) NOT NULL,
    private_details VARCHAR(1000) NULL,
    category_id     BIGINT        NOT NULL,
    zone_id         BIGINT        NOT NULL,
    incident_date   DATE          NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    hidden          BOOLEAN       NOT NULL DEFAULT FALSE,
    resolved_at     DATETIME(6)   NULL,
    version         BIGINT        NOT NULL DEFAULT 0,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    CONSTRAINT fk_posts_author FOREIGN KEY (author_id) REFERENCES users (id),
    CONSTRAINT fk_posts_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT fk_posts_zone FOREIGN KEY (zone_id) REFERENCES zones (id),
    CONSTRAINT ck_posts_type CHECK (type IN ('LOST', 'FOUND')),
    CONSTRAINT ck_posts_status CHECK (status IN ('PUBLISHED', 'IN_REVIEW', 'RESOLVED', 'CLOSED', 'REMOVED')),
    INDEX ix_posts_feed (status, hidden, created_at),
    INDEX ix_posts_author (author_id, created_at),
    INDEX ix_posts_filters (type, category_id, zone_id, incident_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE post_images (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id      BIGINT      NOT NULL,
    storage_key  VARCHAR(80) NOT NULL,
    content_type VARCHAR(40) NOT NULL,
    size_bytes   INT         NOT NULL,
    width        INT         NOT NULL,
    height       INT         NOT NULL,
    position     INT         NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    CONSTRAINT uk_post_images_key UNIQUE (storage_key),
    CONSTRAINT fk_post_images_post FOREIGN KEY (post_id) REFERENCES posts (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE verification_questions (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id  BIGINT       NOT NULL,
    question VARCHAR(200) NOT NULL,
    position INT          NOT NULL,
    CONSTRAINT fk_vq_post FOREIGN KEY (post_id) REFERENCES posts (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE claims (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id       BIGINT        NOT NULL,
    claimant_id   BIGINT        NOT NULL,
    status        VARCHAR(20)   NOT NULL,
    statement     VARCHAR(1000) NOT NULL,
    decided_by    BIGINT        NULL,
    decided_at    DATETIME(6)   NULL,
    decision_note VARCHAR(500)  NULL,
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    CONSTRAINT fk_claims_post FOREIGN KEY (post_id) REFERENCES posts (id),
    CONSTRAINT fk_claims_claimant FOREIGN KEY (claimant_id) REFERENCES users (id),
    CONSTRAINT fk_claims_decider FOREIGN KEY (decided_by) REFERENCES users (id),
    CONSTRAINT ck_claims_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'CANCELLED', 'COMPLETED')),
    INDEX ix_claims_post (post_id, status),
    INDEX ix_claims_claimant (claimant_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE claim_answers (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id    BIGINT       NOT NULL,
    question_id BIGINT       NOT NULL,
    answer      VARCHAR(500) NOT NULL,
    CONSTRAINT fk_ca_claim FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_ca_question FOREIGN KEY (question_id) REFERENCES verification_questions (id),
    CONSTRAINT uk_ca UNIQUE (claim_id, question_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE claim_messages (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id   BIGINT        NOT NULL,
    sender_id  BIGINT        NOT NULL,
    body       VARCHAR(1000) NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    CONSTRAINT fk_cm_claim FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_cm_sender FOREIGN KEY (sender_id) REFERENCES users (id),
    INDEX ix_cm_claim (claim_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE notifications (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT       NOT NULL,
    type       VARCHAR(40)  NOT NULL,
    message    VARCHAR(255) NOT NULL,
    link       VARCHAR(255) NULL,
    read_at    DATETIME(6)  NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX ix_notif_user (user_id, read_at, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE reports (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id     BIGINT       NOT NULL,
    reporter_id BIGINT       NOT NULL,
    reason      VARCHAR(20)  NOT NULL,
    details     VARCHAR(500) NULL,
    status      VARCHAR(20)  NOT NULL,
    resolved_by BIGINT       NULL,
    resolved_at DATETIME(6)  NULL,
    created_at  DATETIME(6)  NOT NULL,
    CONSTRAINT fk_reports_post FOREIGN KEY (post_id) REFERENCES posts (id),
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users (id),
    CONSTRAINT fk_reports_resolver FOREIGN KEY (resolved_by) REFERENCES users (id),
    CONSTRAINT uk_reports UNIQUE (post_id, reporter_id),
    CONSTRAINT ck_reports_reason CHECK (reason IN ('SPAM', 'INAPPROPRIATE', 'FRAUD', 'PERSONAL_DATA', 'OTHER')),
    CONSTRAINT ck_reports_status CHECK (status IN ('OPEN', 'DISMISSED', 'ACTIONED')),
    INDEX ix_reports_status (status, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE moderation_actions (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id    BIGINT       NULL, -- NULL = acción automática del sistema
    action      VARCHAR(40)  NOT NULL,
    target_type VARCHAR(20)  NOT NULL,
    target_id   BIGINT       NOT NULL,
    reason      VARCHAR(500) NULL,
    created_at  DATETIME(6)  NOT NULL,
    CONSTRAINT fk_mod_actor FOREIGN KEY (actor_id) REFERENCES users (id),
    INDEX ix_mod_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO categories (name, active, created_at, updated_at) VALUES
('Electrónicos', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('Documentos e identificaciones', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('Llaves', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('Ropa y accesorios', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('Mochilas y bolsas', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('Útiles y libros', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('Otros', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));

INSERT INTO zones (name, active, created_at, updated_at) VALUES
('Zona general', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));
