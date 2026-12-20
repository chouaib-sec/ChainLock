package com.chainlock.service;

import com.chainlock.db.*;
import com.chainlock.model.*;
import com.chainlock.rules.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class DetectionTest {
    @TempDir Path temp;
    static LogEvent event(long id, int type, String time, String user) {
        return new LogEvent(id, 1, Instant.parse("2026-12-20T" + time + "Z"), type, "Security",
            user, "", "raw", new HashService().sha256("raw"), false, "", "HOST");
    }
    @Test void bruteForceRequiresSuccessAndWindow() {
        var events = new ArrayList<LogEvent>();
        for (int i = 0; i < 5; i++) events.add(event(i + 1, 4625, "02:0" + i + ":00", "admin"));
        var rule = new BruteForceRule();
        assertTrue(rule.evaluate(events, List.of()).isEmpty());
        events.add(event(6, 4624, "02:11:00", "admin"));
        assertTrue(rule.evaluate(events, List.of()).isEmpty());
        events.set(5, event(6, 4624, "02:09:00", "admin"));
        assertEquals(Severity.HIGH, rule.evaluate(events, List.of()).getFirst().severity());
    }
    @Test void offHoursUsesUtcBoundariesAndExcludesMachines() {
        var events = List.of(event(1, 4624, "07:59:00", "a"), event(2, 4624, "08:00:00", "a"),
            event(3, 4624, "18:00:00", "a"), event(4, 4624, "02:00:00", "HOST$"));
        assertEquals(2, new OffHoursRule().evaluate(events, List.of()).size());
    }
    @Test void newAccountAndSuspiciousFile() {
        var failed = event(1, 4625, "02:09:00", "admin");
        var login = event(2, 4624, "02:14:00", "admin");
        var account = event(3, 4720, "02:18:00", "svc");
        var file = new Evidence(5, 1, "plan", "/plan", 1, "hash", null,
            Instant.parse("2026-12-20T02:21:00Z"), null, "", "UNCHECKED");
        assertEquals("svc", new NewAccountRule().evaluate(List.of(account), List.of()).getFirst().boardNote());
        assertTrue(new SuspiciousFileRule().evaluate(List.of(login), List.of(file)).isEmpty());
        var finding = new SuspiciousFileRule().evaluate(List.of(failed, login), List.of(file)).getFirst();
        assertEquals("7 min later", finding.boardNote());
        assertEquals(5L, finding.relatedEvidenceId());
    }
    @Test void demoProducesFourBoardCardsAndDeltas() throws Exception {
        var db = new Database(temp.resolve("board.db"));
        var hashes = new HashService();
        var custody = new CustodyService(db, hashes);
        var evidence = new EvidenceService(db, hashes, new FileAnalyzer(hashes), custody);
        long id = new DemoDataService(db, evidence, new LogImportService(db, hashes), temp.resolve("demo")).load();
        var findings = new AnalysisService(db).run(id);
        var events = new EventDao(db).list(id);
        var cards = new BoardModelBuilder().build(findings, events, new EvidenceDao(db).list(id));
        assertEquals(List.of(BoardModelBuilder.Kind.FAILED_LOGINS, BoardModelBuilder.Kind.LOGIN,
            BoardModelBuilder.Kind.NEW_ACCOUNT, BoardModelBuilder.Kind.FILE, BoardModelBuilder.Kind.FILE), cards.stream().map(BoardModelBuilder.Card::kind).toList());
        assertEquals(List.of(5L, 4L, 1L, 2L), java.util.stream.IntStream.range(1, 5)
            .mapToObj(i -> BoardModelBuilder.deltaMinutes(cards.get(i-1).time(), cards.get(i).time())).toList());
        assertEquals(6, cards.getFirst().eventIds().size());
        assertTrue(cards.getFirst().verified());
        assertEquals(events, new TimelineService().order(events));
    }
}
