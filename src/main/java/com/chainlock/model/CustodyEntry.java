package com.chainlock.model;
import java.time.Instant;
public record CustodyEntry(long id, long caseId, Long evidenceId, String action, String actor,
                           Instant timestamp, String prevHash, String entryHash) {}

