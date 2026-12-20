package com.chainlock.ui;

import com.chainlock.db.*;
import com.chainlock.service.*;
import javafx.animation.PauseTransition;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import java.sql.SQLException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class DetailPanel extends HBox {
    private final AppShell shell;
    private final long caseId;
    private final ReviewService reviews;
    private BoardModelBuilder.Card card;
    private final Label toast = new Label();
    private final PauseTransition hide = new PauseTransition(Duration.seconds(2));
    public DetailPanel(AppShell shell, long id) {
        this.shell = shell; caseId = id;
        reviews = new ReviewService(shell.db, shell.custody);
        getStyleClass().add("detail-panel"); setSpacing(20); setAlignment(Pos.CENTER_LEFT);
        setMinHeight(132); hide.setOnFinished(e -> toast.setText(""));
    }
    public void empty() { getChildren().setAll(new Label("Select an event to inspect its evidence.")); }
    public void show(BoardModelBuilder.Card model, int index, int count) {
        card = model;
        getChildren().clear();
        var heading = new Label(String.format(Locale.ROOT, "SELECTED EVENT: %02d / %s", index + 1,
            model.kind().name().replace('_', ' ')));
        heading.getStyleClass().add("detail-chip");
        var time = new Label(DateTimeFormatter.ofPattern("HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC).format(model.time()));
        time.getStyleClass().add("mono-muted");
        var header = new HBox(12, heading, time); header.setAlignment(Pos.CENTER_LEFT);
        var summary = new Label(model.summary()); summary.setWrapText(true); summary.getStyleClass().add("detail-summary");
        var raw = new Button("▤  View raw log");
        raw.setDisable(model.eventIds().isEmpty()); raw.setOnAction(e -> rawLog());
        var copy = new Button("▧  Copy SHA-256"); copy.setOnAction(e -> copyHash());
        var flag = new Button();
        var actions = new HBox(8, raw, copy, flag, toast); actions.setAlignment(Pos.CENTER_LEFT);
        for (Button b : new Button[]{raw, copy, flag}) b.getStyleClass().add("detail-button");
        try {
            var state = state();
            flag.setText(state.flagged() ? "⚑  Flagged as IOC" : "⚐  Flag as IOC");
            flag.setOnAction(e -> {
                try {
                    reviews.flag(caseId, card.evidenceId(), eventId(), !state.flagged(), "Investigator");
                    shell.refreshStatus();
                    show(card, index, count);
                } catch (SQLException ex) { shell.error(ex); }
            });
        } catch (SQLException e) { flag.setText("Flag as IOC"); flag.setDisable(true); }
        toast.getStyleClass().add("mono-muted");
        var left = new VBox(7, header, summary, actions); HBox.setHgrow(left, Priority.ALWAYS);
        left.setMinWidth(0);
        var divider = new Region(); divider.getStyleClass().add("divider"); divider.setMinSize(1, 92);
        String hash = model.hash();
        var hashValue = new Label("sha256: " + (hash.length() > 18 ? hash.substring(0, 10) + "..." + hash.substring(hash.length()-4) : hash));
        Tooltip.install(hashValue, new Tooltip(hash));
        var badge = new Label(model.verified() ? "●  hash verified" : "●  hash unverified");
        badge.getStyleClass().add(model.verified() ? "verified-badge" : "unverified-badge");
        var hashRow = new HBox(8, key("HASH"), hashValue, badge); hashRow.setAlignment(Pos.CENTER_LEFT);
        var meta = new VBox(7, hashRow, new HBox(8, key("ACTOR"), new Label(model.actor())),
            new HBox(8, key("SYSTEM"), new Label(model.system().isBlank() ? "unknown" : model.system())));
        meta.getStyleClass().add("metadata-block");
        getChildren().addAll(left, divider, meta);
    }
    private Label key(String s) { var l = new Label(s + ":"); l.setMinWidth(54); return l; }
    private long eventId() { return card.eventIds().isEmpty() ? 0 : card.eventIds().getFirst(); }
    private ReviewService.State state() throws SQLException { return reviews.state(caseId, card.evidenceId(), eventId()); }
    private void rawLog() {
        try {
            String raw = new EventDao(shell.db).find(caseId, eventId()).orElseThrow().rawLine();
            var area = new TextArea(raw); area.setEditable(false); area.setWrapText(true);
            area.setStyle("-fx-font-family: 'Consolas', monospace;");
            var dialog = new Dialog<Void>(); dialog.setTitle("Raw log");
            dialog.getDialogPane().setContent(area); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialog.showAndWait();
        } catch (Exception e) { shell.error(e); }
    }
    private void copyHash() {
        var data = new ClipboardContent(); data.putString(card.hash());
        if (Clipboard.getSystemClipboard().setContent(data)) {
            toast.setText("Copied"); hide.playFromStart();
        }
    }
    public void note() {
        if (card == null) return;
        try {
            var dialog = new TextInputDialog(state().note()); dialog.setTitle("Investigator note");
            dialog.setHeaderText("Note for " + card.title()); dialog.setContentText("Note");
            var value = dialog.showAndWait();
            if (value.isPresent()) {
                reviews.note(caseId, card.evidenceId(), eventId(), value.get());
                toast.setText("Note saved"); hide.playFromStart();
            }
        } catch (SQLException e) { shell.error(e); }
    }
}
