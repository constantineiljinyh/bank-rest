--changeset you:2025_10_22_00_01-create-admin

INSERT INTO users (id, username, password, role)
VALUES (gen_random_uuid(), 'admin', '$2a$10$L29ntHo6BOQ02Df8VfDIA.NCy/jvNWcSnJXOxP.CYYYottaqeKory', 'ADMIN')
    ON CONFLICT (username) DO NOTHING;