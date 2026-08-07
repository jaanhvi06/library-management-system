package com.library.exception;

/** Raised when no patron is registered under a given id. */
public class PatronNotFoundException extends EntityNotFoundException {

    public PatronNotFoundException(String patronId) {
        super("No patron registered with id " + patronId);
    }
}
