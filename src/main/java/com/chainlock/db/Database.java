package com.chainlock.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database {
    private final String url;
    public Database(Path file) throws IOException, SQLException {
        Path absolute = file.toAbsolutePath().normalize();
        Files.createDirectories(absolute.getParent());
        url = "jdbc:sqlite:" + absolute;
        migrate();
    }
    public static Path defaultPath() {
        return Path.of(System.getProperty("chainlock.db",
            Path.of(System.getProperty("user.home"), ".chainlock", "chainlock.db").toString()));
    }
    public Connection open() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("PRAGMA busy_timeout=5000");
        } catch (SQLException e) { c.close(); throw e; }
        return c;
    }
    private void migrate() throws SQLException {
        try (Connection c = open(); Statement s = c.createStatement()) {
            int version;
            try (var rs = s.executeQuery("PRAGMA user_version")) { rs.next(); version = rs.getInt(1); }
            if (version > 5) throw new SQLException("Database was created by a newer ChainLock version.");
            if (version == 5) return;
            c.setAutoCommit(false);
            try {
                if (version == 0) for (String sql : SCHEMA) s.execute(sql);
                s.execute("CREATE UNIQUE INDEX IF NOT EXISTS events_import_key ON events(case_id,line_hash,timestamp_utc,event_id)");
                s.execute("CREATE TABLE IF NOT EXISTS demo_cases (demo_key TEXT PRIMARY KEY, case_id INTEGER NOT NULL UNIQUE REFERENCES cases(id) ON DELETE CASCADE)");
                if (version < 3) s.execute("ALTER TABLE findings ADD COLUMN related_evidence_id INTEGER");
                if (version < 4) {
                    s.execute("ALTER TABLE evidence ADD COLUMN note TEXT NOT NULL DEFAULT ''");
                    s.execute("ALTER TABLE evidence ADD COLUMN ioc_flag INTEGER NOT NULL DEFAULT 0");
                }
                s.execute("CREATE TABLE IF NOT EXISTS demo_tamper_backup (case_id INTEGER PRIMARY KEY REFERENCES cases(id) ON DELETE CASCADE, row_id INTEGER NOT NULL, original_actor TEXT NOT NULL, changed_actor TEXT NOT NULL)");
                s.execute("PRAGMA user_version=5");
                c.commit();
            } catch (SQLException e) { c.rollback(); throw e; }
        }
    }
    private static final String[] SCHEMA = {
        """
        CREATE TABLE cases(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,
          description TEXT NOT NULL, investigator TEXT NOT NULL, created_at TEXT NOT NULL)
        """,
        """
        CREATE TABLE evidence(id INTEGER PRIMARY KEY AUTOINCREMENT, case_id INTEGER NOT NULL REFERENCES cases(id) ON DELETE CASCADE,
          file_name TEXT NOT NULL, path TEXT NOT NULL, size INTEGER NOT NULL CHECK(size>=0), sha256 TEXT NOT NULL,
          created TEXT, modified TEXT, added_at TEXT NOT NULL, metadata TEXT NOT NULL DEFAULT '',
          verification_status TEXT NOT NULL DEFAULT 'UNCHECKED' CHECK(verification_status IN ('UNCHECKED','PASS','FAIL')))
        """,
        """
        CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT, case_id INTEGER NOT NULL REFERENCES cases(id) ON DELETE CASCADE,
          timestamp_utc TEXT NOT NULL, event_id INTEGER NOT NULL, source TEXT NOT NULL, username TEXT NOT NULL,
          description TEXT NOT NULL, raw_line TEXT NOT NULL, line_hash TEXT NOT NULL,
          ioc_flag INTEGER NOT NULL DEFAULT 0 CHECK(ioc_flag IN (0,1)), note TEXT NOT NULL DEFAULT '',
          system TEXT NOT NULL DEFAULT '')
        """,
        """
        CREATE TABLE findings(id INTEGER PRIMARY KEY AUTOINCREMENT, case_id INTEGER NOT NULL REFERENCES cases(id) ON DELETE CASCADE,
          rule_name TEXT NOT NULL, severity TEXT NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL,
          board_note TEXT NOT NULL, related_event_ids TEXT NOT NULL, related_time TEXT NOT NULL)
        """,
        """
        CREATE TABLE custody_log(id INTEGER PRIMARY KEY AUTOINCREMENT, case_id INTEGER NOT NULL REFERENCES cases(id) ON DELETE CASCADE,
          evidence_id INTEGER, action TEXT NOT NULL, actor TEXT NOT NULL, timestamp_utc TEXT NOT NULL,
          prev_hash TEXT NOT NULL, entry_hash TEXT NOT NULL)
        """,
        """
        CREATE TABLE custody_heads(case_id INTEGER PRIMARY KEY REFERENCES cases(id) ON DELETE CASCADE,
          entry_count INTEGER NOT NULL, head_hash TEXT NOT NULL)
        """,
        "CREATE INDEX events_case_time ON events(case_id,timestamp_utc,id)",
        "CREATE INDEX evidence_case ON evidence(case_id,id)",
        "CREATE INDEX findings_case ON findings(case_id,related_time,id)",
        "CREATE INDEX custody_case ON custody_log(case_id,id)"
    };
}

