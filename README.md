# Campus Bank ATM Simulator

An educational JavaFX and JDBC project for fictional classroom accounts only.
It is not connected to a real bank, payment network, debit card, or customer
record.

## Demo accounts

| Account number | Test PIN | Starting balance |
| --- | --- | ---: |
| `100200300401` | `1234` | $5000.00 |
| `100200300402` | `4321` | $1000.00 |
| `100200300403` | `1111` | $100.00 |

These credentials are for the local sample database only.

## Database setup

1. Start MySQL 8 or newer.
2. Run `database/banking_db.sql` in a MySQL client. It creates the
   `banking_db` database, tables, and fictional accounts.
3. The default connection uses `localhost:3306`, user `root`, and an empty
   password. Set `DB_URL`, `DB_USER`, and `DB_PASSWORD` environment
   variables to use different local connection settings.

The sample SQL uses a fixed SHA-256 verifier so the classroom seed data is
repeatable. This is demonstration-only password handling, not suitable for
real credentials.

## Run

Use Java 25 and run `./mvnw javafx:run` (Windows: `mvnw.cmd javafx:run`).
The JavaFX interface is built in Java source; it does not use FXML.

## Current implementation

The application shell, login form, configurable JDBC connection, and database
schema are in place. Database-backed login, account operations, transaction
history, and their background-thread handling are the next implementation
steps.
