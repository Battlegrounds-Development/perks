package me.remag501.perk.manager;

import me.remag501.perk.model.PerkProfile;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.registry.WorldRegistry;
import me.remag501.perk.support.FakePerkRegistry;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerkManagerTest {

    @TempDir
    File dataDir;

    private ServerMock server;
    private FakePerkRegistry registry;
    private WorldRegistry worlds;
    private File perksFile;
    private PerkManager manager;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addSimpleWorld("world");
        server.addSimpleWorld("lobby");
        registry = new FakePerkRegistry();
        worlds = new WorldRegistry();
        worlds.setDisabledWorlds(List.of("lobby"));
        perksFile = new File(dataDir, "perks.yml");
        manager = newManager();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private PerkManager newManager() {
        return new PerkManager(Logger.getAnonymousLogger(), registry, worlds,
                new ConfigManager(perksFile.getPath()));
    }

    private YamlConfiguration savedData() {
        return YamlConfiguration.loadConfiguration(perksFile);
    }

    @Test
    void equippedPerksSurviveLogout() {
        PlayerMock player = server.addPlayer();
        manager.handlePlayerJoin(player);
        PerkProfile profile = manager.getProfile(player.getUniqueId());
        profile.addOwnedPerk(PerkType.FLASH);
        profile.equipPerk(PerkType.FLASH, player);

        manager.handlePlayerQuit(player);

        assertEquals(List.of("FLASH"), savedData().getStringList(player.getUniqueId() + "_equipped"));
        assertEquals(0, registry.perk(PerkType.FLASH).running());

        PerkManager restarted = newManager();
        restarted.handlePlayerJoin(player);
        assertTrue(restarted.getProfile(player.getUniqueId()).isEquipped(PerkType.FLASH));
    }

    @Test
    void dependentPerkSavedBeforeItsRequirementIsRestored() {
        PlayerMock player = server.addPlayer();
        UUID id = player.getUniqueId();
        YamlConfiguration data = new YamlConfiguration();
        data.set(id + "_owned", List.of("FERAL", "PACK_MASTER", "0"));
        data.set(id + "_equipped", List.of("FERAL", "PACK_MASTER"));
        saveTo(data);

        PerkManager loaded = newManager();
        loaded.handlePlayerJoin(player);

        PerkProfile profile = loaded.getProfile(id);
        assertTrue(profile.isEquipped(PerkType.PACK_MASTER));
        assertTrue(profile.isEquipped(PerkType.FERAL));
    }

    @Test
    void joiningTwiceDoesNotDoublePoints() {
        PlayerMock player = server.addPlayer();
        YamlConfiguration data = new YamlConfiguration();
        data.set(player.getUniqueId() + "_owned", List.of("FLASH", "7"));
        saveTo(data);

        PerkManager loaded = newManager();
        loaded.handlePlayerJoin(player);
        loaded.handlePlayerJoin(player);

        assertEquals(7, loaded.getProfile(player.getUniqueId()).getPerkPoints());
        assertEquals(1, loaded.getProfile(player.getUniqueId()).getOwnedQuantity(PerkType.FLASH));
    }

    @Test
    void perksStartOnlyInPerkWorldsAndStartOnce() {
        PlayerMock player = server.addPlayer();
        manager.handlePlayerJoin(player);
        PerkProfile profile = manager.getProfile(player.getUniqueId());
        profile.addOwnedPerk(PerkType.FLASH);
        profile.equipPerk(PerkType.FLASH, player);
        assertEquals(1, registry.perk(PerkType.FLASH).running());

        // Re-checking in the same world (respawn, world -> world) must not start it again
        manager.refreshActivation(player);
        assertEquals(1, registry.perk(PerkType.FLASH).enables());

        player.teleport(server.getWorld("lobby").getSpawnLocation());
        manager.refreshActivation(player);
        assertFalse(profile.isPerksActive());
        assertEquals(0, registry.perk(PerkType.FLASH).running());
    }

    @Test
    void profilesThatWereNeverLoadedAreNotSaved() {
        UUID offline = UUID.randomUUID();
        YamlConfiguration data = new YamlConfiguration();
        data.set(offline + "_owned", List.of("FLASH", "12"));
        saveTo(data);

        PerkManager loaded = newManager();
        // e.g. a delayed menu task touching a player who already logged out
        loaded.getProfile(offline);
        loaded.saveAllPerks();

        assertEquals(List.of("FLASH", "12"), savedData().getStringList(offline + "_owned"));
    }

    @Test
    void shutdownStopsRunningPerks() {
        PlayerMock player = server.addPlayer();
        manager.handlePlayerJoin(player);
        PerkProfile profile = manager.getProfile(player.getUniqueId());
        profile.addOwnedPerk(PerkType.FLASH);
        profile.equipPerk(PerkType.FLASH, player);

        manager.shutdown();

        assertEquals(0, registry.perk(PerkType.FLASH).running());
        assertEquals(List.of("FLASH"), savedData().getStringList(player.getUniqueId() + "_equipped"));
    }

    private void saveTo(YamlConfiguration data) {
        try {
            data.save(perksFile);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
