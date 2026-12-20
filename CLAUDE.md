@AGENTS.md

# perks: Claude notes

BGSPerks is the Battlegrounds perk-card plugin: players roll, equip (up to 5, star perks up to 3 stars), scrap and drop perk cards. `AGENTS.md` above is the main guide; this file only points to the rest.

Build and test: `GITHUB_ACTOR=<user> GITHUB_TOKEN=$(gh auth token) ./gradlew build` with Java 21 (compile, JUnit 5 + MockBukkit tests, Checkstyle, plugin.yml check). Tests live in `src/test` (after #8 and #10).

Knowledge files:
- `.claude/knowledge/architecture.md`: classes, core-api services, `perks.yml` format, threading, lifecycle.
- `.claude/knowledge/decisions.md`: settled owner decisions, as rules.
- `.claude/knowledge/gotchas.md`: pitfalls with file:line.
- `.claude/knowledge/conventions.md`: fleet-wide conventions (same in every repo).
- `docs/perk-authoring.md`: writing a new perk.
- `docs/perk-migration.md`: porting a legacy perk to the current model.
