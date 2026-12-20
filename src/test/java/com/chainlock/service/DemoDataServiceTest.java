package com.chainlock.service;

import com.chainlock.db.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class DemoDataServiceTest {
    @TempDir Path temp;
    @Test void demoUsesRealServicesAndIsIdempotent() throws Exception {
        Database db = new Database(temp.resolve("demo.db"));
        var hashes = new HashService();
        var custody = new CustodyService(db, hashes);
        var evidence = new EvidenceService(db, hashes, new FileAnalyzer(hashes), custody);
        var demo = new DemoDataService(db, evidence, new LogImportService(db, hashes), temp.resolve("demo"));
        long id = demo.load();
        assertEquals(id, demo.load());
        assertEquals(1, new CaseDao(db).list().size());
        var events = new EventDao(db).list(id);
        assertEquals(128, events.size());
        assertEquals(6, events.stream().filter(e -> e.eventId() == 4625 && e.username().equals("admin")).count());
        assertTrue(events.stream().anyMatch(e -> e.eventId() == 4624 && e.username().equals("admin")
            && e.timestamp().equals(Instant.parse("2026-12-20T02:14:00Z"))));
        assertTrue(events.stream().anyMatch(e -> e.eventId() == 4720 && e.username().equals("svc_backup")
            && e.timestamp().equals(Instant.parse("2026-12-20T02:18:41Z"))));
        var file = new EvidenceDao(db).list(id).getFirst();
        var files = new EvidenceDao(db).list(id);
        assertEquals(3, files.size());
        assertEquals(Instant.parse("2026-12-20T02:19:00Z"), files.get(2).modified());
        assertEquals(7, custody.verifyChain(id).entryCount());
        assertTrue(new CustodyDao(db).list(id).stream().anyMatch(e -> e.actor().equals("a.benali")));
        assertEquals(Instant.parse("2026-12-20T02:21:00Z"), file.modified());
        assertEquals(file.modified(), Files.getLastModifiedTime(Path.of(file.path())).toInstant());
        assertEquals(EvidenceService.Result.PASS, evidence.verify(id, file.id(), "Analyst", n -> {}));
        assertEquals(8, custody.verifyChain(id).entryCount());
        assertEquals(CustodyService.Status.INTACT, custody.verifyChain(id).status());
    }
}

