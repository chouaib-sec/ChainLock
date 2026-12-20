package com.chainlock.db;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

abstract class DaoSupport {
    protected final Database db;
    DaoSupport(Database db) { this.db = db; }
    @FunctionalInterface interface Mapper<T> { T map(ResultSet rs) throws SQLException; }
    static PreparedStatement prepare(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement p = c.prepareStatement(sql);
        try {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            return p;
        } catch (SQLException e) { p.close(); throw e; }
    }
    static <T> List<T> query(Connection c, String sql, Mapper<T> mapper, Object... args) throws SQLException {
        try (var p = prepare(c, sql, args); var rs = p.executeQuery()) {
            List<T> rows = new ArrayList<>();
            while (rs.next()) rows.add(mapper.map(rs));
            return rows;
        }
    }
    static int update(Connection c, String sql, Object... args) throws SQLException {
        try (var p = prepare(c, sql, args)) { return p.executeUpdate(); }
    }
    static long insert(Connection c, String sql, Object... args) throws SQLException {
        update(c, sql, args);
        try (var p = prepare(c, "SELECT last_insert_rowid()"); var rs = p.executeQuery()) {
            if (!rs.next()) throw new SQLException("No inserted row ID");
            return rs.getLong(1);
        }
    }
    @FunctionalInterface interface Work<T> { T run(Connection c) throws SQLException; }
    protected <T> T read(Work<T> work) throws SQLException {
        try (var c = db.open()) { return work.run(c); }
    }
    protected <T> T transaction(Work<T> work) throws SQLException {
        try (var c = db.open()) {
            c.setAutoCommit(false);
            try { T result = work.run(c); c.commit(); return result; }
            catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
}

