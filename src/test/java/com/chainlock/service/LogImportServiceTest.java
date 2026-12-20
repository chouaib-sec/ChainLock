package com.chainlock.service;

import com.chainlock.db.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.io.StringReader;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class LogImportServiceTest {
    @Test void extractsFrenchAndFallbackAccounts() {
        String subject = "Sujet :\n  Nom du compte : SYSTEM\n  Domaine du compte : CORP\n";
        assertEquals("alice", LogImportService.username(4624, subject +
            "Nouvelle ouverture de session :\n  Nom du compte : alice\n  Compte de domaine : CORP"));
        assertEquals("bob", LogImportService.username(4625, subject +
            "Compte pour lequel l'ouverture de session a échoué :\n  Nom du compte : bob"));
        assertEquals("svc_backup", LogImportService.username(4720, subject +
            "Nouveau compte :\n  Nom du compte : svc_backup\n  Domaine du compte : CORP"));
        assertEquals("alice", LogImportService.username(4624,
            "Other heading:\n Account Name: SYSTEM\n Account Name: alice"));
        assertEquals("bob", LogImportService.username(4625,
            " Account Name: HOST$\n Account Name: SYSTEM\n Account Name: -\n Account Name: bob"));
    }
    @TempDir Path temp;
    Database db;
    long caseId;
    LogImportService importer;
    @BeforeEach void setup() throws Exception {
        db = new Database(temp.resolve("logs.db"));
        caseId = new CaseDao(db).create("Test", "", "Analyst", Instant.now());
        importer = new LogImportService(db, new HashService());
    }
    static String quote(String s) { return "\"" + s.replace("\"", "\"\"") + "\""; }
    @Test void multilineBomReorderedAndExactRawRecord() throws Exception {
        String message = "Subject:\r\n  Account Name: SYSTEM\r\nNew Logon:\r\n  Account Name: admin\r\n  Details: \"quoted\"";
        String raw = quote(message) + ",4624,2026-12-20T02:14:00.0000000Z,HOST,extra";
        String csv = "\ufeffMessage,Id,TimeCreated,MachineName,Extra\r\n" + raw + "\r\n\r\n";
        var result = importer.importCsv(caseId, new StringReader(csv));
        assertEquals(1, result.imported());
        assertEquals(0, result.skipped());
        var event = new EventDao(db).list(caseId).getFirst();
        assertEquals(raw, event.rawLine());
        assertEquals(new HashService().sha256(raw), event.lineHash());
        assertEquals("admin", event.username());
        assertEquals("HOST", event.system());
        var again = importer.importCsv(caseId, new StringReader(csv));
        assertEquals(0, again.imported());
        assertEquals(1, again.duplicates());
        assertEquals(1, new EventDao(db).list(caseId).size());
    }
    @Test void datesAndMalformedRowsAreReported() throws Exception {
        String msg = quote("Account For Which Logon Failed:\n  Account Name: admin");
        String csv = "TimeCreated,Id,Message\n"
            + "12/20/2026 2:09:00 AM,4625," + msg + "\n"
            + "20/12/2026 02:10:00,4625," + msg + "\n"
            + "2026-12-20T03:11:00+01:00,4625," + msg + "\n"
            + "bad-date,4625," + msg + "\n"
            + "2026-12-20T02:12:00Z,not-an-id," + msg + "\n"
            + "2026-12-20T02:13:00Z,4625,\n";
        var result = importer.importCsv(caseId, new StringReader(csv));
        assertEquals(3, result.imported());
        assertEquals(3, result.skipped());
        assertEquals(3, result.reasons().size());
        assertEquals(Instant.parse("2026-12-20T02:09:00Z"), new EventDao(db).list(caseId).getFirst().timestamp());
        assertEquals(Instant.parse("2026-12-20T02:11:00Z"), new EventDao(db).list(caseId).getLast().timestamp());
    }
    @Test void extractsCorrectSectionsAndKeepsMachineAccounts() throws Exception {
        assertEquals("admin", LogImportService.username(4624, "Subject:\n  Account Name: SYSTEM\nNew Logon:\n  Account Name: admin"));
        assertEquals("failed", LogImportService.username(4625, "Subject:\n  Account Name: SYSTEM\nAccount For Which Logon Failed:\n  Account Name: failed"));
        assertEquals("svc_backup", LogImportService.username(4720, "Subject:\n  Account Name: admin\nNew Account:\n  Account Name: svc_backup"));
        String csv = "TimeCreated,Id,Message\n2026-12-20T10:00:00Z,4624," + quote("New Logon:\n  Account Name: HOST$");
        importer.importCsv(caseId, new StringReader(csv));
        assertTrue(new EventDao(db).list(caseId).getFirst().isMachineAccount());
    }
    @Test void unterminatedQuoteIsReported() throws Exception {
        var result = importer.importCsv(caseId, new StringReader("TimeCreated,Id,Message\n2026-12-20T02:00:00Z,4624,\"unfinished"));
        assertEquals(1, result.skipped());
        assertFalse(result.reasons().isEmpty());
    }
}

