package com.chainlock.ui;

import com.chainlock.db.*;
import com.chainlock.model.*;
import com.chainlock.service.*;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import java.sql.SQLException;
import java.time.*;
import java.util.*;

public final class ChainPage extends WorkspacePage {
    private final AppShell shell;
    private final long id;
    private final HBox links=new HBox(0);
    private final ScrollPane chainScroll=new ScrollPane(links);
    private final VBox explainer=UiKit.card();
    private final VBox log=new VBox(8);
    private final List<StackPane> shapes=new ArrayList<>();
    private final List<CustodyEntry> rows;
    private final Map<Long,String> names=new HashMap<>();
    private final VBox banner=UiKit.card();
    private CustodyService.Verification status;
    private int selected;
    private final Label statusText=new Label();
    private final Label checked=new Label();
    public ChainPage(AppShell shell,long id) throws SQLException {
        this.shell=shell; this.id=id;
        rows=new CustodyDao(shell.db).list(id);
        for(var f:new EvidenceDao(shell.db).list(id)) names.put(f.id(),f.fileName());
        status=shell.custody.verifyChain(id);
        var verify=UiKit.button("Verify chain",Feather.SHIELD); verify.setOnAction(e->verify());
        var icon=UiKit.tile(Feather.LINK,status.status()==CustodyService.Status.INTACT?"mint":"coral");
        statusText.getStyleClass().add("chain-status-text"); checked.getStyleClass().add("mono-muted");
        var bar=new HBox(14,icon,new VBox(4,statusText,checked),UiKit.grow(),verify);
        bar.setAlignment(Pos.CENTER_LEFT); banner.getChildren().add(bar); updateBanner();
        var heading=UiKit.heading("Custody chain",26);
        var scroller=chainScroll; scroller.setFitToHeight(true); scroller.setFitToWidth(true);
        scroller.setMaxWidth(910);
        scroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED); scroller.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroller.getStyleClass().add("chain-scroll"); links.setPadding(new Insets(12,34,16,34));
        links.setAlignment(Pos.CENTER);
        var chainCard=UiKit.card(); chainCard.setAlignment(Pos.TOP_CENTER);
        heading.setMaxWidth(Double.MAX_VALUE); heading.setAlignment(Pos.CENTER_LEFT);
        chainCard.getChildren().addAll(heading,scroller);
        var right=UiKit.card(); var logScroll=new ScrollPane(log); logScroll.setFitToWidth(true); logScroll.setPrefHeight(265);
        logScroll.getStyleClass().add("page-scroll"); right.getChildren().addAll(UiKit.heading("Custody log",23),logScroll);
        explainer.setMinWidth(0); right.setMinWidth(0);
        HBox.setHgrow(explainer,Priority.ALWAYS); HBox.setHgrow(right,Priority.ALWAYS);
        explainer.setPrefWidth(500); right.setPrefWidth(500);
        explainer.getStyleClass().add("seal-explainer");
        body.getChildren().addAll(banner,chainCard,explainer,right);
        buildLinks(true); explain(); buildLog();
        UiKit.enter(banner,0,shell.reduceAnimations()); UiKit.enter(chainCard,1,shell.reduceAnimations());
        UiKit.enter(explainer,2,shell.reduceAnimations()); UiKit.enter(right,3,shell.reduceAnimations());
    }
    private String subject(CustodyEntry e) { return e.evidenceId()==null?"Case":names.getOrDefault(e.evidenceId(),"Evidence #"+e.evidenceId()); }
    public void scrollToSeal() {
        javafx.application.Platform.runLater(()->{
            applyCss(); layout();
            double range=body.getHeight()-scroll.getViewportBounds().getHeight();
            if(range>0) scroll.setVvalue(Math.max(0,Math.min(1,(explainer.getBoundsInParent().getMinY()-20)/range)));
        });
    }
    private String shortHash(String s) { return s==null?"":s.substring(0,Math.min(10,s.length())); }
    private void updateBanner() {
        boolean ok=status.status()==CustodyService.Status.INTACT;
        banner.getStyleClass().removeAll("banner-ok","banner-bad"); banner.getStyleClass().add(ok?"banner-ok":"banner-bad");
        statusText.setText(ok?"Sealed. All "+status.entryCount()+" links verified.":
            "Broken at link "+status.firstBadIndex()+". Links "+status.firstBadIndex()+" to "+status.entryCount()+" can no longer be trusted.");
        statusText.setStyle("-fx-font-family: '"+com.chainlock.ui.theme.FontRegistry.face("Fraunces-Regular")+"'; -fx-font-size: 24px;");
        checked.setText("Last checked "+EvidencePage.utc(Instant.now())+" UTC");
    }
    private void buildLinks(boolean animate) {
        links.getChildren().clear(); shapes.clear();
        for(int i=0;i<rows.size();i++) {
            final int index=i; var row=rows.get(i);
            var art=new ChainArtwork(i%2!=0,i>0);
            var mark=new Label("✓"); mark.getStyleClass().add("link-check"); mark.setVisible(false);
            var shape=new StackPane(art,mark); shape.setMinSize(280,112); shapes.add(shape);
            var caption=UiKit.pill("#"+(i+1)+" "+row.action(),i%2==0?"indigo":"coral");
            var name=new Label(subject(row)); name.setMaxWidth(245); name.setAlignment(Pos.CENTER);
            name.setTextOverrun(OverrunStyle.ELLIPSIS);
            var hash=UiKit.mono(shortHash(row.entryHash()));
            var box=new VBox(4,shape,caption,name,hash); box.setAlignment(Pos.TOP_CENTER);
            box.setMinWidth(280); box.setPrefWidth(280); box.setMaxWidth(280);
            box.getStyleClass().add("chain-link"); box.setOnMouseClicked(e->{selected=index; highlight(); explain();});
            box.setFocusTraversable(true); box.setOnKeyPressed(e->{if(e.getCode()==javafx.scene.input.KeyCode.ENTER){selected=index;highlight();explain();}});
            links.getChildren().add(box);
            if(animate) UiKit.enter(box,i,shell.reduceAnimations());
        }
        highlight();
        if(status.status()==CustodyService.Status.BROKEN) brokenVisual(status.firstBadIndex(),false);
    }
    private void highlight() {
        for(int i=0;i<links.getChildren().size();i++) {
            var n=links.getChildren().get(i); n.getStyleClass().remove("link-selected");
            if(i==selected) n.getStyleClass().add("link-selected");
            ((ChainArtwork)shapes.get(i).getChildren().getFirst()).selected(i==selected);
        }
    }
    private void explain() {
        explainer.getChildren().clear();
        if(rows.isEmpty()) {
            explainer.getChildren().addAll(UiKit.heading("How this link is sealed",26),new Label("No custody links yet."));
            return;
        }
        var row=rows.get(selected);
        var linkBadge=UiKit.pill("LINK #"+(selected+1)+(selected==0?"  ·  GENESIS":""),"indigo");
        linkBadge.setGraphic(UiKit.icon(Feather.LOCK,16));
        var header=new HBox(12,UiKit.heading("How this link is sealed",34),UiKit.grow(),linkBadge);
        header.setAlignment(Pos.CENTER_LEFT);
        var input=UiKit.card(); input.getStyleClass().add("seal-step");
        input.getChildren().add(stepLabel("STEP 1  ·  INPUT PAYLOAD"));
        var fields=new FlowPane(6,6);
        for(String value:new String[]{"case "+row.caseId(),"item "+subject(row),"action "+row.action(),
                "actor "+row.actor(),"time "+EvidencePage.utc(row.timestamp())}) {
            var field=UiKit.pill(value,"neutral");
            if(value.startsWith("time ")) Tooltip.install(field,new Tooltip(row.timestamp()==null?"Invalid timestamp":row.timestamp().toString()));
            if(value.startsWith("item ")) Tooltip.install(field,new Tooltip(row.evidenceId()==null?"No evidence ID (case action)":"Evidence ID "+row.evidenceId()));
            fields.getChildren().add(field);
        }
        var prev=UiKit.pill("prev: "+shortHash(row.prevHash())+"  ⓘ","indigo");
        Tooltip.install(prev,new Tooltip(selected==0?"Genesis hash (first link in chain)":row.prevHash()));
        var previous=new HBox(10,prev); previous.setAlignment(Pos.CENTER_LEFT);
        if(selected==0) {
            var hint=new Label("Genesis hash (first link in chain)"); hint.getStyleClass().add("seal-hint");
            previous.getChildren().add(hint);
        } else {
            var go=UiKit.button("Previous link",Feather.ARROW_LEFT);
            go.setOnAction(e->{selected--; highlight(); explain(); revealSelected();}); previous.getChildren().add(go);
        }
        input.getChildren().addAll(fields,previous);
        var lock=UiKit.pill("SHA-256","indigo"); lock.setGraphic(UiKit.icon(Feather.LOCK,16));
        var track=new HBox(line()); track.setPadding(new Insets(0,0,0,290));
        var sealing=new StackPane(track,lock,stepLabel("STEP 2  ·  CRYPTOGRAPHIC SEALING"));
        StackPane.setAlignment(sealing.getChildren().get(2),Pos.CENTER_LEFT);
        var result=UiKit.card(); result.getStyleClass().add("seal-result");
        boolean verified=status.status()==CustodyService.Status.INTACT || selected+1<status.firstBadIndex();
        var hash=new Label(shortHash(row.entryHash())); hash.getStyleClass().add("sealed-hash");
        hash.setStyle("-fx-font-family: '"+com.chainlock.ui.theme.FontRegistry.face("IBMPlexMono-Medium")+"';");
        Tooltip.install(hash,new Tooltip(row.entryHash()));
        var copy=UiKit.button("Copy",Feather.COPY);
        copy.setOnAction(e->{var content=new javafx.scene.input.ClipboardContent(); content.putString(row.entryHash());
            if(javafx.scene.input.Clipboard.getSystemClipboard().setContent(content)) copy.setText("Copied");});
        var values=new HBox(10,hash,UiKit.pill(verified?"✓ verified":"× untrusted",verified?"mint":"coral"),copy);
        values.setAlignment(Pos.CENTER_LEFT);
        result.getChildren().addAll(stepLabel("STEP 3  ·  SEALED ENTRY HASH"),values);
        if(!verified) result.getStyleClass().add("seal-result-bad");
        explainer.getChildren().addAll(header,input,arrowDown(),sealing,arrowDown(),result);
    }
    private Label stepLabel(String text) {
        var label=UiKit.mono(text); label.getStyleClass().add("step-label");
        label.setStyle("-fx-font-family: '"+com.chainlock.ui.theme.FontRegistry.face("IBMPlexMono-Regular")+"'; -fx-font-size: 15px;");
        return label;
    }
    private void revealSelected() {
        if(rows.size()>1) chainScroll.setHvalue((double)selected/(rows.size()-1));
    }
    private Region line() {
        var r=new Region(); r.getStyleClass().add("seal-line"); HBox.setHgrow(r,Priority.ALWAYS); r.setMinWidth(12); return r;
    }
    private Node arrowDown() {
        var stem=new Line(0,0,0,13); stem.setStroke(Color.web("#B6AA92")); stem.getStrokeDashArray().setAll(3.0,3.0);
        var tip=new Path(new MoveTo(-4,11),new LineTo(0,15),new LineTo(4,11));
        tip.setStroke(Color.web("#B6AA92")); tip.setFill(Color.TRANSPARENT);
        var arrow=new StackPane(new Group(stem,tip)); arrow.setPrefHeight(18); return arrow;
    }
    private void buildLog() {
        log.getChildren().clear();
        for(int i=rows.size()-1;i>=0;i--) {
            var r=rows.get(i);
            String tone=switch(r.action()){case "VERIFIED"->"mint";case "ADDED"->"indigo";case "EXPORTED"->"mustard";default->"coral";};
            var actionIcon=switch(r.action()){case "VERIFIED"->Feather.CHECK_CIRCLE;case "ADDED"->Feather.PLUS;
                case "EXPORTED"->Feather.UPLOAD;default->Feather.FLAG;};
            var row=new HBox(10,UiKit.tile(actionIcon,tone),
                new VBox(3,UiKit.pill(r.action(),tone),UiKit.mono(r.actor()+" · "+EvidencePage.utc(r.timestamp())+" UTC"),UiKit.mono(shortHash(r.entryHash()))));
            row.getStyleClass().add("log-card"); row.setAlignment(Pos.CENTER_LEFT); log.getChildren().add(row);
        }
    }
    private void verify() {
        shell.task("Verifying custody chain",()->shell.custody.verifyChain(id),result->{
            try {
                if(!rows.equals(new CustodyDao(shell.db).list(id))) { shell.reload(); return; }
            } catch(SQLException e) { shell.error(e); return; }
            status=result;
            if(shell.reduceAnimations()) { finishVerify(); return; }
            var seq=new SequentialTransition();
            int limit=status.status()==CustodyService.Status.INTACT?rows.size():Math.min(rows.size(),status.firstBadIndex()-1);
            for(int i=0;i<limit;i++) {
                final int j=i;
                var s=shapes.get(j);
                var turn=new RotateTransition(Duration.millis(90),s);
                turn.setAxis(javafx.scene.transform.Rotate.Y_AXIS); turn.setFromAngle(0); turn.setToAngle(90);
                turn.setOnFinished(e->{
                    if(j>0) shapes.get(j-1).setEffect(null);
                    s.setStyle("-fx-background-color: #D6EFE3; -fx-background-radius: 16;");
                    s.setEffect(new javafx.scene.effect.DropShadow(14,Color.web("#60B993")));
                    ((Label)s.getChildren().get(1)).setVisible(true);
                });
                var back=new RotateTransition(Duration.millis(90),s);
                back.setAxis(javafx.scene.transform.Rotate.Y_AXIS); back.setFromAngle(90); back.setToAngle(0);
                seq.getChildren().add(new SequentialTransition(turn,back));
            }
            seq.setOnFinished(e->finishVerify()); seq.play();
        });
    }
    private void finishVerify() {
        shapes.forEach(s->s.setEffect(null));
        if(status.status()==CustodyService.Status.BROKEN) brokenVisual(status.firstBadIndex(),true);
        updateBanner();
        explain();
        try { shell.refreshStatus(); } catch(SQLException e){shell.error(e);}
    }
    private void brokenVisual(int bad,boolean animate) {
        for(int i=Math.max(0,bad-1);i<shapes.size();i++) {
            var shape=shapes.get(i);
            ((ChainArtwork)shape.getChildren().getFirst()).broken(i==bad-1);
            ((Label)shape.getChildren().get(1)).setText("×");
            shape.getChildren().get(1).getStyleClass().add("link-failed");
            ((Label)shape.getChildren().get(1)).setVisible(true);
            if(i!=bad-1) {
                var node=links.getChildren().get(i);
                if(animate && !shell.reduceAnimations()) {
                    var move=new TranslateTransition(Duration.millis(260),node); move.setToY(10);
                    var rotate=new RotateTransition(Duration.millis(260),node); rotate.setToAngle(8);
                    new ParallelTransition(move,rotate).play();
                } else { node.setTranslateY(10); node.setRotate(8); }
            }
        }
    }
}

