package com.chainlock.ui.theme;

import javafx.scene.text.Font;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

public final class FontRegistry {
    private static final Logger LOG = LoggerFactory.getLogger(FontRegistry.class);
    private static final Map<String, String> FALLBACKS = new LinkedHashMap<>();
    private static final Map<String, String> FACES = new LinkedHashMap<>();
    static {
        FALLBACKS.put("Fraunces-Regular", "Georgia");
        FALLBACKS.put("Fraunces-Medium", "Georgia");
        FALLBACKS.put("Inter-Regular", "System");
        FALLBACKS.put("Inter-Medium", "System");
        FALLBACKS.put("IBMPlexMono-Regular", "Consolas");
        FALLBACKS.put("IBMPlexMono-Medium", "Consolas");
        FALLBACKS.put("Caveat-Medium", "cursive");
    }
    private FontRegistry() {}
    public static void load() {
        StringJoiner loaded = new StringJoiner(", ");
        StringJoiner fallback = new StringJoiner(", ");
        FACES.clear();
        FALLBACKS.forEach((name, alternative) -> {
            Font font = null;
            try (var stream = FontRegistry.class.getResourceAsStream("/fonts/" + name + ".ttf")) {
                if (stream != null) font = Font.loadFont(stream, 14);
            } catch (Exception e) {
                LOG.debug("Unable to load font {}", name, e);
            }
            if (font != null) {
                FACES.put(name, font.getName());
                loaded.add(name);
            } else {
                String face = alternative.equals("cursive") && Font.getFamilies().contains("Segoe Script")
                    ? "Segoe Script" : alternative;
                FACES.put(name, face);
                fallback.add(name + "=" + alternative);
            }
        });
        LOG.info("Fonts loaded [{}]; fallbacks [{}]", loaded, fallback);
    }
    public static String face(String name) { return FACES.getOrDefault(name, FALLBACKS.get(name)); }
}
