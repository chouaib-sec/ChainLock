package com.chainlock.ui;

import com.chainlock.db.*;
import com.chainlock.service.*;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.scene.transform.Scale;
import javafx.util.Duration;
import java.sql.SQLException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class BoardView extends VBox {
    private final AppShell shell;
    private final long caseId;
    private final List<BoardModelBuilder.Card> models;
    private final List<EventCard> cards = new ArrayList<>();
    private final BoardCanvas board;
    private final DetailPanel detail;
    private int selected;
    public BoardView(AppShell shell, long id) throws SQLException {
        this.shell = shell; caseId = id;
        setPadding(new Insets(34, 34, 30, 34)); setSpacing(24);
        models = new BoardModelBuilder().build(new FindingDao(shell.db).list(id),
            new EventDao(shell.db).list(id), new EvidenceDao(shell.db).list(id));
        selected = 0;
        for (int i = 0; i < models.size(); i++)
            if (models.get(i).kind() == BoardModelBuilder.Kind.NEW_ACCOUNT) { selected = i; break; }
        board = new BoardCanvas();
        VBox.setVgrow(board, Priority.ALWAYS);
        detail = new DetailPanel(shell, caseId);
        getChildren().addAll(board, detail);
        if (!models.isEmpty()) select(selected);
        else detail.empty();
    }
    private void select(int index) {
        selected = index;
        for (int i = 0; i < cards.size(); i++) cards.get(i).selected(i == index);
        detail.show(models.get(index), index, models.size());
    }
    private final class BoardCanvas extends Pane {
        private final DotGridCanvas dots = new DotGridCanvas();
        private final Group content = new Group();
        private final Scale scale = new Scale(1, 1, 0, 0);
        private final StringLayer strings;
        private final double designWidth;
        private final double designHeight = 340;
        private double zoom = 1, panX, panY, dragX, dragY;
        private boolean dragging;
        private final HBox controls;
        private final Button replay = new Button("▷  Replay");
        private Animation animation;
        BoardCanvas() {
            getStyleClass().add("board-surface");
            setMinHeight(280); setPrefHeight(440);
            var clip = new Rectangle(); clip.widthProperty().bind(widthProperty());
            clip.heightProperty().bind(heightProperty()); clip.setArcWidth(32); clip.setArcHeight(32);
            setClip(clip);
            dots.setManaged(false); content.setManaged(false);
            content.getTransforms().add(scale);
            List<Point2D> pins = new ArrayList<>();
            Group pinLayer = new Group();
            designWidth = Math.max(1120, 80 + models.size() * 270);
            for (int i = 0; i < models.size(); i++) {
                final int index = i;
                var card = new EventCard(models.get(i), i, () -> select(index));
                double x = 58 + i * 270;
                double y = new double[]{62, 90, 56, 90}[i % 4];
                card.relocate(x, y); cards.add(card);
                Point2D p = card.localToParent(EventCard.W / 2, 0);
                pins.add(p);
                var pin = pin(); pin.setLayoutX(p.getX()); pin.setLayoutY(p.getY());
                pinLayer.getChildren().add(pin);
            }
            strings = new StringLayer(pins, models);
            content.getChildren().add(strings);
            content.getChildren().addAll(cards);
            content.getChildren().add(pinLayer);
            replay.getStyleClass().add("board-tool"); replay.setOnAction(e -> {
                if (animation != null && animation.getStatus() == Animation.Status.RUNNING) stopReplay();
                else replay();
            });
            replay.setDisable(shell.reduceAnimations() || cards.isEmpty());
            var minus = new Button("−"); var plus = new Button("+"); var fit = new Button("⛶");
            var note = new Button("✎  + Note");
            for (Button b : List.of(minus, plus, fit, note)) b.getStyleClass().add("flat-tool");
            minus.setAccessibleText("Zoom out"); plus.setAccessibleText("Zoom in"); fit.setAccessibleText("Fit to screen");
            minus.setOnAction(e -> zoom(.8)); plus.setOnAction(e -> zoom(1.25));
            fit.setOnAction(e -> { zoom = 1; panX = panY = 0; requestLayout(); });
            note.setOnAction(e -> { if (!models.isEmpty()) detail.note(); });
            note.setDisable(models.isEmpty());
            controls = new HBox(2, minus, plus, fit, new Separator(Orientation.VERTICAL), note);
            controls.setAlignment(Pos.CENTER); controls.getStyleClass().add("board-controls");
            replay.setManaged(false); controls.setManaged(false);
            getChildren().addAll(dots, content, replay, controls);
            try {
                if (shell.custody.verifyChain(caseId).status() == CustodyService.Status.BROKEN) {
                    var warning = UiKit.pill("Chain broken", "coral");
                    warning.setLayoutX(100); warning.setLayoutY(14); getChildren().add(warning);
                }
            } catch (SQLException e) { shell.error(e); }
            if (models.isEmpty()) {
                var empty = new Label("Run analysis to populate the Board.");
                empty.getStyleClass().add("board-empty"); empty.setLayoutX(32); empty.setLayoutY(80);
                getChildren().add(empty);
            }
            setOnScroll(e -> { zoom(e.getDeltaY() > 0 ? 1.1 : 1 / 1.1); e.consume(); });
            setOnMousePressed(e -> {
                if (e.getTarget() == this || e.getTarget() == dots) {
                    dragging = true; dragX = e.getSceneX() - panX; dragY = e.getSceneY() - panY;
                }
            });
            setOnMouseDragged(e -> {
                if (dragging) { panX = e.getSceneX() - dragX; panY = e.getSceneY() - dragY; requestLayout(); }
            });
            setOnMouseReleased(e -> dragging = false);
        }
        private Group pin() {
            var stem = new Line(-4, 8, 1, -1); stem.setStroke(Color.web("#8C302A")); stem.setStrokeWidth(3);
            var base = new Circle(-2, 2, 6, Color.web("#BB352A"));
            var head = new Circle(3, -7, 6, Color.web("#D94B3A"));
            var pin = new Group(stem, base, head); pin.setMouseTransparent(true); return pin;
        }
        private void zoom(double factor) { zoom = Math.max(.45, Math.min(3, zoom * factor)); requestLayout(); }
        @Override protected void layoutChildren() {
            double w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            if (dots.getWidth() != w || dots.getHeight() != h) dots.resizeGrid(w, h);
            double fit = Math.min((w - 44) / designWidth, (h - 64) / designHeight);
            double s = Math.max(.1, fit) * zoom;
            scale.setX(s); scale.setY(s);
            content.setLayoutX((w - designWidth * s) / 2 + panX);
            content.setLayoutY((h - designHeight * s) / 2 - 38 + panY);
            replay.autosize(); replay.relocate(16, 14);
            controls.autosize(); controls.relocate(w - controls.getWidth() - 16, h - controls.getHeight() - 16);
        }
        private void replay() {
            stopReplay();
            if (shell.reduceAnimations()) return;
            var sequence = new SequentialTransition();
            for (int i = 0; i < cards.size(); i++) {
                EventCard card = cards.get(i); card.setOpacity(0); card.setTranslateY(10);
                var fade = new FadeTransition(Duration.millis(230), card); fade.setToValue(1);
                var slide = new TranslateTransition(Duration.millis(230), card); slide.setToY(0);
                sequence.getChildren().add(new ParallelTransition(fade, slide));
                if (i < strings.links().size()) {
                    var link = strings.links().get(i);
                    link.curve().getStrokeDashArray().setAll(500.0, 500.0);
                    link.curve().setStrokeDashOffset(500); link.pill().setOpacity(0);
                    long minutes = Math.max(1, BoardModelBuilder.deltaMinutes(models.get(i).time(), models.get(i + 1).time()));
                    var draw = new Timeline(new KeyFrame(Duration.ZERO, new KeyValue(link.curve().strokeDashOffsetProperty(), 500)),
                        new KeyFrame(Duration.seconds(minutes), new KeyValue(link.curve().strokeDashOffsetProperty(), 0,
                            javafx.animation.Interpolator.LINEAR)));
                    draw.setOnFinished(e -> { link.curve().getStrokeDashArray().clear(); link.pill().setOpacity(1); });
                    sequence.getChildren().add(draw);
                }
            }
            animation = sequence;
            replay.setText("■  Stop");
            sequence.setOnFinished(e -> stopReplay());
            sequence.play();
        }
        private void stopReplay() {
            if (animation != null) { animation.stop(); animation = null; }
            cards.forEach(c -> { c.setOpacity(1); c.setTranslateY(0); });
            strings.links().forEach(link -> {
                link.curve().getStrokeDashArray().clear();
                link.curve().setStrokeDashOffset(0);
                link.pill().setOpacity(1);
            });
            replay.setText("▷  Replay");
        }
    }
}
