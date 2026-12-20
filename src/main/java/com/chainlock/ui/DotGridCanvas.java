package com.chainlock.ui;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
public final class DotGridCanvas extends Canvas {
    public DotGridCanvas() { mouseTransparentProperty().set(false); }
    public void resizeGrid(double w, double h) {
        setWidth(w); setHeight(h);
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        g.setFill(Color.web("#9DAF95", .65));
        for (double x = 12; x < w; x += 18)
            for (double y = 12; y < h; y += 18) g.fillOval(x, y, 2, 2);
    }
}

