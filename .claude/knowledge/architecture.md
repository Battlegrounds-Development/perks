# perks architecture

Paths are under `src/main/java/me/remag501/perk/` unless stated. Line numbers are from `main` at the time of writing.

## Main classes
| Class | Role |
|---|---|
| `PerksPlugin` | Bootstrap. `onEnable` gets core-api services, loads `config.yml` into `WorldRegistry`, builds everything below, registers `/perks` and the `/bgs perk` bridge. `onDisable` saves `perks.yml`. |
| `perk/PerkType` | Enum of perk metadata only: id, display name, custom model data, rarity (0–3), description, star perk flag, requirements (list of alternatives, e.g. `JUMPED` needs `PACK_MASTER`). |
| `perk/Perk` + `perk/impl/*` | One shared singleton per perk with the logic. `onEnable(Player)` / `onDisable(Player)` subscribe/unsubscribe per player. |
| `registry/PerkRegistry` | `init(perkManager)` registers each `PerkType` → `Perk` and builds its item (Oraxen item if defined, else a fallback paper item). `reload()` rebuilds the items only. `getPerksByRarity` feeds rolls. |
| `registry/WorldRegistry` | `DISABLED_WORLDS`, `DROP_WORLDS` (from `config.yml`) and `BUNKER_PREFIX = "bunker"`. Case-insensitive and the only world check after #8. |
| `model/PerkProfile` | Per-player state: owned copies (max 3 per type), equipped perks with stars (max 5 perks), perk points, pending scrap. After #8 it also tracks whether perks are running (`activate`/`deactivate`). |
| `manager/PerkManager` | `Map<UUID, PerkProfile>`; load/save to `perks.yml`; join/quit handling. |
| `manager/ConfigManager` | Wraps a YAML file. After #9, `save()` snapshots on main and writes on one background thread (sync while disabling). |
| `manager/GambleManager` | Rolls: spends points, upgrades rarity (5% +2, 15% +1, capped at 3), grants a random perk of that rarity, plays the totem animation. |
| `service/ItemService` | Builds perk items/cards and reads their PDC tags (perk id, `HIDDEN` rarity). |
| `ui/PerkMenu`, `ui/GambleMenu`, `ui/ScrapMenu` | Inventories `Choose Your Perk` (54, 14 perks a page), `Roll for Perks` (27), `Confirm Scrap` (9). |
| `listener/*` | `GlobalPerkListener` (join, quit, world change, respawn, death), `PerkMenuListener`, `GambleListener`, `ScrapListener` (menu clicks, matched by title). |
| `command/PerksCommand`, `PerksCompleter` | `/perks` (alias `/perk`) and the `/bgs perk` subcommand: no args opens the menu (`perks.user`); `add`, `remove`, `addpoints`, `addcard`, `reload`, `save`, `hiddenui` need `perks.admin`. |

## Core-api services used (`BGSApi.*`, from BGSCore at runtime)
- `events()`: every listener is `eventService.subscribe(X.class).filter(..).handler(..)`. Perks add `.owner(uuid).namespace(perkId)` and remove with `unregisterListener(uuid, perkId)`.
- `tasks()`: per-player perk timers, stopped with `stopTask(uuid, perkId)`.
- `namespaces()`: `getPerkIdKey()`, `getRarityKey()` for item PDC tags.
- `oraxen()`: custom perk items (`perks_<perk id lower-case>`).
- `commands()`: `registerSubcommand("perk", perksCommand)` for `/bgs perk`.
- `ability()`: cooldowns/charges (e.g. `Kangaroo`).

## Data files
**`config.yml`** (read once in `PerksPlugin.loadConfiguration`, `PerksPlugin.java:97`): `disabled-worlds`, `drop-worlds`, and after #9 `settings.auto-save-interval` (minutes, 0 = off). Other keys are removed by #12.

**`perks.yml`** (player data, in the plugin folder). Two string lists per player, keyed by UUID:
```yaml
<uuid>_owned:      # one entry per owned copy, then the perk points as the LAST entry
  - FLASH
  - FLASH
  - BLOODIED
  - '12'           # perk points (string)
<uuid>_equipped:   # one entry per equipped perk; star perks repeat once per star
  - BLOODIED
  - BLOODIED       # BLOODIED equipped at 2 stars
  - FLASH
```
- Entries are `PerkType` enum names (`PerkType.valueOf`). Unknown ids are logged and skipped on load, so renaming an enum constant drops that perk from saved data.
- Written by `PerkManager.saveProfileToConfig` (`PerkManager.java:151`), read by `loadPerks` (`PerkManager.java:58`). Owned is loaded before equipped; equipped is replayed through `equipPerk`, so requirements and caps still apply.

## Threading
- Everything runs on the main thread: events, menus, commands, perk logic.
- On `main`, `perks.yml` is written synchronously on quit, `/perks save` and disable. After #9 writes go to a single background writer (main thread takes the YAML snapshot), with an auto-save every `settings.auto-save-interval` minutes, and `onDisable` flushes synchronously.
- `GambleManager` reopens the menu with `Bukkit.getScheduler().runTaskLater` (45 ticks, `GambleManager.java:74`), not core `TaskService`.

## Lifecycle
- **Enable:** services → `config.yml` → `ItemService` → `PerkRegistry` → `PerkManager` → `perkRegistry.init` → menus → listeners → commands → `handlePlayerJoin` for online players (covers a reload).
- **Join:** load the profile from `perks.yml`, then enable perks unless the world is disabled or a bunker.
- **World change / respawn:** perks on in allowed worlds, off in disabled/bunker worlds. Entering a disabled or bunker world "extracts" perk cards from the inventory into owned copies.
- **Death:** perks off; in a drop world one random equipped perk drops as cards (N cards for N stars) and the player loses those copies (after #10).
- **Quit:** after #8 perks are deactivated, the loadout saved (equipped perks kept) and the profile dropped from memory.
- **Disable:** `saveAllPerks()`; after #8 `PerkManager.shutdown()` also deactivates every online player first.
- **`/perks reload`:** rebuilds perk items only (`PerkRegistry.reload`). It doesn't reread `config.yml` and doesn't touch running perks. After #10 it also saves.
