package com.chainlock.ui;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.geometry.*;

abstract class WorkspacePage extends StackPane {
    protected final VBox body=new VBox(22);
    protected final StackPane overlay=new StackPane();
    protected final ScrollPane scroll=new ScrollPane(body);
    WorkspacePage() {
        var grid=new Canvas(); grid.widthProperty().bind(widthProperty()); grid.heightProperty().bind(heightProperty());
        Runnable paint=()->{
            var g=grid.getGraphicsContext2D(); g.clearRect(0,0,grid.getWidth(),grid.getHeight());
            g.setFill(Color.web("#BEAD90",.38));
            for(double x=12;x<grid.getWidth();x+=18) for(double y=12;y<grid.getHeight();y+=18) g.fillOval(x,y,2,2);
        };
        grid.widthProperty().addListener((o,a,b)->paint.run()); grid.heightProperty().addListener((o,a,b)->paint.run());
        grid.setMouseTransparent(true);
        body.setPadding(new Insets(28,34,30,34));
        scroll.setFitToWidth(true); scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("page-scroll");
        overlay.setPickOnBounds(false);
        getChildren().addAll(grid,scroll,overlay);
    }
    protected void closeOverlay() { overlay.getChildren().clear(); overlay.setPickOnBounds(false); overlay.getStyleClass().remove("lab-scrim"); }
}

