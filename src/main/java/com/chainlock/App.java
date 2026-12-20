package com.chainlock;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.control.Label;
import com.chainlock.ui.theme.FontRegistry;
import com.chainlock.db.Database;
import com.chainlock.ui.AppShell;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import com.chainlock.service.*;
import javafx.animation.PauseTransition;
import javafx.util.Duration;
import javafx.application.Platform;
import javafx.scene.image.WritableImage;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.List;

public class App extends Application {
    @Override
    public void start(Stage stage) {
        FontRegistry.load();
        AppShell root;
        Path screenshot = null;
        try {
            var args = getParameters().getRaw();
            int index = args.indexOf("--screenshot");
            Database db;
            if (index >= 0) {
                if (index + 1 >= args.size()) throw new IllegalArgumentException("--screenshot requires an output directory.");
                screenshot = Path.of(args.get(index + 1)).toAbsolutePath();
                Files.createDirectories(screenshot);
                Path temp = Files.createTempDirectory("chainlock-screenshot-");
                db = new Database(temp.resolve("demo.db"));
                var hashes = new HashService();
                var custody = new CustodyService(db, hashes);
                var evidence = new EvidenceService(db, hashes, new FileAnalyzer(hashes), custody);
                long id = new DemoDataService(db, evidence, new LogImportService(db, hashes), temp.resolve("demo")).load();
                new AnalysisService(db).run(id);
            } else db = new Database(Database.defaultPath());
            root = new AppShell(db);
        }
        catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, "Could not open the ChainLock database: " + e.getMessage()).showAndWait();
            return;
        }
        var scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(App.class.getResource("/css/chainlock.css").toExternalForm());
        stage.setTitle("ChainLock");
        stage.setMinWidth(1100);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.show();
        if (screenshot != null) capture(root, screenshot, 0);
    }
    private void capture(AppShell root, Path directory, int index) {
        List<String> names = List.of("board", "evidence-drawer", "evidence-integrity-lab", "chain-intact", "chain-seal", "chain-broken");
        if (index == 0) root.showTab("Board");
        else root.screenshotState(List.of("", "drawer", "lab", "intact", "seal", "broken").get(index));
        var wait = new PauseTransition(Duration.millis(1400));
        wait.setOnFinished(e -> {
            try {
                root.applyCss(); root.layout();
                WritableImage image = root.snapshot(null, null);
                int w = (int) image.getWidth(), h = (int) image.getHeight();
                var png = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++)
                    png.setRGB(x, y, image.getPixelReader().getArgb(x, y));
                Path output = directory.resolve(names.get(index) + ".png");
                ImageIO.write(png, "png", output.toFile());
                System.out.println("Saved " + output);
                if (index + 1 < names.size()) capture(root, directory, index + 1);
                else { root.screenshotState("restore"); Platform.exit(); }
            } catch (Exception ex) { System.err.println("Screenshot failed: " + ex.getMessage()); Platform.exit(); }
        });
        wait.play();
    }
    public static void main(String[] args) { launch(args); }
}
