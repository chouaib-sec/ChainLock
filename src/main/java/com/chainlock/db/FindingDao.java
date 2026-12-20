package com.chainlock.db;
import com.chainlock.model.*;
import java.sql.*;
import java.util.*;
import java.util.stream.Collectors;

public final class FindingDao extends DaoSupport {
    public FindingDao(Database db) { super(db); }
    private static Finding map(ResultSet r) throws SQLException {
        String ids = r.getString("related_event_ids");
        List<Long> parsed = ids.isEmpty() ? List.of() : Arrays.stream(ids.split(",")).map(Long::valueOf).toList();
        long evidenceId = r.getLong("related_evidence_id");
        Long relatedEvidence = r.wasNull() ? null : evidenceId;
        return new Finding(r.getLong("id"), r.getLong("case_id"), r.getString("rule_name"),
            Severity.valueOf(r.getString("severity")), r.getString("title"), r.getString("summary"),
            r.getString("board_note"), parsed, DbTime.read(r.getString("related_time")), relatedEvidence);
    }
    public long add(Connection c, Finding f) throws SQLException {
        String ids = f.relatedEventIds().stream().map(String::valueOf).collect(Collectors.joining(","));
        return insert(c, "INSERT INTO findings(case_id,rule_name,severity,title,summary,board_note,related_event_ids,related_time,related_evidence_id) VALUES(?,?,?,?,?,?,?,?,?)",
            f.caseId(), f.ruleName(), f.severity().name(), f.title(), f.summary(), f.boardNote(), ids, DbTime.write(f.relatedTime()), f.relatedEvidenceId());
    }
    public void replace(long caseId, List<Finding> findings) throws SQLException {
        transaction(c -> {
            update(c, "DELETE FROM findings WHERE case_id=?", caseId);
            for (Finding f : findings) {
                if (f.caseId() != caseId) throw new IllegalArgumentException("Finding belongs to another case.");
                add(c, f);
            }
            return null;
        });
    }
    public List<Finding> list(long caseId) throws SQLException {
        return read(c -> query(c, "SELECT * FROM findings WHERE case_id=? ORDER BY related_time,id", FindingDao::map, caseId));
    }
}

