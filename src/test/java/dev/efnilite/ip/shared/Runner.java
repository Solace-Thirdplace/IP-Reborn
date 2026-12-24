package dev.efnilite.ip.shared;

import dev.efnilite.ip.shared.Movement.State;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Looks for a way to get from one landing to the next, trying many directions and jump timings. */
final class Runner {

    /** Heights a block can be stood on at: full, slab, trapdoor, honey, fence. */
    private static final double[] TOPS = {1, 0.5, 3 / 16.0, 15 / 16.0, 1.5};
    private static final int DIRECTIONS = 32;
    private static final int KEEP = 2400;
    private static final int LOOK_AHEAD = 8;
    private static final int TICKS = 60;
    private static final int RESTS = 60;
    private static final int ENOUGH = 24;
    private static final int MORE_TICKS = 6;

    private final Movement movement;

    Runner(Movement movement) {
        this.movement = movement;
    }

    /** Everywhere a player can stand still on this block, including over its edges. */
    List<State> restingOn(Pos block) {
        List<State> rests = new ArrayList<>();
        for (double top : TOPS) {
            double y = block.y() + top;
            for (double dx = -0.25; dx <= 1.26; dx += 0.1) {
                for (double dz = -0.25; dz <= 1.26; dz += 0.1) {
                    double x = block.x() + dx, z = block.z() + dz;
                    if (movement.fits(x, y, z) && movement.supported(x, y, z)) {
                        rests.add(new State(x, y, z, 0, 0, 0, true, false));
                    }
                }
            }
        }
        return rests;
    }

    /**
     * @param moving whether they can only be moving when they get there, as on slime
     * @return the ways of being on the target afterwards, empty if it can't be reached
     */
    List<State> reach(List<State> from, List<Pos> target, boolean moving) {
        Set<Pos> cells = new HashSet<>(target);
        double cx = target.stream().mapToInt(Pos::x).average().orElseThrow() + 0.5;
        double cz = target.stream().mapToInt(Pos::z).average().orElseThrow() + 0.5;
        double lowest = Math.min(target.stream().mapToInt(Pos::y).min().orElseThrow(),
                from.stream().mapToDouble(State::y).min().orElse(0) - 1);

        List<State> simple = simpleRuns(from, cells, cx, cz, lowest);
        if (!simple.isEmpty()) {
            return spread(simple, RESTS);
        }

        List<State> found = new ArrayList<>();
        List<State> open = new ArrayList<>(from);
        Set<Long> seen = new HashSet<>();
        int last = TICKS;
        for (int tick = 0; tick < TICKS && !open.isEmpty() && tick <= last; tick++) {
            if (found.size() >= ENOUGH) {
                last = Math.min(last, tick + MORE_TICKS);
            }
            Map<Long, State> next = new HashMap<>();
            for (State state : open) {
                double toX = cx - state.x(), toZ = cz - state.z(), length = Math.max(Math.hypot(toX, toZ), 1.0E-6);
                for (int d = -2; d < DIRECTIONS; d++) {
                    double dirX = d < 0 ? toX / length : Math.cos(Math.PI * 2 * d / DIRECTIONS);
                    double dirZ = d < 0 ? toZ / length : Math.sin(Math.PI * 2 * d / DIRECTIONS);
                    boolean walk = d != -1;
                    for (int j = 0; j < (state.ladder() ? 3 : state.ground() ? 2 : 1); j++) {
                        State after = movement.tick(state, dirX, dirZ, walk, j == 1, j == 2);
                        if (isOn(after, cells)) {
                            found.add(after); // keeping their speed
                            if (!moving) {
                                found.add(after.standing());
                            }
                        } else if (after.y() > lowest - 1) {
                            next.putIfAbsent(key(after), after);
                        }
                    }
                }
            }
            open = new ArrayList<>();
            for (Map.Entry<Long, State> entry : next.entrySet()) {
                if (seen.add(entry.getKey())) {
                    open.add(entry.getValue());
                }
            }
            if (open.size() > KEEP) {
                // Half are the ones whose speed takes them closest to the target, which finds long jumps.
                // The rest are spread out over space, which finds ways around an obstacle.
                open.sort(Comparator.comparingDouble(s -> Math.hypot(cx - s.x() - s.vx() * LOOK_AHEAD, cz - s.z() - s.vz() * LOOK_AHEAD)));
                List<State> kept = new ArrayList<>(open.subList(0, KEEP / 2));
                kept.addAll(spread(open.subList(KEEP / 2, open.size()), KEEP / 2));
                open = kept;
            }
        }
        return spread(found, RESTS);
    }

    /** What a player tries first: run straight at it, jump, and turn at most once in the air. */
    private List<State> simpleRuns(List<State> from, Set<Pos> cells, double cx, double cz, double lowest) {
        List<State> found = new ArrayList<>();
        for (State start : from) {
            double straight = Math.atan2(cz - start.z(), cx - start.x());
            for (double aim : new double[]{0, 0.12, -0.12, 0.3, -0.3}) {
                for (double turn : new double[]{0, 0.35, -0.35}) {
                    for (int jumpAt = 0; jumpAt <= 14; jumpAt++) {
                        State state = start;
                        for (int tick = 0; tick < TICKS && state.y() > lowest - 1; tick++) {
                            double angle = straight + aim + (tick > jumpAt + 2 ? turn : 0);
                            state = movement.tick(state, Math.cos(angle), Math.sin(angle), true, tick == jumpAt, false);
                            if (isOn(state, cells)) {
                                found.add(state);
                                found.add(state.standing());
                                break;
                            }
                        }
                        if (found.size() >= RESTS) {
                            return found;
                        }
                    }
                }
            }
        }
        return found;
    }

    /** Thins out the states evenly over space. */
    private static List<State> spread(List<State> states, int limit) {
        if (states.size() <= limit) {
            return states;
        }
        List<State> sorted = new ArrayList<>(states);
        sorted.sort(Comparator.comparingDouble(s -> s.vx() * s.vx() + s.vz() * s.vz()));
        Map<Pos, List<State>> places = new HashMap<>();
        for (State s : sorted) {
            places.computeIfAbsent(CourseTracker.at(s.x() * 4, s.y() * 2, s.z() * 4), key -> new ArrayList<>()).add(s);
        }
        List<State> kept = new ArrayList<>(limit);
        for (int round = 0; kept.size() < limit; round++) {
            for (List<State> place : places.values()) {
                if (round < place.size() && kept.size() < limit) {
                    // from the front and the back in turn, which are the slowest and the fastest
                    kept.add(place.get(round % 2 == 0 ? round / 2 : place.size() - 1 - round / 2));
                }
            }
        }
        return kept;
    }

    private static boolean isOn(State state, Set<Pos> cells) {
        return state.ladder() && cells.contains(CourseTracker.at(state.x(), state.y(), state.z()))
                || state.ground() && CourseTracker.under(state.x(), state.y(), state.z()).stream().anyMatch(cells::contains);
    }

    private static long key(State s) {
        long key = Math.round(s.x() * 12);
        key = key * 4001 + Math.round(s.y() * 12);
        key = key * 4001 + Math.round(s.z() * 12);
        key = key * 101 + Math.round(s.vy() * 12);
        key = key * 101 + Math.round(s.vx() * 25);
        key = key * 101 + Math.round(s.vz() * 25);
        return key * 2 + (s.ground() ? 1 : 0);
    }
}
