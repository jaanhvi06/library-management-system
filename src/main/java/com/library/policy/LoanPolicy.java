package com.library.policy;

import java.time.LocalDate;

/**
 * The lending rules — a second application of the Strategy pattern.
 *
 * <p>Loan length, borrowing allowance, hold-shelf duration and fines are exactly
 * the things libraries argue about and change. Isolating them behind an
 * interface keeps {@code LendingService} free of policy constants, and lets a
 * branch run "short loan" rules for high-demand stock simply by being handed a
 * different implementation.</p>
 */
public interface LoanPolicy {

    /** Human-readable name, used in reports and logs. */
    String name();

    /** How many titles a patron may hold at once. */
    int maxConcurrentLoans();

    /** Loan length in days, used to derive the due date. */
    int loanPeriodDays();

    /** How long a reserved copy waits at the desk before the hold lapses. */
    int holdShelfDays();

    /** Fine charged for each day a loan runs past its due date. */
    double dailyOverdueFine();

    /** Derives the due date for a checkout made on {@code checkoutDate}. */
    default LocalDate dueDateFor(LocalDate checkoutDate) {
        return checkoutDate.plusDays(loanPeriodDays());
    }

    /** Computes the fine owed on a loan that is {@code daysLate} days overdue. */
    default double fineFor(long daysLate) {
        return daysLate <= 0 ? 0.0 : daysLate * dailyOverdueFine();
    }
}
