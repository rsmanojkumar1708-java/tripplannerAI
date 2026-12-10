-- Standalone PostgreSQL reference seed (Spring Boot DataSeeder handles automatic demo seeding on startup)
-- Demo password for all accounts (when seeded via DataSeeder): demo123
INSERT INTO users (full_name, email, password_hash)
VALUES
    ('Arjun Kumar', 'arjun@demo.com', '$2a$10$REPLACE_WITH_BCRYPT_HASH'),
    ('Priya Nair',  'priya@demo.com', '$2a$10$REPLACE_WITH_BCRYPT_HASH'),
    ('Karthik Raj', 'karthik@demo.com', '$2a$10$REPLACE_WITH_BCRYPT_HASH')
ON CONFLICT (email) DO NOTHING;
