package com.library.exception;

/**
 * Raised when a request is well-formed but illegal for the current state, e.g.
 * returning a copy that is not on loan, or transferring a copy that is checked out.
 */
public class InvalidOperationException extends LibraryException {

    public InvalidOperationException(String message) {
        super(message);
    }
}
