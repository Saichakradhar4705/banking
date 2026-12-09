package model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Represents a customer bank account persisted in the {@code accounts} table.
 */
public class Account {

    private int accountId;
    private String holderName;
    private String accountType;
    private BigDecimal balance;
    private LocalDateTime createdAt;

    public Account() {
    }

    public Account(String holderName, String accountType, BigDecimal balance) {
        this.holderName = holderName;
        this.accountType = accountType;
        this.balance = balance;
    }

    public Account(int accountId, String holderName, String accountType,
                   BigDecimal balance, LocalDateTime createdAt) {
        this.accountId = accountId;
        this.holderName = holderName;
        this.accountType = accountType;
        this.balance = balance;
        this.createdAt = createdAt;
    }

    public int getAccountId() {
        return accountId;
    }

    public void setAccountId(int accountId) {
        this.accountId = accountId;
    }

    public String getHolderName() {
        return holderName;
    }

    public void setHolderName(String holderName) {
        this.holderName = holderName;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "Account{"
                + "accountId=" + accountId
                + ", holderName='" + holderName + '\''
                + ", accountType='" + accountType + '\''
                + ", balance=" + balance
                + ", createdAt=" + createdAt
                + '}';
    }
}
