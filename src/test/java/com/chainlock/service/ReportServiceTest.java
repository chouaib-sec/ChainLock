package com.chainlock.service;
import com.chainlock.db.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class ReportServiceTest {
    @TempDir Path temp;
    @Test void createsPdfAndRecordsExportWithoutOverwriting() throws Exception {
        var db=new Database(temp.resolve("report.db"));
        long id=new CaseDao(db).create("Report case","","Analyst",Instant.now());
        var custody=new CustodyService(db,new HashService());
        var service=new ReportService(db,custody);
        Path pdf=temp.resolve("report.pdf");
        service.export(id,pdf,"Analyst");
        assertEquals("%PDF-",new String(Files.readAllBytes(pdf),0,5,java.nio.charset.StandardCharsets.US_ASCII));
        assertEquals("EXPORTED",new CustodyDao(db).list(id).getFirst().action());
        byte[] before=Files.readAllBytes(pdf);
        assertThrows(FileAlreadyExistsException.class,()->service.export(id,pdf,"Analyst"));
        assertArrayEquals(before,Files.readAllBytes(pdf));
        assertEquals(1,custody.verifyChain(id).entryCount());
    }
    @Test void failedCustodyAppendRemovesNewReport() throws Exception {
        var db=new Database(temp.resolve("failure.db"));
        long id=new CaseDao(db).create("Case","","Analyst",Instant.now());
        var custody=new CustodyService(db,new HashService());
        custody.record(id,null,"ADDED","Analyst");
        try(var c=db.open(); var p=c.prepareStatement("UPDATE custody_log SET actor=? WHERE case_id=?")) {
            p.setString(1,"changed"); p.setLong(2,id); p.executeUpdate();
        }
        Path pdf=temp.resolve("report.pdf");
        assertThrows(java.sql.SQLException.class,()->new ReportService(db,custody).export(id,pdf,"Analyst"));
        assertFalse(Files.exists(pdf));
    }
}
