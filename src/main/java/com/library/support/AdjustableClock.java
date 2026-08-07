package com.library.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * A {@link Clock} whose hands can be moved forward on demand.
 *
 * <p>Every service takes a {@code Clock} rather than calling
 * {@code LocalDate.now()} directly, which is what makes time an input to the
 * system instead of an ambient global. Injecting this implementation lets the
 * demo — and, more importantly, a test suite — skip a month forward to watch
 * loans fall overdue and reservation holds lapse, without waiting a month or
 * fabricating back-dated records.</p>
 */
public class AdjustableClock extends Clock {

    private final ZoneId zone;
    private volatile Instant instant;

    public AdjustableClock(Instant start, ZoneId zone) {
        this.instant = Validate.notNull(start, "start");
        this.zone = Validate.notNull(zone, "zone");
    }

    /** Starts at the current system time in the default zone. */
    public static AdjustableClock startingNow() {
        return new AdjustableClock(Instant.now(), ZoneId.systemDefault());
    }

    /** Moves time forward. */
    public void advance(Duration amount) {
        Validate.notNull(amount, "amount");
        Validate.state(!amount.isNegative(), "time only moves forward");
        this.instant = this.instant.plus(amount);
    }

    /** Convenience for {@code advance(Duration.ofDays(days))}. */
    public void advanceDays(long days) {
        advance(Duration.ofDays(days));
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId newZone) {
        return new AdjustableClock(instant, newZone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
