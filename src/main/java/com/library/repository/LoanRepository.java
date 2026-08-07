package com.library.repository;

import com.library.domain.Loan;

import java.util.List;
import java.util.Optional;

/**
 * Loan storage — and, by extension, the borrowing history.
 *
 * <p>Returned loans are retained rather than deleted; {@link #findByPatron} over
 * the full set is what the history view and the recommendation engine read.</p>
 */
public interface LoanRepository extends Repository<Loan, String> {

    /** @return every loan a patron has ever taken, oldest first. */
    List<Loan> findByPatron(String patronId);

    /** @return the patron's currently outstanding loans. */
    List<Loan> findActiveByPatron(String patronId);

    /** @return the open loan holding a given copy, if that copy is out. */
    Optional<Loan> findActiveByCopyId(String copyId);

    /** @return every loan of a title, used to measure popularity. */
    List<Loan> findByIsbn(String isbn);

    /** @return all outstanding loans across the whole system. */
    List<Loan> findAllActive();
}
