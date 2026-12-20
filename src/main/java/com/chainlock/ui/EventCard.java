package com.chainlock.ui;

import com.chainlock.service.BoardModelBuilder.*;
import com.chainlock.ui.theme.FontRegistry;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.feather.Feather;

public final class EventCard extends Pane {
    public static final double W = 206, H = 220;
    private final Label selected = new Label("SELECTED");
    public final Card model;
    public EventCard(Card c, int index, Runnable select) {
        model = c;
        setPrefSize(W, H); setMinSize(W, H); setMaxSize(W, H); resize(W, H);
        getStyleClass().add("event-card");
        setRotate(new double[]{-3, 2, 0, 3}[index % 4]);
        setFocusTraversable(true); setAccessibleText(c.title());
        setOnMouseClicked(e -> select.run());
        setOnKeyPressed(e -> { if (e.getCode() == javafx.scene.input.KeyCode.ENTER ||
                e.getCode() == javafx.scene.input.KeyCode.SPACE) { select.run(); e.consume(); } });
        var icon = new FontIcon(switch (c.kind()) {
            case FAILED_LOGINS -> Feather.USER_X;
            case LOGIN -> Feather.LOG_IN;
            case NEW_ACCOUNT -> Feather.USER_PLUS;
            case FILE -> Feather.FILE_TEXT;
            default -> Feather.ACTIVITY;
        });
        icon.setIconSize(25);
        var tile = new StackPane(icon);
        tile.getStyleClass().addAll("icon-tile", "tile-" + c.kind().name().toLowerCase(java.util.Locale.ROOT));
        tile.resizeRelocate(18, 24, 50, 50);
        tile.setPrefSize(50, 50); tile.setMaxSize(50, 50); tile.setMinSize(50, 50);
        var dot = new Circle(4, Color.web(c.verified() ? "#258663" : "#D94B3A"));
        var time = new Label(java.time.format.DateTimeFormatter.ofPattern("HH:mm").withZone(java.time.ZoneOffset.UTC).format(c.time()));
        var stamp = new HBox(6, dot, time); stamp.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        stamp.getStyleClass().add("card-time"); stamp.relocate(18, 88);
        var source = new Label(c.source().contains("Security") ? "Security" : c.source());
        source.setGraphic(UiKit.icon(Feather.SHIELD, 10));
        source.getStyleClass().add("source-chip"); source.setMaxWidth(95);
        source.relocate(18, 194);
        var title = new Label(c.title()); title.getStyleClass().add("card-title");
        title.setMaxWidth(W - 32); title.relocate(18, 111);
        var sub = new Label(c.subtitle()); sub.getStyleClass().add("card-subtitle");
        sub.setMaxWidth(W - 32); sub.setTextOverrun(OverrunStyle.ELLIPSIS);
        sub.relocate(18, 142); Tooltip.install(sub, new Tooltip(c.subtitle()));
        var note = new Label(c.note()); note.getStyleClass().add("hand-note");
        note.setFont(Font.font(FontRegistry.face("Caveat-Medium"), 22));
        note.setRotate(-5); note.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        note.setPrefWidth(W - 36); note.setMinWidth(W - 36); note.relocate(18, 163);
        selected.getStyleClass().add("selected-chip"); selected.relocate(112, 10); selected.setVisible(false);
        getChildren().addAll(tile, stamp, source, title, sub, note, selected);
    }
    public void selected(boolean value) {
        getStyleClass().remove("selected-card");
        if (value) getStyleClass().add("selected-card");
        selected.setVisible(value);
    }
}

