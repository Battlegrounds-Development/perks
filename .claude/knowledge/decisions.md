# perks decisions

Settled owner decisions (2026-12-19) and behaviour confirmed by PRs. Treat these as rules; don't ask about them again.

## Player data and perk ownership
- **Equipped perks persist across logout.** Quitting deactivates the perks and saves the loadout; rejoining restores it. Quitting never unequips. (#8)
- **Dying with an N-star perk drops N cards and removes N copies.** Non-star perks drop 1 card and remove 1 copy. Only in `drop-worlds`, never in `disabled-worlds`. (#10)
- **Cards past the 3-copy cap auto-scrap for points.** This applies to rolls, `/perks add` and cards extracted from the inventory. Auto-scrap converts the *new* copy; it never removes an owned copy or an equipped star. (#10)
- **Every `onEnable` of a perk gets exactly one `onDisable`.** Only `PerkProfile.activate/deactivate` start or stop a player's perks; `PerkManager.refreshActivation` picks by world. (#8)
- Player data lives in `perks.yml` (format in `architecture.md`). Keep the format readable by the current loader; enum names are the keys.

## Saving
- No blocking file I/O on the main thread: `perks.yml` is written by one background writer; `onDisable` writes synchronously so nothing is lost on shutdown. (#9)
- `settings.auto-save-interval` (minutes, 0 = off) is honoured. (#9)
- `/perks save` and `/perks reload` really save. (#10)

## Config
- Remove `config.yml` settings that no code reads rather than wiring them up. `max-equipped-perks`, `max-perk-quantity`, `auto-save-on-quit`, `rewards.*` and `messages.*` were removed (#12); the limits (5 equipped, 3 copies) and scrap values are hard-coded in `PerkProfile`.
- Keep `disabled-worlds`, `drop-worlds` and `settings.auto-save-interval`.

## Commands and permissions
- Admin subcommands (`add`, `remove`, `addpoints`, `addcard`, `reload`, `save`, `hiddenui`) are run only by ops, the console and other plugins. Regular players never run them.
- `/bgs perk <sub>` must enforce the same permissions as `/perks`. Core enforces `perks.user` on the bridge (once the core fix lands); `PerksCommand` itself checks `perks.admin` for every admin subcommand, because the bridge calls the executor directly. `PerksCommandTest.nonOpCannotRunAdminSubcommand` proves it (#10).
- Every permission fix needs a test that fails before the fix.
- Admin errors go to the sender; perk ids are case-insensitive; non-admins get a no-permission message. (#10)

## Reload
- `/perks reload` must never halt gameplay. Running perks keep running; new settings apply from their next cycle or on rejoin. A reload never ends or resets something mid-way. (Cross-plugin rule.)

## Legacy code
- The commented-out legacy perks (`LongSwordPerk`, `DamageMultiplierPerk`, `DamageMultiplierTwoPerk`, `CreeperBrawler`, `FlatDamagePerk`, `GoldenExperiencePerk`, `TheWorldPerk`) and the local `service/NamespaceService.java` are deprecated. All seven perks were hidden (rarity 4) before the rewrite, so they are deleted, not ported (#13). Before deleting any other legacy perk, confirm it exists in `PerkType`/`PerkRegistry` or was hidden.
