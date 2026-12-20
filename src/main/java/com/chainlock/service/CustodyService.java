package com.chainlock.service;

import com.chainlock.db.*;
import com.chainlock.model.CustodyEntry;
import java.sql.*;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class CustodyService {
    public static final String GENESIS = "0".repeat(64);
    public enum Status { INTACT, BROKEN }
    /** firstBadIndex is one-based, or zero for an intact chain. */
    public record Verification(Status status, int firstBadIndex, int entryCount) {}
    private final Database db;
    private final CustodyDao dao;
    private final HashService hashes;
    public CustodyService(Database db, HashService hashes) {
        this.db = db; this.dao = new CustodyDao(db); this.hashes = hashes;
    }
    // Each field is UTF-8 byte length, a colon, then the field. Null uses "-1:".
    public String entryHash(long caseId, Long evidenceId, String action, String actor, Instant time, String prevHash) {
        String[] fields = {Long.toString(caseId), evidenceId == null ? null : evidenceId.toString(),
            action, actor, time.toString(), prevHash};
        StringBuilder encoded = new StringBuilder();
        for (String field : fields) {
            if (field == null) encoded.append("-1:");
            else encoded.append(field.getBytes(StandardCharsets.UTF_8).length).append(':').append(field);
        }
        return hashes.sha256(encoded.toString());
    }
    public void record(long caseId, Long evidenceId, String action, String actor) throws SQLException {
        try (Connection c = db.open()) {
            c.setAutoCommit(false);
            try { append(c, caseId, evidenceId, action, actor); c.commit(); }
            catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
    /** Append in the caller's transaction so an evidence change and its link commit together. */
    public void append(Connection c, long caseId, Long evidenceId, String action, String actor) throws SQLException {
        if (c.getAutoCommit()) throw new IllegalArgumentException("Custody append requires a transaction.");
        if (action == null || !Set.of("ADDED", "VERIFIED", "EXPORTED", "FLAGGED").contains(action)
                || actor == null || actor.isBlank()) throw new IllegalArgumentException("Invalid custody action or actor.");
        Verification check = verifyChain(c, caseId);
        if (check.status() == Status.BROKEN) throw new SQLException("Custody chain is broken at link " + check.firstBadIndex());
        var head = dao.head(c, caseId);
        String prev = head.map(CustodyDao.Head::hash).orElse(GENESIS);
        long count = head.map(CustodyDao.Head::count).orElse(0L);
        Instant now = Instant.now();
        String hash = entryHash(caseId, evidenceId, action, actor, now, prev);
        dao.append(c, new CustodyEntry(0, caseId, evidenceId, action, actor, now, prev, hash));
        dao.setHead(c, caseId, count + 1, hash);
    }
    public Verification verifyChain(long caseId) throws SQLException {
        try (Connection c = db.open()) {
            c.setAutoCommit(false);
            try { var result = verifyChain(c, caseId); c.commit(); return result; }
            catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
    private Verification verifyChain(Connection c, long caseId) throws SQLException {
        List<CustodyDao.RawEntry> rows = dao.rawList(c, caseId);
        String prev = GENESIS;
        for (int i = 0; i < rows.size(); i++) {
            CustodyDao.RawEntry row = rows.get(i);
            Instant timestamp;
            try {
                timestamp = Instant.parse(row.timestamp());
                if (!timestamp.toString().equals(row.timestamp())) throw new IllegalArgumentException();
            } catch (RuntimeException e) {
                return new Verification(Status.BROKEN, i + 1, rows.size());
            }
            String expected = entryHash(row.caseId(), row.evidenceId(), row.action(), row.actor(), timestamp, prev);
            if (!prev.equals(row.prevHash()) || !expected.equals(row.entryHash()))
                return new Verification(Status.BROKEN, i + 1, rows.size());
            prev = row.entryHash();
        }
        var head = dao.head(c, caseId);
        if (head.isEmpty()) {
            if (!rows.isEmpty()) return new Verification(Status.BROKEN, 1, rows.size());
        } else if (head.get().count() != rows.size() || !head.get().hash().equals(prev)) {
            long expectedCount = head.get().count();
            int index = expectedCount > rows.size() ? rows.size() + 1 : Math.max(1, rows.size());
            return new Verification(Status.BROKEN, index, rows.size());
        }
        return new Verification(Status.INTACT, 0, rows.size());
    }
}

