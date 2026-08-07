package com.library.factory;

/**
 * Supplies the surrogate identifiers for copies, loans, patrons and reservations.
 *
 * <p>Abstracting id creation keeps it out of the entities and the services, and
 * makes tests deterministic: a test can inject a generator that hands out
 * predictable ids instead of random ones.</p>
 */
public interface IdGenerator {

    /** @return the next unused id carrying the given prefix, e.g. {@code "LOAN-0007"}. */
    String next(String prefix);
}
