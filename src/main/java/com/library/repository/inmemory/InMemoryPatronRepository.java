package com.library.repository.inmemory;

import com.library.domain.Patron;
import com.library.repository.PatronRepository;

import java.util.Optional;

/** In-memory membership register. */
public class InMemoryPatronRepository extends InMemoryRepository<Patron, String>
        implements PatronRepository {

    @Override
    protected String idOf(Patron patron) {
        return patron.getId();
    }

    @Override
    public Optional<Patron> findByEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return findAll().stream()
                .filter(patron -> patron.getEmail().equalsIgnoreCase(email.strip()))
                .findFirst();
    }
}
