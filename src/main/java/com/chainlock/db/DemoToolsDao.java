package com.chainlock.db;
import java.sql.*;
import java.util.*;

public final class DemoToolsDao extends DaoSupport {
    public record Backup(long rowId, String original, String changed) {}
    public record Row(long id, String actor) {}
    public DemoToolsDao(Database db) { super(db); }
    public boolean isDemo(Connection c, long id) throws SQLException {
        return !query(c, "SELECT 1 FROM demo_cases WHERE case_id=?", r -> r.getInt(1), id).isEmpty();
    }
    public List<Row> rows(Connection c, long id) throws SQLException {
        return query(c, "SELECT id,actor FROM custody_log WHERE case_id=? ORDER BY id", r -> new Row(r.getLong(1),r.getString(2)), id);
    }
    public Optional<Backup> backup(Connection c, long id) throws SQLException {
        return query(c, "SELECT row_id,original_actor,changed_actor FROM demo_tamper_backup WHERE case_id=?",
            r -> new Backup(r.getLong(1),r.getString(2),r.getString(3)), id).stream().findFirst();
    }
    public void save(Connection c, long id, Backup b) throws SQLException {
        update(c, "INSERT INTO demo_tamper_backup(case_id,row_id,original_actor,changed_actor) VALUES(?,?,?,?)",
            id,b.rowId(),b.original(),b.changed());
    }
    public void change(Connection c, long id, long row, String expected, String value) throws SQLException {
        if (update(c,"UPDATE custody_log SET actor=? WHERE case_id=? AND id=? AND actor=?", value,id,row,expected)!=1)
            throw new SQLException("The custody row changed. No edit was made.");
    }
    public void clear(Connection c, long id) throws SQLException { update(c,"DELETE FROM demo_tamper_backup WHERE case_id=?",id); }
}

