package dev.efnilite.ip.shared;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class SectionsTest {

    private static final YamlConfiguration CONFIG = YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
    private static final YamlConfiguration RATINGS = YamlConfiguration.loadConfiguration(new File("src/main/resources/schematics/schematics.yml"));

    /** The built-in sections that are on, as the plugin reads them. */
    static List<Technique> builtIn() throws Exception {
        List<String> skipped = CONFIG.getStringList("shared-course.skip-sections");
        Map<Integer, List<Piece>> byLevel = new TreeMap<>();
        for (Map.Entry<String, Map<Pos, String>> file : SectionFiles.all().entrySet()) {
            String id = file.getKey().substring("parkour-".length());
            if (!skipped.contains(id)) {
                Piece piece = Sections.read(file.getKey(), file.getValue());
                assertNotNull(piece, id);
                byLevel.computeIfAbsent(Sections.level(RATINGS.getDouble("difficulty." + id, 1)), level -> new ArrayList<>()).add(piece);
            }
        }
        return byLevel.entrySet().stream().map(entry -> new Technique("sections", entry.getKey(), entry.getValue())).toList();
    }

    @Test
    void everySectionThatIsOnCanBeDone() throws Exception {
        List<String> failed = builtIn().stream().flatMap(technique -> technique.variants().stream()).toList().parallelStream()
                .filter(piece -> Checker.firstImpossible(piece, Heading.EAST) != 0)
                .map(Piece::name)
                .toList();

        assertEquals(List.of(), failed);
    }

    /** The server does this on the main thread for every new course. */
    @Test
    void readingAllSectionsIsQuick() throws Exception {
        builtIn();
        var files = SectionFiles.all();
        long start = System.nanoTime();
        files.forEach(Sections::read);
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(ms < 50, ms + " ms is more than a tick");
    }

    @Test
    void thereAreSectionsForEveryLevel() throws Exception {
        assertEquals(List.of(1, 2, 3, 4), builtIn().stream().map(Technique::level).toList());
    }

    @Test
    void skippedSectionsExist() throws Exception {
        var files = SectionFiles.all().keySet();
        CONFIG.getStringList("shared-course.skip-sections").forEach(id -> assertTrue(files.contains("parkour-" + id), id));
    }

    @Test
    void ratingsBecomeLevels() {
        assertEquals(1, Sections.level(0.25));
        assertEquals(2, Sections.level(0.5));
        assertEquals(3, Sections.level(0.75));
        assertEquals(4, Sections.level(1));
        assertEquals(1, Sections.level(0));
    }

    @Test
    void everyTechniqueHasASwitch() {
        for (Technique technique : Techniques.all()) {
            assertTrue(CONFIG.getBoolean("shared-course.jumps." + technique.name()), technique.name());
        }
        assertTrue(CONFIG.getBoolean("shared-course.jumps.sections"));
        assertEquals(Techniques.all().size() + 1, CONFIG.getConfigurationSection("shared-course.jumps").getKeys(false).size());
    }

    @Test
    void isOffByDefault() {
        assertFalse(CONFIG.getBoolean("shared-course.enabled", true));
    }

    @Test
    void refusesASectionWithoutAStartOrEnd() {
        assertNull(Sections.read("test", Map.of(new Pos(0, 0, 0), "minecraft:lime_wool")));
        assertNull(Sections.read("test", Map.of(new Pos(0, 0, 0), "minecraft:red_wool")));
        assertNull(Sections.read("test", Map.of(new Pos(0, 0, 0), "minecraft:lime_wool",
                new Pos(5, 0, 0), "minecraft:red_wool", new Pos(-4, 0, 0), "minecraft:stone")), "goes behind its start");
    }
}
