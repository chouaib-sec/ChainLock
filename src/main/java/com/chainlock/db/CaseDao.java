package com.chainlock.db;
import com.chainlock.model.Case;
import java.sql.*;
import java.time.Instant;
import java.util.*;

public final class CaseDao extends DaoSupport {
    public CaseDao(Database db) { super(db); }
    private static Case map(ResultSet r) throws SQLException {
        return new Case(r.getLong("id"), r.getString("name"), r.getString("description"),
            r.getString("investigator"), DbTime.read(r.getString("created_at")));
    }
    public long create(String name, String description, String investigator, Instant created) throws SQLException {
        if (name == null || name.isBlank() || investigator == null || investigator.isBlank() || created == null)
            throw new IllegalArgumentException("Name, investigator and creation time are required.");
        return transaction(c -> insert(c, "INSERT INTO cases(name,description,investigator,created_at) VALUES(?,?,?,?)",
            name.strip(), Objects.requireNonNullElse(description, ""), investigator.strip(), DbTime.write(created)));
    }
    public List<Case> list() throws SQLException { return read(c -> query(c, "SELECT * FROM cases ORDER BY id", CaseDao::map)); }
    public Optional<Case> find(long id) throws SQLException {
        return read(c -> query(c, "SELECT * FROM cases WHERE id=?", CaseDao::map, id).stream().findFirst());
    }
    public boolean delete(long id) throws SQLException {
        return transaction(c -> update(c, "DELETE FROM cases WHERE id=?", id) == 1);
    }
    public long getOrCreateDemo(String key, String name, String description, String investigator, Instant created) throws SQLException {
        return transaction(c -> {
            var existing = query(c, "SELECT case_id FROM demo_cases WHERE demo_key=?", r -> r.getLong(1), key);
            if (!existing.isEmpty()) return existing.getFirst();
            long id = insert(c, "INSERT INTO cases(name,description,investigator,created_at) VALUES(?,?,?,?)",
                name, description, investigator, DbTime.write(created));
            update(c, "INSERT INTO demo_cases(demo_key,case_id) VALUES(?,?)", key, id);
            return id;
        });
    }
}

