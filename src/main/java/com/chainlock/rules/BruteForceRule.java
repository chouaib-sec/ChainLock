package com.chainlock.rules;
import com.chainlock.model.*;
import java.time.*;
import java.util.*;

public final class BruteForceRule implements Rule {
    public static final int THRESHOLD = 5;
    public static final Duration WINDOW = Duration.ofMinutes(10);
    public List<Finding> evaluate(List<LogEvent> events, List<Evidence> evidence) {
        Map<String, ArrayDeque<LogEvent>> failures = new HashMap<>();
        List<Finding> findings = new ArrayList<>();
        for (LogEvent e : events.stream().sorted(Comparator.comparing(LogEvent::timestamp).thenComparingLong(LogEvent::id)).toList()) {
            if (e.username().isBlank() || e.isMachineAccount()) continue;
            String key = e.caseId() + ":" + e.username().toLowerCase(Locale.ROOT);
            var queue = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
            while (!queue.isEmpty() && queue.peekFirst().timestamp().isBefore(e.timestamp().minus(WINDOW))) queue.removeFirst();
            if (e.eventId() == 4625) queue.addLast(e);
            if (e.eventId() == 4624) {
                if (queue.size() >= THRESHOLD) {
                    var ids = new ArrayList<Long>();
                    queue.forEach(f -> ids.add(f.id()));
                    ids.add(e.id());
                    findings.add(new Finding(0, e.caseId(), "BruteForceRule", Severity.HIGH, "Repeated failed logins",
                        queue.size() + " failed logins for " + e.username() + " preceded a successful login.",
                        "brute force?", ids, queue.peekFirst().timestamp()));
                }
                queue.clear();
            }
        }
        return findings;
    }
}

