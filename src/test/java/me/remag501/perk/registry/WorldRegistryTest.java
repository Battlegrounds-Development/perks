package me.remag501.perk.registry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldRegistryTest {

    @Test
    void disabledWorldsMatchIgnoringCase() {
        WorldRegistry registry = new WorldRegistry();
        registry.setDisabledWorlds(List.of("Lobby"));

        assertFalse(registry.isPerkEnabled("lobby"));
        assertFalse(registry.isPerkEnabled("LOBBY"));
        assertTrue(registry.isPerkEnabled("world"));
    }

    @Test
    void bunkerWorldsAreAlwaysDisabled() {
        WorldRegistry registry = new WorldRegistry();

        assertFalse(registry.isPerkEnabled("bunker_42"));
        assertFalse(registry.isPerkEnabled("Bunker_42"));
    }

    @Test
    void dropsNeedADropWorldWherePerksRun() {
        WorldRegistry registry = new WorldRegistry();
        registry.setDropWorlds(List.of("world", "lobby"));
        registry.setDisabledWorlds(List.of("lobby"));

        assertTrue(registry.isDropEnabled("World"));
        assertFalse(registry.isDropEnabled("lobby"));
        assertFalse(registry.isDropEnabled("survival"));
    }

    @Test
    void settingWorldsReplacesThePreviousList() {
        WorldRegistry registry = new WorldRegistry();
        registry.setDisabledWorlds(List.of("lobby"));
        registry.setDisabledWorlds(List.of("arena"));

        assertTrue(registry.isPerkEnabled("lobby"));
        assertFalse(registry.isPerkEnabled("arena"));
    }
}
