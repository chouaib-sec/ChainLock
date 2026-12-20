package com.chainlock.service;
import com.chainlock.db.*;
import com.chainlock.model.*;
import java.sql.SQLException;
import java.util.List;

public final class AnalysisService {
    private final EventDao events;
    private final EvidenceDao evidence;
    private final FindingDao findings;
    private final DetectionEngine engine = new DetectionEngine();
    public AnalysisService(Database db) {
        events = new EventDao(db); evidence = new EvidenceDao(db); findings = new FindingDao(db);
    }
    public List<Finding> run(long caseId) throws SQLException {
        var result = engine.analyze(events.list(caseId), evidence.list(caseId));
        findings.replace(caseId, result);
        return findings.list(caseId);
    }
}

