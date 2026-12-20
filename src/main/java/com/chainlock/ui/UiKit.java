package com.chainlock.ui;
import com.chainlock.ui.theme.FontRegistry;
import javafx.animation.*;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

final class UiKit {
    private UiKit() {}
    static FontIcon icon(Feather code, int size) {
        var i=new FontIcon(code); i.setIconSize(size); return i;
    }
    static Label heading(String text, double size) {
        var l=new Label(text); l.getStyleClass().add("page-heading");
        l.setStyle("-fx-font-family: '"+FontRegistry.face("Fraunces-Regular")+"'; -fx-font-size: "+size+"px;");
        return l;
    }
    static Label mono(String text) {
        var l=new Label(text); l.getStyleClass().add("mono-text");
        l.setStyle("-fx-font-family: '"+FontRegistry.face("IBMPlexMono-Regular")+"'; -fx-font-size: 12px;");
        return l;
    }
    static StackPane tile(Feather code,String color) {
        var t=new StackPane(icon(code,24)); t.getStyleClass().addAll("ui-tile","tone-"+color);
        t.setMinSize(48,48); t.setPrefSize(48,48); t.setMaxSize(48,48); return t;
    }
    static Label pill(String text,String color) {
        var l=new Label(text); l.getStyleClass().addAll("ui-pill","tone-"+color); return l;
    }
    static Button button(String text,Feather icon) {
        var b=new Button(text); b.setGraphic(icon(icon,15)); b.getStyleClass().add("ui-button"); return b;
    }
    static void enter(Node n,int index,boolean reduced) {
        if (reduced) return;
        n.setOpacity(0); n.setTranslateY(10);
        var fade=new FadeTransition(Duration.millis(260),n); fade.setToValue(1);
        var move=new TranslateTransition(Duration.millis(260),n); move.setToY(0);
        var both=new ParallelTransition(fade,move); both.setDelay(Duration.millis(Math.min(index,8)*45)); both.play();
    }
    static void hover(Node n,boolean reduced) {
        if (reduced) return;
        n.setOnMouseEntered(e -> lift(n,-3)); n.setOnMouseExited(e -> lift(n,0));
    }
    private static void lift(Node n,double y) {
        var t=new TranslateTransition(Duration.millis(130),n); t.setToY(y); t.play();
    }
    static void count(Label label,long value,boolean reduced) {
        if (reduced) { label.setText(Long.toString(value)); return; }
        DoubleProperty p=new SimpleDoubleProperty();
        p.addListener((o,a,b)->label.setText(Long.toString(Math.round(b.doubleValue()))));
        new Timeline(new KeyFrame(Duration.ZERO,new KeyValue(p,0)),
            new KeyFrame(Duration.millis(500),new KeyValue(p,value,Interpolator.EASE_OUT))).play();
    }
    static VBox card() { var v=new VBox(12); v.getStyleClass().add("ui-card"); return v; }
    static Region grow() { var r=new Region(); HBox.setHgrow(r,Priority.ALWAYS); return r; }
}

