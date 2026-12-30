package dev.efnilite.ip.shared;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.efnilite.ip.shared.Kind.*;

/**
 * The jumps a shared course is made of. JumpsArePossibleTest runs the game's movement rules
 * against every one of them, so a new jump or size belongs here only if that test passes.
 */
public final class Techniques {

    private static final int FORWARD = 0;
    private static final int BACK = 2;

    /** The plainest jump there is, used when nothing else fits. */
    static final Piece FALLBACK = piece("gap", b -> b.land(3, 0, 0));

    /** Plain jumps to leave a tight spot with. */
    static final List<Piece> WAYS_OUT = List.of(FALLBACK, piece("gap", b -> b.land(2, 0, 0)),
            piece("gap", b -> b.land(3, 0, 1)), piece("gap", b -> b.land(2, 0, 1)),
            piece("gap", b -> b.land(3, 0, -1)), piece("gap", b -> b.land(4, 0, -2)), piece("gap", b -> b.land(2, 0, -3)));

    /** A flat platform to land on safely, with room for a few players. */
    static final Piece CHECKPOINT = piece("checkpoint", b -> {
        for (int f = 3; f <= 5; f++) {
            for (int s = -1; s <= 1; s++) {
                b.put(f, s, 0, Kind.CHECKPOINT, FORWARD, 1);
            }
        }
    });

    private Techniques() {
    }

    public static List<Technique> all() {
        List<Technique> all = new ArrayList<>();
        all.add(new Technique("gap", 1, gaps()));
        all.add(new Technique("diagonal", 1, List.of(
                both("diagonal", b -> b.land(2, 2, 0)),
                both("diagonal", b -> b.land(3, 2, 0)),
                both("diagonal", b -> b.land(3, 3, 0)),
                both("diagonal", b -> b.land(2, 3, -1))).stream().flatMap(List::stream).toList()));
        all.add(new Technique("platform", 1, both("platform", b -> {
            for (int f = 4; f <= 5; f++) {
                for (int s = 0; s <= 1; s++) {
                    b.put(f, s, 0, BLOCK, FORWARD, 1);
                }
            }
        })));
        all.add(new Technique("slabs", 1, List.of(
                piece("slabs", b -> b.on(2, 0, 1, SLAB).land(4, 0, 1)),
                piece("slabs", b -> b.on(3, 0, 1, SLAB).land(5, 0, 1).on(7, 0, 2, SLAB).land(9, 0, 2)))));
        all.add(new Technique("stairs", 1, List.of(
                piece("stairs", b -> b.on(3, 0, 1, STAIRS).put(4, 0, 1, BLOCK, FORWARD, 1)),
                piece("stairs", b -> b.on(3, 0, 1, STAIRS).put(4, 0, 2, STAIRS, FORWARD, 1).put(5, 0, 2, BLOCK, FORWARD, 1)))));
        all.add(new Technique("trapdoor", 1, List.of(
                piece("trapdoor", b -> b.on(3, 0, 1, TRAPDOOR).land(6, 0, 0)),
                piece("trapdoor", b -> b.on(3, 0, 1, TRAPDOOR).on(6, 0, 1, TRAPDOOR).land(9, 0, 1)))));

        all.add(new Technique("ladder", 2, List.of(
                piece("ladder", b -> b.ladder(2, 0, 1, 3).land(3, 0, 3)),
                piece("ladder", b -> b.ladder(3, 0, 1, 2).land(4, 0, 2)))));
        all.add(new Technique("slime", 2, List.of(
                piece("slime", b -> b.on(3, 0, -3, SLIME).land(6, 0, -2)),
                piece("slime", b -> b.on(3, 0, -4, SLIME).land(6, 0, -3)))));
        all.add(new Technique("ice", 2, List.of(
                piece("ice", b -> b.on(3, 0, 0, ICE).land(7, 0, 0)),
                piece("ice", b -> b.on(3, 0, 0, ICE).on(6, 0, 0, ICE).land(9, 0, 1)))));
        all.add(new Technique("fence", 2, List.of(
                piece("fence", b -> b.on(3, 0, 0, FENCE).land(6, 0, 0)),
                piece("fence", b -> b.on(3, 0, 0, FENCE).on(5, 0, 1, FENCE).land(8, 0, 1)))));
        all.add(new Technique("pane", 2, List.of(
                piece("pane", b -> b.on(3, 0, 0, PANE).land(6, 0, 0)),
                piece("pane", b -> b.on(3, 0, -1, PANE).on(5, 0, 0, PANE).land(8, 0, 0)))));
        all.add(new Technique("low-ceiling", 2, List.of(
                piece("low-ceiling", b -> b.on(3, 0, 0, BLOCK).ceiling(3, 5, 0, 3).land(7, 0, 0)))));
        all.add(new Technique("corner", 2, List.of(
                both("corner", b -> b.wall(1, 1, 1, 3).land(2, 2, 0)),
                both("corner", b -> b.wall(2, 1, 1, 3).land(3, 2, 0))).stream().flatMap(List::stream).toList()));

        all.add(new Technique("long", 3, List.of(
                piece("long", b -> b.runway(3, 4, 0).land(9, 0, 0)),
                piece("long", b -> b.runway(3, 4, 0).land(9, 0, -1)))));
        all.add(new Technique("neo", 3, List.of(
                piece("neo", b -> b.wall(1, 0, 1, 3).on(2, 0, 0, BLOCK).land(5, 0, 0)))));
        all.add(new Technique("ladder-to-ladder", 3, both("ladder-to-ladder", b ->
                b.ladder(2, 0, 1, 2).wall(3, 0, 2, 4).ladder(2, 3, 1, 3).land(3, 3, 3))));
        all.add(new Technique("honey", 3, both("honey", b -> {
            for (int f = 3; f <= 6; f++) {
                for (int u = 0; u <= 2; u++) {
                    b.put(f, 1, u, HONEY, FORWARD, 0);
                }
            }
            for (int f = 8; f <= 9; f++) {
                b.put(f, 0, -3, BLOCK, FORWARD, 1).put(f, 1, -3, BLOCK, FORWARD, 1);
            }
        })));
        all.add(new Technique("ice-ceiling", 3, List.of(
                piece("ice-ceiling", b -> b.on(3, 0, 0, ICE).put(4, 0, 0, ICE, FORWARD, 1).ceiling(3, 6, 0, 3).land(8, 0, 0)))));

        all.add(new Technique("fences-far", 4, List.of(
                piece("fences-far", b -> b.on(3, 0, 0, FENCE).on(7, 0, 0, FENCE).land(10, 0, 1)))));
        all.add(new Technique("panes-far", 4, List.of(
                piece("panes-far", b -> b.on(4, 0, 0, PANE).on(7, 0, 0, PANE).land(10, 0, 0)))));
        all.add(new Technique("double-long", 4, List.of(
                piece("double-long", b -> b.runway(3, 4, 0).runway(9, 10, 0).land(15, 0, 0)))));
        all.add(new Technique("double-neo", 4, List.of(
                piece("double-neo", b -> b.wall(1, 0, 1, 3).on(2, 0, 0, BLOCK).wall(3, 0, 1, 3).on(4, 0, 0, BLOCK).land(7, 0, 0)))));
        all.add(new Technique("ladder-far", 4, List.of(
                piece("ladder-far", b -> b.ladder(4, 0, 1, 3).land(5, 0, 3)))));
        return List.copyOf(all);
    }

    private static List<Piece> gaps() {
        List<Piece> gaps = new ArrayList<>();
        int[][] sizes = {{2, 0}, {3, 0}, {4, 0}, {2, 1}, {3, 1}, {3, -1}, {4, -1}, {3, -2}, {4, -2}}; // forward, up
        for (int[] size : sizes) {
            gaps.add(piece("gap", b -> b.land(size[0], 0, size[1])));
            gaps.addAll(both("gap", b -> b.land(size[0], 1, size[1])));
        }
        return gaps;
    }

    private static List<Piece> both(String name, Consumer<Builder> parts) {
        Piece right = piece(name, parts);
        return List.of(right, right.mirrored());
    }

    private static Piece piece(String name, Consumer<Builder> parts) {
        Builder builder = new Builder();
        parts.accept(builder);
        return new Piece(name, builder.cells);
    }

    private static final class Builder {

        private final List<Cell> cells = new ArrayList<>();
        private int landings;

        Builder put(int f, int s, int u, Kind kind, int face, int landing) {
            cells.add(new Cell(f, s, u, kind, face, landing));
            landings = Math.max(landings, landing);
            return this;
        }

        /** The next landing. */
        Builder on(int f, int s, int u, Kind kind) {
            return put(f, s, u, kind, FORWARD, landings + 1);
        }

        Builder land(int f, int s, int u) {
            return on(f, s, u, BLOCK);
        }

        /** A row of blocks as the next landing, to run up on. */
        Builder runway(int from, int to, int u) {
            int landing = landings + 1;
            for (int f = from; f <= to; f++) {
                put(f, 0, u, BLOCK, FORWARD, landing);
            }
            return this;
        }

        Builder wall(int f, int s, int from, int to) {
            for (int u = from; u <= to; u++) {
                put(f, s, u, WALL, FORWARD, 0);
            }
            return this;
        }

        Builder ceiling(int from, int to, int s, int u) {
            for (int f = from; f <= to; f++) {
                put(f, s, u, WALL, FORWARD, 0);
            }
            return this;
        }

        /** A ladder to climb as the next landing, facing the player, with a wall behind it up to one below its top. */
        Builder ladder(int f, int s, int from, int to) {
            int landing = landings + 1;
            for (int u = from; u <= to; u++) {
                put(f, s, u, LADDER, BACK, landing);
                if (u < to) {
                    put(f + 1, s, u, WALL, FORWARD, 0);
                }
            }
            return this;
        }
    }
}
