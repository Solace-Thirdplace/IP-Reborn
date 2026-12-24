package dev.efnilite.ip.player;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActionBarTest {

    @Test
    void showsTheStoredRecord() {
        assertEquals("3/20 at 00:04", ParkourUser.fillActionBar("%score%/%high_score% at %time%", 3, 20, "00:04"));
    }

    @Test
    void recordFollowsTheScoreOnceItIsBeaten() {
        assertEquals("21/21", ParkourUser.fillActionBar("%score%/%high_score%", 21, 20, "00:40"));
    }
}
