package com.chainlock.service;

import com.chainlock.db.*;
import java.sql.*;

public final class ReviewService {
    public record State(String note, boolean flagged) {}
    private final Database db;
    private final EventDao events;
    private final EvidenceDao files;
    private final CustodyService custody;
    public ReviewService(Database db, CustodyService custody) {
        this.db = db; this.events = new EventDao(db); this.files = new EvidenceDao(db); this.custody = custody;
    }
    public State state(long caseId, Long fileId, long eventId) throws SQLException {
        if (fileId != null) {
            var r = files.review(caseId, fileId); return new State(r.note(), r.flagged());
        }
        var e = events.find(caseId, eventId).orElseThrow(() -> new SQLException("Event not found."));
        return new State(e.note(), e.iocFlag());
    }
    public void note(long caseId, Long fileId, long eventId, String note) throws SQLException {
        if (fileId == null) { events.setNote(caseId, eventId, note); return; }
        State s = state(caseId, fileId, eventId);
        try (var c = db.open()) { files.setReview(c, caseId, fileId, note, s.flagged()); }
    }
    public void flag(long caseId, Long fileId, long eventId, boolean flagged, String actor) throws SQLException {
        State s = state(caseId, fileId, eventId);
        try (var c = db.open()) {
            c.setAutoCommit(false);
            try {
                if (fileId == null) events.setFlag(c, caseId, eventId, flagged);
                else files.setReview(c, caseId, fileId, s.note(), flagged);
                custody.append(c, caseId, fileId, "FLAGGED", actor);
                c.commit();
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
}
