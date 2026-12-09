import exception.InsufficientBalanceException;
import model.Account;
import model.Transaction;
import service.BankService;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Interactive console entry point for the Core Banking & Transaction Management System.
 */
public class Main {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final BankService bankService;
    private final Scanner scanner;

    public Main(BankService bankService, Scanner scanner) {
        this.bankService = bankService;
        this.scanner = scanner;
    }

    public static void main(String[] args) {
        BankService service = new BankService();
        try (Scanner scanner = new Scanner(System.in)) {
            Main app = new Main(service, scanner);
            app.run();
        }
    }

    private void run() {
        printBanner();
        boolean running = true;

        while (running) {
            printMenu();
            try {
                int choice = readInt("Select an option (1-6): ");
                switch (choice) {
                    case 1:
                        handleCreateAccount();
                        break;
                    case 2:
                        handleDeposit();
                        break;
                    case 3:
                        handleWithdraw();
                        break;
                    case 4:
                        handleTransfer();
                        break;
                    case 5:
                        handleViewAccountAndStatement();
                        break;
                    case 6:
                        System.out.println("\nThank you for using Core Banking System. Goodbye!");
                        running = false;
                        break;
                    default:
                        System.out.println("[Invalid Option] Please enter a number between 1 and 6.");
                }
            } catch (NoSuchElementException e) {
                System.out.println("\nInput stream closed. Exiting.");
                running = false;
            }
        }
    }

    private void handleCreateAccount() {
        System.out.println("\n--- Create New Account ---");
        try {
            String holderName = readNonBlankString("Account Holder Name: ");
            String accountType = readAccountType();
            double initialDeposit = readDouble("Initial Deposit Amount (>= 0): ");

            int accountId = bankService.createAccount(holderName, accountType, initialDeposit);
            System.out.printf("%n[Success] Account created successfully! Assigned Account ID: %d%n", accountId);
            Account account = bankService.getAccountDetails(accountId);
            if (account != null) {
                printAccountSummary(account);
            }
        } catch (IllegalArgumentException e) {
            System.out.println("[Validation Error] " + e.getMessage());
        } catch (SQLException e) {
            printDatabaseError(e);
        }
    }

    private void handleDeposit() {
        System.out.println("\n--- Deposit Funds ---");
        try {
            int accountId = readInt("Account ID: ");
            double amount = readDouble("Deposit Amount: ");

            bankService.deposit(accountId, amount);
            Account updated = bankService.getAccountDetails(accountId);
            System.out.printf("[Success] Deposited %.2f into account #%d.%n", amount, accountId);
            if (updated != null) {
                System.out.printf("Updated Balance: %.2f%n", updated.getBalance());
            }
        } catch (IllegalArgumentException e) {
            System.out.println("[Error] " + e.getMessage());
        } catch (SQLException e) {
            printDatabaseError(e);
        }
    }

    private void handleWithdraw() {
        System.out.println("\n--- Withdraw Funds ---");
        try {
            int accountId = readInt("Account ID: ");
            double amount = readDouble("Withdrawal Amount: ");

            bankService.withdraw(accountId, amount);
            Account updated = bankService.getAccountDetails(accountId);
            System.out.printf("[Success] Withdrew %.2f from account #%d.%n", amount, accountId);
            if (updated != null) {
                System.out.printf("Remaining Balance: %.2f%n", updated.getBalance());
            }
        } catch (InsufficientBalanceException e) {
            System.out.println("[Transaction Declined] " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println("[Error] " + e.getMessage());
        } catch (SQLException e) {
            printDatabaseError(e);
        }
    }

    private void handleTransfer() {
        System.out.println("\n--- Transfer Funds ---");
        try {
            int fromAccountId = readInt("Source Account ID: ");
            int toAccountId = readInt("Destination Account ID: ");
            double amount = readDouble("Transfer Amount: ");

            bankService.transfer(fromAccountId, toAccountId, amount);
            Account sender = bankService.getAccountDetails(fromAccountId);
            System.out.printf("[Success] Transferred %.2f from account #%d to account #%d.%n",
                    amount, fromAccountId, toAccountId);
            if (sender != null) {
                System.out.printf("Sender Remaining Balance: %.2f%n", sender.getBalance());
            }
        } catch (InsufficientBalanceException e) {
            System.out.println("[Transfer Declined] " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println("[Error] " + e.getMessage());
        } catch (SQLException e) {
            printDatabaseError(e);
        }
    }

    private void handleViewAccountAndStatement() {
        System.out.println("\n--- Account Details & Mini Statement ---");
        try {
            int accountId = readInt("Account ID: ");
            Account account = bankService.getAccountDetails(accountId);
            if (account == null) {
                System.out.println("[Not Found] No account exists with ID: " + accountId);
                return;
            }

            printAccountSummary(account);
            List<Transaction> history = bankService.getTransactionHistory(accountId);
            printMiniStatement(history);
        } catch (IllegalArgumentException e) {
            System.out.println("[Error] " + e.getMessage());
        } catch (SQLException e) {
            printDatabaseError(e);
        }
    }

    private String readAccountType() {
        while (true) {
            System.out.print("Account Type (1. SAVINGS, 2. CURRENT): ");
            String input = scanner.nextLine().trim();
            if ("1".equals(input) || "SAVINGS".equalsIgnoreCase(input)) {
                return "SAVINGS";
            }
            if ("2".equals(input) || "CURRENT".equalsIgnoreCase(input)) {
                return "CURRENT";
            }
            if (!input.isEmpty() && input.length() <= 20) {
                return input.toUpperCase();
            }
            System.out.println("[Invalid Input] Enter 1 for SAVINGS, 2 for CURRENT, or a type name (max 20 chars).");
        }
    }

    private String readNonBlankString(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            if (!input.isEmpty()) {
                return input;
            }
            System.out.println("[Invalid Input] Value cannot be blank.");
        }
    }

    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("[Invalid Input] Please enter a valid whole number.");
            }
        }
    }

    private double readDouble(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                double value = Double.parseDouble(input);
                if (Double.isNaN(value) || Double.isInfinite(value)) {
                    System.out.println("[Invalid Input] Please enter a valid finite amount.");
                    continue;
                }
                return value;
            } catch (NumberFormatException e) {
                System.out.println("[Invalid Input] Please enter a valid numeric amount (e.g., 500.00).");
            }
        }
    }

    private void printBanner() {
        System.out.println("====================================================");
        System.out.println("   CORE BANKING & TRANSACTION MANAGEMENT SYSTEM");
        System.out.println("====================================================");
    }

    private void printMenu() {
        System.out.println("\nMain Menu:");
        System.out.println("  1. Create Account");
        System.out.println("  2. Deposit Funds");
        System.out.println("  3. Withdraw Funds");
        System.out.println("  4. Transfer Funds");
        System.out.println("  5. View Account & Mini Statement");
        System.out.println("  6. Exit");
    }

    private void printAccountSummary(Account account) {
        String created = (account.getCreatedAt() != null)
                ? account.getCreatedAt().format(DATE_FORMATTER)
                : "N/A";
        System.out.println("\n+--------------------------------------------------+");
        System.out.printf("| Account ID   : %-33d |%n", account.getAccountId());
        System.out.printf("| Holder Name  : %-33s |%n", truncate(account.getHolderName(), 33));
        System.out.printf("| Account Type : %-33s |%n", account.getAccountType());
        System.out.printf("| Balance      : %-33.2f |%n", account.getBalance());
        System.out.printf("| Created At   : %-33s |%n", created);
        System.out.println("+--------------------------------------------------+");
    }

    private void printMiniStatement(List<Transaction> transactions) {
        System.out.println("\nRecent Transactions (Last 10):");
        if (transactions.isEmpty()) {
            System.out.println("  No transactions found for this account.");
            return;
        }

        System.out.println("+--------+---------------------+--------------+--------------+-------------------------------+");
        System.out.printf("| %-6s | %-19s | %-12s | %12s | %-29s |%n",
                "Txn ID", "Timestamp", "Type", "Amount", "Remarks");
        System.out.println("+--------+---------------------+--------------+--------------+-------------------------------+");
        for (Transaction txn : transactions) {
            String ts = (txn.getCreatedAt() != null) ? txn.getCreatedAt().format(DATE_FORMATTER) : "N/A";
            String remarks = (txn.getRemarks() != null) ? truncate(txn.getRemarks(), 29) : "";
            System.out.printf("| %-6d | %-19s | %-12s | %12.2f | %-29s |%n",
                    txn.getTxnId(), ts, txn.getTxnType(), txn.getAmount(), remarks);
        }
        System.out.println("+--------+---------------------+--------------+--------------+-------------------------------+");
    }

    private void printDatabaseError(SQLException e) {
        System.out.printf("[Database Error] %s (SQLState: %s, ErrorCode: %d)%n",
                e.getMessage(), e.getSQLState(), e.getErrorCode());
    }

    private static String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength - 3) + "...";
    }
}
