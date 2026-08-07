package com.library.policy;

/** The everyday rules: five titles, three weeks, 25p a day once overdue. */
public class StandardLoanPolicy implements LoanPolicy {

    @Override
    public String name() {
        return "Standard";
    }

    @Override
    public int maxConcurrentLoans() {
        return 5;
    }

    @Override
    public int loanPeriodDays() {
        return 21;
    }

    @Override
    public int holdShelfDays() {
        return 3;
    }

    @Override
    public double dailyOverdueFine() {
        return 0.25;
    }
}
