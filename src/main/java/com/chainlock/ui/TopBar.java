package com.chainlock.ui;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.paint.Color;
import javafx.geometry.Pos;
import java.time.*;
import java.time.format.DateTimeFormatter;
import com.chainlock.service.CustodyService;
import com.chainlock.ui.theme.FontRegistry;
import javafx.scene.text.Font;

public final class TopBar extends HBox {
    private final Label title = new Label("No case selected");
    private final Label seal = new Label("◇  no case");
    private final Label sealedTime = new Label("");
    private final ToggleGroup group = new ToggleGroup();
    public void selectTab(String name) {
        group.getToggles().stream().filter(t -> ((ToggleButton)t).getText().equals(name))
            .findFirst().ifPresent(t -> t.setSelected(true));
    }
    public TopBar(AppShell shell) {
        getStyleClass().add("top-bar");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(18);
        var logo = new Pane();
        logo.setMinSize(28, 28); logo.setMaxSize(28, 28);
        Rectangle a = link("#D94B3A", 10, 2), b = link("#3D3A8C", 2, 10);
        logo.getChildren().addAll(b, a);
        var brand = new Label("ChainLock"); brand.getStyleClass().add("brand");
        var divider = new Region(); divider.getStyleClass().add("divider"); divider.setMinSize(1, 25);
        title.getStyleClass().add("case-title");
        title.setFont(Font.font(FontRegistry.face("Fraunces-Regular"), 22));
        title.setStyle("-fx-font-family: '" + FontRegistry.face("Fraunces-Regular") + "'; -fx-font-size: 22px;");
        var left = new HBox(12, logo, brand, divider, title); left.setAlignment(Pos.CENTER_LEFT);
        var tabs = new HBox(3); tabs.getStyleClass().add("tab-switcher"); tabs.setAlignment(Pos.CENTER);
        for (String name : new String[]{"Board", "Evidence", "Chain"}) {
            var tab = new ToggleButton(name); tab.setToggleGroup(group);
            tab.getStyleClass().add("tab-pill");
            tab.setOnAction(e -> { if (!tab.isSelected()) tab.setSelected(true); shell.showTab(name); });
            if (name.equals("Board")) tab.setSelected(true);
            tabs.getChildren().add(tab);
        }
        var status = new VBox(4, seal, sealedTime); status.setAlignment(Pos.CENTER);
        seal.getStyleClass().add("seal"); sealedTime.getStyleClass().add("mono-muted");
        var menu = new MenuButton("···"); menu.getStyleClass().add("more-button");
        for (String action : new String[]{"New case", "Open case", "Add evidence", "Import logs", "Run analysis", "Verify chain", "Export PDF report"}) {
            var item = new MenuItem(action); item.setOnAction(e -> shell.action(action)); menu.getItems().add(item);
        }
        var reduce = new CheckMenuItem("Reduce animations");
        reduce.selectedProperty().addListener((obs, old, value) -> shell.setReduceAnimations(value));
        menu.getItems().add(new SeparatorMenuItem());
        var tools = new Menu("Demo tools");
        for (String action : new String[]{"Simulate tampering (edit row 3)", "Restore original"}) {
            var item = new MenuItem(action); item.setOnAction(e -> shell.action(action)); tools.getItems().add(item);
        }
        menu.getItems().addAll(tools, reduce);
        var right = new HBox(10, status, menu); right.setAlignment(Pos.CENTER);
        var space1 = new Region(); var space2 = new Region();
        HBox.setHgrow(space1, Priority.ALWAYS); HBox.setHgrow(space2, Priority.ALWAYS);
        getChildren().addAll(left, space1, tabs, space2, right);
    }
    private static Rectangle link(String color, double x, double y) {
        var r = new Rectangle(x, y, 17, 10); r.setArcWidth(10); r.setArcHeight(10);
        r.setFill(Color.TRANSPARENT); r.setStroke(Color.web(color)); r.setStrokeWidth(2.6); r.setRotate(-42);
        return r;
    }
    public void update(String name, CustodyService.Verification check, java.time.Instant latest) {
        title.setText(name == null ? "No case selected" : name);
        boolean broken = check != null && check.status() == CustodyService.Status.BROKEN;
        seal.getStyleClass().removeAll("seal-broken", "seal-empty");
        if (name == null) { seal.setText("◇  no case"); seal.getStyleClass().add("seal-empty"); }
        else if (broken) { seal.setText("◇  chain broken"); seal.getStyleClass().add("seal-broken"); }
        else seal.setText("▣  chain sealed");
        sealedTime.setText(broken ? "Broken at link " + check.firstBadIndex() : latest == null ? "" :
            "Sealed " + DateTimeFormatter.ofPattern("HH:mm 'UTC'").withZone(ZoneOffset.UTC).format(latest));
    }
}

