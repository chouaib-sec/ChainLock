package com.chainlock.model;
import java.time.Instant;
public record LogEvent(long id, long caseId, Instant timestamp, int eventId, String source,
                       String username, String description, String rawLine, String lineHash,
                       boolean iocFlag, String note, String system) {
    public boolean isMachineAccount() { return username != null && username.endsWith("$"); }
}

