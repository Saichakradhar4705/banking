package model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Represents an immutable ledger entry persisted in the {@code transactions} table.
 */
public class Transaction {

    private int txnId;
    private int accountId;
    private String txnType;
    private BigDecimal amount;
    private String remarks;
    private LocalDateTime createdAt;

    public Transaction() {
    }

    public Transaction(int accountId, String txnType, BigDecimal amount, String remarks) {
        this.accountId = accountId;
        this.txnType = txnType;
        this.amount = amount;
        this.remarks = remarks;
    }

    public Transaction(int txnId, int accountId, String txnType, BigDecimal amount,
                       String remarks, LocalDateTime createdAt) {
        this.txnId = txnId;
        this.accountId = accountId;
        this.txnType = txnType;
        this.amount = amount;
        this.remarks = remarks;
        this.createdAt = createdAt;
    }

    public int getTxnId() {
        return txnId;
    }

    public void setTxnId(int txnId) {
        this.txnId = txnId;
    }

    public int getAccountId() {
        return accountId;
    }

    public void setAccountId(int accountId) {
        this.accountId = accountId;
    }

    public String getTxnType() {
        return txnType;
    }

    public void setTxnType(String txnType) {
        this.txnType = txnType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "Transaction{"
                + "txnId=" + txnId
                + ", accountId=" + accountId
                + ", txnType='" + txnType + '\''
                + ", amount=" + amount
                + ", remarks='" + remarks + '\''
                + ", createdAt=" + createdAt
                + '}';
    }
}
