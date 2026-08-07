package com.library.repository;

import java.util.List;
import java.util.Optional;

/**
 * Generic persistence contract shared by every aggregate in the system.
 *
 * <p>This interface is the seam that keeps the service layer independent of
 * storage (Dependency Inversion). Services are written against {@code Repository}
 * subtypes and never learn whether the data lives in a {@code HashMap}, a
 * relational database, or over the network — swapping the implementation is a
 * wiring change in the composition root and nothing more.</p>
 *
 * @param <T>  the aggregate type
 * @param <ID> the type of that aggregate's identifier
 */
public interface Repository<T, ID> {

    /** Inserts or replaces the entity, keyed on its identifier. */
    T save(T entity);

    Optional<T> findById(ID id);

    /** @return every stored entity, in insertion order. */
    List<T> findAll();

    /** @return {@code true} if an entity was actually removed. */
    boolean deleteById(ID id);

    boolean existsById(ID id);

    long count();
}
