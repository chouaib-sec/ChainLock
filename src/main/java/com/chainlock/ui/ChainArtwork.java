package com.chainlock.ui;

import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;

/** A layered, interlocking link. Adjacent links overlap at the connector. */
final class ChainArtwork extends Pane {
    private final boolean coral, connector;
    private boolean selected, broken, cracked;
    ChainArtwork(boolean coral, boolean connector) {
        this.coral=coral; this.connector=connector;
        setMinSize(280,112); setPrefSize(280,112); setMaxSize(280,112);
        setMouseTransparent(true);
        draw();
    }
    void selected(boolean value) { if(selected!=value) { selected=value; draw(); } }
    void broken(boolean crack) { broken=true; cracked=crack; draw(); }
    private void draw() {
        getChildren().clear();
        Color edge=Color.web(broken?"#A83229":coral?"#B43830":"#343374");
        Color body=Color.web(broken?"#DF6756":coral?"#E86C59":"#6967B0");
        Color shine=Color.web(broken?"#F5A08F":coral?"#F8A192":"#A8A7DB");
        double x=-14, y=12, w=308, h=86;
        var outer=round(x,y,w,h,44);
        outer.setFill(selected?Color.web("#D9DBFA",.75):Color.TRANSPARENT);
        outer.setStroke(edge); outer.setStrokeWidth(12);
        var core=round(x,y,w,h,44); core.setFill(Color.TRANSPARENT);
        core.setStroke(body); core.setStrokeWidth(8);
        var rim=round(x+2,y+2,w-4,h-4,42); rim.setFill(Color.TRANSPARENT);
        rim.setStroke(shine); rim.setStrokeWidth(2);
        if(broken) for(Rectangle r:new Rectangle[]{outer,core,rim}) r.getStrokeDashArray().setAll(10.0,7.0);
        getChildren().addAll(outer,core,rim);
        // Short crossbars sit above the overlapping ends of neighboring links.
        if(connector) {
            bar(-25,51,coral?"#3D3A8C":"#D94B3A");
            bar(5,51,coral?"#D94B3A":"#3D3A8C");
        }
        if(cracked) {
            var crack=new Path(new MoveTo(139,5),new LineTo(132,17),new LineTo(143,23),new LineTo(135,35));
            crack.setStroke(Color.web("#A83229")); crack.setStrokeWidth(4); crack.setFill(Color.TRANSPARENT);
            getChildren().add(crack);
        }
    }
    private Rectangle round(double x,double y,double w,double h,double radius) {
        var r=new Rectangle(x,y,w,h); r.setArcWidth(radius*2); r.setArcHeight(radius*2); return r;
    }
    private void bar(double x,double y,String color) {
        var r=round(x,y,22,8,5); r.setFill(Color.web("#FFFDF8"));
        r.setStroke(Color.web(color)); r.setStrokeWidth(2.5); getChildren().add(r);
    }
}
