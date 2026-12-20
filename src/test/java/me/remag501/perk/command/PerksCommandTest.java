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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import me.remag501.perk.perk.PerkType;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    /**
     * Every admin subcommand, called straight through the executor (as {@code /bgs perk} does), must refuse a
     * player without {@code perks.admin} and change nothing. The args name the player so each would act if
     * allowed; {@code reload} and {@code hiddenui} would hit the null registry/menu and throw.
     */
    @ParameterizedTest
    @ValueSource(strings = {"add", "remove", "addpoints", "addcard", "reload", "save", "hiddenui"})
    void nonOpCannotRunAdminSubcommand(String sub) {
        PlayerMock player = server.addPlayer();
        assertFalse(player.isOp());
        assertFalse(player.hasPermission("perks.admin"));
        perkManager.getProfile(player.getUniqueId()).addOwnedPerk(PerkType.FLASH);
        File data = new File(dir, "perks.yml");

        String[] args = switch (sub) {
            case "add", "remove", "addcard" -> new String[] {sub, player.getName(), "FLASH"};
            case "addpoints" -> new String[] {sub, player.getName(), "50"};
            default -> new String[] {sub};
        };
        run(player, args);

        assertTrue(player.nextMessage().contains("You don't have permission"));
        assertNull(player.nextMessage(), "the subcommand must not run");
        assertEquals(1, perkManager.getProfile(player.getUniqueId()).getOwnedQuantity(PerkType.FLASH));
        assertEquals(0, perkManager.getProfile(player.getUniqueId()).getPerkPoints());
        assertFalse(data.exists(), "save/reload must not write perks.yml");
    }

    @Test
    void playerGrantedPerksAdminCanRunAdminSubcommand() {
        PlayerMock admin = server.addPlayer();
        admin.addAttachment(MockBukkit.createMockPlugin("Grants"), "perks.admin", true);
        assertFalse(admin.isOp());
        run(admin, "addpoints", admin.getName(), "5");
        assertEquals(5, perkManager.getProfile(admin.getUniqueId()).getPerkPoints());
    }
}
