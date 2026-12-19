package me.remag501.perk.command;

import me.remag501.perk.manager.ConfigManager;
import me.remag501.perk.manager.PerkManager;
import me.remag501.perk.registry.WorldRegistry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerksCommandTest {

    @TempDir
    File dir;

    private ServerMock server;
    private PerkManager perkManager;
    private PerksCommand command;
    private Command perks;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin("BGSPerks");
        perkManager = new PerkManager(Logger.getAnonymousLogger(), null, new WorldRegistry(),
                new ConfigManager(new File(dir, "perks.yml").getPath()));
        command = new PerksCommand(plugin, perkManager, null, null, null);
        perks = new Command("perks") {
            @Override
            public boolean execute(CommandSender sender, String label, String[] args) {
                return false;
            }
        };
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void run(CommandSender sender, String... args) {
        assertDoesNotThrow(() -> command.onCommand(sender, perks, "perks", args));
    }

    @Test
    void consoleAddWithoutPlayerShowsUsageInsteadOfThrowing() {
        ConsoleCommandSenderMock console = server.getConsoleSender();
        run(console, "add", "FLASH");
        assertTrue(console.nextMessage().contains("Usage: /perks add <player> <perk>"));
    }

    @Test
    void fractionalPointsAreRejected() {
        PlayerMock admin = server.addPlayer();
        admin.setOp(true);
        run(admin, "addpoints", admin.getName(), "1.5");
        assertTrue(admin.nextMessage().contains("whole number"));
        assertEquals(0, perkManager.getProfile(admin.getUniqueId()).getPerkPoints());
    }

    @Test
    void unknownPlayerIsReportedToTheSender() {
        PlayerMock admin = server.addPlayer();
        admin.setOp(true);
        run(admin, "addpoints", "nobody", "5");
        String reply = admin.nextMessage();
        assertNotNull(reply);
        assertTrue(reply.contains("Player not found: nobody"));
    }

    @Test
    void perkIdsAreCaseInsensitive() {
        PlayerMock admin = server.addPlayer();
        admin.setOp(true);
        run(admin, "add", "flash");
        assertEquals(1, perkManager.getProfile(admin.getUniqueId())
                .getOwnedQuantity(me.remag501.perk.perk.PerkType.FLASH));
    }
}
