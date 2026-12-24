package dev.efnilite.ip.shared;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Runs complete courses, because one piece could still get in the way of another. */
class WholeCourseTest {

    private static final int JUMPS = 200;

    @Test
    void canBeRunFromTheStart() throws Exception {
        List<Technique> techniques = new ArrayList<>(Techniques.all());
        techniques.addAll(SectionsTest.builtIn());

        List<String> failed = IntStream.range(0, 8).parallel()
                .mapToObj(seed -> run(seed, techniques))
                .flatMap(List::stream)
                .toList();

        assertEquals(List.of(), failed);
    }

    private static List<String> run(long seed, List<Technique> techniques) {
        Pos start = new Pos(0, 137, 0);
        Course course = new Course(seed, techniques, new Course.Limits(100, 200, 4400), start, Heading.EAST);
        Movement movement = new Movement();
        movement.add(start, Kind.BLOCK, Heading.EAST);
        while (course.length() < JUMPS) {
            course.extend().forEach(placed -> assertTrue(Checker.add(movement, placed.cell(), placed.pos(), placed.heading())));
        }

        Runner runner = new Runner(movement);
        List<Movement.State> from = new ArrayList<>(runner.restingOn(start));
        List<String> failed = new ArrayList<>();
        int reached = 0;
        for (int number = 1; number <= JUMPS; number++) {
            List<Pos> landing = course.landing(number).blocks();
            List<Movement.State> after = runner.reach(from, landing, false);
            if (!after.isEmpty()) {
                reached = number;
                from = new ArrayList<>(after);
            } else if (number - reached > 1) { // one place in a section can be passed by, such as the top of a wall
                failed.add("seed " + seed + " jump " + number + ": " + course.landing(number - 1) + " to " + course.landing(number));
                reached = number;
                from = new ArrayList<>();
            } else {
                continue;
            }
            for (Pos pos : landing) {
                from.addAll(runner.restingOn(pos));
            }
        }
        return failed;
    }
}
