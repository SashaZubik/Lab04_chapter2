package exception;

// Проверяемое исключение (наследуется от Exception)
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message) {
        super(message);
    }
}