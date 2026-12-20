package com.chainlock.db;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
final class DbTime {
    private static final DateTimeFormatter FORMAT = new DateTimeFormatterBuilder().appendInstant(9).toFormatter();
    private DbTime() {}
    static String write(Instant time) { return time == null ? null : FORMAT.format(time); }
    static Instant read(String time) { return time == null ? null : Instant.parse(time); }
}

