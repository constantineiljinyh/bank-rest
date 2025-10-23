--liquibase formatted sql

--changeset you:2025_10_20_00_01-create-users
CREATE TABLE users (
                       id UUID PRIMARY KEY,
                       username VARCHAR(255) NOT NULL UNIQUE,
                       password VARCHAR(255) NOT NULL,
                       role VARCHAR(20) NOT NULL
);

--changeset you:2025_10_20_00_02-create-cards
CREATE TABLE cards (
                       id UUID PRIMARY KEY,
                       card_number_encrypted VARCHAR(512) NOT NULL,
                       masked_number VARCHAR(19) NOT NULL,
                       owner_id UUID NOT NULL,
                       expiry_date DATE NOT NULL,
                       status VARCHAR(20) NOT NULL,
                       balance NUMERIC(15,2) NOT NULL,
                       CONSTRAINT fk_cards_owner FOREIGN KEY (owner_id)
                           REFERENCES users(id)
                           ON UPDATE RESTRICT
                           ON DELETE RESTRICT
);
CREATE INDEX idx_cards_owner_id ON cards(owner_id);

--changeset you:2025_10_20_00_03-create-transfers
CREATE TABLE transfers (
                           id UUID PRIMARY KEY,
                           from_card_id UUID NOT NULL,
                           to_card_id UUID NOT NULL,
                           amount NUMERIC(15,2) NOT NULL,
                           created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP NOT NULL,
                           CONSTRAINT fk_transfers_from_card FOREIGN KEY (from_card_id)
                               REFERENCES cards(id)
                               ON UPDATE RESTRICT
                               ON DELETE RESTRICT,
                           CONSTRAINT fk_transfers_to_card FOREIGN KEY (to_card_id)
                               REFERENCES cards(id)
                               ON UPDATE RESTRICT
                               ON DELETE RESTRICT
);
CREATE INDEX idx_transfers_from_card_id ON transfers(from_card_id);
CREATE INDEX idx_transfers_to_card_id ON transfers(to_card_id);

--changeset you:2025_10_20_00_04-add-check-constraints
ALTER TABLE users ADD CONSTRAINT chk_users_role CHECK (role IN ('ADMIN','USER'));
ALTER TABLE cards ADD CONSTRAINT chk_cards_status CHECK (status IN ('ACTIVE','BLOCKED','EXPIRED'));