package com.library.exception;

/** Raised when a patron tries to borrow beyond the allowance granted by the loan policy. */
public class LoanLimitExceededException extends LibraryException {

    public LoanLimitExceededException(String patronId, int limit) {
        super("Patron %s already holds the maximum of %d concurrent loans".formatted(patronId, limit));
    }
}
