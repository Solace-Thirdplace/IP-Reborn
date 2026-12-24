package dev.efnilite.ip.shared;

import dev.efnilite.ip.shared.Movement.State;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Puts a piece in an empty world and runs it. */
final class Checker {

    private static final Pattern FACING = Pattern.compile("facing=(\\w+)");

    private Checker() {
    }

    /** @return the first landing that can't be reached, 0 when the whole piece can be done, -1 when it has blocks this can't judge */
    static int firstImpossible(Piece piece, Heading heading) {
        Movement movement = new Movement();
        movement.add(new Pos(0, 0, 0), Kind.BLOCK, heading);
        for (Cell cell : piece.cells()) {
            if (!add(movement, cell, at(cell, heading), heading)) {
                return -1;
            }
        }
        Runner runner = new Runner(movement);
        List<State> from = new ArrayList<>(runner.restingOn(new Pos(0, 0, 0)));
        int reached = 0;
        for (int number = 1; number <= piece.landings(); number++) {
            List<Cell> landing = piece.landing(number);
            if (landing.isEmpty()) {
                continue;
            }
            Kind kind = kind(landing.get(0));
            List<State> after = runner.reach(from, landing.stream().map(cell -> at(cell, heading)).toList(),
                    kind == Kind.SLIME);
            if (!after.isEmpty()) {
                from.clear();
                from.addAll(after);
                if (kind != Kind.SLIME && kind != Kind.LADDER) { // once there, they can walk around on it
                    landing.forEach(cell -> from.addAll(runner.restingOn(at(cell, heading))));
                }
                reached = number;
            } else if (number - reached > 1 || number == piece.landings()) { // a place in a section can be passed by, such as the top of a wall
                return number;
            }
        }
        return 0;
    }

    static Pos at(Cell cell, Heading heading) {
        return new Pos(heading.dx(cell.f(), cell.s()), cell.u(), heading.dz(cell.f(), cell.s()));
    }

    static Kind kind(Cell cell) {
        if (cell.kind() != Kind.SECTION) {
            return cell.kind();
        }
        return switch (Sections.id(cell.data())) {
            case "smooth_quartz" -> Kind.BLOCK;
            case "smooth_quartz_slab" -> cell.data().contains("type=bottom") ? Kind.SLAB : cell.data().contains("type=double") ? Kind.BLOCK : null;
            case "ladder" -> Kind.LADDER;
            case "honey_block" -> Kind.HONEY;
            case "packed_ice" -> Kind.ICE;
            case "slime_block" -> Kind.SLIME;
            case "oak_fence" -> Kind.FENCE;
            default -> null;
        };
    }

    static boolean add(Movement movement, Cell cell, Pos pos, Heading heading) {
        Heading face = heading.turn(cell.face());
        if (cell.data() != null) {
            switch (Sections.id(cell.data())) {
                case "oak_fence" -> {
                    List<Heading> arms = new ArrayList<>();
                    for (Heading side : Heading.values()) {
                        if (cell.data().contains(side.name().toLowerCase() + "=true")) {
                            arms.add(face.turn(side.ordinal()));
                        }
                    }
                    movement.addFence(pos, arms);
                    return true;
                }
                case "oak_door", "oak_trapdoor" -> {
                    if (!cell.data().contains(cell.data().contains("half=bottom") ? "open=true" : "open=false")) {
                        return false;
                    }
                    Matcher facing = FACING.matcher(cell.data());
                    if (!facing.find()) {
                        return false;
                    }
                    movement.addPlate(pos, face.turn(Heading.valueOf(facing.group(1).toUpperCase()).ordinal() + 2));
                    return true;
                }
                default -> {
                }
            }
        }
        Kind kind = kind(cell);
        if (kind == null) {
            return false;
        }
        if (cell.data() != null) {
            Matcher facing = FACING.matcher(cell.data());
            if (facing.find()) {
                face = face.turn(Heading.valueOf(facing.group(1).toUpperCase()).ordinal());
            }
        }
        movement.add(pos, kind, face);
        return true;
    }
}
