package com.library.exception;

/** Raised when every copy of a title is already on loan, on hold, or in transit. */
public class NoCopyAvailableException extends LibraryException {

    public NoCopyAvailableException(String isbn, String branchId) {
        super("No copy of ISBN %s is available for loan at branch %s".formatted(isbn, branchId));
    }
}
