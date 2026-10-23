-- ==============================================================================
-- Flyway Database Migration: V1__Initial_Setup.sql
-- Baseline schema definition for the Treasure Backend relational domain.
-- ==============================================================================

-- ------------------------------------------------------------------------------
-- 1. Table: app_users
-- Stores user account credentials, OAuth2 identities, roles, and status flags.
-- ------------------------------------------------------------------------------
CREATE TABLE app_users
(
    id                   BIGSERIAL PRIMARY KEY,
    email                VARCHAR(255) NOT NULL UNIQUE,
    provider_id          VARCHAR(255) UNIQUE,
    full_name            VARCHAR(255),
    profile_picture      VARCHAR(500),
    role                 VARCHAR(50)  NOT NULL,
    status               VARCHAR(50)  NOT NULL,
    drive_linked         BOOLEAN      NOT NULL DEFAULT FALSE,
    google_refresh_token VARCHAR(255),
    created_at           TIMESTAMP,
    updated_at           TIMESTAMP
);

-- ------------------------------------------------------------------------------
-- 2. Table: games
-- Core video game catalog storing pricing, metadata, and JSONB structures.
-- ------------------------------------------------------------------------------
CREATE TABLE games
(
    id                    VARCHAR(255) PRIMARY KEY,
    title                 VARCHAR(255) NOT NULL,
    thumbnail             VARCHAR(500),
    primary_store         VARCHAR(100),
    original_price        DOUBLE PRECISION,
    current_price         DOUBLE PRECISION,
    discount_percent      INTEGER,
    up_votes              VARCHAR(50),
    up_vote_color         VARCHAR(50),
    expected_release_date BIGINT,
    hype_score            INTEGER,
    description           TEXT,
    developer             VARCHAR(255),
    publisher             VARCHAR(255),
    franchise             VARCHAR(255),
    release_date          VARCHAR(100),
    maturity_rating       VARCHAR(50),
    trailer_url           VARCHAR(500),
    screenshots           JSONB,
    genres                JSONB,
    platforms             JSONB,
    system_requirements   JSONB,
    other_stores          JSONB,
    last_enriched_at      TIMESTAMP
);

-- ------------------------------------------------------------------------------
-- 3. Table: game_categories
-- ElementCollection join table mapping game entities to active deal categories.
-- ------------------------------------------------------------------------------
CREATE TABLE game_categories
(
    game_id  VARCHAR(255) NOT NULL,
    category VARCHAR(50)  NOT NULL,
    CONSTRAINT fk_game_categories_game FOREIGN KEY (game_id) REFERENCES games (id) ON DELETE CASCADE
);

-- ------------------------------------------------------------------------------
-- 4. Table: wishlist_items
-- Maps bookmarked game titles to user accounts with unique compound constraints.
-- ------------------------------------------------------------------------------
CREATE TABLE wishlist_items
(
    id       BIGSERIAL PRIMARY KEY,
    user_id  BIGINT       NOT NULL,
    game_id  VARCHAR(255) NOT NULL,
    added_at TIMESTAMP,
    CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES app_users (id) ON DELETE CASCADE,
    CONSTRAINT uk_user_game UNIQUE (user_id, game_id)
);

-- ------------------------------------------------------------------------------
-- 5. Table: refresh_tokens
-- Multi-device authentication session store indexed by unique hashed token.
-- ------------------------------------------------------------------------------
CREATE TABLE refresh_tokens
(
    id          BIGSERIAL PRIMARY KEY,
    token       VARCHAR(255) NOT NULL UNIQUE,
    user_id     BIGINT       NOT NULL,
    expiry_date TIMESTAMP    NOT NULL,
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES app_users (id) ON DELETE CASCADE
);

-- ------------------------------------------------------------------------------
-- 6. Table: drive_sync_logs
-- Audit log tracking asynchronous Google Drive media synchronization tasks.
-- ------------------------------------------------------------------------------
CREATE TABLE drive_sync_logs
(
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT       NOT NULL,
    game_id       VARCHAR(255) NOT NULL,
    image_url     VARCHAR(500) NOT NULL,
    status        VARCHAR(50)  NOT NULL,
    error_message TEXT,
    created_at    TIMESTAMP,
    CONSTRAINT fk_drive_log_user FOREIGN KEY (user_id) REFERENCES app_users (id) ON DELETE CASCADE
);
