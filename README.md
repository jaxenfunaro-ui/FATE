# Fate: Magecraft

A Type-Moon / Nasuverse Magecraft mod for **Minecraft 26.3** on **NeoForge 26.3.0.118** (Java 25).

## Phase 1: Magic Circuits, Od & Mana (done)

| Package | Contents |
|---|---|
| `com.fatemagecraft` | `FateMagecraft`: mod entrypoint, wires the registries and network |
| `.registry` | `ModAttachments` (MagusData attachment), `ModDataComponents`, `ModItems`, `ModTags` |
| `.magus` | `MagusData`, `Element`, `Origin`, `AriaTier`, `MagicCrest`, `MagusAwakening`, `MagusBalance` |
| `.magus.energy` | `ManaDensity` (leylines vs. Civilization), `PranaService` (turns Od/Mana into Magical Energy) |
| `.magus.circuit` | `CircuitController`: open/close, regen, exhaustion, Circuit Overheat |
| `.network` | `MagusSyncPayload` (S→C), `ToggleCircuitsPayload` (C→S), `MagusSync` (throttled sync) |
| `.event` | `MagusServerEvents`: tick, login, death/clone, crest drop, commands |
| `.command` | `/magus` debug/admin command |
| `.item` | `MagicCrestItem`: a removed crest, inherited by using it |
| `.client` | `FateMagecraftClient` (keybind, payload handler, HUD layer), `MagusHud` |

Phase 2 will add `.magecraft`: the Aria chant state machine, plus Reinforcement, Projection/Tracing and Gandr.

## Mechanics

- **Circuits** are rolled once, on first login. Most players get about 24 circuits; rarely 40 to 80. Quality is 0.5 to 3.0.
- **Od** max = 50 + 5 × circuits. It regenerates slowly and costs food. Below 15% you get Weakness + Mining Fatigue; below 5% those get stronger and you also get Slowness.
- **Mana density** = dimension base + leyline − Civilization.
  - Leylines are fixed by the world seed: ley nodes cover about 6% of the world.
  - Civilization: blocks in `#fatemagecraft:mana_suppressing` (redstone and machines) in the 3×3 chunks around you.
- **Circuits ON** (default key `V`):
  - Pull ambient Mana into the circuits, and heat them over time.
  - Spending more than the per-action output cap (2 × circuits) adds extra heat.
  - At 100 heat, Overheat does magic damage; at 160, backlash does fire damage and closes the circuits.
- **Cost** = base ÷ quality, × 0.7 when the craft matches one of your elements. Held Mana is spent before Od.
- **Magic Crest** drops as an item on death (unless keepInventory is on). Use the item to graft the crest onto yourself.

## Commands

`/magus info [player]`. These need op: `reroll`, `circuits`, `quality`, `origin`, `element add|remove`, `crest grant|remove`, `od fill`.

## Build

```bash
JAVA_HOME=/path/to/jdk25 ./gradlew build
```
