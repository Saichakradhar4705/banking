package exception;

/**
 * Custom checked exception thrown when an account has insufficient funds
 * to fulfill a withdrawal or fund transfer request.
 */
public class InsufficientBalanceException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new InsufficientBalanceException with the specified detail message.
     *
     * @param message detail message explaining the balance shortfall
     */
    public InsufficientBalanceException(String message) {
        super(message);
    }
}
