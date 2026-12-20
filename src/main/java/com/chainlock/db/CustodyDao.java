package com.chainlock.db;
import com.chainlock.model.CustodyEntry;
import java.sql.*;
import java.util.*;

public final class CustodyDao extends DaoSupport {
    public record Head(long count, String hash) {}
    public record RawEntry(long caseId, Long evidenceId, String action, String actor,
                           String timestamp, String prevHash, String entryHash) {}
    public CustodyDao(Database db) { super(db); }
    private static CustodyEntry map(ResultSet r) throws SQLException {
        long id = r.getLong("evidence_id");
        Long evidence = r.wasNull() ? null : id;
        java.time.Instant timestamp;
        try { timestamp = DbTime.read(r.getString("timestamp_utc")); }
        catch (java.time.format.DateTimeParseException e) { timestamp = null; }
        return new CustodyEntry(r.getLong("id"), r.getLong("case_id"), evidence, r.getString("action"),
            r.getString("actor"), timestamp, r.getString("prev_hash"), r.getString("entry_hash"));
    }
    public List<CustodyEntry> list(long caseId) throws SQLException { return read(c -> list(c, caseId)); }
    public List<CustodyEntry> list(Connection c, long caseId) throws SQLException {
        return query(c, "SELECT * FROM custody_log WHERE case_id=? ORDER BY id", CustodyDao::map, caseId);
    }
    public List<RawEntry> rawList(Connection c, long caseId) throws SQLException {
        return query(c, "SELECT * FROM custody_log WHERE case_id=? ORDER BY id", r -> {
            long id = r.getLong("evidence_id");
            Long evidence = r.wasNull() ? null : id;
            return new RawEntry(r.getLong("case_id"), evidence, r.getString("action"), r.getString("actor"),
                r.getString("timestamp_utc"), r.getString("prev_hash"), r.getString("entry_hash"));
        }, caseId);
    }
    public Optional<Head> head(Connection c, long caseId) throws SQLException {
        return query(c, "SELECT * FROM custody_heads WHERE case_id=?", r -> new Head(r.getLong("entry_count"), r.getString("head_hash")), caseId)
            .stream().findFirst();
    }
    public long append(Connection c, CustodyEntry e) throws SQLException {
        return insert(c, "INSERT INTO custody_log(case_id,evidence_id,action,actor,timestamp_utc,prev_hash,entry_hash) VALUES(?,?,?,?,?,?,?)",
            e.caseId(), e.evidenceId(), e.action(), e.actor(), e.timestamp().toString(), e.prevHash(), e.entryHash());
    }
    public void setHead(Connection c, long caseId, long count, String hash) throws SQLException {
        update(c, "INSERT INTO custody_heads(case_id,entry_count,head_hash) VALUES(?,?,?) ON CONFLICT(case_id) DO UPDATE SET entry_count=excluded.entry_count,head_hash=excluded.head_hash",
            caseId, count, hash);
    }
}

