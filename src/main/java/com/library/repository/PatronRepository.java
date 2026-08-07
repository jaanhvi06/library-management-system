package com.library.repository;

import com.library.domain.Patron;

import java.util.Optional;

/** Membership storage, keyed by patron id. */
public interface PatronRepository extends Repository<Patron, String> {

    /** Supports the "one membership per email address" rule. */
    Optional<Patron> findByEmail(String email);
}
