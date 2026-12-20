package com.chainlock.service;

import com.chainlock.db.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.sql.*;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class CustodyServiceTest {
    @TempDir Path temp;
    Database db;
    CustodyService service;
    long caseId;
    @BeforeEach void setup() throws Exception {
        db = new Database(temp.resolve("chain.db"));
        caseId = new CaseDao(db).create("Case", "", "Analyst", Instant.now());
        service = new CustodyService(db, new HashService());
        for (int i = 0; i < 3; i++) service.record(caseId, null, "VERIFIED", "Analyst");
    }
    void sql(String sql, Object... args) throws Exception {
        try (var c = db.open(); var p = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            p.executeUpdate();
        }
    }
    void brokenAt(int index) throws Exception {
        var result = service.verifyChain(caseId);
        assertEquals(CustodyService.Status.BROKEN, result.status());
        assertEquals(index, result.firstBadIndex());
    }
    @Test void validChain() throws Exception {
        var result = service.verifyChain(caseId);
        assertEquals(CustodyService.Status.INTACT, result.status());
        assertEquals(0, result.firstBadIndex());
        assertEquals(3, result.entryCount());
    }
    @Test void editedRow() throws Exception {
        sql("UPDATE custody_log SET actor=? WHERE id=?", "Changed", 2);
        brokenAt(2);
        assertThrows(SQLException.class, () -> service.record(caseId, null, "EXPORTED", "Analyst"));
    }
    @Test void malformedTimestamp() throws Exception {
        sql("UPDATE custody_log SET timestamp_utc=? WHERE id=?", "invalid", 2);
        brokenAt(2);
    }
    @Test void deletedMiddleRow() throws Exception {
        sql("DELETE FROM custody_log WHERE id=?", 2);
        brokenAt(2);
    }
    @Test void deletedTailRow() throws Exception {
        sql("DELETE FROM custody_log WHERE id=?", 3);
        brokenAt(3);
    }
    @Test void insertedRow() throws Exception {
        sql("UPDATE custody_log SET id=id*10");
        sql("INSERT INTO custody_log(id,case_id,evidence_id,action,actor,timestamp_utc,prev_hash,entry_hash) VALUES(?,?,?,?,?,?,?,?)",
            15, caseId, null, "VERIFIED", "Intruder", "2026-01-01T00:00:00Z", "fake", "fake");
        brokenAt(2);
    }
    @Test void encodingIsUnambiguous() {
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        assertNotEquals(service.entryHash(1, null, "ADDED", "ab", t, CustodyService.GENESIS),
            service.entryHash(1, 0L, "ADDED", "ab", t, CustodyService.GENESIS));
        assertNotEquals(service.entryHash(1, null, "ADDED", "a:b", t, CustodyService.GENESIS),
            service.entryHash(1, null, "ADDED:a", "b", t, CustodyService.GENESIS));
    }
}

