# Core Banking & Transaction Management System

A console-based Core Banking and Transaction Management System built in **Core Java (JDBC)** and **MySQL**, designed with Object-Oriented Programming principles and ACID-compliant database transactions.

---

## Project Overview

This application simulates core retail banking workflows—account creation, deposits, withdrawals, atomic fund transfers, and mini-statement reporting—backed by a relational MySQL ledger. It demonstrates clean separation of concerns across `model`, `service`, `util`, `exception`, and CLI presentation layers without relying on external frameworks.

---

## Key Features & Engineering Highlights

- **ACID Transaction Management**: Deposits, withdrawals, and fund transfers run inside explicit JDBC transactions (`setAutoCommit(false)`, `commit()`, `rollback()`).
- **Concurrency & Deadlock Safety**:
  - Uses pessimistic row-level locking (`SELECT ... FOR UPDATE`) before debiting funds.
  - Acquires locks in deterministic ascending `account_id` order during transfers to prevent deadlocks across concurrent sessions.
- **SQL Injection Prevention**: Every database operation uses parameterized JDBC `PreparedStatement` queries.
- **Monetary Precision**: Maps SQL `DECIMAL(12,2)` columns to `java.math.BigDecimal` with validated scaling to avoid floating-point rounding drift.
- **Environment-Based Configuration**: Reads `DB_USER`, `DB_PASSWORD` (and optional `DB_URL`) from environment variables with local fallbacks (`root` / `password`).
- **Custom Exception Handling**: Enforces balance invariants with a checked `InsufficientBalanceException` and handles invalid inputs and `SQLException` gracefully in the CLI.

---

## Project Structure

```text
banking/
├── sql/
│   └── schema.sql
├── src/
│   ├── exception/
│   │   └── InsufficientBalanceException.java
│   ├── model/
│   │   ├── Account.java
│   │   └── Transaction.java
│   ├── service/
│   │   └── BankService.java
│   ├── util/
│   │   └── DBConnection.java
│   └── Main.java
├── .gitignore
└── README.md
```

---

## Prerequisites

- **Java Development Kit (JDK)**: JDK 8 or higher (`javac` and `java`)
- **MySQL Server**: MySQL 8.0+ (InnoDB storage engine)
- **MySQL Connector/J**: Official JDBC driver JAR (e.g., `mysql-connector-j-8.4.0.jar`)

---

## Database Setup

1. Ensure your MySQL server is running.
2. Execute the schema script to create `bank_db`, `accounts`, and `transactions`:

```bash
mysql -u root -p < sql/schema.sql
```

3. Configure database credentials via environment variables (recommended over using defaults):

**Windows (PowerShell):**
```powershell
$env:DB_USER="root"
$env:DB_PASSWORD="your_mysql_password"
```

**Windows (Command Prompt):**
```cmd
set DB_USER=root
set DB_PASSWORD=your_mysql_password
```

**Linux / macOS:**
```bash
export DB_USER="root"
export DB_PASSWORD="your_mysql_password"
```

*(If `DB_USER` and `DB_PASSWORD` are unset, `DBConnection` defaults to `root` and `password` targeting `jdbc:mysql://localhost:3306/bank_db`.)*

---

## Compile and Run

1. Download **MySQL Connector/J** (e.g., `mysql-connector-j-8.4.0.jar`) and place it in a `lib/` folder inside the project root (`lib/mysql-connector-j-*.jar`). *(JAR files are gitignored via `.gitignore`.)*

2. Create an output directory and compile all Java source files:

**Windows (PowerShell / CMD):**
```powershell
mkdir bin
javac -d bin src\exception\*.java src\model\*.java src\util\*.java src\service\*.java src\Main.java
```

**Linux / macOS:**
```bash
mkdir -p bin
javac -d bin src/exception/*.java src/model/*.java src/util/*.java src/service/*.java src/Main.java
```

3. Run the application with the MySQL Connector/J JAR on the classpath:

**Windows (PowerShell / CMD):**
```powershell
java -cp "bin;lib\*" Main
```
*(Or specify the exact JAR filename, e.g., `java -cp "bin;lib\mysql-connector-j-8.4.0.jar" Main`.)*

**Linux / macOS:**
```bash
java -cp "bin:lib/*" Main
```

---

## Sample Console Output

```text
====================================================
   CORE BANKING & TRANSACTION MANAGEMENT SYSTEM
====================================================

Main Menu:
  1. Create Account
  2. Deposit Funds
  3. Withdraw Funds
  4. Transfer Funds
  5. View Account & Mini Statement
  6. Exit
Select an option (1-6): 1

--- Create New Account ---
Account Holder Name: Alice Johnson
Account Type (1. SAVINGS, 2. CURRENT): 1
Initial Deposit Amount (>= 0): 5000

[Success] Account created successfully! Assigned Account ID: 1

+--------------------------------------------------+
| Account ID   : 1                                 |
| Holder Name  : Alice Johnson                     |
| Account Type : SAVINGS                           |
| Balance      : 5000.00                           |
| Created At   : 2026-12-09 14:40:12               |
+--------------------------------------------------+

Main Menu:
  1. Create Account
  2. Deposit Funds
  3. Withdraw Funds
  4. Transfer Funds
  5. View Account & Mini Statement
  6. Exit
Select an option (1-6): 4

--- Transfer Funds ---
Source Account ID: 1
Destination Account ID: 2
Transfer Amount: 1250.50
[Success] Transferred 1250.50 from account #1 to account #2.
Sender Remaining Balance: 3749.50

Main Menu:
  1. Create Account
  2. Deposit Funds
  3. Withdraw Funds
  4. Transfer Funds
  5. View Account & Mini Statement
  6. Exit
Select an option (1-6): 5

--- Account Details & Mini Statement ---
Account ID: 1

+--------------------------------------------------+
| Account ID   : 1                                 |
| Holder Name  : Alice Johnson                     |
| Account Type : SAVINGS                           |
| Balance      : 3749.50                           |
| Created At   : 2026-12-09 14:40:12               |
+--------------------------------------------------+

Recent Transactions (Last 10):
+--------+---------------------+--------------+--------------+-------------------------------+
| Txn ID | Timestamp           | Type         |       Amount | Remarks                       |
+--------+---------------------+--------------+--------------+-------------------------------+
| 3      | 2026-12-09 14:41:05 | TRANSFER_OUT |      1250.50 | Transfer to account #2        |
| 1      | 2026-12-09 14:40:12 | DEPOSIT      |      5000.00 | Initial deposit               |
+--------+---------------------+--------------+--------------+-------------------------------+
```
