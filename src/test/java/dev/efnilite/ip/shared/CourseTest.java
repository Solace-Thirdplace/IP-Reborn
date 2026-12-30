package dev.efnilite.ip.shared;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class CourseTest {

    private static final Pos START = new Pos(0, 137, 0);
    private static final Course.Limits LIMITS = new Course.Limits(100, 200, 4400);

    private static List<Technique> techniques() throws Exception {
        List<Technique> all = new ArrayList<>(Techniques.all());
        all.addAll(SectionsTest.builtIn());
        return all;
    }

    private static List<Course.Placed> build(Course course, int jumps) {
        List<Course.Placed> placed = new ArrayList<>();
        while (course.length() < jumps) {
            placed.addAll(course.extend());
        }
        return placed;
    }

    @Test
    void theSameSeedGivesTheSameCourse() throws Exception {
        List<Course.Placed> first = build(new Course(42, techniques(), LIMITS, START, Heading.EAST), 300);
        assertEquals(first, build(new Course(42, techniques(), LIMITS, START, Heading.EAST), 300));
        assertNotEquals(first, build(new Course(43, techniques(), LIMITS, START, Heading.EAST), 300));
    }

    @Test
    void neverOverlapsAnEarlierPart() throws Exception {
        List<Technique> techniques = techniques();
        IntStream.range(0, 300).parallel().forEach(seed -> {
            Set<Pos> seen = new HashSet<>(Set.of(START));
            build(new Course(seed, techniques, LIMITS, START, Heading.values()[seed % 4]), 400)
                    .forEach(placed -> assertTrue(seen.add(placed.pos()), "seed " + seed + " at " + placed));
        });
    }

    @Test
    void staysInItsArea() throws Exception {
        List<Technique> techniques = techniques();
        Course.Limits small = new Course.Limits(100, 200, 150);
        IntStream.range(0, 100).parallel().forEach(seed -> {
            Set<Pos> seen = new HashSet<>(Set.of(START));
            for (Course.Placed placed : build(new Course(seed, techniques, small, START, Heading.EAST), 600)) {
                Pos pos = placed.pos();
                assertTrue(pos.y() >= 100 && pos.y() <= 200, "height " + pos + " seed " + seed);
                assertTrue(Math.abs(pos.x()) < 150 + 100, "turns around at the edge: " + pos + " seed " + seed);
                assertTrue(seen.add(pos), "overlaps after turning around: " + pos + " seed " + seed);
            }
        });
    }

    @Test
    void neverRepeatsATechnique() throws Exception {
        Course course = new Course(7, techniques(), LIMITS, START, Heading.EAST);
        String last = null;
        for (int i = 0; i < 400; i++) {
            course.extend();
            assertNotEquals(last, course.lastName(), "piece " + i);
            last = course.lastName();
        }
    }

    @Test
    void getsHarderAndKeepsEasierJumps() throws Exception {
        Map<String, Integer> levels = new HashMap<>();
        Techniques.all().forEach(technique -> levels.put(technique.name(), technique.level()));
        int[][] used = new int[5][5];
        for (int seed = 0; seed < 50; seed++) {
            Course course = new Course(seed, Techniques.all(), LIMITS, START, Heading.EAST);
            while (course.length() < 300) {
                int level = Course.level(course.length());
                course.extend();
                if (course.lastName().equals("checkpoint")) {
                    continue;
                }
                used[level][levels.get(course.lastName())]++;
            }
        }
        for (int level = 1; level <= 4; level++) {
            for (int technique = 1; technique <= 4; technique++) {
                assertEquals(technique <= level, used[level][technique] > 0, "level " + level + " technique " + technique);
            }
            assertTrue(used[level][level] > used[level][1] || level == 1, "level " + level + " is mostly its own jumps");
        }
    }

    @Test
    void hasACheckpointAtEveryDifficultyChange() throws Exception {
        List<Technique> techniques = techniques();
        IntStream.range(0, 300).parallel().forEach(seed -> {
            Course course = new Course(seed, techniques, LIMITS, START, Heading.values()[seed % 4]);
            List<Integer> starts = new ArrayList<>();
            while (course.length() < 400) {
                course.extend();
                if (course.lastName().equals("checkpoint")) {
                    starts.add(course.length());
                    assertEquals(9, course.landing(course.length()).blocks().size());
                    assertEquals(course.length(), course.checkpoint(course.length()));
                }
            }
            assertEquals(3, starts.size(), "seed " + seed + " has " + starts);
            for (int i = 0; i < 3; i++) {
                int change = List.of(25, 75, 150).get(i);
                assertTrue(starts.get(i) >= change && starts.get(i) <= change + 10, "seed " + seed + " has " + starts);
                assertEquals(i == 0 ? 0 : starts.get(i - 1), course.checkpoint(starts.get(i) - 1));
            }
            assertEquals(starts.get(2), course.checkpoint(400));
        });
    }

    @Test
    void levelsStartWhereTheyShould() {
        assertEquals(List.of(1, 1, 2, 2, 3, 3, 4, 4),
                IntStream.of(0, 24, 25, 74, 75, 149, 150, 1000).map(Course::level).boxed().toList());
    }

    @Test
    void worksWithEveryTechniqueOff() {
        assertTrue(build(new Course(1, List.of(), LIMITS, START, Heading.EAST), 50).size() >= 50);
    }
}
