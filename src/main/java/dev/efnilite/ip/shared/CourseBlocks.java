package dev.efnilite.ip.shared;

import dev.efnilite.ip.foundation.schematic.io.SchematicPaster;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;

/** Picks the block for each part of a course. */
final class CourseBlocks {

    private final SharedSettings settings;

    CourseBlocks(SharedSettings settings) {
        this.settings = settings;
    }

    BlockData data(Course.Placed placed) {
        Cell cell = placed.cell();
        Heading face = placed.heading().turn(cell.face());
        return switch (cell.kind()) {
            case BLOCK -> settings.blocks().get(placed.level() - 1).createBlockData();
            case WALL -> settings.walls().get(placed.level() - 1).createBlockData();
            case CHECKPOINT -> Material.GOLD_BLOCK.createBlockData();
            case ICE -> Material.PACKED_ICE.createBlockData();
            case SLIME -> Material.SLIME_BLOCK.createBlockData();
            case HONEY -> Material.HONEY_BLOCK.createBlockData();
            case SLAB -> Material.SMOOTH_QUARTZ_SLAB.createBlockData("[type=bottom]");
            case STAIRS -> facing(Material.QUARTZ_STAIRS, face);
            case TRAPDOOR -> facing(Material.IRON_TRAPDOOR, face);
            case FENCE -> Material.OAK_FENCE.createBlockData();
            case PANE -> Material.GLASS_PANE.createBlockData();
            case LADDER -> facing(Material.LADDER, face);
            case SECTION -> SchematicPaster.rotate(Bukkit.createBlockData(cell.data()), -face.ordinal() * Math.PI / 2);
        };
    }

    private static BlockData facing(Material material, Heading face) {
        BlockData data = material.createBlockData();
        ((Directional) data).setFacing(BlockFace.valueOf(face.name()));
        return data;
    }
}
