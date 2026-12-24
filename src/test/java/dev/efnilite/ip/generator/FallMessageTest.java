package dev.efnilite.ip.generator;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class FallMessageTest {

    @Test
    void saysNothingWithoutPoints() {
        assertNull(ParkourGenerator.getShortFallMessage(0, 0));
        assertNull(ParkourGenerator.getShortFallMessage(0, 12));
    }

    @Test
    void picksTheMessageForTheResult() {
        assertTrue(ParkourGenerator.getShortFallMessage(5, 12).endsWith(".miss"));
        assertTrue(ParkourGenerator.getShortFallMessage(12, 12).endsWith(".tied"));
        assertTrue(ParkourGenerator.getShortFallMessage(13, 12).endsWith(".beat"));
    }

    @Test
    void everyMessageExistsInTheEnglishLocale() {
        var locale = YamlConfiguration.loadConfiguration(new InputStreamReader(
                getClass().getClassLoader().getResourceAsStream("locales/en.yml"), StandardCharsets.UTF_8));

        for (int score : new int[]{5, 12, 13}) {
            String format = locale.getString(ParkourGenerator.getShortFallMessage(score, 12));
            assertNotNull(format);
            assertTrue(format.formatted(score, 12).contains(Integer.toString(score)));
        }
        assertTrue(locale.getString("play.action_bar").contains("%score%"));
    }
}
