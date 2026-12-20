package com.chainlock.service;
import com.chainlock.db.*;
import com.chainlock.model.Evidence;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.Instant;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

class StageEightTest {
    @TempDir Path temp;
    @Test void integrityLabChangesOnlyTheCopy() throws Exception {
        Path file=temp.resolve("original.bin");
        byte[] original={10,20,30,40}; Files.write(file,original);
        var hashes=new HashService();
        var evidence=new Evidence(1,1,"original.bin",file.toString(),4,hashes.sha256(file),
            null,null,Instant.now(),"","UNCHECKED");
        var result=new IntegrityLabService(hashes).run(evidence);
        assertTrue(result.originalUnchanged());
        assertEquals(hashes.sha256(new byte[]{11,20,30,40}),result.changedHash());
        assertArrayEquals(original,Files.readAllBytes(file));
        Files.write(file,new byte[]{9,20,30,40});
        assertThrows(java.io.IOException.class,()->new IntegrityLabService(hashes).run(evidence));
        assertArrayEquals(new byte[]{9,20,30,40},Files.readAllBytes(file));
        Files.write(file,new byte[0]);
        assertThrows(java.io.IOException.class,()->new IntegrityLabService(hashes).run(evidence));
    }
    @Test void malformedCustodyTimeCanBeDisplayedAndIsBroken() throws Exception {
        var db=new Database(temp.resolve("invalid.db"));
        long id=new CaseDao(db).create("Case","","Analyst",Instant.now());
        var custody=new CustodyService(db,new HashService());
        custody.record(id,null,"EXPORTED","Analyst");
        try(var c=db.open(); var p=c.prepareStatement("UPDATE custody_log SET timestamp_utc=? WHERE case_id=?")) {
            p.setString(1,"invalid"); p.setLong(2,id); p.executeUpdate();
        }
        assertNull(new CustodyDao(db).list(id).getFirst().timestamp());
        assertEquals(CustodyService.Status.BROKEN,custody.verifyChain(id).status());
        assertEquals(1,custody.verifyChain(id).firstBadIndex());
    }
    @Test void demoTamperAndRestoreAreRepeatableAndRestricted() throws Exception {
        var db=new Database(temp.resolve("test.db")); var hashes=new HashService();
        var custody=new CustodyService(db,hashes);
        var evidence=new EvidenceService(db,hashes,new FileAnalyzer(hashes),custody);
        long id=new DemoDataService(db,evidence,new LogImportService(db,hashes),temp.resolve("demo")).load();
        var tools=new DemoTamperService(db);
        for(int i=0;i<2;i++) {
            tools.simulate(id);
            assertEquals(3,custody.verifyChain(id).firstBadIndex());
            assertEquals(CustodyService.Status.BROKEN,custody.verifyChain(id).status());
            assertThrows(SQLException.class,()->tools.simulate(id));
            tools.restore(id);
            assertEquals(CustodyService.Status.INTACT,custody.verifyChain(id).status());
        }
        long other=new CaseDao(db).create("Other","","Analyst",Instant.now());
        assertThrows(SQLException.class,()->tools.simulate(other));
        assertThrows(SQLException.class,()->tools.restore(other));
    }
}
