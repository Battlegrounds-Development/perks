package me.remag501.perk.listener;

import me.remag501.core.api.event.EventService;
import me.remag501.core.api.util.BGSColor;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.manager.PerkManager;
import me.remag501.perk.model.PerkProfile;
import me.remag501.perk.registry.PerkRegistry;
import me.remag501.perk.registry.WorldRegistry;
import me.remag501.perk.service.ItemService;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GlobalPerkListener {

    private final PerkManager perkManager;
    private final PerkRegistry perkRegistry;
    private final WorldRegistry worldRegistry;
    private final ItemService itemService;

    public GlobalPerkListener(EventService eventService, PerkManager perkManager, PerkRegistry perkRegistry, WorldRegistry worldRegistry, ItemService itemService) {
        this.perkManager = perkManager;
        this.perkRegistry = perkRegistry;
        this.worldRegistry = worldRegistry;
        this.itemService = itemService;

        // 1. Join & Quit
        eventService.subscribe(PlayerJoinEvent.class).handler(this::handleJoin);
        eventService.subscribe(PlayerQuitEvent.class).handler(this::handleQuit);

        // 2. World Movement & Respawn
        eventService.subscribe(PlayerChangedWorldEvent.class).handler(this::handleWorldChange);
        eventService.subscribe(PlayerRespawnEvent.class).handler(e -> perkManager.refreshActivation(e.getPlayer()));

        // 3. Combat & Death
        eventService.subscribe(PlayerDeathEvent.class).handler(this::handleDeath);
    }

    private void handleJoin(PlayerJoinEvent event) {
        perkManager.handlePlayerJoin(event.getPlayer());
    }

    private void handleQuit(PlayerQuitEvent event) {
        perkManager.handlePlayerQuit(event.getPlayer());
    }

    private void handleWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        perkManager.refreshActivation(player);

        if (!worldRegistry.isPerkEnabled(player.getWorld())) {
            handlePerkExtraction(player);
        }
    }

    private void handleDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        // Perks stay stopped until the player respawns
        perkManager.getProfile(player.getUniqueId()).deactivate(player);

        if (!worldRegistry.isDropEnabled(player.getWorld())) {
            return;
        }

        processPerkDrop(event, player);
    }

    // --- Internal Logic (The "Machinery") ---

    private void handlePerkExtraction(Player player) {
        PlayerInventory inventory = player.getInventory();
        List<PerkType> collectedPerks = itemService.itemsToPerks(inventory);

        if (collectedPerks.isEmpty()) return;

        PerkProfile profile = perkManager.getProfile(player.getUniqueId());
        for (PerkType perkType : collectedPerks) {
//            ItemMeta meta = perkRegistry.getPerkItem(perkType).getItemMeta();
//
//            char colorCode;
//            if (meta != null && meta.getLore() != null) colorCode = meta.getLore().getFirst().charAt(1);
//            else colorCode = 'f'; // default to white if no lore

//            String itemName = "§" + colorCode + "§l" + perkType.getDisplayName();
            String itemName = perkType.getDisplayName();
            player.sendMessage(BGSColor.PREFIX_PERKS + "You have obtained " + ChatColor.GOLD + itemName);
            profile.addOwnedPerk(perkType);
        }
    }

    private void processPerkDrop(PlayerDeathEvent event, Player player) {
        PerkProfile profile = perkManager.getProfile(player.getUniqueId());
        Map<PerkType, Integer> equippedPerks = profile.getEquippedPerks();

        if (equippedPerks.isEmpty()) return;

        List<PerkType> equippedList = new ArrayList<>(equippedPerks.keySet());
        PerkType droppedType = equippedList.get((int) (Math.random() * equippedList.size()));
        int stars = equippedPerks.get(droppedType);

        ItemStack perkItem = itemService.getPerkCard(droppedType);
        if (droppedType.isStarPerk()) {
            for (int i = 0; i < stars; i++) {
                event.getDrops().add(perkItem.clone());
            }
        } else {
            event.getDrops().add(perkItem);
        }

        profile.removeOwnedPerk(droppedType);
        String starInfo = droppedType.isStarPerk() ? " §e" + "★".repeat(stars) : "";
        player.sendMessage(BGSColor.PREFIX_PERKS + "You have lost the perk " + perkItem.getItemMeta().getDisplayName() + starInfo);
    }
}