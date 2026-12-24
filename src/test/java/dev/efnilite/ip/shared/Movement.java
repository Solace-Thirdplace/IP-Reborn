package dev.efnilite.ip.shared;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How a sprinting player moves on Java Edition 1.21, one tick at a time: the constants and the
 * order of steps follow LivingEntity.travel and Entity.move. Only what a course can contain.
 */
final class Movement {

    static final double HALF = 0.3;
    static final double HEIGHT = 1.8;
    private static final double EPS = 1.0E-7;

    record Box(double x0, double y0, double z0, double x1, double y1, double z1) {
    }

    record Placed(Kind kind, Box box) {
    }

    /** @param ladder true while the feet are in a ladder block */
    record State(double x, double y, double z, double vx, double vy, double vz, boolean ground, boolean ladder) {

        State standing() {
            return new State(x, y, z, 0, 0, 0, ground, ladder);
        }
    }

    private final Map<Pos, List<Placed>> blocks = new HashMap<>();
    private final Map<Pos, Kind> kinds = new HashMap<>();

    void add(Pos pos, Kind kind, Heading face) {
        kinds.put(pos, kind);
        List<Placed> shapes = new ArrayList<>();
        switch (kind) {
            case SLAB -> shapes.add(new Placed(kind, box(pos, 0, 0, 0, 1, 0.5, 1)));
            case TRAPDOOR -> shapes.add(new Placed(kind, box(pos, 0, 0, 0, 1, 3 / 16.0, 1)));
            case HONEY -> shapes.add(new Placed(kind, box(pos, 1 / 16.0, 0, 1 / 16.0, 15 / 16.0, 15 / 16.0, 15 / 16.0)));
            case FENCE -> shapes.add(new Placed(kind, box(pos, 6 / 16.0, 0, 6 / 16.0, 10 / 16.0, 1.5, 10 / 16.0)));
            case PANE -> shapes.add(new Placed(kind, box(pos, 7 / 16.0, 0, 7 / 16.0, 9 / 16.0, 1, 9 / 16.0)));
            case STAIRS -> {
                shapes.add(new Placed(kind, box(pos, 0, 0, 0, 1, 0.5, 1)));
                shapes.add(new Placed(kind, side(pos, face, 0.5, 0.5)));
            }
            // attached to the block behind it
            case LADDER -> shapes.add(new Placed(kind, side(pos, face.turn(2), 3 / 16.0, 0)));
            default -> shapes.add(new Placed(kind, box(pos, 0, 0, 0, 1, 1, 1)));
        }
        blocks.put(pos, shapes);
    }

    /** A fence joined to its neighbours. */
    void addFence(Pos pos, List<Heading> arms) {
        add(pos, Kind.FENCE, Heading.EAST);
        for (Heading arm : arms) {
            blocks.get(pos).add(new Placed(Kind.FENCE, box(pos, arm.x > 0 ? 10 / 16.0 : arm.x < 0 ? 0 : 6 / 16.0, 0,
                    arm.z > 0 ? 10 / 16.0 : arm.z < 0 ? 0 : 6 / 16.0, arm.x < 0 ? 6 / 16.0 : arm.x > 0 ? 1 : 10 / 16.0, 1.5,
                    arm.z < 0 ? 6 / 16.0 : arm.z > 0 ? 1 : 10 / 16.0)));
        }
    }

    /** A closed door or open trapdoor: a thin upright plate against one side of its block. */
    void addPlate(Pos pos, Heading side) {
        kinds.put(pos, Kind.WALL);
        blocks.put(pos, new ArrayList<>(List.of(new Placed(Kind.WALL, side(pos, side, 3 / 16.0, 0)))));
    }

    private static Box box(Pos p, double x0, double y0, double z0, double x1, double y1, double z1) {
        return new Box(p.x() + x0, p.y() + y0, p.z() + z0, p.x() + x1, p.y() + y1, p.z() + z1);
    }

    /** The slice of a block that is against the side it faces. */
    private static Box side(Pos p, Heading face, double thick, double bottom) {
        return box(p, face.x > 0 ? 1 - thick : 0, bottom, face.z > 0 ? 1 - thick : 0,
                face.x < 0 ? thick : 1, 1, face.z < 0 ? thick : 1);
    }

    private Kind kindAt(double x, double y, double z) {
        return kinds.get(new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
    }

    private List<Placed> near(double x0, double y0, double z0, double x1, double y1, double z1) {
        List<Placed> found = new ArrayList<>();
        for (int x = (int) Math.floor(x0 - EPS); x <= Math.floor(x1 + EPS); x++) {
            for (int y = (int) Math.floor(y0 - EPS) - 1; y <= Math.floor(y1 + EPS); y++) { // a fence reaches into the block above
                for (int z = (int) Math.floor(z0 - EPS); z <= Math.floor(z1 + EPS); z++) {
                    List<Placed> here = blocks.get(new Pos(x, y, z));
                    if (here != null) {
                        found.addAll(here);
                    }
                }
            }
        }
        return found;
    }

    boolean fits(double x, double y, double z) {
        for (Placed placed : near(x - HALF, y, z - HALF, x + HALF, y + HEIGHT, z + HALF)) {
            Box b = placed.box;
            if (x + HALF > b.x0 + EPS && x - HALF < b.x1 - EPS && y + HEIGHT > b.y0 + EPS && y < b.y1 - EPS
                    && z + HALF > b.z0 + EPS && z - HALF < b.z1 - EPS) {
                return false;
            }
        }
        return true;
    }

    boolean supported(double x, double y, double z) {
        return !fits(x, y - 0.001, z);
    }

    /**
     * @param dirX where the player looks, as a unit vector. Forward and sprint are held when walk is true
     * @param jump whether jump is held
     * @param sneak whether sneak is held, which stops a player from sliding down a ladder
     */
    State tick(State s, double dirX, double dirZ, boolean walk, boolean jump, boolean sneak) {
        double vx = s.vx, vy = s.vy, vz = s.vz;
        if (vx * vx + vz * vz < 9.0E-6) {
            vx = 0;
            vz = 0;
        }
        if (Math.abs(vy) < 0.003) {
            vy = 0;
        }
        Kind below = s.ground ? kindAt(s.x, s.y - 0.500001, s.z) : null;
        if (jump && s.ground) {
            vy = 0.42 * (below == Kind.HONEY ? 0.5 : 1);
            if (walk) {
                vx += dirX * 0.2;
                vz += dirZ * 0.2;
            }
        }

        double slip = !s.ground ? 1 : below == Kind.ICE ? 0.98 : below == Kind.SLIME ? 0.8 : 0.6;
        double friction = slip * 0.91;
        if (walk) {
            double speed = sneak ? 0.3 * 0.02 : s.ground ? 0.13 * (0.21600002 / (slip * slip * slip)) : 0.025999999;
            vx += dirX * 0.98 * speed;
            vz += dirZ * 0.98 * speed;
        }
        if (s.ladder) {
            vx = Math.clamp(vx, -0.15, 0.15);
            vz = Math.clamp(vz, -0.15, 0.15);
            vy = Math.max(vy, sneak ? 0 : -0.15);
        }

        // move, up or down first, then along the faster axis
        List<Placed> shapes = near(s.x - HALF + Math.min(vx, 0), s.y + Math.min(vy, 0), s.z - HALF + Math.min(vz, 0),
                s.x + HALF + Math.max(vx, 0), s.y + HEIGHT + Math.max(vy, 0) + 0.6, s.z + HALF + Math.max(vz, 0));
        double[] moved = collide(shapes, s.x, s.y, s.z, vx, vy, vz);
        boolean landed = vy < 0 && moved[1] != vy;
        if ((s.ground || landed) && (moved[0] != vx || moved[2] != vz)) {
            double[] step = stepUp(shapes, s.x, s.y + (landed ? moved[1] : 0), s.z, vx, vz);
            if (step[0] * step[0] + step[2] * step[2] > moved[0] * moved[0] + moved[2] * moved[2]) {
                moved = new double[]{step[0], step[1] + (landed ? moved[1] : 0), step[2]};
            }
        }
        double x = s.x + moved[0], y = s.y + moved[1], z = s.z + moved[2];
        boolean hitX = Math.abs(moved[0] - vx) > 1.0E-5, hitZ = Math.abs(moved[2] - vz) > 1.0E-5;
        boolean hitY = moved[1] != vy;
        boolean ground = hitY && vy < 0;
        if (hitX) {
            vx = 0;
        }
        if (hitZ) {
            vz = 0;
        }
        Kind on = ground ? kindAt(x, y - 0.2, z) : null;
        if (hitY) {
            vy = on == Kind.SLIME ? -vy : 0;
        }
        if (on == Kind.SLIME && Math.abs(vy) < 0.1) {
            double slow = 0.4 + Math.abs(vy) * 0.2;
            vx *= slow;
            vz *= slow;
        }
        if (ground && kindAt(x, y - 0.500001, z) == Kind.HONEY) {
            vx *= 0.4;
            vz *= 0.4;
        }

        boolean ladder = kindAt(x, y, z) == Kind.LADDER;
        if ((hitX || hitZ || jump) && ladder) {
            vy = 0.2;
        }
        vy = (vy - 0.08) * 0.98;
        vx *= friction;
        vz *= friction;
        if (!ground && touchesHoney(x, y, z) && vy / 0.98 + 0.08 < -0.08) {
            double old = vy / 0.98 + 0.08;
            if (old < -0.13) {
                vx *= -0.05 / old;
                vz *= -0.05 / old;
            }
            vy = (-0.05 - 0.08) * 0.98;
        }
        return new State(x, y, z, vx, vy, vz, ground, ladder);
    }

    private boolean touchesHoney(double x, double y, double z) {
        for (Placed placed : near(x - HALF, y, z - HALF, x + HALF, y + HEIGHT, z + HALF)) {
            if (placed.kind != Kind.HONEY) {
                continue;
            }
            Box b = placed.box;
            double cx = (b.x0 + b.x1) / 2, cz = (b.z0 + b.z1) / 2;
            boolean inside = x + HALF > cx - 0.5 && x - HALF < cx + 0.5 && z + HALF > cz - 0.5 && z - HALF < cz + 0.5
                    && y < b.y0 + 1 && y + HEIGHT > b.y0;
            double reach = 0.4375 + HALF;
            if (inside && y <= b.y0 + 0.9375 - EPS && (Math.abs(cx - x) + EPS > reach || Math.abs(cz - z) + EPS > reach)) {
                return true;
            }
        }
        return false;
    }

    private static double[] stepUp(List<Placed> shapes, double x, double y, double z, double vx, double vz) {
        double up = clipY(shapes, x, y, z, 0.6);
        double[] flat = collide(shapes, x, y + up, z, vx, 0, vz);
        double down = clipY(shapes, x + flat[0], y + up, z + flat[2], -up);
        return new double[]{flat[0], up + down, flat[2]};
    }

    private static double[] collide(List<Placed> shapes, double x, double y, double z, double vx, double vy, double vz) {
        double dy = clipY(shapes, x, y, z, vy);
        y += dy;
        double dx, dz;
        if (Math.abs(vx) < Math.abs(vz)) {
            dz = clipZ(shapes, x, y, z, vz);
            dx = clipX(shapes, x, y, z + dz, vx);
        } else {
            dx = clipX(shapes, x, y, z, vx);
            dz = clipZ(shapes, x + dx, y, z, vz);
        }
        return new double[]{dx, dy, dz};
    }

    private static double clipY(List<Placed> shapes, double x, double y, double z, double v) {
        for (Placed placed : shapes) {
            Box b = placed.box;
            if (x + HALF > b.x0 + EPS && x - HALF < b.x1 - EPS && z + HALF > b.z0 + EPS && z - HALF < b.z1 - EPS) {
                v = clip(v, y, y + HEIGHT, b.y0, b.y1);
            }
        }
        return v;
    }

    private static double clipX(List<Placed> shapes, double x, double y, double z, double v) {
        for (Placed placed : shapes) {
            Box b = placed.box;
            if (y + HEIGHT > b.y0 + EPS && y < b.y1 - EPS && z + HALF > b.z0 + EPS && z - HALF < b.z1 - EPS) {
                v = clip(v, x - HALF, x + HALF, b.x0, b.x1);
            }
        }
        return v;
    }

    private static double clipZ(List<Placed> shapes, double x, double y, double z, double v) {
        for (Placed placed : shapes) {
            Box b = placed.box;
            if (y + HEIGHT > b.y0 + EPS && y < b.y1 - EPS && x + HALF > b.x0 + EPS && x - HALF < b.x1 - EPS) {
                v = clip(v, z - HALF, z + HALF, b.z0, b.z1);
            }
        }
        return v;
    }

    private static double clip(double v, double low, double high, double from, double to) {
        if (v > 0 && high <= from + EPS) {
            return Math.min(v, Math.max(from - high, 0));
        }
        if (v < 0 && low >= to - EPS) {
            return Math.max(v, Math.min(to - low, 0));
        }
        return v;
    }
}
