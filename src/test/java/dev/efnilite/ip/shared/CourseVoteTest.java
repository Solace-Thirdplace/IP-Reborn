package dev.efnilite.ip.shared;

import dev.efnilite.ip.shared.CourseVote.Result;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourseVoteTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), D = new UUID(0, 4);

    private final CourseVote vote = new CourseVote(600, 2400);

    @Test
    void aloneItPassesAtOnce() {
        assertEquals(Result.PASSED, vote.cast(A, Set.of(A), 0));
    }

    @Test
    void takesMoreThanHalf() {
        Set<UUID> four = Set.of(A, B, C, D);
        assertEquals(Result.STARTED, vote.cast(A, four, 0));
        assertEquals(Result.COUNTED, vote.cast(B, four, 10), "half isn't enough");
        assertEquals(Result.PASSED, vote.cast(C, four, 20));
    }

    @Test
    void twoPlayersBothHaveToAgree() {
        assertEquals(Result.STARTED, vote.cast(A, Set.of(A, B), 0));
        assertEquals(Result.PASSED, vote.cast(B, Set.of(A, B), 5));
    }

    @Test
    void votingTwiceCountsOnce() {
        Set<UUID> three = Set.of(A, B, C);
        vote.cast(A, three, 0);
        assertEquals(Result.ALREADY, vote.cast(A, three, 10));
        assertEquals(1, vote.votes(three));
    }

    @Test
    void playersWhoStoppedMovingDontCount() {
        vote.cast(A, Set.of(A, B), 0);
        assertEquals(Result.NONE, vote.check(Set.of(A, B), 20));
        assertEquals(Result.PASSED, vote.check(Set.of(A), 40));
    }

    @Test
    void someoneLeavingCanDecideIt() {
        Set<UUID> four = Set.of(A, B, C, D);
        vote.cast(A, four, 0);
        vote.cast(B, four, 0);
        vote.leave(D);
        assertEquals(Result.PASSED, vote.check(Set.of(A, B, C), 20));
    }

    @Test
    void theVoteOfSomeoneWhoLeftIsGone() {
        Set<UUID> four = Set.of(A, B, C, D);
        vote.cast(A, four, 0);
        vote.cast(B, four, 0);
        vote.leave(B);
        assertEquals(Result.NONE, vote.check(Set.of(A, C, D), 20));
        assertEquals(Result.PASSED, vote.cast(C, Set.of(A, C, D), 30));
    }

    @Test
    void failsWhenTimeIsUpAndThenHasToWait() {
        Set<UUID> three = Set.of(A, B, C);
        vote.cast(A, three, 0);
        assertEquals(Result.NONE, vote.check(three, 599));
        assertEquals(Result.FAILED, vote.check(three, 600));
        assertEquals(Result.WAIT, vote.cast(B, three, 700));
        assertEquals(2300, vote.waiting(700));
        assertEquals(Result.STARTED, vote.cast(B, three, 3000), "earlier votes don't count for the next one");
        assertEquals(1, vote.votes(three));
    }

    @Test
    void nobodyActiveIsNotAMajority() {
        vote.cast(A, Set.of(A, B), 0);
        assertEquals(Result.NONE, vote.check(Set.of(), 20));
    }
}
