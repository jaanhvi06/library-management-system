package com.library.repository.inmemory;

import com.library.domain.Book;
import com.library.repository.BookRepository;

import java.util.List;
import java.util.function.Predicate;

/** In-memory catalogue. */
public class InMemoryBookRepository extends InMemoryRepository<Book, String>
        implements BookRepository {

    @Override
    protected String idOf(Book book) {
        return book.getIsbn();
    }

    @Override
    public List<Book> findMatching(Predicate<Book> criteria) {
        return filter(criteria);
    }
}
