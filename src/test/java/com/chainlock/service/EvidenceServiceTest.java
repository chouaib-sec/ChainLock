package com.chainlock.service;

import com.chainlock.db.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class EvidenceServiceTest {
    @TempDir Path temp;
    @Test void registersWithoutChangingOriginalAndVerifiesChanges() throws Exception {
        Path file = temp.resolve("evidence.txt");
        Files.writeString(file, "original evidence");
        var modified = Files.getLastModifiedTime(file);
        Database db = new Database(temp.resolve("db.sqlite"));
        long caseId = new CaseDao(db).create("Case", "", "Analyst", Instant.now());
        var hashes = new HashService();
        var custody = new CustodyService(db, hashes);
        var service = new EvidenceService(db, hashes, new FileAnalyzer(hashes), custody);
        long id = service.add(caseId, file, "Analyst", n -> {});
        var stored = new EvidenceDao(db).find(caseId, id).orElseThrow();
        assertEquals(file.toAbsolutePath().normalize().toString(), stored.path());
        assertEquals(Files.size(file), stored.size());
        assertEquals(modified, Files.getLastModifiedTime(file));
        assertEquals("original evidence", Files.readString(file));
        assertEquals(EvidenceService.Result.PASS, service.verify(caseId, id, "Analyst", n -> {}));
        Files.writeString(file, "changed"); // Test fixture simulates external modification.
        assertEquals(EvidenceService.Result.FAIL, service.verify(caseId, id, "Analyst", n -> {}));
        assertEquals("FAIL", new EvidenceDao(db).find(caseId, id).orElseThrow().verificationStatus());
        assertEquals(3, custody.verifyChain(caseId).entryCount());
        assertEquals(CustodyService.Status.INTACT, custody.verifyChain(caseId).status());
    }
    @Test void missingFileFailsAndIsRecorded() throws Exception {
        Path file = temp.resolve("gone.txt");
        Files.writeString(file, "data");
        Database db = new Database(temp.resolve("db.sqlite"));
        long caseId = new CaseDao(db).create("Case", "", "Analyst", Instant.now());
        var hashes = new HashService();
        var custody = new CustodyService(db, hashes);
        var service = new EvidenceService(db, hashes, new FileAnalyzer(hashes), custody);
        long id = service.add(caseId, file, "Analyst", n -> {});
        Files.delete(file);
        assertEquals(EvidenceService.Result.FAIL, service.verify(caseId, id, "Analyst", n -> {}));
        assertEquals(2, custody.verifyChain(caseId).entryCount());
    }
}

