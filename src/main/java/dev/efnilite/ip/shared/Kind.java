package dev.efnilite.ip.shared;

/** What a course block is for. The generator picks the material, so each level can have its own colours. */
public enum Kind {
    /** Something to land on, in the level's colours. */
    BLOCK,
    /** Part of an obstacle, in the level's darker colour. */
    WALL,
    /** The platform players come back to when they fall. */
    CHECKPOINT,
    ICE, SLIME, HONEY, SLAB, STAIRS, TRAPDOOR, FENCE, PANE, LADDER,
    /** A block from a section file, which brings its own block data. */
    SECTION
}
