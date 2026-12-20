package com.chainlock.ui;

import com.chainlock.db.*;
import com.chainlock.model.*;
import com.chainlock.service.*;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import java.io.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public final class AppShell extends BorderPane {
    final Database db;
    final HashService hashes = new HashService();
    final CustodyService custody;
    final EvidenceService evidence;
    final LogImportService logs;
    final DemoDataService demo;
    final AnalysisService analysis;
    private final TopBar top;
    private final Label busy = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final HBox progress = new HBox(8, spinner, busy);
    private Long caseId;
    private String tab = "Board";
    private boolean working;
    private boolean reduceAnimations;
    public boolean reduceAnimations() { return reduceAnimations; }
    public void setReduceAnimations(boolean value) { reduceAnimations = value; }
    public AppShell(Database db) throws SQLException {
        this.db = db;
        custody = new CustodyService(db, hashes);
        evidence = new EvidenceService(db, hashes, new FileAnalyzer(hashes), custody);
        logs = new LogImportService(db, hashes);
        demo = new DemoDataService(db, evidence, logs);
        analysis = new AnalysisService(db);
        getStyleClass().add("app-root");
        top = new TopBar(this); setTop(top);
        spinner.setMaxSize(18, 18); progress.setAlignment(Pos.CENTER_LEFT);
        progress.getStyleClass().add("progress-bar"); progress.setVisible(false); progress.setManaged(false);
        setBottom(progress);
        var cases = new CaseDao(db).list();
        if (!cases.isEmpty()) caseId = cases.getFirst().id();
        refresh();
    }
    public Long currentCase() { return caseId; }
    public void openCase(long id) throws SQLException { caseId = id; tab = "Board"; refresh(); }
    public void showTab(String name) {
        tab = name; top.selectTab(name);
        try {
            refresh();
            if (name.equals("Board") && !reduceAnimations && getCenter() instanceof BoardView board) UiKit.enter(board,0,false);
        } catch (SQLException e) { error(e); }
    }
    public void refresh() throws SQLException {
        var c = caseId == null ? Optional.<Case>empty() : new CaseDao(db).find(caseId);
        if (c.isEmpty()) caseId = null;
        var links = caseId == null ? List.<CustodyEntry>of() : new CustodyDao(db).list(caseId);
        top.update(c.map(Case::name).orElse(null), caseId == null ? null : custody.verifyChain(caseId),
            links.isEmpty() ? null : links.getLast().timestamp());
        if (caseId == null) { setCenter(empty()); return; }
        long id = caseId;
        switch (tab) {
            case "Board" -> setCenter(new BoardView(this, id));
            case "Evidence" -> setCenter(new EvidencePage(this, id));
            case "Chain" -> setCenter(new ChainPage(this, id));
        }
    }
    public void refreshStatus() throws SQLException {
        if (caseId == null) return;
        var c = new CaseDao(db).find(caseId).orElseThrow();
        var links = new CustodyDao(db).list(caseId);
        top.update(c.name(), custody.verifyChain(caseId), links.isEmpty() ? null : links.getLast().timestamp());
    }
    public void screenshotState(String state) {
        try {
            switch (state) {
                case "drawer" -> { showTab("Evidence"); ((EvidencePage)getCenter()).drawerFirst(); }
                case "lab" -> { showTab("Evidence"); ((EvidencePage)getCenter()).labFirst(); }
                case "intact" -> showTab("Chain");
                case "seal" -> { showTab("Chain"); ((ChainPage)getCenter()).scrollToSeal(); }
                case "broken" -> { new DemoTamperService(db).simulate(caseId); showTab("Chain"); }
                case "restore" -> { new DemoTamperService(db).restore(caseId); refreshStatus(); }
            }
        } catch (Exception e) { error(e); }
    }
    private Node empty() {
        var title = new Label("Start an investigation"); title.getStyleClass().add("empty-title");
        var subtitle = new Label("Create a case or explore the bundled midnight intrusion.");
        subtitle.getStyleClass().add("muted");
        var create = new Button("Create case"); create.setOnAction(e -> action("New case"));
        var load = new Button("Load demo case"); load.getStyleClass().add("primary-button"); load.setOnAction(e -> loadDemo());
        var buttons = new HBox(10, create, load); buttons.setAlignment(Pos.CENTER);
        var box = new VBox(16, title, subtitle, buttons); box.setAlignment(Pos.CENTER); return box;
    }
    public void loadDemo() {
        task("Loading demo case", () -> { long id = demo.load(); analysis.run(id); return id; },
            id -> { caseId = id; tab = "Board"; reload(); });
    }
    public void action(String action) {
        if (working) return;
        try {
            switch (action) {
                case "New case" -> createCase();
                case "Open case" -> chooseCase();
                case "Add evidence" -> {
                    if (caseId == null) return;
                    File file = new FileChooser().showOpenDialog(window());
                    if (file != null) { long id = caseId; task("Adding evidence", () -> evidence.add(id, file.toPath(), "Investigator", n -> {}), x -> reload()); }
                }
                case "Import logs" -> {
                    if (caseId == null) return;
                    File file = new FileChooser().showOpenDialog(window());
                    if (file != null) { long id = caseId; task("Importing logs", () -> logs.importCsv(id, file.toPath()),
                        r -> { info("Import", r.imported() + " imported, " + r.duplicates() + " duplicates, " + r.skipped() + " skipped.\n" + String.join("\n", r.reasons())); reload(); }); }
                }
                case "Run analysis" -> { if (caseId != null) { long id = caseId; task("Analyzing case", () -> analysis.run(id), x -> { tab = "Board"; reload(); }); } }
                case "Verify chain" -> { if (caseId != null) { long id = caseId; task("Verifying chain", () -> custody.verifyChain(id),
                    r -> { info("Chain verification", r.status() + (r.firstBadIndex() == 0 ? "" : " at link " + r.firstBadIndex())); reload(); }); } }
                case "Export PDF report" -> {
                    if (caseId == null) { info("Report", "Open a case first."); return; }
                    var chooser = new FileChooser();
                    chooser.setTitle("Export PDF report");
                    chooser.setInitialFileName("chainlock-report.pdf");
                    chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF report", "*.pdf"));
                    File file = chooser.showSaveDialog(window());
                    if (file != null) {
                        long id = caseId;
                        task("Exporting PDF report", () -> {
                            new ReportService(db, custody).export(id, file.toPath(), "Investigator");
                            return file.toPath();
                        }, path -> { try { refreshStatus(); } catch (SQLException e) { error(e); }
                            info("Report exported", path.toString()); });
                    }
                }
                case "Simulate tampering (edit row 3)" -> {
                    if (caseId != null) { new DemoTamperService(db).simulate(caseId); tab = "Chain"; top.selectTab(tab); refresh(); }
                }
                case "Restore original" -> {
                    if (caseId != null) { new DemoTamperService(db).restore(caseId); tab = "Chain"; top.selectTab(tab); refresh(); }
                }
            }
        } catch (Exception e) { error(e); }
    }
    private void createCase() throws SQLException {
        var name = new TextInputDialog(); name.setTitle("Create case"); name.setHeaderText("Case name");
        var n = name.showAndWait(); if (n.isEmpty() || n.get().isBlank()) return;
        var actor = new TextInputDialog(System.getProperty("user.name", "Investigator"));
        actor.setTitle("Create case"); actor.setHeaderText("Investigator");
        var a = actor.showAndWait(); if (a.isEmpty() || a.get().isBlank()) return;
        openCase(new CaseDao(db).create(n.get(), "", a.get(), Instant.now()));
    }
    private void chooseCase() throws SQLException {
        var list = new CaseDao(db).list();
        if (list.isEmpty()) { info("Open case", "No cases exist yet."); return; }
        var choices = list.stream().map(c -> c.id() + " · " + c.name()).toList();
        var dialog = new ChoiceDialog<>(choices.getFirst(), choices);
        dialog.setTitle("Open case"); dialog.setHeaderText("Select a case");
        var selected = dialog.showAndWait();
        if (selected.isPresent()) openCase(Long.parseLong(selected.get().split(" · ")[0]));
    }
    Node evidencePane(long id) throws SQLException {
        var box = new VBox(12); box.setPadding(new Insets(32));
        var heading = new Label("Evidence"); heading.getStyleClass().add("empty-title"); box.getChildren().add(heading);
        for (Evidence e : new EvidenceDao(db).list(id)) {
            var verify = new Button("Verify"); verify.setOnAction(x -> task("Verifying evidence",
                () -> evidence.verify(id, e.id(), "Investigator", n -> {}), r -> { info("Verification", r.name()); reload(); }));
            var card = new VBox(8, new Label(e.fileName()), new Label(e.sha256()), new Label(e.verificationStatus()), verify);
            card.getStyleClass().add("surface-card"); box.getChildren().add(card);
        }
        return new ScrollPane(box);
    }
    Node chainPane(long id) throws SQLException {
        var box = new VBox(12); box.setPadding(new Insets(32));
        var status = custody.verifyChain(id);
        var heading = new Label(status.status() == CustodyService.Status.INTACT ? "Sealed. All " + status.entryCount() + " links verified."
            : "Broken at link " + status.firstBadIndex()); heading.getStyleClass().add("empty-title");
        box.getChildren().add(heading);
        var verify = new Button("Verify chain"); verify.setOnAction(e -> action("Verify chain")); box.getChildren().add(verify);
        for (var link : new CustodyDao(db).list(id)) {
            var card = new Label(link.action() + "  ·  " + link.actor() + "  ·  " + link.entryHash().substring(0, 12));
            card.getStyleClass().add("surface-card"); box.getChildren().add(card);
        }
        return new ScrollPane(box);
    }
    public <T> void task(String message, Callable<T> work, Consumer<T> success) {
        task(message, work, success, e -> {});
    }
    public boolean isWorking() { return working; }
    public <T> void task(String message, Callable<T> work, Consumer<T> success, Consumer<Throwable> failure) {
        if (working) return;
        working = true; busy.setText(message); progress.setManaged(true); progress.setVisible(true);
        var task = new Task<T>() { protected T call() throws Exception { return work.call(); } };
        task.setOnSucceeded(e -> { finish(); success.accept(task.getValue()); });
        task.setOnFailed(e -> { finish(); failure.accept(task.getException()); error(task.getException()); });
        var thread = new Thread(task, "chainlock-worker"); thread.setDaemon(true); thread.start();
    }
    private void finish() { working = false; progress.setVisible(false); progress.setManaged(false); }
    public void reload() { try { refresh(); } catch (SQLException e) { error(e); } }
    private Window window() { return getScene() == null ? null : getScene().getWindow(); }
    public void info(String title, String message) {
        var alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setTitle(title); alert.setHeaderText(null); alert.showAndWait();
    }
    public void error(Throwable e) {
        var alert = new Alert(Alert.AlertType.ERROR, Objects.toString(e.getMessage(), "Operation failed."), ButtonType.OK);
        alert.setTitle("ChainLock"); alert.setHeaderText("Unable to complete operation"); alert.showAndWait();
    }
}

