package com.library.support;

import com.library.exception.ValidationException;

import java.util.Collection;

/**
 * Small guard-clause helper used by constructors, builders and services.
 *
 * <p>Centralising validation here keeps the domain classes free of repetitive
 * {@code if (x == null) throw ...} boilerplate and guarantees that every
 * failure surfaces as the same {@link ValidationException} type.</p>
 */
public final class Validate {

    private Validate() {
        // utility class
    }

    /** Ensures the supplied reference is not {@code null}. */
    public static <T> T notNull(T value, String field) {
        if (value == null) {
            throw new ValidationException(field + " must not be null");
        }
        return value;
    }

    /** Ensures the supplied string carries at least one non-whitespace character. */
    public static String notBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(field + " must not be blank");
        }
        return value.strip();
    }

    /** Ensures the supplied collection holds at least one element. */
    public static <T extends Collection<?>> T notEmpty(T value, String field) {
        notNull(value, field);
        if (value.isEmpty()) {
            throw new ValidationException(field + " must not be empty");
        }
        return value;
    }

    /** Ensures {@code value} sits within the inclusive range {@code [min, max]}. */
    public static int inRange(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new ValidationException(
                    "%s must be between %d and %d but was %d".formatted(field, min, max, value));
        }
        return value;
    }

    /** Ensures {@code value} is strictly greater than zero. */
    public static int positive(int value, String field) {
        if (value <= 0) {
            throw new ValidationException(field + " must be positive but was " + value);
        }
        return value;
    }

    /** Ensures an arbitrary invariant holds, otherwise reports {@code message}. */
    public static void state(boolean condition, String message) {
        if (!condition) {
            throw new ValidationException(message);
        }
    }
}
