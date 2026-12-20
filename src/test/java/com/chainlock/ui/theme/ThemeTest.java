package com.chainlock.ui.theme;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeTest {
    @Test void colorsAreValidHex() {
        for (String color : new String[]{Theme.BACKGROUND, Theme.BOARD, Theme.CARD, Theme.PANEL,
                Theme.BORDER, Theme.TEXT, Theme.MUTED, Theme.CORAL, Theme.INDIGO, Theme.MUSTARD,
                Theme.MINT, Theme.LIGHT_CORAL, Theme.LIGHT_INDIGO}) {
            assertTrue(color.matches("#[0-9A-F]{6}"));
        }
    }
}
