package dev.efnilite.ip.shared;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the game's movement rules against every technique, in every size and direction. */
class JumpsArePossibleTest {

    @Test
    void everyTechniqueCanBeDoneInEveryDirection() {
        List<Technique> all = new ArrayList<>(Techniques.all());
        all.add(new Technique("way out", 1, Techniques.WAYS_OUT));
        all.add(new Technique("checkpoint", 1, List.of(Techniques.CHECKPOINT)));
        List<String> failed = all.stream()
                .flatMap(technique -> technique.variants().stream()).toList().parallelStream()
                .flatMap(piece -> java.util.Arrays.stream(Heading.values())
                        .filter(heading -> Checker.firstImpossible(piece, heading) != 0)
                        .map(heading -> piece.name() + " " + heading + " fails at landing " + Checker.firstImpossible(piece, heading) + ": " + piece.cells()))
                .toList();

        assertEquals(List.of(), failed);
    }

    /** If the movement were too generous, the test above would prove nothing. */
    @Test
    void knowsWhatAPlayerCannotDo() {
        assertImpossible(new Cell(6, 0, 0, Kind.BLOCK, 0, 1)); // five blocks of air
        assertImpossible(new Cell(5, 0, 1, Kind.BLOCK, 0, 1)); // four, and one up
        assertImpossible(new Cell(2, 0, 2, Kind.BLOCK, 0, 1)); // two up
        assertImpossible(new Cell(3, 0, 1, Kind.FENCE, 0, 1)); // a fence is half a block higher
        assertImpossible(new Cell(8, 0, -3, Kind.BLOCK, 0, 1)); // needs the honey wall
        assertPossible(new Cell(5, 0, 0, Kind.BLOCK, 0, 1));
        assertPossible(new Cell(4, 0, 1, Kind.BLOCK, 0, 1));
    }

    @Test
    void theLastBlockOfAPieceIsPlainAndHasRoom() {
        for (Technique technique : Techniques.all()) {
            for (Piece piece : technique.variants()) {
                Cell end = piece.end();
                assertEquals(Kind.BLOCK, end.kind(), piece.name());
                assertTrue(piece.cells().stream().noneMatch(cell -> cell.f() == end.f() && cell.s() == end.s()
                        && cell.u() > end.u() && cell.u() <= end.u() + 3), piece.name());
            }
        }
    }

    private static void assertImpossible(Cell cell) {
        assertEquals(1, Checker.firstImpossible(new Piece("test", List.of(cell)), Heading.EAST), cell.toString());
    }

    private static void assertPossible(Cell cell) {
        assertEquals(0, Checker.firstImpossible(new Piece("test", List.of(cell)), Heading.EAST), cell.toString());
    }
}
