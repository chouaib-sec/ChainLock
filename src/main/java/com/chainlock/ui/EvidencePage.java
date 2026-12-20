package com.chainlock.ui;

import com.chainlock.db.*;
import com.chainlock.model.*;
import com.chainlock.service.*;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import java.nio.file.*;
import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class EvidencePage extends WorkspacePage {
    private final AppShell shell;
    private final long id;
    private final FlowPane grid=new FlowPane(16,16);
    private final HBox stats=new HBox(14);
    private final Map<Long,VBox> cards=new HashMap<>();
    private List<Evidence> items=List.of();
    private int columns;
    public EvidencePage(AppShell shell,long id) throws SQLException {
        this.shell=shell; this.id=id;
        var title=UiKit.heading("Evidence vault",32);
        var subtitle=new Label("Every file is fingerprinted the moment it is sealed."); subtitle.getStyleClass().add("muted");
        var add=UiKit.button("Add evidence",Feather.PLUS); add.setOnAction(e->shell.action("Add evidence"));
        var verify=UiKit.button("Verify all",Feather.CHECK_CIRCLE); verify.setOnAction(e->verifyAll());
        var lab=UiKit.button("Integrity lab",Feather.SLASH); lab.setOnAction(e->labFirst());
        var header=new HBox(10,new VBox(4,title,subtitle),UiKit.grow(),add,verify,lab); header.setAlignment(Pos.CENTER_LEFT);
        body.getChildren().addAll(header,stats,grid);
        widthProperty().addListener((o,a,b)->resizeGrid(b.doubleValue()));
        reload(true);
    }
    private void reload(boolean animate) throws SQLException {
        items=new EvidenceDao(shell.db).list(id);
        stats.getChildren().clear();
        long bytes=items.stream().mapToLong(Evidence::size).sum();
        var links=new CustodyDao(shell.db).list(id);
        Instant last=links.stream().filter(x->x.action().equals("VERIFIED")).map(CustodyEntry::timestamp)
            .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
        stat("Items sealed",Long.toString(items.size()),Feather.PACKAGE,"indigo",animate?items.size():-1);
        stat("Total size",size(bytes),Feather.HARD_DRIVE,"mustard",-1);
        stat("Last verified",last==null?"Never":relative(last)+" · "+utc(last),Feather.CLOCK,"mint",-1);
        stat("Algorithm","SHA-256",Feather.HASH,"coral",-1);
        columns=0; resizeGrid(getWidth()>0?getWidth():1200,animate);
    }
    private void stat(String name,String value,Feather icon,String tone,long count) {
        var label=new Label(value); label.getStyleClass().add("stat-value");
        var caption=new Label(name); caption.getStyleClass().add("muted");
        var box=new HBox(12,UiKit.tile(icon,tone),new VBox(3,caption,label)); box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("ui-card"); HBox.setHgrow(box,Priority.ALWAYS); box.setMaxWidth(Double.MAX_VALUE);
        stats.getChildren().add(box);
        if(count>=0) UiKit.count(label,count,shell.reduceAnimations());
    }
    private void resizeGrid(double w) { resizeGrid(w,false); }
    private void resizeGrid(double w,boolean animate) {
        int n=Math.max(1,(int)((w-68+16)/330));
        n=Math.min(5,n);
        if(n==columns || w<100) return;
        columns=n; grid.getChildren().clear(); cards.clear();
        double width=(w-68-16*(n-1)-18)/n;
        int index=0;
        for(var item:items) {
            VBox card=bag(item); card.setPrefWidth(width); card.setMinWidth(width); card.setMaxWidth(width);
            grid.getChildren().add(card); cards.put(item.id(),card);
            UiKit.hover(card,shell.reduceAnimations());
            if(animate) UiKit.enter(card,index++,shell.reduceAnimations());
        }
        if(items.isEmpty()) grid.getChildren().add(new Label("No evidence sealed yet. Add a file to begin."));
    }
    private VBox bag(Evidence e) {
        String ext=e.fileName().toLowerCase(Locale.ROOT);
        String tone=ext.endsWith(".csv")?"mustard":ext.endsWith(".ps1")?"mint":ext.endsWith(".txt")||ext.endsWith(".docx")?"indigo":"coral";
        Feather icon=ext.endsWith(".csv")?Feather.GRID:ext.endsWith(".ps1")?Feather.TERMINAL:Feather.FILE_TEXT;
        var seal=UiKit.pill(e.verificationStatus().equals("PASS")?"✓ Verified":e.verificationStatus().equals("FAIL")?"× Altered":"◇ Unchecked",
            e.verificationStatus().equals("PASS")?"mint":e.verificationStatus().equals("FAIL")?"coral":"neutral");
        var band=new HBox(8,UiKit.tile(icon,tone),UiKit.grow(),seal); band.setAlignment(Pos.CENTER_LEFT);
        band.getStyleClass().addAll("bag-band","tone-"+tone);
        var name=new Label(e.fileName()); name.getStyleClass().add("card-heading"); name.setWrapText(true);
        var info=UiKit.mono(size(e.size())+"  ·  "+(e.modified()==null?"Unknown":utc(e.modified()))+" UTC");
        var chips=chips(e.sha256(),null);
        var verify=UiKit.button("Verify",Feather.CHECK_CIRCLE); verify.setOnAction(x->verify(e));
        var details=UiKit.button("Details",Feather.INFO); details.setOnAction(x->drawer(e));
        var actions=new HBox(8,verify,details);
        var content=new VBox(12,name,info,chips,actions); content.getStyleClass().add("bag-content");
        var card=new VBox(0,band,content); card.getStyleClass().addAll("ui-card","bag-card");
        card.setOnMouseClicked(x->{
            Node n=x.getTarget() instanceof Node node?node:null;
            while(n!=null && n!=card) { if(n instanceof Button) return; n=n.getParent(); }
            drawer(e);
        });
        return card;
    }
    static FlowPane chips(String hash,String compare) {
        var flow=new FlowPane(3,4); flow.getStyleClass().add("hash-chips");
        flow.setPrefWrapLength(301); flow.setMaxWidth(301);
        for(int i=0;i<Math.min(64,hash.length());i+=4) {
            String part=hash.substring(i,Math.min(i+4,hash.length()));
            var l=UiKit.mono(part); l.getStyleClass().add("hash-chip");
            l.setMinWidth(35); l.setPrefWidth(35); l.setMaxWidth(35); l.setAlignment(Pos.CENTER);
            if(compare!=null && (compare.length()<i+part.length() || !compare.substring(i,i+part.length()).equals(part)))
                l.getStyleClass().add("hash-diff");
            flow.getChildren().add(l);
        }
        return flow;
    }
    private void verify(Evidence e) {
        if(shell.isWorking()) return;
        VBox card=cards.get(e.id()); if(card==null) return;
        var progress=new ProgressBar(); progress.setMaxWidth(Double.MAX_VALUE); card.getChildren().add(progress);
        shell.task("Verifying evidence",()->shell.evidence.verify(id,e.id(),"Investigator",n->{}),r->{
            try { reload(false); shell.refreshStatus(); stamp(cards.get(e.id()),r==EvidenceService.Result.PASS); }
            catch(SQLException ex){ shell.error(ex); }
        },ex->card.getChildren().remove(progress));
    }
    private void stamp(VBox card,boolean pass) {
        if(card==null) return;
        var label=UiKit.pill(pass?"VERIFIED":"ALTERED",pass?"mint":"coral");
        label.getStyleClass().add("rubber-stamp"); label.setRotate(-12);
        card.getChildren().add(label);
        if(shell.reduceAnimations()) return;
        label.setScaleX(1.6); label.setScaleY(1.6); label.setOpacity(0);
        var scale=new ScaleTransition(Duration.millis(260),label); scale.setToX(1); scale.setToY(1);
        var fade=new FadeTransition(Duration.millis(220),label); fade.setToValue(1);
        new ParallelTransition(scale,fade).play();
    }
    private void verifyAll() {
        var snapshot=List.copyOf(items);
        shell.task("Verifying all evidence",()->{
            for(var e:snapshot) shell.evidence.verify(id,e.id(),"Investigator",n->{});
            return true;
        },r->{ try { reload(false); shell.refreshStatus(); } catch(SQLException ex){shell.error(ex);} });
    }
    public void drawerFirst() { if(!items.isEmpty()) drawer(items.getFirst()); }
    private void drawer(Evidence e) {
        try {
            closeOverlay();
            var panel=UiKit.card(); panel.getStyleClass().add("drawer-panel"); panel.setPrefWidth(405); panel.setMaxWidth(405);
            var close=new Button("×"); close.setOnAction(x->closeOverlay());
            var header=new HBox(8,UiKit.heading("Evidence details",24),UiKit.grow(),close); header.setAlignment(Pos.CENTER_LEFT);
            var copy=UiKit.button("Copy SHA-256",Feather.COPY);
            copy.setOnAction(x->{ var cb=new ClipboardContent(); cb.putString(e.sha256()); Clipboard.getSystemClipboard().setContent(cb); copy.setText("Copied"); });
            var hash=UiKit.mono(e.sha256()); hash.setWrapText(true);
            var path=UiKit.mono(e.path()); path.setWrapText(true);
            panel.getChildren().addAll(header,new Label(e.fileName()),new Label("SHA-256"),hash,copy,new Label("File path"),path,new Label("Metadata"));
            var metadata=new VBox(5);
            for(String line:e.metadata().split("\\R")) {
                int colon=line.indexOf(':');
                if(colon>0) { var l=UiKit.mono(line.substring(0,colon)+"  ·  "+line.substring(colon+1).strip()); l.setWrapText(true); metadata.getChildren().add(l); }
            }
            panel.getChildren().add(metadata); panel.getChildren().add(new Label("Custody history"));
            for(var link:new CustodyDao(shell.db).list(id)) if(Objects.equals(link.evidenceId(),e.id())) {
                panel.getChildren().add(new HBox(8,UiKit.pill(link.action(),"indigo"),new VBox(UiKit.mono(link.actor()),UiKit.mono(utc(link.timestamp())+" UTC"))));
            }
            var scroll=new ScrollPane(panel); scroll.setFitToWidth(true); scroll.setMaxWidth(430);
            scroll.getStyleClass().add("drawer-scroll");
            StackPane.setAlignment(scroll,Pos.CENTER_RIGHT); overlay.getChildren().add(scroll);
            overlay.setPickOnBounds(false);
            if(!shell.reduceAnimations()) { scroll.setTranslateX(60); var slide=new TranslateTransition(Duration.millis(220),scroll); slide.setToX(0); slide.play(); }
        } catch(SQLException ex){ shell.error(ex); }
    }
    public void labFirst() {
        if(items.isEmpty()) { shell.info("Integrity lab","Add evidence first."); return; }
        closeOverlay(); overlay.setPickOnBounds(true); overlay.getStyleClass().add("lab-scrim");
        var choice=new ComboBox<Evidence>(); choice.getItems().setAll(items); choice.getSelectionModel().selectFirst();
        choice.setConverter(new javafx.util.StringConverter<>() {
            public String toString(Evidence e){return e==null?"":e.fileName();}
            public Evidence fromString(String s){return null;}
        });
        var result=new VBox(10);
        var run=UiKit.button("Change one byte in a copy",Feather.ACTIVITY);
        var close=UiKit.button("Close",Feather.X); close.setOnAction(x->closeOverlay());
        var panel=UiKit.card(); panel.getStyleClass().add("lab-panel"); panel.setMaxWidth(560);
        panel.setMaxHeight(Region.USE_PREF_SIZE);
        panel.getChildren().addAll(UiKit.heading("Integrity lab",26),
            new Label("A temporary copy is changed and deleted after hashing."),choice,new HBox(8,run,close),result);
        run.setOnAction(x->{
            if(shell.isWorking()) return;
            var selected=choice.getValue(); if(selected==null) return;
            run.setDisable(true);
            shell.task("Testing temporary copy",()->new IntegrityLabService(shell.hashes).run(selected),r->{
                run.setDisable(false);
                result.getChildren().setAll(new Label("Stored fingerprint"),chips(r.storedHash(),null),
                    new Label("Fingerprint after changing one byte"),chips(r.changedHash(),r.storedHash()),
                    UiKit.pill("Original file untouched: "+(r.originalUnchanged()?"PASS":"FAIL"),r.originalUnchanged()?"mint":"coral"));
            },ex->run.setDisable(false));
        });
        overlay.getChildren().add(panel);
        // Open the lab with a real experiment ready to inspect.
        run.fire();
    }
    public static String utc(Instant t) { return t==null?"Invalid timestamp":DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC).format(t); }
    private static String relative(Instant t) {
        long minutes=Math.max(0,java.time.Duration.between(t,Instant.now()).toMinutes());
        return minutes<1?"Just now":minutes<60?minutes+"m ago":minutes<1440?minutes/60+"h ago":minutes/1440+"d ago";
    }
    private static String size(long n) { return n<1024?n+" B":String.format(Locale.ROOT,"%.1f KB",n/1024.0); }
}

