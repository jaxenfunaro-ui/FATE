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

## Phase 2: Jewel Magecraft & Mystic Codes (done)

| Package | Contents |
|---|---|
| `.magecraft` | `Magecraft` (base craft), `JewelContext`; crafts `JewelBurst`, `JewelBarrier`, `JewelHealing` |
| `.registry` | adds `ModMagecraft` (custom `fatemagecraft:magecraft` registry), `ModBlocks`, `ModEntities`, `ModEffects`, `ModCreativeTabs` |
| `.jewel` | `GemGrade`, `GemItem`, `JewelCharge` (Data Component), `OdInfusion`, `JewelDischarge`, `MagecraftTableBlock` |
| `.mysticcode` | `MysticCodeState` (Data Component), `MysticCodeItem` (base), `AzothDaggerItem`, `ZelretchJeweledSwordItem`, `BlackKeyItem` + `BlackKeyEntity`, `VolumenHydrargyrumItem` |
| `.effect` | `ShadowPinnedEffect` |
| `.event` | adds `MysticCodeEvents` (Volumen guard, Shadow Pin teleport/jump lock) |
| `.client` | adds `VesselTooltips` (elemental resonance line) and the Black Key renderer |
| `.gametest` | `ModGameTests`: in-world tests, run with `./gradlew runGameTestServer` |

### Gems

| Gem | Capacity | Element | Source |
|---|---|---|---|
| Cut Quartz | 50 | none | stonecutter: quartz |
| Cut Amethyst | 150 | Ether | stonecutter: amethyst shard |
| Topaz | 250 | Earth | ore |
| Cut Emerald | 300 | Wind | stonecutter: emerald |
| Sapphire | 400 | Water | ore |
| Ruby | 400 | Fire | ore |
| Cut Diamond | 1000 | none | stonecutter: diamond |

Ruby, sapphire and topaz ores (stone and deepslate) generate in the Overworld between Y −16 and Y 48.

- **Infusion:** open circuits, sneak, and hold the gem (or a Mystic Code) in the main hand.
  - It transfers 0.025 prana per tick × quality, ×1.5 when the gem matches your element.
  - Infusion stops when your Od reaches 10%.
  - A Diamond takes about 1.7 in-game days of infusion at quality 1.0, and in practice longer, because your Od runs out first.
- **Inscribe:** with circuits open, use a charged gem on the **Magecraft Table**. It cycles through the crafts you know and charges each one's inscription cost. Sneak-use erases the inscription.
- **Discharge:** right-click a gem holding at least 10% of its capacity.
  - No Aria is needed, and the circuit output cap doesn't apply.
  - A gem that matches your element releases ×1.3 prana.
  - The gem always shatters, even in creative.
- **Jewel Burst:** radius = 2.5 + √prana/4, damage = prana × 0.12, with an elemental secondary effect.

### Mystic Codes

- **Azoth Dagger:** in the off-hand, all prana costs are cut by 15%. Melee does +5 damage to magi with open circuits and to `#fatemagecraft:servants`.
- **Jeweled Sword Zelretch (replica):** hold use with circuits open to fire an Ether beam.
  - Each pulse refills your held Mana from parallel worlds and costs 1 durability.
  - Wielders with fewer than 50 circuits take heat, hunger and Od strain.
- **Black Key:** throwing doesn't need circuits; sneak-use throws three.
  - 7 damage, ×2.5 against undead and `#fatemagecraft:vampiric`.
  - Hits apply Slowness IV and Shadow Pinned for 3 s. Shadow Pinned blocks ender teleports, pearls, chorus fruit and jumps.
- **Volumen Hydrargyrum:** sneak-use cycles Dormant → Auto-Guard → Seek-and-Destroy.
  - Auto-Guard stops melee hits and projectiles at 3 Od per damage point.
  - Seek-and-Destroy: use for a 7-block whip arc, and it auto-strikes the nearest hostile.

## Phase 3: Aria & starter Magecraft (done)

| Package | Contents |
|---|---|
| `.magecraft` | `AriaChant` (chant state machine), `CastContext`; `Magecraft` gains `chantable()`, `castCost()`, `cast()` |
| `.magecraft.craft` | `Reinforcement` + `Reinforced` component, `Projection` (with Tracing) + `Projected` component, `Gandr` + `GandrEntity` |
| `.event` | `MagecraftEvents`: Reinforcement damage modifiers, chant breaking, Projection fading |
| `.network` | `ChantPayload` (C→S: chant / next craft / next Aria length) |
| `.client` | chant keybinds, the HUD's Aria row, Reinforced/Projected tooltips, Gandr renderer |

### Aria (chanting)

Keys: **G** starts the selected chant (press again to cancel), **H** selects the next craft, **J** selects the Aria length. The HUD's bottom row shows the selection while idle and the segment bar while chanting.

| Aria | Segments | Mystery | Cost |
|---|---|---|---|
| Single-Action | 1 | ×1.0 | ×1.0 |
| Single-Line | 3 | ×1.6 | ×1.3 |
| Full Aria | 10 | ×3.0 | ×1.8 |

- One segment takes 0.5 s. A Magic Crest removes `ariaReduction` segments (at least 1 remains) but keeps the full tier's Mystery.
- Mystery = Aria multiplier × circuit quality.
- The cost is paid when the last segment completes, through `PranaService.channel`, so element discount, quality, Azoth Dagger and overdraw heat apply. Too little prana and the chant fizzles.
- Closing the circuits cancels a chant. Taking damage **breaks** it: no cast and +12 Circuit Heat.

### Starter Magecraft

Every magus knows these (older saves learn them on login). All three can also be inscribed into gems at the Magecraft Table.

- **Reinforcement** (15 prana): reinforces the held weapon, tool or armour piece by `max(1, round(Mystery))` levels for 60 s × Mystery.
  - +20% melee damage per level on a weapon; −5% damage taken per level on worn armour (−50% at most).
  - The safe level is `2 + ⌊1.5 × quality⌋`. Each level beyond it is a 35% chance that the item bursts apart.
  - Empty hands reinforce the body: Strength, Resistance and Speed for 10 s × Mystery.
  - From a gem, it reinforces the off-hand item.
- **Projection** (30 prana, Sword element gets the discount): copies the item held by what you look at, else your off-hand, else your main hand; with nothing to copy, an iron sword.
  - Plain Projection: no enchantments, 25% durability, fades after 30 s × Mystery.
  - **Tracing** (Sword element or Sword Origin): melee weapons only, enchantments kept, full durability, fades after 2 min × Mystery; costs 20 + 6 per enchantment level.
  - Copies fade in the inventory, on the ground, and in containers (swept when opened).
- **Gandr** (6 prana per bolt): a black-red curse bolt. 2 + 1.5 × Mystery magic damage and Weakness (II from Mystery 2.5), plus Nausea from Mystery 2.
  - **Gandr machine gun**: with 40+ circuits it fires `4 + (circuits − 40) / 10` bolts, one every 2 ticks, paid up front.
  - From a gem: one heavy bolt with Mystery 1 + prana / 100.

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

`/magus info [player]`. The rest need op and take the target player first, e.g. `/magus craft @s learn fatemagecraft:jewel_barrier`: `reroll <player>`, `circuits <player> <n>`, `quality <player> <q>`, `origin <player> <origin>`, `element <player> add|remove <element>`, `crest <player> grant <tier> <lineage>|remove`, `od <player> fill`, `craft <player> learn|forget <id>`, `vessel <player> fill` (fills the held gem or Mystic Code).

## Textures and models

Every texture and model is made in Blockbench (with the Blockbench MCP plugin running, `http://localhost:3000/bb-mcp`; the repo's `.mcp.json` points Claude Code at it):

- `tools/blockbench/sprites.py`: the 16x16 pixel designs (gems in three cuts, Mystic Codes, Magic Crest, Gandr orb, ore gem clusters), drawn from reference images of Rin's jewels, the Azoth Dagger, Black Keys, Volumen Hydrargyrum, the Jeweled Sword Zelretch, Fate magic circles and Gandr.
- `python tools/blockbench/paint_in_blockbench.py`: Blockbench paints every design with its own brush (ores over vanilla stone/deepslate, read from the Minecraft jar the Gradle build downloads, so run any `gradlew` task once first), exports the PNGs into the mod, checks every pixel against the design, and saves `fatemagecraft_textures.bbmodel`.
- `python tools/blockbench/model_magecraft_table.py`: builds the Magecraft Table (dark-oak desk with a crimson magic circle, gold-and-ruby inlay, shelf, and a ruby on a stand), paints its textures and exports it with Blockbench's Java block codec. Source: `magecraft_table.bbmodel`.

The screenshot tour's `12_blocks` shot shows the table and all six ores placed in a world.

## Testing

Three automated layers, none of which needs anyone at the keyboard:

| Layer | Command | Covers |
|---|---|---|
| Game tests | `./gradlew runGameTestServer` | 18 in-world tests with mock players: chant timing, crests, costs, every craft, guard windows, beam pulses, real click/damage paths. Expect `All 18 required tests passed`. |
| Headless server | `python tools/rcon/run_scenarios.py` | Starts the `headlessServer` run (`run-server/`, fresh flat world), plays `tools/rcon/scenarios.json` over RCON: Gandr and Black Key projectiles, Reinforced armour, Projection fading on the ground, ore loot. Filters: `run_scenarios.py gandr`; `--keep-world`; `--attach` to an already running server. |
| Screenshot tour | `python tools/screenshots/run_tour.py` | Starts the `screenshotTour` client (`run-screenshots/`), which builds a flat creative world, plays a scripted tour and quits. 11 shots land in `run-screenshots/screenshots/tour_*.png`: HUD, circuits, chanting, every item texture, creative tab, Gandr machine gun, Tracing, Zelretch beam, Volumen, jewel burst. A game window shows for about a minute. |

All three need `JAVA_HOME` pointing at a JDK 25. The runners are plain Python 3 (standard library only). `run-server/` and `run-screenshots/` are separate from `run/`, so your own worlds and options are never touched.

The repo lives in OneDrive on the main dev machine; Gradle there can fail with "Failed to clean up stale outputs". The runners delete `build/classes` and `build/resources` first; do the same before a manual `gradlew` run if it happens.

## Build

```bash
JAVA_HOME=/path/to/jdk25 ./gradlew build
```
