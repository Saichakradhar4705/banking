-- Core Banking & Transaction Management System Schema
-- Compatible with MySQL 8.0+ (InnoDB for ACID transactions and row-level locking)

CREATE DATABASE IF NOT EXISTS bank_db;
USE bank_db;

-- Stores customer bank accounts and current balances
CREATE TABLE IF NOT EXISTS accounts (
    account_id INT PRIMARY KEY AUTO_INCREMENT,
    holder_name VARCHAR(100) NOT NULL,
    account_type VARCHAR(20) NOT NULL,
    balance DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_accounts_balance CHECK (balance >= 0.00)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Stores immutable audit trail of all account transactions
CREATE TABLE IF NOT EXISTS transactions (
    txn_id INT PRIMARY KEY AUTO_INCREMENT,
    account_id INT NOT NULL,
    txn_type VARCHAR(20) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    remarks VARCHAR(150),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_transactions_account
        FOREIGN KEY (account_id) REFERENCES accounts(account_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT chk_transactions_amount CHECK (amount > 0.00),
    INDEX idx_transactions_account_created (account_id, created_at DESC, txn_id DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
