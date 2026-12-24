package dev.efnilite.ip.shared;

import dev.efnilite.ip.IP;
import dev.efnilite.ip.config.Config;
import dev.efnilite.ip.menu.ParkourOption;
import dev.efnilite.ip.mode.DefaultMode;
import dev.efnilite.ip.mode.Modes;
import dev.efnilite.ip.mode.MultiMode;
import dev.efnilite.ip.player.ParkourPlayer;
import dev.efnilite.ip.player.ParkourUser;
import dev.efnilite.ip.session.Session;
import dev.efnilite.ip.world.Divider;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/** The default mode when shared-course is on: everyone who joins ends up on the same course. */
public final class SharedMode extends DefaultMode implements MultiMode {

    /** Settings that would change the course for everyone, or give one player a say over the others. */
    private static final Set<ParkourOption> OFF = EnumSet.of(ParkourOption.STYLES, ParkourOption.LEADS, ParkourOption.SCHEMATICS,
            ParkourOption.SPECIAL_BLOCKS, ParkourOption.SCOREBOARD, ParkourOption.LOBBY, ParkourOption.VISIBILITY, ParkourOption.PLAYER_MANAGEMENT);

    public static boolean isOn() {
        return Modes.DEFAULT instanceof SharedMode;
    }

    public static boolean allows(ParkourOption option) {
        return !isOn() || !OFF.contains(option);
    }

    /** @return the course people are on now, null when nobody is playing */
    public static @Nullable Session current() {
        return Divider.sections.keySet().stream()
                .filter(session -> session.generator instanceof SharedGenerator generator && !generator.stopped && !session.getPlayers().isEmpty())
                .findFirst()
                .orElse(null);
    }

    @Override
    public void create(Player player) {
        if (!IP.getPlugin().isEnabled()) {
            return;
        }
        if (!Config.CONFIG.getBoolean("joining")) {
            player.sendMessage("Joining is currently disabled.");
            return;
        }
        Session current = current();
        if (current != null) {
            join(player, current);
        } else if (ParkourPlayer.getPlayer(player) == null) {
            player.closeInventory();
            Session.create(SharedGenerator::new, session -> true, null, player);
        }
    }

    @Override
    public void join(Player player, Session session) {
        if (ParkourPlayer.getPlayer(player) != null) {
            return;
        }
        player.closeInventory();
        ParkourPlayer joined = ParkourUser.register(player, session);
        session.addPlayers(joined);
        joined.setup(session.generator.playerSpawn);
    }

    @Override
    public void leave(Player player, Session session) {
        ParkourPlayer leaving = ParkourPlayer.getPlayer(player);
        if (leaving != null && session.generator instanceof SharedGenerator generator) {
            generator.leave(leaving);
        }
    }

    @Override
    public int getMaxPlayers() {
        return Integer.MAX_VALUE;
    }
}
