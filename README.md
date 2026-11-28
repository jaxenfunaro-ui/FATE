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

The Aria chant system and Reinforcement, Projection/Tracing and Gandr come next. They register into the same `fatemagecraft:magecraft` registry, so they can be inscribed into gems.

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

## Textures

The placeholder pixel art is generated by `tools/gen_textures.py`. It overlays gem specks onto the vanilla stone and deepslate textures.

## Build

```bash
JAVA_HOME=/path/to/jdk25 ./gradlew build
```
