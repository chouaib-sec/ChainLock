package com.chainlock.service;

import com.chainlock.model.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

public final class BoardModelBuilder {
    public enum Kind { FAILED_LOGINS, LOGIN, NEW_ACCOUNT, FILE, EVENT }
    public record Card(Kind kind, Instant time, String title, String subtitle, String note, String source,
                       String summary, List<Long> eventIds, Long evidenceId, String hash, boolean verified,
                       String actor, String system) {
        public Card { eventIds = List.copyOf(eventIds); }
    }
    public List<Card> build(List<Finding> findings, List<LogEvent> events, List<Evidence> evidence) {
        Map<Long, LogEvent> byId = new HashMap<>();
        events.forEach(e -> byId.put(e.id(), e));
        Map<Long, Evidence> files = new HashMap<>();
        evidence.forEach(e -> files.put(e.id(), e));
        Map<String, Card> cards = new LinkedHashMap<>();
        HashService hashes = new HashService();
        for (Finding f : findings) {
            if (f.relatedEvidenceId() != null) {
                Evidence file = files.get(f.relatedEvidenceId());
                if (file == null) continue;
                cards.put("file:" + file.id(), new Card(Kind.FILE, f.relatedTime(), f.title(), file.fileName() + " modified",
                    f.boardNote(), "File", f.summary(), f.relatedEventIds(), file.id(), file.sha256(),
                    "PASS".equals(file.verificationStatus()), file.fileName(), "unknown"));
                continue;
            }
            List<LogEvent> linked = f.relatedEventIds().stream().map(byId::get).filter(Objects::nonNull)
                .sorted(Comparator.comparing(LogEvent::timestamp)).toList();
            if (linked.isEmpty()) continue;
            if (f.ruleName().equals("BruteForceRule")) {
                var failed = linked.stream().filter(e -> e.eventId() == 4625).toList();
                if (!failed.isEmpty()) {
                    var first = failed.getFirst();
                    String ip = networkAddress(first.description());
                    cards.put("failed:" + first.id(), card(Kind.FAILED_LOGINS, first,
                        failed.size() + " failed logins", ip.isEmpty() ? "User: " + first.username() : "IP " + ip, f, failed, hashes));
                }
                linked.stream().filter(e -> e.eventId() == 4624).findFirst().ifPresent(e ->
                    cards.putIfAbsent("login:" + e.id(), card(Kind.LOGIN, e, e.username() + " logs in",
                        "User: " + e.username(), f, List.of(e), hashes)));
            } else {
                LogEvent e = linked.getFirst();
                Kind kind = switch (f.ruleName()) {
                    case "OffHoursRule" -> Kind.LOGIN;
                    case "NewAccountRule" -> Kind.NEW_ACCOUNT;
                    default -> Kind.EVENT;
                };
                String key = kind == Kind.LOGIN ? "login:" + e.id() : kind + ":" + e.id();
                String title = kind == Kind.LOGIN ? e.username() + " logs in" : f.title();
                cards.put(key, card(kind, e, title, "User: " + e.username(), f, List.of(e), hashes));
            }
        }
        return cards.values().stream().sorted(Comparator.comparing(Card::time)).toList();
    }
    private static String networkAddress(String message) {
        var matcher = java.util.regex.Pattern.compile("(?im)^[\\t ]*Source Network Address:[\\t ]*([^\\r\\n]+)").matcher(message);
        return matcher.find() ? matcher.group(1).strip() : "";
    }
    private Card card(Kind kind, LogEvent e, String title, String subtitle, Finding f,
                      List<LogEvent> linked, HashService hashes) {
        boolean valid = linked.stream().allMatch(x -> hashes.sha256(x.rawLine()).equals(x.lineHash()));
        return new Card(kind, e.timestamp(), title, subtitle, f.boardNote(), e.source(), f.summary(),
            linked.stream().map(LogEvent::id).toList(), null, e.lineHash(), valid, e.username(), e.system());
    }
    public static long deltaMinutes(Instant a, Instant b) {
        return Duration.between(a.truncatedTo(ChronoUnit.MINUTES), b.truncatedTo(ChronoUnit.MINUTES)).toMinutes();
    }
}

