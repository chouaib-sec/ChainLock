package com.chainlock.rules;
import com.chainlock.model.*;
import java.time.*;
import java.util.*;

public final class SuspiciousFileRule implements Rule {
    public static final Duration WINDOW = Duration.ofMinutes(15);
    public List<Finding> evaluate(List<LogEvent> events, List<Evidence> evidence) {
        var sorted = events.stream().sorted(Comparator.comparing(LogEvent::timestamp).thenComparingLong(LogEvent::id)).toList();
        var result = new ArrayList<Finding>();
        for (Evidence file : evidence) {
            if (file.modified() == null) continue;
            LogEvent login = null;
            for (LogEvent e : sorted) {
                if (e.caseId() != file.caseId() || e.eventId() != 4624 || e.isMachineAccount() || e.username().isBlank()) continue;
                Duration gap = Duration.between(e.timestamp(), file.modified());
                if (gap.isNegative() || gap.isZero() || gap.compareTo(WINDOW) > 0) continue;
                boolean failed = sorted.stream().anyMatch(f -> f.caseId() == e.caseId() && f.eventId() == 4625
                    && f.username().equalsIgnoreCase(e.username()) && f.timestamp().isBefore(e.timestamp())
                    && !f.timestamp().isBefore(e.timestamp().minus(BruteForceRule.WINDOW)));
                if (failed) login = e;
            }
            if (login != null) {
                long minutes = Duration.between(login.timestamp(), file.modified()).toMinutes();
                result.add(new Finding(0, file.caseId(), "SuspiciousFileRule", Severity.HIGH, "File edited",
                    file.fileName() + " was modified after a login preceded by failed attempts.",
                    minutes + " min later", List.of(login.id()), file.modified(), file.id()));
            }
        }
        return result;
    }
}

