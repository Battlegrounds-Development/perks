package me.remag501.perk.manager;

import me.remag501.perk.model.PerkProfile;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.registry.PerkRegistry;
import me.remag501.perk.registry.WorldRegistry;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Singleton manager for all player perk profiles.
 * Clean implementation without PerkInstance - works directly with PerkProfile.
 */
public class PerkManager {

    private final Map<UUID, PerkProfile> profiles;
    // Players whose data was read from perks.yml. Only these are ever written back, so a
    // profile created for someone who is offline (e.g. by a delayed task) cannot wipe their data.
    private final Set<UUID> loadedPlayers;
    private final Logger logger; // Used for .logger
    private final ConfigManager perkConfigManager;
    private final PerkRegistry perkRegistry;
    private final WorldRegistry worldRegistry;

    public PerkManager(Logger logger, PerkRegistry perkRegistry, WorldRegistry worldRegistry, ConfigManager perkConfigManager) {
        this.logger = logger;
        this.perkRegistry = perkRegistry;
        this.worldRegistry = worldRegistry;
        this.perkConfigManager = perkConfigManager;
        this.profiles = new HashMap<>();
        this.loadedPlayers = new HashSet<>();
    }

    /**
     * Get or create a player's perk profile.
     */
    public PerkProfile getProfile(UUID playerUUID) {
        // k represents the playerUUID being passed into the map
        return profiles.computeIfAbsent(playerUUID, k -> new PerkProfile(this.perkRegistry, k));
    }

    /**
     * Remove a player's profile (e.g., on logout).
     */
    public void removeProfile(UUID playerUUID) {
        profiles.remove(playerUUID);
        loadedPlayers.remove(playerUUID);
    }

    /**
     * Check if a profile exists.
     */
    public boolean hasProfile(UUID playerUUID) {
        return profiles.containsKey(playerUUID);
    }

    /**
     * Load a player's perks from config into a fresh profile.
     * The equipped perks are not started; call {@link #refreshActivation(Player)} for that.
     */
    public void loadPerks(Player player) {
        UUID playerUUID = player.getUniqueId();

        // Replace any profile left over in memory so loading twice can't double points or perks
        PerkProfile previous = profiles.remove(playerUUID);
        if (previous != null) {
            previous.deactivate(player);
        }
        PerkProfile profile = getProfile(playerUUID);

        String playerID = playerUUID.toString();
        FileConfiguration config = perkConfigManager.getConfig();

        List<String> equippedList = config.getStringList(playerID + "_equipped");
        List<String> ownedList = config.getStringList(playerID + "_owned");

        if (!ownedList.isEmpty()) {
            // Last item is perk points
            String perkPointString = ownedList.remove(ownedList.size() - 1);
            try {
                int points = Integer.parseInt(perkPointString);
                profile.addPerkPoints(points);
            } catch (NumberFormatException e) {
                logger.warning("Invalid perk points for player " + playerUUID);
            }
        }

        // Load owned perks first
        for (String perkId : ownedList) {
            try {
                PerkType type = PerkType.valueOf(perkId);
                profile.addOwnedPerk(type);
            } catch (IllegalArgumentException e) {
                logger.warning("Invalid perk type in owned perks: " + perkId);
            }
        }

        // Load equipped perks (with star counting), keeping the saved order
        Map<PerkType, Integer> starCounts = new LinkedHashMap<>();
        for (String perkId : equippedList) {
            try {
                PerkType type = PerkType.valueOf(perkId);
                starCounts.put(type, starCounts.getOrDefault(type, 0) + 1);
            } catch (IllegalArgumentException e) {
                logger.warning("Invalid perk type in equipped perks: " + perkId);
            }
        }

        // Equip perks with correct star counts. A perk whose requirement (e.g. Pack Master)
        // is saved after it would fail on the first try, so keep passing until nothing changes.
        Map<PerkType, Integer> pending = new EnumMap<>(PerkType.class);
        pending.putAll(starCounts);
        boolean progress = true;
        while (!pending.isEmpty() && progress) {
            progress = false;
            for (PerkType type : new ArrayList<>(pending.keySet())) {
                if (!profile.equipPerk(type, player)) {
                    continue;
                }
                int stars = pending.remove(type);
                progress = true;

                // If it's a star perk, equip additional times for stars
                if (type.isStarPerk()) {
                    for (int i = 1; i < stars && i < 3; i++) {
                        profile.equipPerk(type, player);
                    }
                }
            }
        }
        for (PerkType type : pending.keySet()) {
            logger.warning("Could not re-equip " + type.getId() + " for player " + playerUUID
                    + " (requirements or ownership no longer met)");
        }

        loadedPlayers.add(playerUUID);
    }

    /**
     * Start or stop the player's equipped perks depending on the world they are in.
     */
    public void refreshActivation(Player player) {
        PerkProfile profile = getProfile(player.getUniqueId());
        if (worldRegistry.isPerkEnabled(player.getWorld())) {
            profile.activate(player);
        } else {
            profile.deactivate(player);
        }
    }

    /**
     * Save all player perks to config.
     */
    public void saveAllPerks() {

        FileConfiguration config = perkConfigManager.getConfig();

        for (Map.Entry<UUID, PerkProfile> entry : profiles.entrySet()) {
            UUID playerUUID = entry.getKey();
            if (!loadedPlayers.contains(playerUUID)) {
                continue;
            }
            saveProfileToConfig(config, playerUUID, entry.getValue());
        }

        perkConfigManager.save();
    }

    /**
     * Save a specific player's perks.
     */
    public void savePlayerPerks(UUID playerUUID) {
        PerkProfile profile = profiles.get(playerUUID);
        if (profile == null || !loadedPlayers.contains(playerUUID)) {
            return;
        }

        FileConfiguration config = perkConfigManager.getConfig();

        saveProfileToConfig(config, playerUUID, profile);
        perkConfigManager.save();
    }

    /**
     * Helper method to save a profile to config.
     */
    private void saveProfileToConfig(FileConfiguration config, UUID playerUUID, PerkProfile profile) {
        String playerID = playerUUID.toString();

        // Save equipped perks (with stars)
        List<String> equippedList = new ArrayList<>();
        Map<PerkType, Integer> equippedPerks = profile.getEquippedPerks();

        for (Map.Entry<PerkType, Integer> entry : equippedPerks.entrySet()) {
            PerkType type = entry.getKey();
            int stars = entry.getValue();

            if (type.isStarPerk()) {
                // Add one entry per star
                for (int i = 0; i < stars; i++) {
                    equippedList.add(type.getId());
                }
            } else {
                equippedList.add(type.getId());
            }
        }
        config.set(playerID + "_equipped", equippedList);

        // Save owned perks
        List<String> ownedList = new ArrayList<>();
        Map<PerkType, Integer> ownedPerks = profile.getOwnedPerks();

        for (Map.Entry<PerkType, Integer> entry : ownedPerks.entrySet()) {
            PerkType type = entry.getKey();
            int quantity = entry.getValue();

            // Add one entry per quantity
            for (int i = 0; i < quantity; i++) {
                ownedList.add(type.getId());
            }
        }

        // Add perk points at the end
        ownedList.add(String.valueOf(profile.getPerkPoints()));
        config.set(playerID + "_owned", ownedList);
    }

    /**
     * Handle player joining - load their perks and start them if the world allows it.
     */
    public void handlePlayerJoin(Player player) {
        loadPerks(player);
        refreshActivation(player);
    }

    /**
     * Handle player leaving - save and cleanup.
     */
    public void handlePlayerQuit(Player player) {
        UUID playerUUID = player.getUniqueId();
        PerkProfile profile = profiles.get(playerUUID);

        if (profile != null) {
            // Stop all equipped perks (they stay equipped and are saved)
            profile.deactivate(player);

            // Save the profile
            savePlayerPerks(playerUUID);

            // Remove from memory
            removeProfile(playerUUID);
        }
    }

    /**
     * Stop every online player's perks and save all data. Called from the plugin's onDisable,
     * so listeners, tasks and potion effects owned by BGSCore don't outlive this plugin.
     */
    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PerkProfile profile = profiles.get(player.getUniqueId());
            if (profile != null) {
                profile.deactivate(player);
            }
        }
        saveAllPerks();
    }

    /**
     * Get all loaded profiles (for admin commands, etc.)
     */
    public Collection<PerkProfile> getAllProfiles() {
        return new ArrayList<>(profiles.values());
    }

}