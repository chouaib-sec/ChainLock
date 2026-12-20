package com.chainlock.service;

import com.chainlock.db.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.sql.SQLException;
import java.time.Instant;

public final class DemoDataService {
    private static final String KEY = "midnight-intrusion-v1";
    public static final Instant FILE_TIME = Instant.parse("2026-12-20T02:21:00Z");
    private final Database db;
    private final EvidenceService evidence;
    private final LogImportService logs;
    private final Path demoDirectory;
    private final CustodyService custody;
    public DemoDataService(Database db, EvidenceService evidence, LogImportService logs) {
        this(db, evidence, logs, Path.of(System.getProperty("user.home"), ".chainlock", "demo"));
    }
    public DemoDataService(Database db, EvidenceService evidence, LogImportService logs, Path demoDirectory) {
        this.db = db; this.evidence = evidence; this.logs = logs; this.demoDirectory = demoDirectory;
        this.custody = new CustodyService(db, new HashService());
    }
    public synchronized long load() throws IOException, SQLException {
        long id = new CaseDao(db).getOrCreateDemo(KEY, "Case 001: The midnight intrusion",
            "Bundled Windows security log exercise.", "Demo investigator", Instant.now());
        Path directory = demoDirectory.toAbsolutePath().normalize().resolve(Long.toString(id));
        Files.createDirectories(directory);
        String[] names = {"secret_plan.txt", "logs.csv", "svc_backup_setup.ps1"};
        Instant[] times = {FILE_TIME, Instant.parse("2026-12-20T01:00:00Z"), Instant.parse("2026-12-20T02:19:00Z")};
        for (int i = 0; i < names.length; i++) {
            Path file = directory.resolve(names[i]);
            boolean registered = new EvidenceDao(db).list(id).stream().anyMatch(e -> e.path().equals(file.toString()));
            if (registered) continue;
            if (Files.notExists(file)) {
                try (InputStream in = resource(names[i])) { Files.copy(in, file); }
                Files.setLastModifiedTime(file, FileTime.from(times[i]));
            } else if (!Files.getLastModifiedTime(file).toInstant().equals(times[i])) {
                throw new IOException("Demo file already exists with a different timestamp: " + file);
            }
            String actor = i == 1 ? "a.benali" : "Demo investigator";
            long evidenceId = evidence.add(id, file, actor, n -> {});
            if (evidence.verify(id, evidenceId, actor, n -> {}) != EvidenceService.Result.PASS)
                throw new IOException("Demo evidence could not be verified.");
        }
        if (new CustodyDao(db).list(id).stream().noneMatch(e -> e.action().equals("EXPORTED")))
            custody.record(id, null, "EXPORTED", "Demo investigator (simulated report export)");
        try (Reader reader = new InputStreamReader(resource("logs.csv"), StandardCharsets.UTF_8)) {
            logs.importCsv(id, reader);
        }
        return id;
    }
    private static InputStream resource(String name) throws IOException {
        InputStream in = DemoDataService.class.getResourceAsStream("/sample-data/" + name);
        if (in == null) throw new FileNotFoundException("Missing bundled demo resource: " + name);
        return in;
    }
}
