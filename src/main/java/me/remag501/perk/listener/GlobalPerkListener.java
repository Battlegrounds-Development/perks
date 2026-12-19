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
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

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
        eventService.subscribe(PlayerRespawnEvent.class).handler(e -> checkAllowedWorld(e.getPlayer()));

        // 3. Combat & Death
        eventService.subscribe(PlayerDeathEvent.class).handler(this::handleDeath);
    }

    private void handleJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        perkManager.handlePlayerJoin(player);
        checkAllowedWorld(player);
    }

    private void handleQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        disablePlayerPerks(player);
        perkManager.handlePlayerQuit(player);
    }

    private void handleWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        checkAllowedWorld(player);

        String worldName = player.getWorld().getName().toLowerCase();
        if (worldRegistry.DISABLED_WORLDS.contains(worldName) || worldName.startsWith(worldRegistry.BUNKER_PREFIX)) {
            handlePerkExtraction(player);
        }
    }

    private void handleDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        disablePlayerPerks(player);

        String worldName = player.getWorld().getName();
        if (!worldRegistry.DROP_WORLDS.contains(worldName) || worldRegistry.DISABLED_WORLDS.contains(worldName)) {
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
            // Cards beyond the 3-copy cap used to vanish; scrap them for points like rolls do
            boolean atMax = profile.getOwnedQuantity(perkType) >= 3;
            int points = profile.grantPerk(perkType);
            if (atMax) {
                player.sendMessage(BGSColor.PREFIX_PERKS + "You already had 3 " + ChatColor.GOLD + itemName
                        + ChatColor.GRAY + ". Auto-scrapped the card for " + points + " points.");
            } else {
                player.sendMessage(BGSColor.PREFIX_PERKS + "You have obtained " + ChatColor.GOLD + itemName);
            }
        }
    }

    private void processPerkDrop(PlayerDeathEvent event, Player player) {
        PerkProfile profile = perkManager.getProfile(player.getUniqueId());
        Map<PerkType, Integer> equippedPerks = profile.getEquippedPerks();

        if (equippedPerks.isEmpty()) return;

        List<PerkType> equippedList = new ArrayList<>(equippedPerks.keySet());
        PerkType droppedType = equippedList.get((int) (Math.random() * equippedList.size()));
        int stars = equippedPerks.get(droppedType);

        // One card per copy in use (one per star), and the player loses exactly those copies.
        // Dropping a card per star but removing a single copy duplicated perks.
        int cards = droppedType.isStarPerk() ? stars : 1;
        ItemStack perkItem = itemService.getPerkCard(droppedType);
        for (int i = 0; i < cards; i++) {
            event.getDrops().add(perkItem.clone());
        }

        for (int i = 0; i < cards; i++) {
            profile.removeOwnedPerk(droppedType);
        }
        String starInfo = droppedType.isStarPerk() ? " §e" + "★".repeat(stars) : "";
        player.sendMessage(BGSColor.PREFIX_PERKS + "You have lost the perk " + perkItem.getItemMeta().getDisplayName() + starInfo);
    }

    private void checkAllowedWorld(Player player) {
        String name = player.getWorld().getName().toLowerCase();
        if (worldRegistry.DISABLED_WORLDS.contains(name) || name.startsWith(worldRegistry.BUNKER_PREFIX)) {
            disablePlayerPerks(player);
        } else {
            enablePlayerPerks(player);
        }
    }

    private void disablePlayerPerks(Player player) {
        PerkProfile profile = perkManager.getProfile(player.getUniqueId());
        profile.getEquippedPerks().forEach((type, stars) -> {
            perkRegistry.getPerk(type).onDisable(player);
        });
    }

    private void enablePlayerPerks(Player player) {
        PerkProfile profile = perkManager.getProfile(player.getUniqueId());
        profile.getEquippedPerks().forEach((type, stars) -> {
            perkRegistry.getPerk(type).onEnable(player, stars);
        });
    }
}