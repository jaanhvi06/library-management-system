package com.library.exception;

/** Base class for "you asked for something that is not in the system" failures. */
public class EntityNotFoundException extends LibraryException {

    public EntityNotFoundException(String message) {
        super(message);
    }
}
