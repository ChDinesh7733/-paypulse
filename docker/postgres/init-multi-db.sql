-- PayPulse Multi-Database Initialization Script
-- Automatically executed by the PostgreSQL official image on container initialization

CREATE DATABASE wallet_db;
CREATE DATABASE payment_db;
CREATE DATABASE audit_db;

GRANT ALL PRIVILEGES ON DATABASE wallet_db TO postgres;
GRANT ALL PRIVILEGES ON DATABASE payment_db TO postgres;
GRANT ALL PRIVILEGES ON DATABASE audit_db TO postgres;
