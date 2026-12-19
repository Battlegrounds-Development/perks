package me.remag501.perk;

import me.remag501.core.api.BGSApi;
import me.remag501.core.api.command.CommandService;
import me.remag501.core.api.event.EventService;
import me.remag501.core.api.namespace.NamespaceService;
import me.remag501.core.api.oraxen.OraxenService;
import me.remag501.core.api.task.TaskService;
import me.remag501.perk.command.PerksCommand;
import me.remag501.perk.command.PerksCompleter;
import me.remag501.perk.listener.GambleListener;
import me.remag501.perk.listener.GlobalPerkListener;
import me.remag501.perk.listener.PerkMenuListener;
import me.remag501.perk.listener.ScrapListener;
import me.remag501.perk.manager.GambleManager;
import me.remag501.perk.manager.PerkManager;
import me.remag501.perk.registry.PerkRegistry;
import me.remag501.perk.registry.WorldRegistry;
import me.remag501.perk.service.ItemService;
import me.remag501.perk.ui.GambleMenu;
import me.remag501.perk.ui.PerkMenu;
import me.remag501.perk.manager.ConfigManager;
import me.remag501.perk.ui.ScrapMenu;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;


public class PerksPlugin extends JavaPlugin {

    private PerkManager perkManager;
    private WorldRegistry worldRegistry;

    @Override
    public void onEnable() {
        getLogger().info("Starting Perks plugin initialization...");

        // 1. Get the services from the BGS api
        CommandService commandService = BGSApi.commands();
        EventService eventService = BGSApi.events();
        TaskService taskService = BGSApi.tasks();
        NamespaceService namespaceService = BGSApi.namespaces();
        OraxenService oraxenService = BGSApi.oraxen();

        // 2. Load configuration first
        worldRegistry = new WorldRegistry();
        loadConfiguration();

        // 3. Initialize singletons in correct order
        ItemService itemService = new ItemService(namespaceService, oraxenService);

        PerkRegistry perkRegistry = new PerkRegistry(eventService, taskService, itemService);
        ConfigManager configManager = new ConfigManager(this, "perks.yml"); // Access plugin's folder config
        perkManager = new PerkManager(getLogger(), perkRegistry, worldRegistry, configManager);
        perkRegistry.init(perkManager);
        startAutoSave();

        GambleMenu gambleMenu = new GambleMenu(perkManager, itemService);
        GambleManager gambleManager = new GambleManager(this, perkManager, perkRegistry, gambleMenu);
        PerkMenu perkMenu = new PerkMenu(perkManager, perkRegistry, itemService);
        ScrapMenu scrapMenu = new ScrapMenu();

        // 4. Register event listeners
        new GlobalPerkListener(eventService, perkManager, perkRegistry, worldRegistry, itemService);;
        new PerkMenuListener(eventService, perkManager, perkMenu, gambleMenu, itemService, scrapMenu);
        new GambleListener(eventService, gambleManager, perkMenu);
        new ScrapListener(eventService, perkManager, perkRegistry, perkMenu);

        // 5. Register commands
        PerksCommand perksCommand = new PerksCommand(this, perkManager, perkMenu, itemService, perkRegistry);
        this.getCommand("perks").setExecutor(perksCommand);
        this.getCommand("perks").setTabCompleter(new PerksCompleter(this));
        commandService.registerSubcommand("perk", perksCommand);

        // Load perks for online players (in case of reload)
        Bukkit.getOnlinePlayers().forEach(player -> perkManager.handlePlayerJoin(player));

        getLogger().info("Perks plugin enabled successfully!");
    }

    @Override
    public void onDisable() {
        getLogger().info("Saving all player perk data...");

        // Save all player data before shutdown
        if (perkManager != null) {
            perkManager.saveAllPerks();
        }

        getLogger().info("Perks plugin disabled!");
    }

    /**
     * Periodically save every loaded profile, as configured by {@code settings.auto-save-interval}
     * (minutes, 0 to disable). The snapshot is taken on the main thread and written in the
     * background by {@link ConfigManager}. Bukkit cancels the task when the plugin disables.
     */
    private void startAutoSave() {
        long minutes = getConfig().getLong("settings.auto-save-interval", 5);
        if (minutes <= 0) {
            return;
        }
        long ticks = minutes * 60 * 20;
        Bukkit.getScheduler().runTaskTimer(this, perkManager::saveAllPerks, ticks, ticks);
        getLogger().info("Auto-saving perk data every " + minutes + " minute(s)");
    }

    /**
     * Load configuration from config.yml and perks.yml
     */
    private void loadConfiguration() {
        // Save default config if it doesn't exist
        saveDefaultConfig();

        // Load main config
        FileConfiguration config = getConfig();

        // Load world lists from config
        List<String> dropWorlds = config.getStringList("drop-worlds");
        List<String> disabledWorlds = config.getStringList("disabled-worlds");

        if (dropWorlds != null) {
            worldRegistry.DROP_WORLDS.clear();
            worldRegistry.DROP_WORLDS.addAll(dropWorlds);
            getLogger().info("Loaded " + dropWorlds.size() + " drop worlds");
        }

        if (disabledWorlds != null) {
            worldRegistry.DISABLED_WORLDS.clear();
            worldRegistry.DISABLED_WORLDS.addAll(disabledWorlds);
            getLogger().info("Loaded " + disabledWorlds.size() + " disabled worlds");
        }

        // Ensure perks.yml exists (will be created by ConfigUtil if needed)
        ConfigManager perkConfig = new ConfigManager(this, "perks.yml");
        perkConfig.save();
    }

}