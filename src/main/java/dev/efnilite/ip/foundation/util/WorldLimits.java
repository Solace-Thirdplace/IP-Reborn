package dev.efnilite.ip.foundation.util;

import dev.efnilite.ip.IP;
import org.bukkit.World;

/**
 * Lifts the server-wide world size limit for the parkour worlds.
 *
 * <p>The server applies {@code max-world-size} from server.properties to the border of every world.
 * Sessions are placed thousands of blocks apart, so with a low limit every session but the first
 * would be outside the border. Bukkit has no method for this limit, hence the reflection. The
 * server's other worlds keep their limit.</p>
 */
public final class WorldLimits {

    /**
     * The limit of a server that doesn't set max-world-size.
     */
    static final int VANILLA_LIMIT = 29_999_984;

    private WorldLimits() {
    }

    public static void lift(World world) {
        try {
            Object level = world.getClass().getMethod("getHandle").invoke(world);
            Object border = level.getClass().getMethod("getWorldBorder").invoke(level);
            border.getClass().getMethod("setAbsoluteMaxSize", int.class).invoke(border, VANILLA_LIMIT);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            IP.logging().warn("Could not lift the world size limit of '%s' (%s). If max-world-size in server.properties is low, only one player can use the parkour at a time.".formatted(world.getName(), ex));
        }
    }
}
