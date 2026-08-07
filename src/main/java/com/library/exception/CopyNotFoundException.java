package com.library.exception;

/** Raised when no physical copy exists for a given copy id. */
public class CopyNotFoundException extends EntityNotFoundException {

    public CopyNotFoundException(String copyId) {
        super("No physical copy exists with id " + copyId);
    }
}
