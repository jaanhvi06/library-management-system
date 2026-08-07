package com.library.repository;

import com.library.domain.BookCopy;
import com.library.domain.CopyStatus;

import java.util.List;

/** Storage for the physical items, keyed by copy id. */
public interface BookCopyRepository extends Repository<BookCopy, String> {

    /** @return every copy of a title, across all branches. */
    List<BookCopy> findByIsbn(String isbn);

    /** @return every copy currently attached to a branch, regardless of status. */
    List<BookCopy> findByBranch(String branchId);

    /** @return copies of a title at a branch that are in the given state. */
    List<BookCopy> findByIsbnAndBranchAndStatus(String isbn, String branchId, CopyStatus status);

    /** @return every copy in the given state, across all titles and branches. */
    List<BookCopy> findByStatus(CopyStatus status);
}
