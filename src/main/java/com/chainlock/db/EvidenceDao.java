package com.chainlock.db;
import com.chainlock.model.Evidence;
import java.sql.*;
import java.util.*;

public final class EvidenceDao extends DaoSupport {
    public EvidenceDao(Database db) { super(db); }
    private static Evidence map(ResultSet r) throws SQLException {
        return new Evidence(r.getLong("id"), r.getLong("case_id"), r.getString("file_name"),
            r.getString("path"), r.getLong("size"), r.getString("sha256"), DbTime.read(r.getString("created")),
            DbTime.read(r.getString("modified")), DbTime.read(r.getString("added_at")),
            r.getString("metadata"), r.getString("verification_status"));
    }
    public long add(Evidence e) throws SQLException { return transaction(c -> add(c, e)); }
    public long add(Connection c, Evidence e) throws SQLException {
        return insert(c, "INSERT INTO evidence(case_id,file_name,path,size,sha256,created,modified,added_at,metadata,verification_status) VALUES(?,?,?,?,?,?,?,?,?,?)",
            e.caseId(), e.fileName(), e.path(), e.size(), e.sha256(), DbTime.write(e.created()),
            DbTime.write(e.modified()), DbTime.write(e.addedAt()), e.metadata(), e.verificationStatus());
    }
    public List<Evidence> list(long caseId) throws SQLException {
        return read(c -> query(c, "SELECT * FROM evidence WHERE case_id=? ORDER BY id", EvidenceDao::map, caseId));
    }
    public Optional<Evidence> find(long caseId, long id) throws SQLException {
        return read(c -> query(c, "SELECT * FROM evidence WHERE case_id=? AND id=?", EvidenceDao::map, caseId, id).stream().findFirst());
    }
    public void setVerification(Connection c, long caseId, long id, String status) throws SQLException {
        if (update(c, "UPDATE evidence SET verification_status=? WHERE case_id=? AND id=?", status, caseId, id) != 1)
            throw new SQLException("Evidence not found.");
    }
    public record Review(String note, boolean flagged) {}
    public Review review(long caseId, long id) throws SQLException {
        return read(c -> query(c, "SELECT note,ioc_flag FROM evidence WHERE case_id=? AND id=?",
            r -> new Review(r.getString(1), r.getBoolean(2)), caseId, id).stream().findFirst()
            .orElseThrow(() -> new SQLException("Evidence not found.")));
    }
    public void setReview(Connection c, long caseId, long id, String note, boolean flagged) throws SQLException {
        if (update(c, "UPDATE evidence SET note=?,ioc_flag=? WHERE case_id=? AND id=?", note, flagged, caseId, id) != 1)
            throw new SQLException("Evidence not found.");
    }
}

