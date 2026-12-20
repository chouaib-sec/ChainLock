package com.chainlock.service;

import com.chainlock.db.*;
import com.chainlock.model.Evidence;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.*;
import java.time.Instant;
import java.util.function.LongConsumer;

public final class EvidenceService {
    public enum Result { PASS, FAIL }
    private final Database db;
    private final EvidenceDao evidence;
    private final FileAnalyzer analyzer;
    private final HashService hashes;
    private final CustodyService custody;
    public EvidenceService(Database db, HashService hashes, FileAnalyzer analyzer, CustodyService custody) {
        this.db = db; this.evidence = new EvidenceDao(db); this.hashes = hashes;
        this.analyzer = analyzer; this.custody = custody;
    }
    public long add(long caseId, Path path, String actor, LongConsumer progress) throws IOException, SQLException {
        var a = analyzer.analyze(path, progress);
        var item = new Evidence(0, caseId, a.path().getFileName().toString(), a.path().toString(), a.size(),
            a.sha256(), a.created(), a.modified(), Instant.now(), a.metadata(), "UNCHECKED");
        try (Connection c = db.open()) {
            c.setAutoCommit(false);
            try {
                long id = evidence.add(c, item);
                custody.append(c, caseId, id, "ADDED", actor);
                c.commit();
                return id;
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
    public Result verify(long caseId, long id, String actor, LongConsumer progress) throws SQLException {
        Evidence item = evidence.find(caseId, id).orElseThrow(() -> new SQLException("Evidence not found."));
        Result result;
        try {
            result = hashes.sha256(Path.of(item.path()), progress).equals(item.sha256()) ? Result.PASS : Result.FAIL;
        } catch (IOException | java.nio.file.InvalidPathException e) {
            if (Thread.currentThread().isInterrupted()) throw new SQLException("Verification cancelled.", e);
            result = Result.FAIL;
        }
        try (Connection c = db.open()) {
            c.setAutoCommit(false);
            try {
                evidence.setVerification(c, caseId, id, result.name());
                custody.append(c, caseId, id, "VERIFIED", actor);
                c.commit();
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
        return result;
    }
}

