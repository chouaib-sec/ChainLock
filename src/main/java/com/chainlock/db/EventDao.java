package com.chainlock.db;
import com.chainlock.model.LogEvent;
import java.sql.*;
import java.util.*;

public final class EventDao extends DaoSupport {
    public EventDao(Database db) { super(db); }
    private static LogEvent map(ResultSet r) throws SQLException {
        return new LogEvent(r.getLong("id"), r.getLong("case_id"), DbTime.read(r.getString("timestamp_utc")),
            r.getInt("event_id"), r.getString("source"), r.getString("username"), r.getString("description"),
            r.getString("raw_line"), r.getString("line_hash"), r.getBoolean("ioc_flag"), r.getString("note"), r.getString("system"));
    }
    public long add(LogEvent e) throws SQLException { return transaction(c -> add(c, e)); }
    public long add(Connection c, LogEvent e) throws SQLException {
        return insert(c, "INSERT INTO events(case_id,timestamp_utc,event_id,source,username,description,raw_line,line_hash,ioc_flag,note,system) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
            e.caseId(), DbTime.write(e.timestamp()), e.eventId(), e.source(), e.username(), e.description(),
            e.rawLine(), e.lineHash(), e.iocFlag(), e.note(), e.system());
    }
    public boolean addIfAbsent(Connection c, LogEvent e) throws SQLException {
        return update(c, """
            INSERT INTO events(case_id,timestamp_utc,event_id,source,username,description,raw_line,line_hash,ioc_flag,note,system)
            VALUES(?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(case_id,line_hash,timestamp_utc,event_id) DO NOTHING
            """, e.caseId(), DbTime.write(e.timestamp()), e.eventId(), e.source(), e.username(), e.description(),
            e.rawLine(), e.lineHash(), e.iocFlag(), e.note(), e.system()) == 1;
    }
    public List<LogEvent> list(long caseId) throws SQLException {
        return read(c -> query(c, "SELECT * FROM events WHERE case_id=? ORDER BY timestamp_utc,id", EventDao::map, caseId));
    }
    public Optional<LogEvent> find(long caseId, long id) throws SQLException {
        return read(c -> query(c, "SELECT * FROM events WHERE case_id=? AND id=?", EventDao::map, caseId, id).stream().findFirst());
    }
    public void setNote(long caseId, long id, String note) throws SQLException {
        transaction(c -> { if (update(c, "UPDATE events SET note=? WHERE case_id=? AND id=?", note, caseId, id) != 1)
            throw new SQLException("Event not found."); return null; });
    }
    public void setFlag(Connection c, long caseId, long id, boolean flagged) throws SQLException {
        if (update(c, "UPDATE events SET ioc_flag=? WHERE case_id=? AND id=?", flagged, caseId, id) != 1)
            throw new SQLException("Event not found.");
    }
}

