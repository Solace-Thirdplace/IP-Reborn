package dev.efnilite.ip.shared;

import org.jetbrains.annotations.Nullable;

/**
 * One block of a {@link Piece}, relative to the block the player jumps from.
 *
 * @param f       blocks forward
 * @param s       blocks to the right
 * @param u       blocks up
 * @param face    where the block faces in quarter turns: 0 forward, 1 right, 2 back, 3 left
 * @param landing which landing of the piece this block belongs to, counted from 1. 0 for obstacles
 * @param data    the block data of a {@link Kind#SECTION} block, as it is when the piece runs east
 */
public record Cell(int f, int s, int u, Kind kind, int face, int landing, @Nullable String data) {

    public Cell(int f, int s, int u, Kind kind, int face, int landing) {
        this(f, s, u, kind, face, landing, null);
    }

    Cell mirrored() {
        return new Cell(f, -s, u, kind, face % 2 == 0 ? face : 4 - face, landing, data);
    }
}
