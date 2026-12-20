package com.chainlock.ui;
import javafx.scene.*;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.shape.CubicCurve;
import javafx.geometry.Point2D;
import com.chainlock.service.BoardModelBuilder;
import java.util.*;

public final class StringLayer extends Group {
    public record StringLink(CubicCurve curve, Label pill) {}
    private final List<StringLink> links = new ArrayList<>();
    public StringLayer(List<Point2D> pins, List<BoardModelBuilder.Card> cards) {
        setMouseTransparent(true);
        for (int i = 1; i < pins.size(); i++) {
            Point2D a = pins.get(i - 1), b = pins.get(i);
            double dx = b.getX() - a.getX(), sag = 45;
            var curve = new CubicCurve(a.getX(), a.getY(), a.getX() + dx * .30, a.getY() + sag,
                b.getX() - dx * .30, b.getY() + sag, b.getX(), b.getY());
            curve.setFill(Color.TRANSPARENT); curve.setStroke(Color.web("#C83D32")); curve.setStrokeWidth(3);
            curve.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
            long minutes = BoardModelBuilder.deltaMinutes(cards.get(i - 1).time(), cards.get(i).time());
            var pill = new Label("+" + minutes + "m"); pill.getStyleClass().add("delta-pill");
            pill.autosize();
            double mx = (a.getX() + b.getX()) / 2, my = (a.getY() + b.getY()) / 2 + .75 * sag;
            pill.relocate(mx - pill.prefWidth(-1) / 2, my - pill.prefHeight(-1) / 2);
            links.add(new StringLink(curve, pill)); getChildren().addAll(curve, pill);
        }
    }
    public List<StringLink> links() { return List.copyOf(links); }
}

