package dev.efnilite.ip.shared;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The vote for a new course. It passes once more than half of the active players want it, so one
 * player who left their computer can't hold it up. Times are in ticks.
 */
public final class CourseVote {

    public enum Result {
        /** The first vote. Everyone should hear about it. */
        STARTED,
        COUNTED,
        /** They voted before, and it hasn't passed yet. */
        ALREADY,
        /** The last vote failed too recently. */
        WAIT,
        PASSED,
        FAILED,
        /** Nothing changed. */
        NONE
    }

    private final int length;
    private final int cooldown;
    private final Set<UUID> votes = new HashSet<>();
    private boolean open;
    private int endsAt;
    private int readyAt = Integer.MIN_VALUE;

    public CourseVote(int length, int cooldown) {
        this.length = length;
        this.cooldown = cooldown;
    }

    /** @param active the players who count, without watchers and players who haven't moved for a while */
    public Result cast(UUID voter, Set<UUID> active, int now) {
        if (now < readyAt) {
            return Result.WAIT;
        }
        boolean first = !open;
        if (first) {
            open = true;
            endsAt = now + length;
        }
        boolean added = votes.add(voter);
        Set<UUID> counted = new HashSet<>(active);
        counted.add(voter); // voting is being active
        if (hasPassed(counted)) {
            close();
            return Result.PASSED;
        }
        return first ? Result.STARTED : added ? Result.COUNTED : Result.ALREADY;
    }

    /** Checks whether it ended, by time or because players left or stopped moving. */
    public Result check(Set<UUID> active, int now) {
        if (!open) {
            return Result.NONE;
        }
        if (hasPassed(active)) {
            close();
            return Result.PASSED;
        }
        if (now >= endsAt) {
            close();
            readyAt = now + cooldown;
            return Result.FAILED;
        }
        return Result.NONE;
    }

    public void leave(UUID player) {
        votes.remove(player);
    }

    /** @return how many active players voted for it */
    public int votes(Set<UUID> active) {
        return (int) votes.stream().filter(active::contains).count();
    }

    /** @return how many votes it takes */
    public static int needed(int active) {
        return active / 2 + 1;
    }

    /** @return ticks until a new vote can start */
    public int waiting(int now) {
        return now < readyAt ? readyAt - now : 0;
    }

    private boolean hasPassed(Set<UUID> active) {
        return !active.isEmpty() && votes(active) >= needed(active.size());
    }

    private void close() {
        open = false;
        votes.clear();
    }
}
