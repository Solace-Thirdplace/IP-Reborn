package dev.efnilite.ip.api;

import dev.efnilite.ip.mode.Modes;
import dev.efnilite.ip.player.ParkourPlayer;
import dev.efnilite.ip.session.Session;
import dev.efnilite.ip.shared.SharedMode;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What other plugins can ask about the course everyone shares, when shared-course is on. */
@SuppressWarnings("unused")
public final class SharedCourse {

    private SharedCourse() {
    }

    public static boolean isOn() {
        return SharedMode.isOn();
    }

    /** @return the players on the course, the one who has been there longest first. Watchers aren't included. */
    public static @NotNull List<Player> getPlayers() {
        Session session = SharedMode.current();
        return session == null ? List.of() : session.getPlayers().stream().map(playing -> playing.player).toList();
    }

    /** @return the score of the player's current run, 0 when they aren't playing */
    public static int getScore(@NotNull Player player) {
        ParkourPlayer playing = ParkourPlayer.getPlayer(player);
        return playing == null ? 0 : playing.session.generator.scoreOf(playing);
    }

    /**
     * Lets someone watch the course.
     *
     * @param target who to watch, null for whoever is nearest
     * @return false when nobody is playing or they are playing themselves
     */
    public static boolean watch(@NotNull Player viewer, @Nullable Player target) {
        Session session = SharedMode.current();
        if (session == null || ParkourPlayer.getPlayer(viewer) != null) {
            return false;
        }
        ParkourPlayer watched = target == null ? null : ParkourPlayer.getPlayer(target);
        Modes.SPECTATOR.create(viewer, session, watched);
        return true;
    }
}
