package me.remag501.perk.manager;

import me.remag501.perk.model.PerkProfile;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.registry.PerkRegistry;
import me.remag501.perk.ui.GambleMenu;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.List;

public class GambleManager {

    private final Plugin plugin;
    private final PerkManager perkManager;
    private final PerkRegistry perkRegistry;
    private final GambleMenu gambleMenu;

    public GambleManager(Plugin plugin, PerkManager perkManager, PerkRegistry perkRegistry, GambleMenu gambleMenu) {
        this.plugin = plugin;
        this.perkManager = perkManager;
        this.perkRegistry = perkRegistry;
        this.gambleMenu = gambleMenu;
    }

    public void rollPerk(Player player, int rarity, int cost) {
        PerkProfile perkProfile = perkManager.getProfile(player.getUniqueId());

        if (!perkProfile.spendPerkPoints(cost)) {
            player.sendMessage("§cYou don't have enough points!");
            return;
        }

        // RNG Logic
        int roll = (int) (Math.random() * 100) + 1;
        if (roll > 95) rarity += 2;
        else if (roll > 80) rarity++;

        int finalRarity = Math.min(rarity, 3);
        List<PerkType> possible = perkRegistry.getPerksByRarity(finalRarity);
        if (possible.isEmpty()) {
            // Nothing to roll at this rarity: give the points back rather than throwing
            perkProfile.addPerkPoints(cost);
            player.sendMessage("§cThere are no perks of that rarity to roll right now.");
            return;
        }
        PerkType rolledType = possible.get((int) (Math.random() * possible.size()));

        // Process Result
        boolean atMax = perkProfile.getOwnedQuantity(rolledType) >= 3;
        int points = perkProfile.grantPerk(rolledType);
        if (atMax) {
            player.sendMessage("§6§lPERKS §8» §7You already had 3 of this perk. Auto-scrapped one for " + points + " points.");
        } else {
            player.sendMessage("§6§lPERKS §8» §7You obtained: " + ChatColor.GOLD + rolledType.getDisplayName());
        }

        triggerTotemAnimation(player, rolledType);

    }

    private void triggerTotemAnimation(Player player, PerkType perkType) {
        player.closeInventory();

        ItemStack totem = perkRegistry.getPerkItem(perkType).clone();
        totem.setType(Material.TOTEM_OF_UNDYING);

        ItemStack cache = player.getInventory().getItemInMainHand();
        int slot = player.getInventory().getHeldItemSlot();

        player.getInventory().setItem(slot, totem);
        player.playEffect(EntityEffect.TOTEM_RESURRECT);
        player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
        player.getInventory().setItem(slot, cache);

        // Reopen Menu (unless they logged out during the animation)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                gambleMenu.open(player);
            }
        }, 45L);
    }
}