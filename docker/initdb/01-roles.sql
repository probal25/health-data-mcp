-- Database roles for local development and tests. Synthetic data only.
-- Run once by the PostgreSQL image on an empty data directory, as the administrator.
-- A missing password variable leaves a psql variable unset, which fails initialisation.
\getenv owner_password DB_OWNER_PASSWORD
\getenv loader_password DB_LOADER_PASSWORD
\getenv app_password DB_APP_PASSWORD

CREATE ROLE healthdata_owner LOGIN PASSWORD :'owner_password';
CREATE ROLE healthdata_loader LOGIN PASSWORD :'loader_password';
CREATE ROLE healthdata_app LOGIN PASSWORD :'app_password';

-- The owner runs migrations and owns every object they create.
ALTER DATABASE :"DBNAME" OWNER TO healthdata_owner;

REVOKE ALL ON DATABASE :"DBNAME" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"DBNAME" TO healthdata_loader, healthdata_app;

-- An extra safeguard only: a session can switch this off. Grants are the real control.
ALTER ROLE healthdata_app SET default_transaction_read_only = on;
