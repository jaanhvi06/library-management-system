package com.library.exception;

/** Raised when no catalogue record exists for a given ISBN. */
public class BookNotFoundException extends EntityNotFoundException {

    public BookNotFoundException(String isbn) {
        super("No book found in the catalogue with ISBN " + isbn);
    }
}
