package me.remag501.perk.model;

import me.remag501.perk.perk.Perk;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.registry.PerkRegistry;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;


/**
 * Simplified PerkProfile - no PerkInstance dependency.
 * Stars are stored here, cooldowns are in each Perk.
 *
 * <p>Whether the equipped perks are currently <em>running</em> (their {@code onEnable}
 * has been called) is tracked by {@link #isPerksActive()}. Only {@link #activate(Player)}
 * and {@link #deactivate(Player)} flip that state; equip/unequip changes only toggle perk
 * logic while the profile is active. This keeps every {@code onEnable} paired with exactly
 * one {@code onDisable}.
 */
public class PerkProfile {

    private final UUID playerUUID;
    private final Map<PerkType, Integer> ownedPerks; // PerkType -> quantity
    private final Map<PerkType, Integer> equippedPerks; // PerkType -> stars (1-3)
    private int perkPoints;
    private PerkType pendingScrap;
    private boolean perksActive;

    private final PerkRegistry perkRegistry;

    public PerkProfile(PerkRegistry perkRegistry, UUID playerUUID) {
        this.perkRegistry = perkRegistry;
        this.playerUUID = playerUUID;
        this.ownedPerks = new HashMap<>();
        this.equippedPerks = new HashMap<>();
        this.perkPoints = 0;
    }

    public UUID getPlayerUUID() {
        return playerUUID;
    }

    // ==================== OWNED PERKS ====================

    public boolean addOwnedPerk(PerkType type) {
        int currentQuantity = ownedPerks.getOrDefault(type, 0);
        if (currentQuantity >= 3) {
            return false;
        }
        ownedPerks.put(type, currentQuantity + 1);
        return true;
    }

    public boolean removeOwnedPerk(PerkType type) {
        int currentQuantity = ownedPerks.getOrDefault(type, 0);
        if (currentQuantity <= 0) {
            return false;
        }

        Player player = Bukkit.getPlayer(playerUUID);
        boolean equipped = isEquipped(type); // Cache the status

        if (currentQuantity == 1) {
            ownedPerks.remove(type);
            equippedPerks.remove(type);

            // Only disable logic if they were actually using it
            if (equipped && isRunning(player)) {
                perkRegistry.getPerk(type).onDisable(player);
            }
            if (equipped) {
                removeDependentPerks(player);
            }
        } else {
            int newQuantity = currentQuantity - 1;
            ownedPerks.put(type, newQuantity);

            // Stars can never exceed the number of copies owned; only downgrade when they would
            int currentStars = equippedPerks.getOrDefault(type, 0);
            if (type.isStarPerk() && currentStars > newQuantity) {
                equippedPerks.put(type, newQuantity);

                // Only toggle gameplay logic while the perks are running
                if (isRunning(player)) {
                    perkRegistry.getPerk(type).onDisable(player);
                    // Re-enable with the new (lower) star count
                    perkRegistry.getPerk(type).onEnable(player, newQuantity);
                }
            }
        }
        return true;
    }

    public int getOwnedQuantity(PerkType type) {
        return ownedPerks.getOrDefault(type, 0);
    }

    public boolean ownsPerk(PerkType type) {
        return ownedPerks.containsKey(type);
    }

    public List<PerkType> getOwnedPerksList() {
        List<PerkType> list = new ArrayList<>();
        for (Map.Entry<PerkType, Integer> entry : ownedPerks.entrySet()) {
            for (int i = 0; i < entry.getValue(); i++) {
                list.add(entry.getKey());
            }
        }
        return list;
    }

    public Map<PerkType, Integer> getOwnedPerks() {
        return new HashMap<>(ownedPerks);
    }

    // ==================== EQUIPPED PERKS ====================

    public boolean equipPerk(PerkType type, Player player) {
        // Check if at max equipped perks
        if (equippedPerks.size() >= 5 && !equippedPerks.containsKey(type)) {
            return false;
        }

        // Check if player owns the perk
        if (!ownsPerk(type)) {
            return false;
        }

        // Check requirements
        if (!hasRequirements(type)) {
            return false;
        }

        Integer equippedPerkCount = equippedPerks.get(type);
        int ownedPerkCount = ownedPerks.get(type);

        // Handle star perks
        if (equippedPerkCount != null && type.isStarPerk() && equippedPerkCount < 3) {

            if (equippedPerkCount >= ownedPerkCount) {
                player.sendMessage("§c§l(!) §7You need more of this perk to unlock more stars!");
                return false;
            }

            int newStars = equippedPerkCount + 1;
            equippedPerks.put(type, newStars);

            // Re-enable with new star count
            Perk perk = perkRegistry.getPerk(type);

            if (isRunning(player)) {
                perk.onDisable(player);
                perk.onEnable(player, newStars);
            }

            return true;
        }

        // Already equipped and not a star perk
        if (equippedPerkCount != null) {
            return false;
        }

        // Equip new perk
        equippedPerks.put(type, 1); // Start with 1 star
        Perk perk = perkRegistry.getPerk(type);

        if (isRunning(player)) {
            perk.onEnable(player, 1);
        }

        return true;
    }

    public boolean unequipPerk(PerkType type, Player player) {
        Integer stars = equippedPerks.get(type);
        if (stars == null) {
            return false;
        }

        // Handle star perks
        if (type.isStarPerk() && stars > 1) {
            int newStars = stars - 1;
            equippedPerks.put(type, newStars);

            // Re-enable with new star count
            Perk perk = perkRegistry.getPerk(type);

            if (isRunning(player)) {
                perk.onDisable(player);
                perk.onEnable(player, newStars);
            }
            return true;
        }

        // Remove the perk
        equippedPerks.remove(type);
        Perk perk = perkRegistry.getPerk(type);

        if (isRunning(player)) {
            perk.onDisable(player);
        }

        // Check for dependent perks and remove them
        removeDependentPerks(player);

        return true;
    }

    public boolean isActive(PerkType type) {
        return perksActive && isEquipped(type);
    }

    public boolean isEquipped(PerkType type) {
        return equippedPerks.containsKey(type);
    }

    public int getEquippedStars(PerkType type) {
        return equippedPerks.getOrDefault(type, 0);
    }

    public List<PerkType> getEquippedPerksList() {
        return new ArrayList<>(equippedPerks.keySet());
    }

    public Map<PerkType, Integer> getEquippedPerks() {
        return new HashMap<>(equippedPerks);
    }

    // ==================== REQUIREMENTS ====================

    private boolean hasRequirements(PerkType type) {
        List<List<PerkType>> requirements = type.getRequirements();
        if (requirements == null || requirements.isEmpty()) {
            return true;
        }

        Set<PerkType> equippedSet = new HashSet<>(equippedPerks.keySet());

        for (List<PerkType> requirementGroup : requirements) {
            boolean hasOneFromGroup = false;
            for (PerkType required : requirementGroup) {
                if (equippedSet.contains(required)) {
                    equippedSet.remove(required);
                    hasOneFromGroup = true;
                    break;
                }
            }
            if (!hasOneFromGroup) {
                return false;
            }
        }
        return true;
    }

    private void removeDependentPerks(Player player) {
        // Removing a dependent can orphan another one, so repeat until stable
        boolean removedAny = true;
        while (removedAny) {
            List<PerkType> toRemove = new ArrayList<>();
            for (PerkType equipped : equippedPerks.keySet()) {
                if (!hasRequirements(equipped)) {
                    toRemove.add(equipped);
                }
            }

            for (PerkType type : toRemove) {
                equippedPerks.remove(type);
                if (isRunning(player)) {
                    perkRegistry.getPerk(type).onDisable(player);
                }
            }
            removedAny = !toRemove.isEmpty();
        }
    }

    // ==================== PERK POINTS ====================

    public int getPerkPoints() {
        return perkPoints;
    }

    public void addPerkPoints(int amount) {
        this.perkPoints += amount;
    }

    public boolean spendPerkPoints(int amount) {
        if (perkPoints >= amount) {
            perkPoints -= amount;
            return true;
        }
        return false;
    }

    // ==================== SCRAP ====================

    public int scrapPerk(PerkType type) {
        if (!removeOwnedPerk(type)) {
            return 0;
        }

        int pointsGained = calculateScrapValue(type);
        addPerkPoints(pointsGained);
        return pointsGained;
    }

    private int calculateScrapValue(PerkType type) {
        int rarity = type.getRarity();
        switch (rarity) {
            case 0: return 1;
            case 1: return 2;
            case 2: return 3;
            case 3: return 5;
            default: return 0;
        }
    }

    public void setPendingScrap(PerkType type) {
        this.pendingScrap = type;
    }

    public PerkType getPendingScrap() {
        return pendingScrap;
    }

    // ==================== UTILITY ====================

    /**
     * Whether the equipped perks are currently running for this player.
     */
    public boolean isPerksActive() {
        return perksActive;
    }

    /**
     * Start every equipped perk. Does nothing if they are already running, so it is
     * safe to call on every join, respawn and world change.
     */
    public void activate(Player player) {
        if (perksActive || player == null) {
            return;
        }
        perksActive = true;
        for (Map.Entry<PerkType, Integer> entry : new HashMap<>(equippedPerks).entrySet()) {
            perkRegistry.getPerk(entry.getKey()).onEnable(player, entry.getValue());
        }
    }

    /**
     * Stop every equipped perk without unequipping it. Does nothing if they are not running.
     */
    public void deactivate(Player player) {
        if (!perksActive) {
            return;
        }
        perksActive = false;
        if (player == null) {
            return;
        }
        for (PerkType type : new ArrayList<>(equippedPerks.keySet())) {
            perkRegistry.getPerk(type).onDisable(player);
        }
    }

    private boolean isRunning(Player player) {
        return perksActive && player != null;
    }

}