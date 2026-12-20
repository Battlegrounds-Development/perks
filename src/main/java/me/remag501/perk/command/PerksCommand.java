package me.remag501.perk.command;

import me.remag501.core.api.util.BGSColor;
import me.remag501.perk.model.PerkProfile;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.manager.PerkManager;
import me.remag501.perk.registry.PerkRegistry;
import me.remag501.perk.ui.PerkMenu;
import me.remag501.perk.service.ItemService;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Locale;

public class PerksCommand implements CommandExecutor {

    private final Plugin plugin;
    private final PerkManager perkManager;
    private final PerkMenu perkMenu;
    private final ItemService itemService;
    private final PerkRegistry perkRegistry;

    public PerksCommand(Plugin plugin, PerkManager perkManager, PerkMenu perkMenu, ItemService itemService, PerkRegistry perkRegistry) {
        this.plugin = plugin;
        this.perkManager = perkManager;
        this.perkMenu = perkMenu;
        this.itemService = itemService;
        this.perkRegistry = perkRegistry;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 && sender.hasPermission("perks.user")) {
            openPerkUI(sender, false);
            return true;
        }

        if (!sender.hasPermission("perks.admin")) {
            // All admin commands after this
            sender.sendMessage(BGSColor.PREFIX_PERKS + "You don't have permission to use this command.");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload":
                reload(sender);
                return true;
            case "add":
                if (args.length == 1) {
                    printPerks(sender);
                } else if (args.length == 2) {
                    if (sender instanceof Player player) {
                        addPerk(player, args[1]);
                    } else {
                        sender.sendMessage(BGSColor.PREFIX_PERKS + "Usage: /perks add <player> <perk>");
                    }
                } else if (args.length == 3) {
                    addPerk(sender, args[1], args[2]);
                } else {
                    sender.sendMessage(BGSColor.PREFIX_PERKS + "Too many arguments");
                }
                return true;
            case "addpoints":
                if (args.length == 1) {
                    sender.sendMessage(BGSColor.PREFIX_PERKS + "Usage: /perks addpoints <player> <points>");
                } else if (args.length == 2 && parsePoints(args[1]) != null) {
                    addPerkPoints(sender, sender.getName(), parsePoints(args[1]));
                } else if (args.length == 3 && parsePoints(args[2]) != null) {
                    addPerkPoints(sender, args[1], parsePoints(args[2]));
                } else if (args.length > 3) {
                    sender.sendMessage(BGSColor.PREFIX_PERKS + "Too many arguments");
                } else {
                    sender.sendMessage(BGSColor.PREFIX_PERKS + "Points must be a whole number. Usage: /perks addpoints <player> <points>");
                }
                return true;
            case "addcard":
                if (args.length == 1) {
                    printPerks(sender);
                } else if (args.length == 2) {
                    addPerkCard(sender, sender.getName(), args[1]);
                } else if (args.length == 3) {
                    addPerkCard(sender, args[1], args[2]);
                } else {
                    sender.sendMessage(BGSColor.PREFIX_PERKS + "Too many arguments");
                }
                return true;
            case "remove":
                if (args.length == 1) {
                    printPerks(sender);
                } else if (args.length == 2) {
                    removePerk(sender, sender.getName(), args[1]);
                } else if (args.length == 3) {
                    removePerk(sender, args[1], args[2]);
                } else {
                    sender.sendMessage(BGSColor.PREFIX_PERKS + "Too many arguments");
                }
                return true;
            case "hiddenui":
                openPerkUI(sender, true);
                return true;
            case "save":
                saveAll(sender);
                return true;
            default:
                sender.sendMessage(BGSColor.PREFIX_PERKS + "Usage: reload/add/addpoints/addcard/remove/save");
                return true;
        }
    }

    /**
     * Parse a whole number of points, or {@code null} if it isn't one (e.g. "1.5" or out of int range).
     */
    private static Integer parsePoints(String str) {
        try {
            return Integer.parseInt(str);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Look up a perk by id, ignoring case, or {@code null} if there is none.
     */
    private static PerkType parsePerk(String name) {
        try {
            return PerkType.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void printPerks(CommandSender sender) {
        sender.sendMessage(BGSColor.PREFIX_PERKS + "You need to specify a perk type");
        StringBuilder rv = new StringBuilder();
        for (PerkType type : PerkType.values()) {
            rv.append(String.valueOf(type)).append(" ");
        }
        sender.sendMessage(rv.toString());
    }

    private void addPerkCard(CommandSender sender, String playerName, String perkName) {
        // Get player
        Player player = Bukkit.getPlayer(playerName);
        if (player == null) {
            sender.sendMessage("§6§lPERKS §8» §cPlayer not found: " + playerName);
            return;
        }

        // Get perk from command arguments
        PerkType perkType = parsePerk(perkName);
        if (perkType == null) {
            sender.sendMessage(BGSColor.PREFIX_PERKS + "Invalid perk type: " + perkName);
            return;
        }

        // Get the perk card itemstack and give to player
        player.getInventory().addItem(itemService.getPerkCard(perkType));
        player.sendMessage("§6§lPERKS §8» §7You received a " + ChatColor.GOLD + perkType.getDisplayName() + ChatColor.GRAY + " perk card!");
    }

    private void addPerkPoints(CommandSender sender, String playerName, int points) {
        // Get player
        Player player = Bukkit.getPlayer(playerName);
        if (player == null) {
            sender.sendMessage("§6§lPERKS §8» §cPlayer not found: " + playerName);
            return;
        }

        PerkProfile profile = perkManager.getProfile(player.getUniqueId());
        profile.addPerkPoints(points);
        player.sendMessage(BGSColor.PREFIX_PERKS + "You received " + points + " perk points. Total: " + profile.getPerkPoints());
    }

    private void addPerk(Player player, String perkName) {
        // Get perk from command arguments
        PerkType perk = parsePerk(perkName);
        if (perk == null) {
            player.sendMessage(BGSColor.PREFIX_PERKS + "Invalid perk type: " + perkName);
            return;
        }

        // Get player's profile
        PerkProfile profile = perkManager.getProfile(player.getUniqueId());

        // Add perk to player's owned perks list, auto-scrapping the new copy if at max quantity
        boolean atMax = profile.getOwnedQuantity(perk) >= 3;
        int points = profile.grantPerk(perk);
        if (atMax) {
            player.sendMessage(BGSColor.PREFIX_PERKS + "You already had 3 of this perk. Auto-scrapped one for " + points + " points.");
        } else {
            player.sendMessage(BGSColor.PREFIX_PERKS + "Added perk: " + perk.getDisplayName());
        }
    }

    private void addPerk(CommandSender sender, String playerName, String perkType) {
        Player player = Bukkit.getPlayer(playerName);
        if (player == null) {
            sender.sendMessage("§6§lPERKS §8» §cPlayer not found: " + playerName);
            return;
        }

        if (parsePerk(perkType) == null) {
            sender.sendMessage("§6§lPERKS §8» §cInvalid perk type: " + perkType);
            return;
        }

        addPerk(player, perkType);
        if (sender != player) {
            sender.sendMessage("§6§lPERKS §8» §aGave " + perkType.toUpperCase(Locale.ROOT) + " to " + player.getName());
        }
    }

    private void removePerk(CommandSender sender, String playerName, String perkType) {
        // Get player from player name
        Player player = Bukkit.getPlayer(playerName);
        if (player == null) {
            sender.sendMessage("§6§lPERKS §8» §cPlayer not found: " + playerName);
            return;
        }

        // Get perk from command arguments
        PerkType perk = parsePerk(perkType);
        if (perk == null) {
            sender.sendMessage("§6§lPERKS §8» §cInvalid perk type: " + perkType);
            return;
        }

        // Get player's profile
        PerkProfile profile = perkManager.getProfile(player.getUniqueId());

        // Remove perk from player's owned perks list
        if (profile.removeOwnedPerk(perk)) {
            sender.sendMessage("§6§lPERKS §8» §aRemoved perk: " + perk.getDisplayName() + " from " + playerName);
        } else {
            sender.sendMessage("§6§lPERKS §8» §c" + playerName + " doesn't own that perk!");
        }
    }

    private void reload(CommandSender sender) {
        // Save all current data
        perkManager.saveAllPerks();
        sender.sendMessage("§6§lPERKS §8» §aAll perk data saved!");

        // Rebuild perk items (e.g. after an Oraxen change). config.yml needs a restart.
        perkRegistry.reload();
        sender.sendMessage("§6§lPERKS §8» §aPerk items reloaded. config.yml changes need a restart.");
    }

    private void saveAll(CommandSender sender) {
        perkManager.saveAllPerks();
        sender.sendMessage("§6§lPERKS §8» §aAll perk data saved!");
    }

    private void openPerkUI(CommandSender sender, boolean hiddenMenu) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§6§lPERKS §8» §cOnly players can use this command!");
            return;
        }

        // Ensure the player's profile exists (it should from join event, but just in case)
        perkManager.getProfile(player.getUniqueId());

        // Open the perk menu (start at page 0)
        perkMenu.open(player, 0, hiddenMenu);
    }
}