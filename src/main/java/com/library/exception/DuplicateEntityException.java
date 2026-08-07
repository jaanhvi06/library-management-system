package com.library.exception;

/** Raised when registering an entity whose natural key is already taken. */
public class DuplicateEntityException extends LibraryException {

    public DuplicateEntityException(String message) {
        super(message);
    }
}
