package dev.efnilite.ip.shared;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * One random course. The seed decides every jump, so two courses with the same seed and the same
 * techniques are the same. It only knows positions: SharedGenerator places the blocks.
 */
public final class Course {

    /** The jump each level starts at. */
    private static final int[] LEVELS = {0, 25, 75, 150};
    /** How often a technique comes up when it is this many levels below the current one. */
    private static final double[] WEIGHTS = {6, 2, 1, 1};
    /** How far the course may climb or drop from where it started before it is steered back. */
    private static final int DRIFT = 18;
    /** Blocks to go ahead between two sideways parts, so the course can't turn back into itself. */
    private static final int APART = 14;
    private static final int TRIES = 60;
    /** Blocks kept free above a piece. A jumping player's head gets just into the fourth one. */
    private static final int HEADROOM = 4;

    /**
     * Where the course may go.
     *
     * @param reach blocks from the start in each direction
     */
    public record Limits(int minY, int maxY, int reach) {
    }

    /** One block of the course in the world. */
    public record Placed(Pos pos, Cell cell, Heading heading, int level) {
    }

    /**
     * A place to land.
     *
     * @param number its jump, counted from 1. The block the course starts from is 0
     * @param lowest the height of its lowest block
     */
    public record Landing(int number, List<Pos> blocks, int lowest) {
    }

    private record Box(int x0, int y0, int z0, int x1, int y1, int z1) {

        boolean contains(Pos pos) {
            return pos.x() >= x0 && pos.x() <= x1 && pos.y() >= y0 && pos.y() <= y1 && pos.z() >= z0 && pos.z() <= z1;
        }
    }

    public final long seed;
    private final Random random;
    private final List<Technique> techniques;
    private final Limits limits;
    private final Pos start;

    private final List<Landing> landings = new ArrayList<>();
    private final Map<Pos, Integer> landingAt = new HashMap<>();
    private final Map<Pos, Kind> blocks = new HashMap<>();
    private final List<Box> rooms = new ArrayList<>();
    private final List<Integer> checkpoints = new ArrayList<>();

    private Pos end;
    private Heading ahead;
    private Heading heading;
    private int sinceSideways = APART;
    private Heading lastSideways;
    /** Once the course has turned around, the side it moves to so it stays clear of the way it came. */
    private @Nullable Heading away;
    private @Nullable String lastName;

    /**
     * @param techniques what can come up. The order matters for the seed
     * @param start      the block the first jump is made from
     */
    public Course(long seed, List<Technique> techniques, Limits limits, Pos start, Heading heading) {
        this.seed = seed;
        this.random = new Random(seed);
        this.techniques = List.copyOf(techniques);
        this.limits = limits;
        this.start = start;
        this.end = start;
        this.ahead = heading;
        this.heading = heading;
        this.lastSideways = heading.turn(1);
        addLanding(List.of(start));
    }

    /** @return the level of a jump, 1 to 4 */
    public static int level(int jumps) {
        int level = 1;
        while (level < LEVELS.length && jumps >= LEVELS[level]) {
            level++;
        }
        return level;
    }

    /** @return the number of the last jump that has been made up so far */
    public int length() {
        return landings.size() - 1;
    }

    public Landing landing(int number) {
        return landings.get(number);
    }

    /** @return the jump this block belongs to, or -1 */
    public int landingAt(Pos pos) {
        return landingAt.getOrDefault(pos, -1);
    }

    public boolean contains(Pos pos) {
        return blocks.containsKey(pos);
    }

    /** @return the number of the last checkpoint up to this jump, 0 for the start */
    public int checkpoint(int number) {
        int last = 0;
        for (int checkpoint : checkpoints) {
            if (checkpoint <= number) {
                last = checkpoint;
            }
        }
        return last;
    }

    /** @return the technique that was added last, null at the start */
    @Nullable String lastName() {
        return lastName;
    }

    /** Adds the next technique or section, and returns its blocks. */
    public List<Placed> extend() {
        steer();
        // the platform is the last jump before the harder ones, or a little later if it doesn't fit there
        if (checkpoints.size() < level(length() + 1) - 1) {
            for (Heading way : heading == ahead.turn(2) ? List.of(away) : List.of(heading, ahead)) {
                if (fits(Techniques.CHECKPOINT, way)) {
                    checkpoints.add(length() + 1);
                    return add(Techniques.CHECKPOINT.name(), Techniques.CHECKPOINT, way, level(length() + 1));
                }
            }
        }
        int level = level(length());
        for (int i = 0; i < TRIES; i++) {
            Technique technique = pick(level);
            Piece piece = technique.variants().get(random.nextInt(technique.variants().size()));
            Heading way = pickHeading();
            if (fits(piece, way)) {
                return add(technique.name(), piece, way, level);
            }
        }
        // boxed in by an earlier part, so any way out will do
        for (Piece piece : Techniques.WAYS_OUT) {
            for (Heading way : List.of(heading, away == null ? ahead : away, ahead, ahead.turn(1), ahead.turn(-1), ahead.turn(2))) {
                if (fits(piece, way)) {
                    return add(piece.name(), piece, way, level);
                }
            }
        }
        return add(Techniques.FALLBACK.name(), Techniques.FALLBACK, ahead, level);
    }

    /** At the edge of its area, the course goes sideways and then back the other way. */
    private void steer() {
        int out = (end.x() - start.x()) * ahead.x + (end.z() - start.z()) * ahead.z;
        if (out > limits.reach) {
            ahead = ahead.turn(2);
            if (away == null) {
                away = ahead.turn(random.nextBoolean() ? 1 : -1);
            }
            sinceSideways = APART;
        }
    }

    private Technique pick(int level) {
        double total = 0;
        double[] weights = new double[techniques.size()];
        for (int i = 0; i < weights.length; i++) {
            Technique technique = techniques.get(i);
            if (technique.level() <= level && !technique.name().equals(lastName)) {
                weights[i] = WEIGHTS[level - technique.level()] / ofLevel(technique.level());
                total += weights[i];
            }
        }
        double at = random.nextDouble() * total;
        for (int i = 0; i < weights.length; i++) {
            at -= weights[i];
            if (weights[i] > 0 && at < 0) {
                return techniques.get(i);
            }
        }
        return new Technique(Techniques.FALLBACK.name(), 1, List.of(Techniques.FALLBACK));
    }

    /** Levels with many techniques shouldn't come up more often because of it. */
    private long ofLevel(int level) {
        return techniques.stream().filter(technique -> technique.level() == level).count();
    }

    private Heading pickHeading() {
        double roll = random.nextDouble();
        if (heading == ahead.turn(2)) { // just turned around, and straight back is where it came from
            return away;
        }
        if (roll < 0.6) {
            return heading;
        }
        if (heading != ahead) {
            return ahead;
        }
        if (away != null) {
            return away;
        }
        Heading side = ahead.turn(roll < 0.8 ? 1 : -1);
        return sinceSideways < APART ? lastSideways : side;
    }

    private boolean fits(Piece piece, Heading way) {
        Cell last = piece.end();
        int y = end.y() + last.u();
        if (y > Math.min(limits.maxY, start.y() + DRIFT) && last.u() >= 0 || y < Math.max(limits.minY, start.y() - DRIFT) && last.u() <= 0) {
            return false;
        }
        for (Cell cell : piece.cells()) {
            Pos pos = at(cell, way);
            if (pos.y() < limits.minY || pos.y() > limits.maxY || blocks.containsKey(pos)
                    || rooms.stream().anyMatch(room -> room.contains(pos))) {
                return false;
            }
        }
        Box room = room(piece, way);
        return blocks.keySet().stream().noneMatch(pos -> !pos.equals(end) && room.contains(pos));
    }

    /** The space a player needs to get through a piece. */
    private Box room(Piece piece, Heading way) {
        int f1 = 1, s0 = 0, s1 = 0, u0 = 0, u1 = 0;
        for (Cell cell : piece.cells()) {
            f1 = Math.max(f1, cell.f());
            s0 = Math.min(s0, cell.s());
            s1 = Math.max(s1, cell.s());
            u0 = Math.min(u0, cell.u());
            u1 = Math.max(u1, cell.u());
        }
        s0--;
        s1++;
        int xa = end.x() + way.dx(1, s0), xb = end.x() + way.dx(f1, s1);
        int za = end.z() + way.dz(1, s0), zb = end.z() + way.dz(f1, s1);
        return new Box(Math.min(xa, xb), end.y() + u0, Math.min(za, zb), Math.max(xa, xb), end.y() + u1 + HEADROOM, Math.max(za, zb));
    }

    private Pos at(Cell cell, Heading way) {
        return new Pos(end.x() + way.dx(cell.f(), cell.s()), end.y() + cell.u(), end.z() + way.dz(cell.f(), cell.s()));
    }

    private List<Placed> add(String name, Piece piece, Heading way, int level) {
        rooms.add(room(piece, way));
        List<Placed> placed = new ArrayList<>();
        for (Cell cell : piece.cells()) {
            Pos pos = at(cell, way);
            blocks.put(pos, cell.kind());
            placed.add(new Placed(pos, cell, way, level));
        }
        for (int number = 1; number <= piece.landings(); number++) {
            List<Pos> landing = piece.landing(number).stream().map(cell -> at(cell, way)).toList();
            if (!landing.isEmpty()) {
                addLanding(landing);
            }
        }

        Pos before = end;
        end = at(piece.end(), way);
        heading = way;
        lastName = name;
        if (way == ahead) {
            sinceSideways += Math.abs(end.x() - before.x()) * Math.abs(ahead.x) + Math.abs(end.z() - before.z()) * Math.abs(ahead.z);
        } else {
            sinceSideways = 0;
            lastSideways = way;
        }
        return Collections.unmodifiableList(placed);
    }

    private void addLanding(List<Pos> at) {
        int number = landings.size();
        landings.add(new Landing(number, at, at.stream().mapToInt(Pos::y).min().orElseThrow()));
        at.forEach(pos -> {
            landingAt.put(pos, number);
            blocks.putIfAbsent(pos, Kind.BLOCK);
        });
    }
}
