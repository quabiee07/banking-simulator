CREATE DATABASE IF NOT EXISTS campus_atm_db;
USE campus_atm_db;

CREATE TABLE IF NOT EXISTS accounts
(
    account_id     INT PRIMARY KEY AUTO_INCREMENT,
    account_number VARCHAR(20)    NOT NULL UNIQUE,
    customer_name  VARCHAR(100)   NOT NULL,
    pin_hash       VARCHAR(64)    NOT NULL,
    balance        DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    created_at     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_accounts_nonnegative_balance CHECK (balance >= 0)
);

CREATE TABLE IF NOT EXISTS transactions
(
    transaction_id   BIGINT PRIMARY KEY AUTO_INCREMENT,
    account_id       INT            NOT NULL,
    transaction_type VARCHAR(20)    NOT NULL,
    amount           DECIMAL(12, 2) NOT NULL,
    balance_after    DECIMAL(12, 2) NOT NULL,
    transaction_time TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_transactions_type CHECK (transaction_type IN ('DEPOSIT', 'WITHDRAWAL')),
    CONSTRAINT chk_transactions_positive_amount CHECK (amount > 0),
    CONSTRAINT fk_transactions_account FOREIGN KEY (account_id)
        REFERENCES accounts (account_id) ON DELETE CASCADE,
    INDEX idx_transactions_account_time (account_id, transaction_time DESC)
);

-- Fictional classroom accounts. The demo verifier is SHA-256 of
-- "campus-atm-demo:" followed by the PIN; use a stronger password hashing
-- scheme for any real credential system. Never use real accounts or PINs.
INSERT INTO accounts (account_number, customer_name, pin_hash, balance)
VALUES ('100200300401', 'Alice Fictional', SHA2('campus-atm-demo:1234', 256), 500.00),
       ('100200300402', 'Brian Testcase', SHA2('campus-atm-demo:4321', 256), 1000.00),
       ('100200300403', 'Dana Demo', SHA2('campus-atm-demo:1111', 256), 100.00);