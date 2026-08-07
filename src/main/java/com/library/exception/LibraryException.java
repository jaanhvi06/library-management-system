package com.library.exception;

/**
 * Root of the library's exception hierarchy.
 *
 * <p>Every failure raised by the domain or the service layer extends this type,
 * so a caller that only cares about "something in the library went wrong" can
 * catch a single class, while callers that need to react to a specific failure
 * can catch the narrower subtypes.</p>
 */
public class LibraryException extends RuntimeException {

    public LibraryException(String message) {
        super(message);
    }

    public LibraryException(String message, Throwable cause) {
        super(message, cause);
    }
}
