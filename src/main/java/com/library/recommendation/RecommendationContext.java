package com.library.recommendation;

import com.library.domain.Book;
import com.library.domain.Loan;
import com.library.repository.BookRepository;
import com.library.repository.LoanRepository;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A pre-computed snapshot of everything the recommendation strategies need.
 *
 * <p><b>Why this class exists.</b> Each strategy on its own would want to walk
 * the entire loan ledger — one pass for author affinity, another for genre,
 * another for popularity, another to find similar patrons. Building the indexes
 * once up front and handing them round turns an O(S x L) job into O(L + B + S x C):
 * a single pass over the loans (L) and the catalogue (B), after which every
 * strategy (S) does constant-time map lookups over the candidates (C).</p>
 *
 * <p>It also keeps the strategies honest: they receive plain data structures and
 * hold no repository references, so each one is a pure scoring function that is
 * trivial to test in isolation.</p>
 */
public final class RecommendationContext {

    private final Map<String, Book> booksByIsbn;

    /** ISBNs the target patron has already had out — never recommend these back. */
    private final Set<String> alreadyBorrowed;

    /** The target patron's own loans, most recent last. */
    private final List<Loan> patronHistory;

    /** ISBN to total number of times it has ever been borrowed, by anyone. */
    private final Map<String, Integer> borrowCounts;

    /** Inverted index: ISBN to the set of patrons who borrowed it. */
    private final Map<String, Set<String>> patronsByIsbn;

    /** Forward index: patron to the set of ISBNs they borrowed. */
    private final Map<String, Set<String>> isbnsByPatron;

    private RecommendationContext(Map<String, Book> booksByIsbn,
                                  Set<String> alreadyBorrowed,
                                  List<Loan> patronHistory,
                                  Map<String, Integer> borrowCounts,
                                  Map<String, Set<String>> patronsByIsbn,
                                  Map<String, Set<String>> isbnsByPatron) {
        this.booksByIsbn = Collections.unmodifiableMap(booksByIsbn);
        this.alreadyBorrowed = Collections.unmodifiableSet(alreadyBorrowed);
        this.patronHistory = List.copyOf(patronHistory);
        this.borrowCounts = Collections.unmodifiableMap(borrowCounts);
        this.patronsByIsbn = Collections.unmodifiableMap(patronsByIsbn);
        this.isbnsByPatron = Collections.unmodifiableMap(isbnsByPatron);
    }

    /**
     * Builds the indexes in a single pass over the catalogue and the loan ledger.
     *
     * @param targetPatronId the patron the recommendations are for
     */
    public static RecommendationContext build(String targetPatronId,
                                              BookRepository bookRepository,
                                              LoanRepository loanRepository) {
        Map<String, Book> booksByIsbn = new HashMap<>();
        for (Book book : bookRepository.findAll()) {
            booksByIsbn.put(book.getIsbn(), book);
        }

        Set<String> alreadyBorrowed = new HashSet<>();
        List<Loan> patronHistory = new java.util.ArrayList<>();
        Map<String, Integer> borrowCounts = new HashMap<>();
        Map<String, Set<String>> patronsByIsbn = new HashMap<>();
        Map<String, Set<String>> isbnsByPatron = new HashMap<>();

        for (Loan loan : loanRepository.findAll()) {
            String isbn = loan.getIsbn();
            String patronId = loan.getPatronId();

            borrowCounts.merge(isbn, 1, Integer::sum);
            patronsByIsbn.computeIfAbsent(isbn, unused -> new HashSet<>()).add(patronId);
            isbnsByPatron.computeIfAbsent(patronId, unused -> new LinkedHashSet<>()).add(isbn);

            if (patronId.equals(targetPatronId)) {
                alreadyBorrowed.add(isbn);
                patronHistory.add(loan);
            }
        }

        return new RecommendationContext(booksByIsbn, alreadyBorrowed, patronHistory,
                borrowCounts, patronsByIsbn, isbnsByPatron);
    }

    /** @return the titles worth scoring: everything in the catalogue bar what the patron has read. */
    public List<Book> candidates() {
        return booksByIsbn.values().stream()
                .filter(book -> !alreadyBorrowed.contains(book.getIsbn()))
                .toList();
    }

    public Map<String, Book> booksByIsbn() {
        return booksByIsbn;
    }

    public Set<String> alreadyBorrowed() {
        return alreadyBorrowed;
    }

    public List<Loan> patronHistory() {
        return patronHistory;
    }

    /** @return how many times this title has ever been borrowed. */
    public int borrowCount(String isbn) {
        return borrowCounts.getOrDefault(isbn, 0);
    }

    /** @return the highest borrow count in the system, used to normalise popularity to 0..1. */
    public int maxBorrowCount() {
        return borrowCounts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    public Set<String> patronsWhoBorrowed(String isbn) {
        return patronsByIsbn.getOrDefault(isbn, Set.of());
    }

    public Set<String> isbnsBorrowedBy(String patronId) {
        return isbnsByPatron.getOrDefault(patronId, Set.of());
    }

    /** @return every patron who appears anywhere in the loan ledger. */
    public Set<String> allPatronIds() {
        return isbnsByPatron.keySet();
    }

    /** @return {@code true} when the patron has no history, so history-based strategies must abstain. */
    public boolean historyIsEmpty() {
        return patronHistory.isEmpty();
    }
}
