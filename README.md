# BGSPerks

[![CI](https://github.com/Battlegrounds-Development/perks/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Battlegrounds-Development/perks/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/Battlegrounds-Development/perks?sort=semver&display_name=tag)](https://github.com/Battlegrounds-Development/perks/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Battlegrounds-Development/perks/total)](https://github.com/Battlegrounds-Development/perks/releases)
![Paper](https://img.shields.io/badge/Paper-1.21.8-blue)
![Java](https://img.shields.io/badge/Java-21-orange)

The perk system for the Battlegrounds server: players roll, collect, equip and scrap perk cards through a menu, and equipped perks grant passive and active abilities in the worlds where perks are enabled.

## Download

**[⬇ Download the latest release](https://github.com/Battlegrounds-Development/perks/releases/latest)**: grab `BGSPerks-<version>.jar` from the release's Assets.

- Release candidates (`-rc.N`) are listed on the [Releases page](https://github.com/Battlegrounds-Development/perks/releases) as pre-releases.
- Every pull request's CI run also attaches a test jar; the link is in the PR's "BGS CI" comment.
- Release jars carry [build provenance](https://github.com/Battlegrounds-Development/perks/attestations). Verify with `gh attestation verify <jar> -R Battlegrounds-Development/perks`.

## Requirements

| | Version |
|---|---|
| Server | Paper 1.21.8 |
| Java | 21 |
| [BGSCore](https://github.com/Battlegrounds-Development/core/releases/latest) | 1.0.0+ |
| Oraxen (used through BGSCore) | Perk items are looked up as `perks_<PERK_ID>` |

## Installation

1. Install the plugins listed under Requirements.
2. Drop `BGSPerks-<version>.jar` into `plugins/` and restart the server.
3. Edit `plugins/BGSPerks/config.yml`: `disabled-worlds` (perks off; worlds starting with `bunker` are always off), `drop-worlds` (players drop an equipped perk on death) and `settings` (max equipped perks, max copies per perk, auto-save on quit). Player data is stored in `perks.yml`.

## Commands & permissions

`/perks` (alias `/perk`) is also reachable as `/bgs perk` through BGSCore.

| Command | Permission | Description |
|---|---|---|
| `/perks` | `perks.user` (default: everyone) | Open the perk menu |
| `/perks add [player] <perk>` | `perks.add` | Add a perk to yourself or a player |
| `/perks remove [player] <perk>` | `perks.remove` | Remove a perk from yourself or a player |
| `/perks addpoints [player] <amount>` | `perks.addpoints` | Add perk points |
| `/perks addcard [player] <perk>` | `perks.addcard` | Give a perk card item |
| `/perks reload` | `perks.reload` | Reload the configuration |
| `/perks save` | `perks.save` | Save all player perk data |
| `/perks hiddenui` | `perks.hiddenui` | Open the menu with hidden perks visible |

`perks.admin` grants every admin permission above; `perks.*` grants `perks.user` and `perks.admin`. Admin permissions default to op.

## Building from source

```bash
export GITHUB_TOKEN=$(gh auth token)   # GitHub Packages needs a token with read:packages, even for public packages
./gradlew build                        # jar in build/libs/
```

The build uses the shared [BGS Gradle conventions](https://github.com/Battlegrounds-Development/build-logic/blob/main/docs/gradle-conventions.md).

## Releasing

Versions come only from git tags (SemVer). On `main`:

```bash
git tag v1.3.0 && git push origin v1.3.0        # or v1.3.0-rc.1 for a release candidate
```

CI builds, tests, attaches the jar to a GitHub Release, and attests its provenance.

## Further reading

- [`docs/perk-authoring.md`](docs/perk-authoring.md): writing new perks.
- [`docs/perk-migration.md`](docs/perk-migration.md): porting legacy perks to the current model.
- [`AGENTS.md`](AGENTS.md): architecture notes.

## Known issues

- **Berserker**: infinite damage stacking (3 s timer); cannot reproduce.
- **`/perks hiddenui`**: does not work with the current display method; deferred.
- **`onEnable` double register**: calling `onEnable` twice interferes with perk tasks (confirmed on WolfBounded); in progress.
- **Prerequisite lore**: the menu shows wrong prerequisites; the checks themselves still work.
- **Perk star death drop**: drops twice the cards on death when only one card is equipped.
- **Tai Chi** (unconfirmed): attackers of a Tai Chi player may also gain its effects (possibly the CustomArmorSets fister set).
- **Extra menu page**: an extra page can appear, likely from the hidden-UI change.
- **Improvement**: perks keep their own active-perk lists; this should move into the `Perk` interface.
