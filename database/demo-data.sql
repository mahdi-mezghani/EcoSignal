-- Fictional demonstration identities only. The password_hash values below
-- are not usable password hashes; this application has no authentication flow.
--
-- Run once, in a fresh database, immediately after schema.sql. The observer
-- is inserted first so its generated ID is 1 when the users identity is empty,
-- matching ObservationClientApp's default user ID.

BEGIN;

INSERT INTO users
    (username, email, password_hash, full_name, role, active, created_at)
VALUES
    ('demo.observer', 'observer@ecosignal.invalid',
     'DEMO_ONLY_NOT_A_REAL_HASH', 'Demo Observer', 'OBSERVER', TRUE, CURRENT_TIMESTAMP);

INSERT INTO users
    (username, email, password_hash, full_name, role, active, created_at)
VALUES
    ('demo.field-agent', 'field-agent@ecosignal.invalid',
     'DEMO_ONLY_NOT_A_REAL_HASH', 'Demo Field Agent', 'OBSERVER', TRUE, CURRENT_TIMESTAMP),
    ('demo.analyst', 'analyst@ecosignal.invalid',
     'DEMO_ONLY_NOT_A_REAL_HASH', 'Demo Environmental Analyst',
     'ENVIRONMENTAL_ANALYST', TRUE, CURRENT_TIMESTAMP);

INSERT INTO organizations
    (name, description, contact_email, active, created_at)
VALUES
    ('EcoSignal Demo Response Organization',
     'Fictional organization for local EcoSignal demonstrations.',
     'response@ecosignal.invalid', TRUE, CURRENT_TIMESTAMP);

INSERT INTO organization_memberships
    (user_id, organization_id, role, active, joined_at)
SELECT
    users.id,
    organizations.id,
    'FIELD_AGENT',
    TRUE,
    CURRENT_TIMESTAMP
FROM users
CROSS JOIN organizations
WHERE users.username = 'demo.field-agent'
  AND organizations.name = 'EcoSignal Demo Response Organization';

INSERT INTO organization_memberships
    (user_id, organization_id, role, active, joined_at)
SELECT
    users.id,
    organizations.id,
    'ANALYST',
    TRUE,
    CURRENT_TIMESTAMP
FROM users
CROSS JOIN organizations
WHERE users.username = 'demo.analyst'
  AND organizations.name = 'EcoSignal Demo Response Organization';

COMMIT;
