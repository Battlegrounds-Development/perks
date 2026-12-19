package me.remag501.perk.manager;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigManagerTest {

    @TempDir
    File dir;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void saveWithoutPluginWritesImmediatelyAndLeavesNoTempFile() {
        File file = new File(dir, "perks.yml");
        ConfigManager manager = new ConfigManager(file.getPath());
        manager.getConfig().set("points", 7);

        assertTrue(manager.save());

        assertEquals(7, YamlConfiguration.loadConfiguration(file).getInt("points"));
        assertFalse(new File(dir, "perks.yml.tmp").exists());
    }

    @Test
    void saveWhileEnabledIsWrittenInOrderByFlush() throws IOException {
        Plugin plugin = MockBukkit.createMockPlugin("Perks");
        File file = new File(plugin.getDataFolder(), "perks.yml");
        Files.createDirectories(file.getParentFile().toPath());
        Files.writeString(file.toPath(), "points: 0\n");
        ConfigManager manager = new ConfigManager(plugin, "perks.yml");

        for (int i = 1; i <= 20; i++) {
            manager.getConfig().set("points", i);
            manager.save();
        }
        manager.flush();

        assertEquals(20, YamlConfiguration.loadConfiguration(file).getInt("points"));
    }

    @Test
    void saveWhileDisablingWritesSynchronously() throws IOException {
        Plugin plugin = MockBukkit.createMockPlugin("Perks");
        File file = new File(plugin.getDataFolder(), "perks.yml");
        Files.createDirectories(file.getParentFile().toPath());
        Files.writeString(file.toPath(), "points: 0\n");
        ConfigManager manager = new ConfigManager(plugin, "perks.yml");

        manager.getConfig().set("points", 1);
        manager.save(); // queued in the background
        MockBukkit.getMock().getPluginManager().disablePlugin(plugin);
        manager.getConfig().set("points", 2);
        manager.save(); // waits for the queued write, then writes now

        assertEquals(2, YamlConfiguration.loadConfiguration(file).getInt("points"));
    }
}
