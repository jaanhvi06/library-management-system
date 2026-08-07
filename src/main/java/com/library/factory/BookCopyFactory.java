package com.library.factory;

import com.library.domain.BookCopy;
import com.library.support.Validate;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory for physical copies.
 *
 * <p>Copies need generated identifiers, so this factory pairs the entity with an
 * {@link IdGenerator}. Because acquisitions almost always arrive several at a
 * time, it also knows how to mint a whole batch.</p>
 */
public class BookCopyFactory {

    private static final String COPY_ID_PREFIX = "COPY";

    private final IdGenerator idGenerator;

    public BookCopyFactory(IdGenerator idGenerator) {
        this.idGenerator = Validate.notNull(idGenerator, "idGenerator");
    }

    /** Creates a single copy of a title, shelved at the given branch. */
    public BookCopy create(String isbn, String branchId) {
        return new BookCopy(idGenerator.next(COPY_ID_PREFIX), isbn, branchId);
    }

    /** Creates {@code quantity} copies of a title for one branch. */
    public List<BookCopy> createBatch(String isbn, String branchId, int quantity) {
        Validate.positive(quantity, "quantity");
        List<BookCopy> copies = new ArrayList<>(quantity);
        for (int i = 0; i < quantity; i++) {
            copies.add(create(isbn, branchId));
        }
        return copies;
    }
}
