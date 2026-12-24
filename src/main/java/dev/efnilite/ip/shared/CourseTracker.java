package dev.efnilite.ip.shared;

import java.util.ArrayList;
import java.util.List;

/** Works out which blocks a player is standing on from where their feet are. */
public final class CourseTracker {

    private static final double HALF_WIDTH = 0.3;

    private CourseTracker() {
    }

    public static Pos at(double x, double y, double z) {
        return new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    /** @return the blocks that can be holding up a player who is on the ground, nearest first */
    public static List<Pos> under(double x, double y, double z) {
        List<Pos> under = new ArrayList<>(10);
        double[] offsets = {0, -HALF_WIDTH, HALF_WIDTH};
        // slabs and thin blocks have their top inside their own block, a fence reaches into the block above it
        for (double depth : new double[]{0.05, 0.55}) {
            for (double dx : offsets) {
                for (double dz : offsets) {
                    Pos pos = at(x + dx, y - depth, z + dz);
                    if (!under.contains(pos)) {
                        under.add(pos);
                    }
                }
            }
        }
        return under;
    }
}
