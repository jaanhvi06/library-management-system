package com.library.policy;

/**
 * Tighter rules for high-demand stock: fewer titles, one week, a stiffer fine.
 *
 * <p>Its existence is the point — {@code LendingService} works with either
 * policy without modification, which is the substitutability the Strategy
 * pattern is there to provide.</p>
 */
public class ShortLoanPolicy implements LoanPolicy {

    @Override
    public String name() {
        return "Short loan (high demand)";
    }

    @Override
    public int maxConcurrentLoans() {
        return 2;
    }

    @Override
    public int loanPeriodDays() {
        return 7;
    }

    @Override
    public int holdShelfDays() {
        return 2;
    }

    @Override
    public double dailyOverdueFine() {
        return 1.00;
    }
}
