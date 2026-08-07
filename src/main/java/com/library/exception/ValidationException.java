package com.library.exception;

/** Raised when input fails a domain invariant (blank title, impossible year, ...). */
public class ValidationException extends LibraryException {

    public ValidationException(String message) {
        super(message);
    }

    /** Wraps a lower-level failure, such as a number that would not parse. */
    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
