package dev.efnilite.ip.shared;

import java.util.List;

/** How far one player is on a course. Players share the course, but each has a run of their own. */
public final class CourseRun {

    /** How far below the course around them a player is when they have fallen. */
    private static final int FALL = 5;
    /** The jumps before and after the player's that count as around them. */
    private static final int BEHIND = 1;
    private static final int AHEAD = 4;

    private int at;
    private int score;

    /** @return one point for every jump of this run */
    public int score() {
        return score;
    }

    /**
     * @param under the blocks that can be holding up the player, nearest first
     * @return the points this is worth: 0 when they have been here before or it isn't part of the course
     */
    public int land(Course course, List<Pos> under) {
        int number = under.stream().mapToInt(course::landingAt).filter(landing -> landing >= 0).findFirst().orElse(-1);
        if (number < 0) {
            return 0;
        }
        at = number;
        int points = Math.max(0, number - score);
        score += points;
        return points;
    }

    public boolean hasFallen(Course course, double y) {
        int lowest = Integer.MAX_VALUE;
        for (int number = Math.max(0, at - BEHIND); number <= Math.min(course.length(), at + AHEAD); number++) {
            lowest = Math.min(lowest, course.landing(number).lowest());
        }
        return y < lowest - FALL;
    }

    /** @return the checkpoint they go back to, 0 for the start. Their score is what it was there */
    public int fall(Course course) {
        score = course.checkpoint(score);
        at = score;
        return score;
    }
}
