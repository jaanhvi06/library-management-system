package com.library.factory;

import com.library.support.Validate;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Hands out zero-padded, per-prefix sequential ids: {@code BOOK-0001},
 * {@code LOAN-0001}, and so on.
 *
 * <p>Each prefix gets its own {@link AtomicLong}, so ids stay readable and
 * counters never collide across entity types. Thread-safe by construction.</p>
 */
public class SequentialIdGenerator implements IdGenerator {

    private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final int padWidth;

    public SequentialIdGenerator() {
        this(4);
    }

    public SequentialIdGenerator(int padWidth) {
        this.padWidth = Validate.positive(padWidth, "padWidth");
    }

    @Override
    public String next(String prefix) {
        String key = Validate.notBlank(prefix, "prefix");
        long value = counters.computeIfAbsent(key, unused -> new AtomicLong()).incrementAndGet();
        return String.format("%s-%0" + padWidth + "d", key, value);
    }
}
