package dev.efnilite.ip.shared;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CourseRunTest {

    private final Course course = course();

    private static Course course() {
        Course course = new Course(5, Techniques.all(), new Course.Limits(100, 200, 4400), new Pos(0, 137, 0), Heading.EAST);
        while (course.length() < 120) {
            course.extend();
        }
        return course;
    }

    private int land(CourseRun run, int number) {
        return run.land(course, course.landing(number).blocks());
    }

    @Test
    void everyJumpIsAPoint() {
        CourseRun run = new CourseRun();
        assertEquals(0, land(run, 0));
        for (int number = 1; number <= 100; number++) {
            assertEquals(1, land(run, number));
            assertEquals(number, run.score());
        }
    }

    @Test
    void goingBackGivesNothing() {
        CourseRun run = new CourseRun();
        land(run, 1);
        land(run, 2);
        assertEquals(0, land(run, 1));
        assertEquals(0, land(run, 2));
        assertEquals(1, land(run, 3));
        assertEquals(3, run.score());
    }

    @Test
    void otherBlocksGiveNothing() {
        CourseRun run = new CourseRun();
        assertEquals(0, run.land(course, List.of(new Pos(500, 500, 500))));
        assertEquals(0, run.score());
    }

    @Test
    void oneFallLeavesTheOthersAlone() {
        CourseRun falls = new CourseRun(), stays = new CourseRun();
        for (int number = 1; number <= 40; number++) {
            land(falls, number);
            land(stays, number);
        }
        falls.restart();
        assertEquals(0, falls.score());
        assertEquals(40, stays.score());
        assertEquals(1, land(stays, 41));
        assertEquals(1, land(falls, 1), "starts at the first jump again");
    }

    @Test
    void aLateJoinerCanRunTheWholeCourse() {
        CourseRun leader = new CourseRun();
        for (int number = 1; number <= 100; number++) {
            land(leader, number);
        }
        CourseRun late = new CourseRun();
        for (int number = 1; number <= 100; number++) {
            assertTrue(course.landing(number).blocks().stream().allMatch(course::contains), "still there");
            assertEquals(1, land(late, number));
        }
    }

    @Test
    void aFallIsFiveBlocksBelowTheCourseAroundThem() {
        CourseRun run = new CourseRun();
        for (int number = 1; number <= 60; number++) {
            land(run, number);
            int lowest = Integer.MAX_VALUE;
            for (int near = number - 1; near <= number + 4; near++) {
                lowest = Math.min(lowest, course.landing(near).lowest());
            }
            assertFalse(run.hasFallen(course, course.landing(number).lowest() + 1));
            assertFalse(run.hasFallen(course, lowest - 5));
            assertTrue(run.hasFallen(course, lowest - 5.1));
        }
    }
}
