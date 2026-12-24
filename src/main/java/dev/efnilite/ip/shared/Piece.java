package dev.efnilite.ip.shared;

import java.util.List;

/**
 * A technique or section, from the first jump up to its last landing. The player starts on the
 * block at 0, 0, 0 and the last landing is a plain block with room around it, so any piece can
 * follow any other.
 */
public record Piece(String name, List<Cell> cells) {

    public Piece {
        cells = List.copyOf(cells);
        if (cells.stream().noneMatch(cell -> cell.landing() > 0)) {
            throw new IllegalArgumentException(name + " has nothing to land on");
        }
    }

    public int landings() {
        return cells.stream().mapToInt(Cell::landing).max().orElseThrow();
    }

    public List<Cell> landing(int number) {
        return cells.stream().filter(cell -> cell.landing() == number).toList();
    }

    /** @return the block the next piece starts from: the furthest one of the last landing */
    public Cell end() {
        return landing(landings()).stream()
                .max((a, b) -> a.f() != b.f() ? a.f() - b.f() : a.u() != b.u() ? a.u() - b.u() : Math.abs(b.s()) - Math.abs(a.s()))
                .orElseThrow();
    }

    public Piece mirrored() {
        return new Piece(name, cells.stream().map(Cell::mirrored).toList());
    }
}
