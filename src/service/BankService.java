package service;

import exception.InsufficientBalanceException;
import model.Account;
import model.Transaction;
import util.DBConnection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Core banking service encapsulating account lifecycle, ACID-compliant transactions,
 * row-level pessimistic locking ({@code FOR UPDATE}), and mini-statement retrieval.
 */
public class BankService {

    private static final BigDecimal MAX_DECIMAL_AMOUNT = new BigDecimal("9999999999.99");
    private static final int MAX_HOLDER_NAME_LENGTH = 100;
    private static final int MAX_ACCOUNT_TYPE_LENGTH = 20;
    private static final int MINI_STATEMENT_LIMIT = 10;

    private static final String SQL_INSERT_ACCOUNT =
            "INSERT INTO accounts (holder_name, account_type, balance) VALUES (?, ?, ?)";
    private static final String SQL_SELECT_ACCOUNT_FOR_UPDATE =
            "SELECT balance FROM accounts WHERE account_id = ? FOR UPDATE";
    private static final String SQL_CREDIT_BALANCE =
            "UPDATE accounts SET balance = balance + ? WHERE account_id = ?";
    private static final String SQL_DEBIT_BALANCE =
            "UPDATE accounts SET balance = balance - ? WHERE account_id = ?";
    private static final String SQL_INSERT_TRANSACTION =
            "INSERT INTO transactions (account_id, txn_type, amount, remarks) VALUES (?, ?, ?, ?)";
    private static final String SQL_SELECT_ACCOUNT_DETAILS =
            "SELECT account_id, holder_name, account_type, balance, created_at "
                    + "FROM accounts WHERE account_id = ?";
    private static final String SQL_SELECT_MINI_STATEMENT =
            "SELECT txn_id, account_id, txn_type, amount, remarks, created_at "
                    + "FROM transactions WHERE account_id = ? "
                    + "ORDER BY created_at DESC, txn_id DESC LIMIT ?";

    /**
     * Opens a JDBC connection via {@link DBConnection}.
     * Marked protected so subclasses/tests can supply custom connections if needed.
     *
     * @return an open JDBC connection
     * @throws SQLException if connecting to the database fails
     */
    protected Connection getConnection() throws SQLException {
        return DBConnection.getConnection();
    }

    /**
     * Creates a new bank account and logs an initial {@code DEPOSIT} transaction
     * if {@code initialDeposit > 0}.
     *
     * @param name           account holder full name
     * @param type           account type (e.g., SAVINGS, CURRENT)
     * @param initialDeposit opening deposit amount ({@code >= 0})
     * @return auto-generated {@code account_id}
     * @throws SQLException             if a database error occurs
     * @throws IllegalArgumentException if any input fails validation
     */
    public int createAccount(String name, String type, double initialDeposit) throws SQLException {
        String cleanName = validateText(name, "Account holder name", MAX_HOLDER_NAME_LENGTH);
        String cleanType = validateText(type, "Account type", MAX_ACCOUNT_TYPE_LENGTH).toUpperCase();
        // Convert double via BigDecimal.valueOf to preserve exact decimal representation for DECIMAL(12,2)
        BigDecimal openingBalance = toMonetaryAmount(initialDeposit, true, "Initial deposit");

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                int generatedAccountId;
                try (PreparedStatement ps = conn.prepareStatement(
                        SQL_INSERT_ACCOUNT, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, cleanName);
                    ps.setString(2, cleanType);
                    ps.setBigDecimal(3, openingBalance);
                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Creating account failed: no generated ID returned.");
                        }
                        generatedAccountId = keys.getInt(1);
                    }
                }

                if (openingBalance.compareTo(BigDecimal.ZERO) > 0) {
                    insertTransaction(conn, generatedAccountId, "DEPOSIT", openingBalance, "Initial deposit");
                }

                conn.commit();
                return generatedAccountId;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    /**
     * Credits {@code amount} to the specified account inside an explicit ACID transaction.
     *
     * @param accountId target account ID
     * @param amount    positive deposit amount
     * @throws SQLException             if a database error occurs
     * @throws IllegalArgumentException if inputs are invalid or the account does not exist
     */
    public void deposit(int accountId, double amount) throws SQLException {
        validateAccountId(accountId, "Account ID");
        BigDecimal depositAmount = toMonetaryAmount(amount, false, "Deposit amount");

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                lockAndFetchBalance(conn, accountId);
                creditBalance(conn, accountId, depositAmount);
                insertTransaction(conn, accountId, "DEPOSIT", depositAmount, "Cash deposit");
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    /**
     * Debits {@code amount} from the specified account using pessimistic row locking
     * ({@code SELECT ... FOR UPDATE}) inside an explicit transaction.
     *
     * @param accountId target account ID
     * @param amount    positive withdrawal amount
     * @throws InsufficientBalanceException if available funds are less than {@code amount}
     * @throws SQLException                 if a database error occurs
     * @throws IllegalArgumentException     if inputs are invalid or the account does not exist
     */
    public void withdraw(int accountId, double amount)
            throws InsufficientBalanceException, SQLException {
        validateAccountId(accountId, "Account ID");
        BigDecimal withdrawAmount = toMonetaryAmount(amount, false, "Withdrawal amount");

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                BigDecimal currentBalance = lockAndFetchBalance(conn, accountId);
                if (currentBalance.compareTo(withdrawAmount) < 0) {
                    throw new InsufficientBalanceException(
                            String.format("Insufficient balance in account #%d. Available: %.2f, Requested: %.2f",
                                    accountId, currentBalance, withdrawAmount));
                }

                debitBalance(conn, accountId, withdrawAmount);
                insertTransaction(conn, accountId, "WITHDRAWAL", withdrawAmount, "Cash withdrawal");
                conn.commit();
            } catch (InsufficientBalanceException | SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    /**
     * Atomically transfers {@code amount} from {@code fromAccountId} to {@code toAccountId}.
     * Locks both account rows in ascending {@code account_id} order to prevent deadlocks,
     * verifies sufficient sender balance, updates both balances, and records matching
     * {@code TRANSFER_OUT} and {@code TRANSFER_IN} ledger entries.
     *
     * @param fromAccountId source account ID
     * @param toAccountId   destination account ID
     * @param amount        positive transfer amount
     * @throws InsufficientBalanceException if the sender lacks sufficient funds
     * @throws SQLException                 if a database error occurs
     * @throws IllegalArgumentException     if IDs match, are invalid, or an account does not exist
     */
    public void transfer(int fromAccountId, int toAccountId, double amount)
            throws InsufficientBalanceException, SQLException {
        validateAccountId(fromAccountId, "Source account ID");
        validateAccountId(toAccountId, "Destination account ID");
        if (fromAccountId == toAccountId) {
            throw new IllegalArgumentException("Source and destination accounts must be different.");
        }
        BigDecimal transferAmount = toMonetaryAmount(amount, false, "Transfer amount");

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Lock rows in deterministic ascending ID order to avoid deadlocks under concurrent transfers
                int firstLockId = Math.min(fromAccountId, toAccountId);
                int secondLockId = Math.max(fromAccountId, toAccountId);

                BigDecimal firstBalance = lockAndFetchBalance(conn, firstLockId);
                BigDecimal secondBalance = lockAndFetchBalance(conn, secondLockId);
                BigDecimal senderBalance = (fromAccountId == firstLockId) ? firstBalance : secondBalance;

                if (senderBalance.compareTo(transferAmount) < 0) {
                    throw new InsufficientBalanceException(
                            String.format("Insufficient balance in account #%d. Available: %.2f, Transfer amount: %.2f",
                                    fromAccountId, senderBalance, transferAmount));
                }

                debitBalance(conn, fromAccountId, transferAmount);
                creditBalance(conn, toAccountId, transferAmount);

                insertTransaction(conn, fromAccountId, "TRANSFER_OUT", transferAmount,
                        "Transfer to account #" + toAccountId);
                insertTransaction(conn, toAccountId, "TRANSFER_IN", transferAmount,
                        "Transfer from account #" + fromAccountId);

                conn.commit();
            } catch (InsufficientBalanceException | SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    /**
     * Fetches account metadata and current balance for the given {@code accountId}.
     *
     * @param accountId account ID to look up
     * @return {@link Account} instance, or {@code null} if no matching account exists
     * @throws SQLException             if a database error occurs
     * @throws IllegalArgumentException if {@code accountId <= 0}
     */
    public Account getAccountDetails(int accountId) throws SQLException {
        validateAccountId(accountId, "Account ID");

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ACCOUNT_DETAILS)) {
            ps.setInt(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Account(
                        rs.getInt("account_id"),
                        rs.getString("holder_name"),
                        rs.getString("account_type"),
                        rs.getBigDecimal("balance"),
                        toLocalDateTime(rs.getTimestamp("created_at"))
                );
            }
        }
    }

    /**
     * Returns up to the 10 most recent transactions for an account, ordered newest first.
     *
     * @param accountId account ID whose statement is requested
     * @return list of up to 10 {@link Transaction} records ordered by {@code created_at DESC}
     * @throws SQLException             if a database error occurs
     * @throws IllegalArgumentException if {@code accountId <= 0}
     */
    public List<Transaction> getTransactionHistory(int accountId) throws SQLException {
        validateAccountId(accountId, "Account ID");
        List<Transaction> transactions = new ArrayList<>();

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_MINI_STATEMENT)) {
            ps.setInt(1, accountId);
            ps.setInt(2, MINI_STATEMENT_LIMIT);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    transactions.add(new Transaction(
                            rs.getInt("txn_id"),
                            rs.getInt("account_id"),
                            rs.getString("txn_type"),
                            rs.getBigDecimal("amount"),
                            rs.getString("remarks"),
                            toLocalDateTime(rs.getTimestamp("created_at"))
                    ));
                }
            }
        }
        return transactions;
    }

    private BigDecimal lockAndFetchBalance(Connection conn, int accountId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ACCOUNT_FOR_UPDATE)) {
            ps.setInt(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Account not found with ID: " + accountId, "02000");
                }
                return rs.getBigDecimal("balance");
            }
        }
    }

    private void creditBalance(Connection conn, int accountId, BigDecimal amount) throws SQLException {
        applyBalanceUpdate(conn, SQL_CREDIT_BALANCE, accountId, amount);
    }

    private void debitBalance(Connection conn, int accountId, BigDecimal amount) throws SQLException {
        applyBalanceUpdate(conn, SQL_DEBIT_BALANCE, accountId, amount);
    }

    private void applyBalanceUpdate(Connection conn, String sql, int accountId, BigDecimal amount)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setInt(2, accountId);
            int rowsAffected = ps.executeUpdate();
            if (rowsAffected != 1) {
                throw new SQLException("Unexpected update count for account #" + accountId + ": " + rowsAffected);
            }
        }
    }

    private void insertTransaction(Connection conn, int accountId, String txnType,
                                   BigDecimal amount, String remarks) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT_TRANSACTION)) {
            ps.setInt(1, accountId);
            ps.setString(2, txnType);
            ps.setBigDecimal(3, amount);
            ps.setString(4, remarks);
            ps.executeUpdate();
        }
    }

    private static void validateAccountId(int accountId, String fieldName) {
        if (accountId <= 0) {
            throw new IllegalArgumentException(fieldName + " must be a positive integer.");
        }
    }

    private static String validateText(String value, String fieldName, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " cannot be empty.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + " cannot exceed " + maxLength + " characters.");
        }
        return trimmed;
    }

    private static BigDecimal toMonetaryAmount(double amount, boolean allowZero, String fieldName) {
        if (Double.isNaN(amount) || Double.isInfinite(amount)) {
            throw new IllegalArgumentException(fieldName + " must be a valid finite number.");
        }
        if (allowZero ? amount < 0 : amount <= 0) {
            throw new IllegalArgumentException(
                    fieldName + (allowZero ? " cannot be negative." : " must be greater than 0."));
        }
        BigDecimal scaled = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
        if (!allowZero && scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(fieldName + " must be at least 0.01.");
        }
        if (scaled.compareTo(MAX_DECIMAL_AMOUNT) > 0) {
            throw new IllegalArgumentException(fieldName + " exceeds maximum supported limit.");
        }
        return scaled;
    }

    private static LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return (timestamp != null) ? timestamp.toLocalDateTime() : null;
    }

    private static void rollbackQuietly(Connection conn, Throwable original) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            original.addSuppressed(rollbackEx);
        }
    }

    private static void restoreAutoCommit(Connection conn) {
        try {
            if (!conn.getAutoCommit()) {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ignored) {
            // Connection is about to be closed by try-with-resources
        }
    }
}
