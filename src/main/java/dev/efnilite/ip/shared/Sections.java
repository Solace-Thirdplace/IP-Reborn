package dev.efnilite.ip.shared;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns a saved parkour section into a {@link Piece}. A section starts at lime wool and ends at
 * red wool. What lies between is worked out from the blocks, so every jump inside it counts.
 */
public final class Sections {

    /** Blocks between the previous landing and the first block of a section. */
    private static final int APPROACH = 3;
    private static final Set<String> NO_FOOTING = Set.of("air", "cave_air", "void_air", "oak_door", "torch", "wall_torch", "lever", "light", "barrier");

    private Sections() {
    }

    /**
     * @param blocks block data by position, as saved
     * @return the section running east, or null when it has no start or end or goes behind its own start
     */
    public static @Nullable Piece read(String name, Map<Pos, String> blocks) {
        Pos start = find(blocks, "lime_wool");
        Pos end = find(blocks, "red_wool");
        if (start == null || end == null) {
            return null;
        }
        int dx = end.x() - start.x();
        int dz = end.z() - start.z();
        Heading heading = Math.abs(dx) >= Math.abs(dz) ? dx >= 0 ? Heading.EAST : Heading.WEST : dz >= 0 ? Heading.SOUTH : Heading.NORTH;

        Map<Pos, String> turned = new HashMap<>(); // x forward, z right
        blocks.forEach((pos, data) -> {
            if (id(data).endsWith("air")) {
                return;
            }
            int x = pos.x() - start.x(), z = pos.z() - start.z();
            turned.put(new Pos(x * heading.x + z * heading.z + APPROACH, pos.y() - start.y(), -x * heading.z + z * heading.x), data);
        });
        if (turned.keySet().stream().anyMatch(pos -> pos.x() < 1)) {
            return null;
        }

        Map<Pos, Integer> landings = landings(turned, new Pos(APPROACH, 0, 0), new Pos(
                dx * heading.x + dz * heading.z + APPROACH, end.y() - start.y(), -dx * heading.z + dz * heading.x));
        int quarters = -heading.ordinal(); // from how it was saved to running east
        List<Cell> cells = new ArrayList<>();
        turned.forEach((pos, data) -> {
            boolean wool = id(data).equals("lime_wool") || id(data).equals("red_wool");
            cells.add(new Cell(pos.x(), pos.z(), pos.y(), wool ? Kind.BLOCK : Kind.SECTION, Math.floorMod(quarters, 4),
                    landings.getOrDefault(pos, 0), wool ? null : data));
        });
        cells.sort(Comparator.comparingInt(Cell::f).thenComparingInt(Cell::s).thenComparingInt(Cell::u)); // a map has no fixed order, the course needs one
        return new Piece(name, cells);
    }

    /**
     * @param difficulty from schematics.yml, 0.25 to 1
     * @return the level a section comes up at, 1 to 4
     */
    static int level(double difficulty) {
        return Math.clamp((int) Math.ceil(difficulty * 4), 1, 4);
    }

    static String id(String data) {
        int state = data.indexOf('[');
        String id = state < 0 ? data : data.substring(0, state);
        return id.substring(id.indexOf(':') + 1);
    }

    private static @Nullable Pos find(Map<Pos, String> blocks, String id) {
        return blocks.entrySet().stream().filter(entry -> id(entry.getValue()).equals(id)).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private static boolean climbable(String data) {
        return data != null && Set.of("ladder", "scaffolding", "vine").contains(id(data));
    }

    /** Numbers the places to stand from the start to the end, following the shortest hops. */
    private static Map<Pos, Integer> landings(Map<Pos, String> blocks, Pos start, Pos end) {
        List<Set<Pos>> places = places(blocks);
        int from = indexOf(places, start), to = indexOf(places, end);
        if (from < 0 || to < 0) {
            return Map.of(start, 1, end, 2);
        }

        double[] cost = new double[places.size()];
        int[] previous = new int[places.size()];
        boolean[] done = new boolean[places.size()];
        Arrays.fill(cost, Double.MAX_VALUE);
        Arrays.fill(previous, -1);
        cost[from] = 0;
        while (!done[to]) {
            int next = -1;
            for (int i = 0; i < cost.length; i++) {
                if (!done[i] && (next < 0 || cost[i] < cost[next])) {
                    next = i;
                }
            }
            done[next] = true;
            for (int i = 0; i < cost.length; i++) {
                double total = cost[next] + hop(blocks, places.get(next), places.get(i));
                if (!done[i] && total < cost[i]) {
                    cost[i] = total;
                    previous[i] = next;
                }
            }
        }

        List<Integer> path = new ArrayList<>();
        for (int at = to; at >= 0; at = previous[at]) {
            path.add(0, at);
        }
        Map<Pos, Integer> landings = new HashMap<>();
        for (int i = 0; i < path.size(); i++) {
            int number = i + 1;
            places.get(path.get(i)).forEach(pos -> landings.put(pos, number));
        }
        return landings;
    }

    /** Connected blocks a player can stand on or climb. */
    private static List<Set<Pos>> places(Map<Pos, String> blocks) {
        Set<Pos> open = new HashSet<>();
        blocks.forEach((pos, data) -> {
            boolean room = free(blocks, pos.x(), pos.y() + 1, pos.z()) && free(blocks, pos.x(), pos.y() + 2, pos.z());
            if (climbable(data) || room && !NO_FOOTING.contains(id(data))) {
                open.add(pos);
            }
        });
        List<Set<Pos>> places = new ArrayList<>();
        List<Pos> ordered = new ArrayList<>(open);
        ordered.sort(Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y));
        for (Pos first : ordered) {
            if (!open.remove(first)) {
                continue;
            }
            Set<Pos> place = new HashSet<>();
            List<Pos> todo = new ArrayList<>(List.of(first));
            while (!todo.isEmpty()) {
                Pos pos = todo.remove(todo.size() - 1);
                place.add(pos);
                boolean climb = climbable(blocks.get(pos));
                int[][] sides = climb ? new int[][]{{0, 1, 0}, {0, -1, 0}} : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
                for (int[] side : sides) {
                    Pos beside = new Pos(pos.x() + side[0], pos.y() + side[1], pos.z() + side[2]);
                    if (open.contains(beside) && climbable(blocks.get(beside)) == climb) {
                        open.remove(beside);
                        todo.add(beside);
                    }
                }
            }
            places.add(place);
        }
        return places;
    }

    private static boolean free(Map<Pos, String> blocks, int x, int y, int z) {
        String data = blocks.get(new Pos(x, y, z));
        return data == null || climbable(data) || NO_FOOTING.contains(id(data));
    }

    private static int indexOf(List<Set<Pos>> places, Pos pos) {
        for (int i = 0; i < places.size(); i++) {
            if (places.get(i).contains(pos)) {
                return i;
            }
        }
        return -1;
    }

    /** Longer hops cost much more, so the path uses every place on the way. */
    private static double hop(Map<Pos, String> blocks, Set<Pos> from, Set<Pos> to) {
        double best = Double.MAX_VALUE;
        for (Pos a : from) {
            for (Pos b : to) {
                double flat = Math.pow(a.x() - b.x(), 2) + Math.pow(a.z() - b.z(), 2);
                int up = b.y() - a.y();
                boolean tooHigh = up > 1 && !climbable(blocks.get(a)) && !climbable(blocks.get(b));
                best = Math.min(best, flat + up * up + (tooHigh ? 1000 : 0));
            }
        }
        return best;
    }
}
