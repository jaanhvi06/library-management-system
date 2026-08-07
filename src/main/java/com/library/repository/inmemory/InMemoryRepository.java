package com.library.repository.inmemory;

import com.library.repository.Repository;
import com.library.support.Validate;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Shared in-memory implementation of the generic {@link Repository} contract.
 *
 * <p>Every concrete repository extends this and supplies only {@link #idOf},
 * which keeps the CRUD plumbing in exactly one place. A {@link LinkedHashMap}
 * backs the store so iteration order is insertion order — that determinism keeps
 * listings and reports stable and reproducible.</p>
 *
 * <p>The map is wrapped in a synchronized view, and every bulk read snapshots it
 * under the monitor before streaming, so concurrent writers cannot trigger a
 * {@code ConcurrentModificationException} mid-iteration.</p>
 *
 * @param <T>  the aggregate type
 * @param <ID> the type of that aggregate's identifier
 */
public abstract class InMemoryRepository<T, ID> implements Repository<T, ID> {

    private final Map<ID, T> store = Collections.synchronizedMap(new LinkedHashMap<>());

    /** Extracts the identifier from an entity — the one thing subclasses must supply. */
    protected abstract ID idOf(T entity);

    @Override
    public T save(T entity) {
        Validate.notNull(entity, "entity");
        store.put(idOf(entity), entity);
        return entity;
    }

    @Override
    public Optional<T> findById(ID id) {
        return id == null ? Optional.empty() : Optional.ofNullable(store.get(id));
    }

    @Override
    public List<T> findAll() {
        synchronized (store) {
            return List.copyOf(store.values());
        }
    }

    @Override
    public boolean deleteById(ID id) {
        return id != null && store.remove(id) != null;
    }

    @Override
    public boolean existsById(ID id) {
        return id != null && store.containsKey(id);
    }

    @Override
    public long count() {
        return store.size();
    }

    /**
     * Convenience for subclasses implementing their bespoke finders: takes a
     * consistent snapshot and filters it.
     */
    protected List<T> filter(Predicate<T> criteria) {
        Validate.notNull(criteria, "criteria");
        return findAll().stream().filter(criteria).toList();
    }
}
