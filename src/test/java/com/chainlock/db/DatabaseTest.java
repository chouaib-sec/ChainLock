package com.chainlock.db;

import com.chainlock.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseTest {
    @TempDir Path temp;
    private final Instant time = Instant.parse("2026-01-01T02:18:41.123456789Z");

    @Test void persistsAndCascadesCaseData() throws Exception {
        Path path = temp.resolve("db.sqlite");
        Database db = new Database(path);
        CaseDao cases = new CaseDao(db);
        long id = cases.create("Test ' case", "", "Analyst", time);
        EventDao events = new EventDao(db);
        long event = events.add(new LogEvent(0, id, time, 4624, "Security", "admin", "login",
            "raw", "hash", false, "", "host"));
        events.setNote(id, event, "Review");
        EvidenceDao evidence = new EvidenceDao(db);
        long file = evidence.add(new Evidence(0, id, "test.txt", "/test.txt", 4, "hash",
            time, time, time, "", "UNCHECKED"));
        FindingDao findings = new FindingDao(db);
        findings.replace(id, List.of(new Finding(0, id, "Test", Severity.MEDIUM, "Login",
            "Summary", "note", List.of(event), time)));
        Database reopened = new Database(path);
        assertEquals(time, new CaseDao(reopened).find(id).orElseThrow().createdAt());
        assertEquals("Review", events.find(id, event).orElseThrow().note());
        assertEquals(file, evidence.list(id).getFirst().id());
        assertEquals(List.of(event), findings.list(id).getFirst().relatedEventIds());
        assertTrue(cases.delete(id));
        assertTrue(events.list(id).isEmpty());
        assertTrue(evidence.list(id).isEmpty());
        assertTrue(findings.list(id).isEmpty());
    }

    @Test void custodyRowsAndHeadRoundTripAtomically() throws Exception {
        Database db = new Database(temp.resolve("chain.sqlite"));
        long id = new CaseDao(db).create("Case", "", "Analyst", time);
        CustodyDao custody = new CustodyDao(db);
        try (var c = db.open()) {
            c.setAutoCommit(false);
            custody.append(c, new CustodyEntry(0, id, null, "EXPORTED", "Analyst", time, "genesis", "hash"));
            custody.setHead(c, id, 1, "hash");
            c.commit();
            assertEquals(new CustodyDao.Head(1, "hash"), custody.head(c, id).orElseThrow());
        }
        assertNull(custody.list(id).getFirst().evidenceId());
    }

    @Test void rejectsBlankCaseAndCrossCaseFindings() throws Exception {
        Database db = new Database(temp.resolve("validation.sqlite"));
        CaseDao cases = new CaseDao(db);
        assertThrows(IllegalArgumentException.class, () -> cases.create(" ", "", "A", time));
        long id = cases.create("Case", "", "A", time);
        FindingDao findings = new FindingDao(db);
        assertThrows(IllegalArgumentException.class, () -> findings.replace(id, List.of(
            new Finding(0, id + 1, "Test", Severity.LOW, "", "", "", List.of(), time))));
        assertTrue(findings.list(id).isEmpty());
    }
}
