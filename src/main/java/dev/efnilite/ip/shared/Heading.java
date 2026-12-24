package dev.efnilite.ip.shared;

/** The four directions a course can run in, in quarter turns to the right starting from east. */
public enum Heading {
    EAST(1, 0), SOUTH(0, 1), WEST(-1, 0), NORTH(0, -1);

    public final int x;
    public final int z;

    Heading(int x, int z) {
        this.x = x;
        this.z = z;
    }

    public Heading turn(int quarters) {
        return values()[Math.floorMod(ordinal() + quarters, 4)];
    }

    /** @return the world x offset of a cell that is f forward and s to the right */
    public int dx(int f, int s) {
        return f * x - s * z;
    }

    public int dz(int f, int s) {
        return f * z + s * x;
    }
}
