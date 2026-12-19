package me.remag501.perk.model;

import me.remag501.perk.manager.ConfigManager;
import me.remag501.perk.manager.PerkManager;
import me.remag501.perk.perk.PerkType;
import me.remag501.perk.registry.WorldRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerkProfileGrantTest {

    @TempDir
    File dir;

    private PerkProfile profile;

    @BeforeEach
    void setUp() {
        // grantPerk never touches perk logic, so no registry is needed
        PerkManager manager = new PerkManager(Logger.getAnonymousLogger(), null, new WorldRegistry(),
                new ConfigManager(new File(dir, "perks.yml").getPath()));
        profile = manager.getProfile(UUID.randomUUID());
    }

    @Test
    void grantAddsACopyBelowTheCap() {
        assertEquals(0, profile.grantPerk(PerkType.FLASH));
        assertEquals(1, profile.getOwnedQuantity(PerkType.FLASH));
        assertEquals(0, profile.getPerkPoints());
    }

    @Test
    void grantAtTheCapScrapsTheNewCopyWithoutTouchingOwnedOnes() {
        for (int i = 0; i < 3; i++) {
            profile.grantPerk(PerkType.BLOODIED); // rare
        }

        int points = profile.grantPerk(PerkType.BLOODIED);

        assertEquals(3, points);
        assertEquals(3, profile.getOwnedQuantity(PerkType.BLOODIED));
        assertEquals(3, profile.getPerkPoints());
    }
}
