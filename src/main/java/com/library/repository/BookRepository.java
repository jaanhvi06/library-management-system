package com.library.repository;

import com.library.domain.Book;

import java.util.List;
import java.util.function.Predicate;

/**
 * Catalogue storage, keyed by normalised ISBN.
 *
 * <p>The interface stays deliberately narrow (Interface Segregation): it adds a
 * single predicate-based query on top of the generic contract, rather than one
 * bespoke {@code findByTitle} / {@code findByAuthor} / {@code findByGenre}
 * method per field. The search <em>criteria</em> belong to the search strategies,
 * not to the storage layer.</p>
 */
public interface BookRepository extends Repository<Book, String> {

    /** @return every catalogue record satisfying {@code criteria}, in insertion order. */
    List<Book> findMatching(Predicate<Book> criteria);
}
