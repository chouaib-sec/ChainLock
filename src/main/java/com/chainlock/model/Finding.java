package com.chainlock.model;
import java.time.Instant;
import java.util.List;
public record Finding(long id, long caseId, String ruleName, Severity severity, String title,
                      String summary, String boardNote, List<Long> relatedEventIds, Instant relatedTime, Long relatedEvidenceId) {
    public Finding(long id, long caseId, String ruleName, Severity severity, String title, String summary,
                   String boardNote, List<Long> relatedEventIds, Instant relatedTime) {
        this(id, caseId, ruleName, severity, title, summary, boardNote, relatedEventIds, relatedTime, null);
    }
    public Finding { relatedEventIds = List.copyOf(relatedEventIds); }
}

