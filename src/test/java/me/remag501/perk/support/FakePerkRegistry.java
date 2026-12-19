package me.remag501.perk.support;

import me.remag501.perk.perk.Perk;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.registry.PerkRegistry;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.Map;

/**
 * A {@link PerkRegistry} whose perks only count how often they are enabled and disabled.
 */
public class FakePerkRegistry extends PerkRegistry {

    private final Map<PerkType, RecordingPerk> perks = new EnumMap<>(PerkType.class);

    public FakePerkRegistry() {
        super(null, null, null);
        for (PerkType type : PerkType.values()) {
            perks.put(type, new RecordingPerk(type));
        }
    }

    @Override
    public Perk getPerk(PerkType type) {
        return perks.get(type);
    }

    public RecordingPerk perk(PerkType type) {
        return perks.get(type);
    }

    public static final class RecordingPerk extends Perk {
        private int enables;
        private int disables;
        private int lastStars;

        RecordingPerk(PerkType type) {
            super(type);
        }

        @Override
        public void onEnable(Player player, int stars) {
            enables++;
            lastStars = stars;
        }

        @Override
        public void onDisable(Player player) {
            disables++;
        }

        public int enables() {
            return enables;
        }

        public int disables() {
            return disables;
        }

        public int lastStars() {
            return lastStars;
        }

        /** Enables minus disables: 1 while running, 0 while stopped. */
        public int running() {
            return enables - disables;
        }
    }
}
