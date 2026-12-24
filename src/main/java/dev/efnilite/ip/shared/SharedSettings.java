package dev.efnilite.ip.shared;

import dev.efnilite.ip.IP;
import dev.efnilite.ip.config.Config;
import dev.efnilite.ip.foundation.schematic.Schematic;
import dev.efnilite.ip.foundation.schematic.Schematics;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The shared-course section of config.yml. Read again for every new course, so /ip reload is enough.
 *
 * @param ahead      jumps to have ready in front of the leader
 * @param techniques what can come up, in a fixed order
 * @param blocks     the block to land on for each level
 * @param walls      the block obstacles are made of for each level
 */
record SharedSettings(int ahead, int voteSeconds, int voteCooldown, int warning, int idleSeconds,
                      List<Technique> techniques, List<Material> blocks, List<Material> walls) {

    static final int LEVELS = 4;
    private static final String PATH = "shared-course.";

    static SharedSettings read() {
        List<Technique> techniques = new ArrayList<>();
        for (Technique technique : Techniques.all()) {
            if (isOn(technique.name())) {
                techniques.add(technique);
            }
        }
        if (isOn("sections")) {
            techniques.addAll(sections());
        }
        List<Material> blocks = new ArrayList<>(), walls = new ArrayList<>();
        for (int level = 1; level <= LEVELS; level++) {
            blocks.add(material("level-%d.block".formatted(level), Material.WHITE_CONCRETE));
            walls.add(material("level-%d.wall".formatted(level), Material.GRAY_CONCRETE));
        }
        return new SharedSettings(Math.max(3, Config.CONFIG.getInt(PATH + "jumps-ahead")),
                Config.CONFIG.getInt(PATH + "vote.seconds"), Config.CONFIG.getInt(PATH + "vote.cooldown"),
                Config.CONFIG.getInt(PATH + "vote.warning"), Config.CONFIG.getInt(PATH + "vote.idle"),
                techniques, blocks, walls);
    }

    private static boolean isOn(String technique) {
        String path = PATH + "jumps." + technique;
        return !Config.CONFIG.isPath(path) || Config.CONFIG.getBoolean(path);
    }

    private static Material material(String path, Material otherwise) {
        String name = Config.CONFIG.getString(PATH + path);
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isSolid()) {
            IP.logging().error("Invalid block %s for %s%s, using %s".formatted(name, PATH, path, otherwise));
            return otherwise;
        }
        return material;
    }

    /** The sections, as one technique for each level. They share a name, so two never follow each other. */
    private static List<Technique> sections() {
        Set<String> skipped = new HashSet<>(Config.CONFIG.getStringList(PATH + "skip-sections"));
        List<List<Piece>> byLevel = new ArrayList<>();
        for (int level = 0; level < LEVELS; level++) {
            byLevel.add(new ArrayList<>());
        }
        for (String file : new TreeSet<>(Schematics.getSchematicNames(IP.getPlugin()))) {
            String id = file.replaceFirst("^parkour-", "").replaceFirst("\\..*$", "");
            if (!file.startsWith("parkour-") || skipped.contains(id)) {
                continue;
            }
            Schematic schematic = Schematics.getSchematic(IP.getPlugin(), file);
            Piece piece = schematic == null || schematic.hasUnknownMaterials() ? null : read(file, schematic);
            if (piece == null) {
                IP.logging().warn("Section %s is left out of the shared course: it needs lime wool at the start, red wool at the end and nothing behind its start".formatted(file));
                continue;
            }
            byLevel.get(Sections.level(difficulty(id)) - 1).add(piece);
        }
        List<Technique> sections = new ArrayList<>();
        for (int level = 1; level <= LEVELS; level++) {
            if (!byLevel.get(level - 1).isEmpty()) {
                sections.add(new Technique("sections", level, byLevel.get(level - 1)));
            }
        }
        return sections;
    }

    private static Piece read(String name, Schematic schematic) {
        Map<Pos, String> blocks = new HashMap<>();
        for (Map.Entry<org.bukkit.util.Vector, BlockData> entry : schematic.getVectorBlockMap().entrySet()) {
            org.bukkit.util.Vector at = entry.getKey();
            blocks.put(new Pos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), entry.getValue().getAsString());
        }
        return Sections.read(name, blocks);
    }

    private static double difficulty(String id) {
        String path = "difficulty." + id;
        return Config.SCHEMATICS.isPath(path) ? Config.SCHEMATICS.getDouble(path) : 1;
    }
}
