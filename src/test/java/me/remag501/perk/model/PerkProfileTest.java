package me.remag501.perk.model;

import me.remag501.perk.perk.PerkType;
import me.remag501.perk.support.FakePerkRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerkProfileTest {

    private FakePerkRegistry registry;
    private PlayerMock player;
    private PerkProfile profile;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        server.addSimpleWorld("world");
        player = server.addPlayer();
        registry = new FakePerkRegistry();
        profile = new PerkProfile(registry, player.getUniqueId());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void activateAndDeactivateAreIdempotent() {
        profile.addOwnedPerk(PerkType.FLASH);
        profile.equipPerk(PerkType.FLASH, player);

        profile.activate(player);
        profile.activate(player);
        assertEquals(1, registry.perk(PerkType.FLASH).enables());

        profile.deactivate(player);
        profile.deactivate(player);
        assertEquals(1, registry.perk(PerkType.FLASH).disables());
        assertTrue(profile.isEquipped(PerkType.FLASH), "deactivating must not unequip");
    }

    @Test
    void equipOnlyStartsThePerkWhileActive() {
        profile.addOwnedPerk(PerkType.FLASH);
        profile.addOwnedPerk(PerkType.HOT_HANDS);

        profile.equipPerk(PerkType.FLASH, player);
        assertEquals(0, registry.perk(PerkType.FLASH).enables());
        assertFalse(profile.isActive(PerkType.FLASH));

        profile.activate(player);
        profile.equipPerk(PerkType.HOT_HANDS, player);
        assertEquals(1, registry.perk(PerkType.HOT_HANDS).running());
        assertTrue(profile.isActive(PerkType.HOT_HANDS));
    }

    @Test
    void removingASpareCopyKeepsStars() {
        for (int i = 0; i < 3; i++) {
            profile.addOwnedPerk(PerkType.BLOODIED);
        }
        profile.equipPerk(PerkType.BLOODIED, player);

        profile.removeOwnedPerk(PerkType.BLOODIED);

        assertEquals(2, profile.getOwnedQuantity(PerkType.BLOODIED));
        assertEquals(1, profile.getEquippedStars(PerkType.BLOODIED));
    }

    @Test
    void removingACopyInUseDropsAStar() {
        for (int i = 0; i < 2; i++) {
            profile.addOwnedPerk(PerkType.BLOODIED);
        }
        profile.equipPerk(PerkType.BLOODIED, player);
        profile.equipPerk(PerkType.BLOODIED, player);
        profile.activate(player);

        profile.removeOwnedPerk(PerkType.BLOODIED);

        assertEquals(1, profile.getEquippedStars(PerkType.BLOODIED));
        assertEquals(1, registry.perk(PerkType.BLOODIED).lastStars());
        assertEquals(1, registry.perk(PerkType.BLOODIED).running());
    }

    @Test
    void losingTheLastRequiredPerkUnequipsDependents() {
        profile.addOwnedPerk(PerkType.PACK_MASTER);
        profile.addOwnedPerk(PerkType.FERAL);
        profile.equipPerk(PerkType.PACK_MASTER, player);
        profile.equipPerk(PerkType.FERAL, player);
        profile.activate(player);

        profile.removeOwnedPerk(PerkType.PACK_MASTER);

        assertFalse(profile.isEquipped(PerkType.FERAL));
        assertEquals(0, registry.perk(PerkType.FERAL).running());
        assertEquals(0, registry.perk(PerkType.PACK_MASTER).running());
    }
}
