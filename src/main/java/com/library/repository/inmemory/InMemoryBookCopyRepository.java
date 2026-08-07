package com.library.repository.inmemory;

import com.library.domain.Book;
import com.library.domain.BookCopy;
import com.library.domain.CopyStatus;
import com.library.repository.BookCopyRepository;

import java.util.List;
import java.util.Objects;

/** In-memory store of physical items. */
public class InMemoryBookCopyRepository extends InMemoryRepository<BookCopy, String>
        implements BookCopyRepository {

    @Override
    protected String idOf(BookCopy copy) {
        return copy.getCopyId();
    }

    @Override
    public List<BookCopy> findByIsbn(String isbn) {
        String normalised = Book.normaliseIsbn(isbn);
        return filter(copy -> copy.getIsbn().equals(normalised));
    }

    @Override
    public List<BookCopy> findByBranch(String branchId) {
        return filter(copy -> Objects.equals(copy.getBranchId(), branchId));
    }

    @Override
    public List<BookCopy> findByIsbnAndBranchAndStatus(String isbn, String branchId, CopyStatus status) {
        String normalised = Book.normaliseIsbn(isbn);
        return filter(copy -> copy.getIsbn().equals(normalised)
                && Objects.equals(copy.getBranchId(), branchId)
                && copy.getStatus() == status);
    }

    @Override
    public List<BookCopy> findByStatus(CopyStatus status) {
        return filter(copy -> copy.getStatus() == status);
    }
}
