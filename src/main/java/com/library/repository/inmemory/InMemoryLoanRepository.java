package com.library.repository.inmemory;

import com.library.domain.Book;
import com.library.domain.Loan;
import com.library.repository.LoanRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** In-memory loan ledger. */
public class InMemoryLoanRepository extends InMemoryRepository<Loan, String>
        implements LoanRepository {

    @Override
    protected String idOf(Loan loan) {
        return loan.getId();
    }

    @Override
    public List<Loan> findByPatron(String patronId) {
        return filter(loan -> Objects.equals(loan.getPatronId(), patronId)).stream()
                .sorted(Comparator.comparing(Loan::getCheckedOutOn))
                .toList();
    }

    @Override
    public List<Loan> findActiveByPatron(String patronId) {
        return filter(loan -> Objects.equals(loan.getPatronId(), patronId) && loan.isActive());
    }

    @Override
    public Optional<Loan> findActiveByCopyId(String copyId) {
        return filter(loan -> Objects.equals(loan.getCopyId(), copyId) && loan.isActive())
                .stream()
                .findFirst();
    }

    @Override
    public List<Loan> findByIsbn(String isbn) {
        String normalised = Book.normaliseIsbn(isbn);
        return filter(loan -> loan.getIsbn().equals(normalised));
    }

    @Override
    public List<Loan> findAllActive() {
        return filter(Loan::isActive);
    }
}
