package me.remag501.perk.registry;

import org.bukkit.World;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * World gating for perks. All world-name checks go through here and are case-insensitive,
 * so {@code config.yml} entries match regardless of how the world folder is capitalised.
 */
public class WorldRegistry {

    public static final String BUNKER_PREFIX = "bunker";

    private final Set<String> dropWorlds = new HashSet<>();
    private final Set<String> disabledWorlds = new HashSet<>();

    public void setDropWorlds(Collection<String> worlds) {
        replace(dropWorlds, worlds);
    }

    public void setDisabledWorlds(Collection<String> worlds) {
        replace(disabledWorlds, worlds);
    }

    /**
     * Whether perks run in this world: not listed in {@code disabled-worlds} and not a bunker.
     */
    public boolean isPerkEnabled(World world) {
        return world != null && isPerkEnabled(world.getName());
    }

    public boolean isPerkEnabled(String worldName) {
        String name = normalise(worldName);
        return !disabledWorlds.contains(name) && !name.startsWith(BUNKER_PREFIX);
    }

    /**
     * Whether a death here drops an equipped perk: listed in {@code drop-worlds} and perks are enabled.
     */
    public boolean isDropEnabled(World world) {
        return world != null && isDropEnabled(world.getName());
    }

    public boolean isDropEnabled(String worldName) {
        return dropWorlds.contains(normalise(worldName)) && isPerkEnabled(worldName);
    }

    private static void replace(Set<String> target, Collection<String> worlds) {
        target.clear();
        if (worlds == null) {
            return;
        }
        for (String world : worlds) {
            if (world != null) {
                target.add(normalise(world));
            }
        }
    }

    private static String normalise(String worldName) {
        return worldName == null ? "" : worldName.toLowerCase(Locale.ROOT);
    }
}
