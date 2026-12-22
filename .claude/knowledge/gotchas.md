# perks gotchas

Paths are under `src/main/java/me/remag501/perk/`. Line numbers are from `main` at the time of writing.

## Menus are matched by title and button names
- Click listeners filter on the exact inventory title: `PerkMenuListener.java:35` (`Choose Your Perk`), `GambleListener.java:22` (`Roll for Perks`), `ScrapListener.java:28` (`Confirm Scrap`). The titles are created in `ui/PerkMenu.java:33`, `ui/GambleMenu.java:24`, `ui/ScrapMenu.java:13`. Change both sides together, or clicks stop being cancelled and players can take items out of the menu.
- Buttons are matched by display name with legacy colour codes, e.g. `"§6§lOBTAIN PERKS"` (`PerkMenuListener.java:57`), `"§a§lNEXT"` / `"§c§lBACK"` (`PerkMenuListener.java:69,72`). Restyling a button breaks it.
- The current page is parsed from the lore of slot 53 (`PerkMenuListener.java:108`).

## Hidden rarity: -1 vs 4
- `ItemService.createPerkItem` treats rarity **4** as hidden: lore `§8§lHidden` and a `HIDDEN` rarity PDC tag (`service/ItemService.java:39,50-54`).
- `PerkMenu.perkTypesByPage` hides rarity **-1** instead (`ui/PerkMenu.java:139`).
- So a `PerkType` with rarity 4 is tagged hidden but still listed in the normal menu, and one with -1 is left out of the menu but gets "§7Unknown" lore and no `HIDDEN` tag. No current `PerkType` uses either, so nothing is broken today; pick one value and fix both places before adding a hidden perk.
- Hidden perks are never rolled (`GambleManager` caps rarity at 3) and scrap for 0 points (`PerkProfile.calculateScrapValue`, `default: return 0`).

## Global listeners outlive a plugin reload
- `GlobalPerkListener`, `PerkMenuListener`, `GambleListener` and `ScrapListener` subscribe through core's `EventService` with no owner or namespace (e.g. `GlobalPerkListener.java:37-45`). They live in BGSCore's registry, and perks never unregisters them: `EventService` only has `unregisterListener(ownerId, namespace)`.
- Disabling and re-enabling perks without restarting BGSCore (PlugMan, `/reload`) leaves the old handlers running next to the new ones, still holding the old `PerkManager`. A full restart is the only safe way to reload the jar. `/perks reload` is fine: it doesn't recreate listeners.

## Deprecated API
- `GambleManager.java:69` plays `EntityEffect.TOTEM_RESURRECT`, which Paper 1.21.8 deprecates **for removal** (compiler warning `[removal]`). The replacement constant is `EntityEffect.PROTECTED_FROM_DEATH`.
- Menus and messages use legacy `§` strings and `ChatColor`; don't migrate them piecemeal, because the listeners match on those exact strings (see above).

## Worlds
- On `main`, `GlobalPerkListener` lowercases the world name (`GlobalPerkListener.java:64,130`) but the death check (`:75`) and `WorldRegistry.isPerkEnabled` don't, so mixed-case world names in `config.yml` behave inconsistently. After #8, `WorldRegistry` is case-insensitive and the only check.
- Any world whose name starts with `bunker` disables perks (`WorldRegistry.BUNKER_PREFIX`), regardless of `config.yml`.

## Data and commands
- `perks.yml`'s `_owned` list ends with the perk points; the loader pops the **last** entry as points (`PerkManager.java:68-77`). Don't append anything after it.
- Renaming a `PerkType` constant silently drops it from saved data (unknown ids are logged and skipped, `PerkManager.java:84`).
- `/bgs perk` calls `PerksCommand.onCommand` directly, so `plugin.yml`'s `permission: perks.user` on `/perks` does not apply to it. Admin subcommands must keep the in-code `perks.admin` check (`PerksCommand.java:41`).
- `config.yml` is read only at enable; `/perks reload` rebuilds perk items but doesn't reread it.
- On `main`, the gamble menu reopens 45 ticks after a roll even if the player has quit (`GambleManager.java:74`); fixed in #10.
