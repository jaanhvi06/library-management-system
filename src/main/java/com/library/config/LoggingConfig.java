package com.library.config;

import java.io.PrintStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.StreamHandler;

/**
 * Configures {@code java.util.logging}, the logging framework this project uses.
 *
 * <p>JUL ships with the JDK, so the whole system builds and runs with nothing
 * but {@code javac} — no downloaded jars, which matters for an assignment that
 * has to be compiled and marked on someone else's machine. Everything the code
 * does through {@link Logger} would work identically against SLF4J or Log4j2;
 * only this one class would change.</p>
 *
 * <p>Two deliberate choices here. The default {@code ConsoleHandler} writes to
 * {@code System.err}, which interleaves unpredictably with the demo's
 * {@code System.out} output — so this installs a handler on {@code System.out}
 * that flushes on every record, keeping the narrative readable. And the default
 * two-line format is collapsed to one compact line per event.</p>
 */
public final class LoggingConfig {

    private LoggingConfig() {
        // utility class
    }

    /** Initialises logging at {@link Level#INFO}. */
    public static void initialise() {
        initialise(Level.INFO);
    }

    /**
     * Initialises logging at the given level.
     *
     * <p>Raise it to {@link Level#FINE} to see the publisher's per-listener
     * dispatch, search-hit counts, and the reservation queue checks.</p>
     */
    public static void initialise(Level level) {
        LogManager.getLogManager().reset();

        Logger root = Logger.getLogger("");
        root.setLevel(level);

        StreamHandler handler = new FlushingStreamHandler(System.out, new CompactFormatter());
        handler.setLevel(Level.ALL);
        root.addHandler(handler);
    }

    /** A {@link StreamHandler} that flushes after every record so output stays in order. */
    private static final class FlushingStreamHandler extends StreamHandler {

        private FlushingStreamHandler(PrintStream target, Formatter formatter) {
            super(target, formatter);
        }

        @Override
        public synchronized void publish(LogRecord record) {
            super.publish(record);
            flush();
        }

        @Override
        public synchronized void close() {
            // Only flush: closing would take System.out down with it.
            flush();
        }
    }

    /** One line per record: {@code 14:32:01 INFO  LendingService  message}. */
    private static final class CompactFormatter extends Formatter {

        private static final DateTimeFormatter TIME =
                DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

        @Override
        public String format(LogRecord record) {
            String source = record.getLoggerName() == null ? "" : record.getLoggerName();
            int lastDot = source.lastIndexOf('.');
            String shortName = lastDot < 0 ? source : source.substring(lastDot + 1);

            StringBuilder line = new StringBuilder()
                    .append(TIME.format(Instant.ofEpochMilli(record.getMillis())))
                    .append(' ')
                    // 8 wide: "WARNING" is itself 7 characters, so a narrower
                    // column would run straight into the logger name.
                    .append(String.format("%-8s", record.getLevel().getName()))
                    .append(String.format("%-24s", shortName))
                    .append(' ')
                    .append(formatMessage(record))
                    .append(System.lineSeparator());

            if (record.getThrown() != null) {
                line.append("        ").append(record.getThrown()).append(System.lineSeparator());
            }
            return line.toString();
        }
    }
}
