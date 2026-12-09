# Fate: Magecraft

A Type-Moon / Nasuverse Magecraft mod for **Minecraft 26.3** on **NeoForge 26.3.0.118** (Java 25). Requires **GeckoLib 5.5.7+** (fetched from Modrinth's maven by the build), which animates the familiars.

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
  - **Tracing** (Sword element or Sword Origin): melee weapons only, enchantments kept, full durability, and (since Phase 9) does not fade until broken or dismissed; costs 20 + 6 per enchantment level.
  - Copies fade in the inventory, on the ground, and in containers (swept when opened).
- **Gandr** (6 prana per bolt): a black-red curse bolt. 2 + 1.5 × Mystery magic damage and Weakness (II from Mystery 2.5), plus Nausea from Mystery 2.
  - **Gandr machine gun**: with 40+ circuits it fires `4 + (circuits − 40) / 10` bolts, one every 2 ticks, paid up front.
  - From a gem: one heavy bolt with Mystery 1 + prana / 100.

## Phase 4: Lineage & learning (done)

Canon from the TYPE-MOON wiki: a Magic Crest is "an archive of Magecraft capability" whose heir "will be able to cast any spell recorded in the Magic Crest, even if he himself never had the chance to learn it", and grimoires are "magical books recording spells... similar in function to Magic Crests".

### Grimoires (learning)

- **Studying:** hold use on a written grimoire to decipher it. It takes `400 + 30 × inscription cost` ticks at rate 1.0.
  - Rate is your circuit quality, ×1.5 if the craft shares one of your elements (or you are an Average One), ×0.6 if it has a different element, ×0.75 for an ancient tome.
  - Reading costs 1% of max Od per second and stops below 10%.
  - Progress is kept per craft between sittings (and survives logging out), so a tome can be read over several sessions or passed around.
- **Writing:** at the Magecraft Table, copy a craft you can cast onto a **Blank Grimoire** (shapeless: book + ink sac + cut amethyst). Costs 1 level and 2 × the inscription cost in prana. The tome records you as its author.
- **Finding:** ancient grimoires turn up in dungeon, mineshaft, desert and jungle temple, stronghold library, mansion, ancient city and end city chests (a global loot modifier, about 56% per chest). They shimmer and read more slowly.

### The Magecraft Table screen (lineage)

Use the table with an empty hand to open it. It shows your crest's lineage, tier, refinement bar and engraved formulae, then every craft you can cast with **Engrave** and **Write** buttons (✦ marks crest formulae, ? marks crest-only crafts you have not learnt yourself).

- **Found Lineage:** "the first generation of a family's Magic Crest is developed by implanting... a 'Core'". Needs no crest, a Core in your inventory (nether star, heart of the sea, echo shard, dragon's breath, totem of undying, or a Mystic Code; tag `#fatemagecraft:crest_cores`) and 10 levels. You get a tier-1 crest named after you, become heir to it, and suffer 10 minutes of strong Crest Rejection.
- **Engrave:** records a craft you learnt yourself into the crest. Costs `2 + tier` levels and 3 × inscription cost in prana. A crest holds `2 + tier` formulae (3 at tier 1, 12 at tier 10).
- **Refine:** spends up to 5 levels at 10 refinement each. A tier needs `100 × tier` refinement to advance; tiers cap at 10. Every chant of a crest formula also adds 2.
- **Split Branch:** a tier 3+ crest tears off a branch crest item at half the tier with the first half of its formulae, lineage "X (branch)". The source loses a tier and its refinement, and you take 4 magic damage.

### The crest in the body

- **Casting crest formulae:** anything stored in your crest can be chanted and inscribed into gems even if you never learnt it, with the existing Aria reduction.
- **Grafting** (using a crest item): rejection lasts `(1 + formulae) × tier × 30 s`, a quarter of that if the crest's lineage is your bloodline, and none at all for a crest that holds no magecraft (the Blackmore case). Four or more formulae make it Crest Rejection II. Grafting makes you that lineage's heir.
- **Crest Rejection** (effect): Od regenerates at 40%, hunger drains faster, plus Weakness and a moment of Nausea.
- **Preservation:** "whenever the magus gets heavily injured, the Magic Crest is capable of keeping them alive for as long as there is still magical energy". A lethal hit is cancelled once per cooldown (20 min at tier 1 down to 5 min at tier 10), burning `43% − 3% × tier` of max Od from mana first, then Od. You return at `4 + tier` health with brief Regeneration II and Resistance III. It cannot save you from the void or `/kill`.

## Phase 5: Bounded Fields & Workshops (done)

Canon from the TYPE-MOON wiki: a Bounded Field (結界) is "a barrier that separates the inside from the outside", from the Emiya house's field that "only rings like an alarm bell" to People-Clearing fields; a Workshop (工房) is a magus's base, "where a magus is at their strongest", best raised on a Spiritual Ground.

### Bounded Field anchors

A field can be anchored three canon ways, each with its tradition's strengths. The placer owns the anchor.

| Anchor | Canon (TYPE-MOON wiki) | Recipe | Prana | Radius | Ambient income | Upkeep |
|---|---|---|---|---|---|---|
| **Runestone** | Rune Magecraft: a rune "takes time to engrave", then is released as a Single-Action; Tiwaz is the rune of protection ("Runestones", Cú's rune-marked stones) | amethyst shard over 3 chiselled stone bricks (makes 2) | 200 | 10 | ×1 | ×1 |
| **Jewel Barrier** | Jewel Magecraft: jewels are "excellent vessels" that accumulate magical energy ("Jewel barrier") | ruby in a ring of gold ingots over an iron block | 1200 | 12 | none: it holds a charged gem's Od at ×1.5 | ×1 |
| **Ritual Circle** | A field made by "encircling a prepared component": drawn magic circles (FGO "Great Bounded Field Sealing Circle") | 2 redstone, lapis, ink sac | 400 | 16 | ×2 | ×0.75 |

- **Sneak-use (empty hand):** cycle the mode: Dormant, Alarm, Repelling, People-Clearing. The runestone's rune, the Jewel Barrier's jewel and the drawn circle take the mode's colour.
- **Use with circuits open:** channel 40 prana into it. **Use with a charged gem:** pour the gem's Od in. Otherwise use shows mode, prana and radius.
- **Ritual Circle:** drawn on the ground and walked over; it stays inert until its owner stands in it with circuits open for 10 seconds (stepping out starts over), then works the circle into the land.
- **Prana:** it feeds itself from ambient Mana (0.5 × density per second × the anchor's income: about 0.18/s for a runestone in plain Overworld, up to 0.45/s on a leyline) and pays its mode's upkeep every second; an empty field falls dormant and tells its owner.
- Inside its owner's Workshop an anchor reaches 8 blocks further and draws twice the Mana.
- Intruders are hostile mobs and players other than the owner (not spectators).

| Mode | Upkeep | Effect |
|---|---|---|
| Alarm | 0.2/s | An intruder crossing in gets Glowing for 10 s; the owner hears a bell and sees who and where, anywhere in the world (at most every 5 s). |
| Repelling | 0.6/s | Hostile mobs inside are thrust back out across the boundary and slowed (1 prana each). Trespassing players feel it as Slowness and Mining Fatigue. |
| People-Clearing | 0.4/s | Nothing outside the field can take anyone inside as its target; mobs already locked on lose interest. |

Breaking a raised anchor that isn't yours tells its owner who did it. (Older worlds' Boundary Stones are now Runestones.)

### Workshop Core

Crafted around a Magecraft Table (books, a cut diamond, lapis blocks, polished deepslate). Placing it claims a Workshop: a box 16 blocks out and 10 up and down. Each magus keeps one; claiming a new core abandons the old one.

- While its owner stands inside: ambient Mana +0.25 (+0.15 more on a Spiritual Ground, where the leyline at the core is at least 0.15), Od regenerates ×1.5, and all magecraft costs ×0.85 (stacking with Mystic Codes).
- The owner's field anchors inside reach 8 blocks further and feed twice as fast.
- Entering and leaving are announced on the action bar. Using the core shows its owner, ground, leyline strength and how many of the owner's fields it holds.

## Phase 6: Origins awakened & elemental crafts (done)

### Origins (起源)

TYPE-MOON wiki: an Origin is "the 'impulse' that pushes a being", and an awakened one bends a magus's magecraft toward it. About 8% of magi wake with one. Anyone else can force theirs awake at the Magecraft Table (**Awaken**, 30 levels; Araya Souren's ritual): it is one of the six at random, it leaves you reeling, and it can't be rerolled. Each Origin gives a passive trait and its own craft, which only a magus of that Origin can cast and which can't be written into a grimoire.

| Origin | Passive | Signature craft |
|---|---|---|
| Sword | Tracing (Phase 3) | Tracing, inside Projection |
| Severing and Binding | A wound of 4+ knits itself: Regeneration I for 4 s, at most every 20 s. | **Origin Bullet** (40 prana): a shot 48 blocks out. A magus hit while their circuits are open has them "cut and tied back together": `6 + 2 × Mystery` plus 15% of the Od and Mana in them (capped at 30), circuits slammed shut, the chant broken, the circuits left burning. Anything else takes `6 + 2 × Mystery` and is **Severed** (cannot heal) for `8 + 4 × Mystery` s. |
| Consumption | Melee hits feed you Od equal to the damage dealt. | **Devour** (25): a 6-block cone of hunger hits up to 5 things for `3 + 1.5 × Mystery`; you take back half the damage as health and twice it as Od. |
| Stagnation | Standing still for 2 s grants Resistance I. | **Stillness** (30): everything within `4 + Mystery` blocks is held (Slowness V, Mining Fatigue III, motion cancelled) for `2 + Mystery` s, and others' projectiles stop dead. |
| Nothingness | A 25% chance that magic damage finds nothing to hit. | **Return to Nothing** (35): within 6 blocks, others lose every effect and their chant; you lose only harmful effects; others' projectiles (Gandr, Black Keys) vanish; other magi's Bounded Fields there are emptied. |
| Prohibition | Grimoires are deciphered 25% faster. | **Taboo** (30): the target (24 blocks) is forbidden to act for `5 + 3 × Mystery` s: its attacks do nothing, and a magus can't open their circuits or chant. |

### Elemental crafts (属性)

Every magus learns the craft of each element they hold (older saves pick them up on login). The others can be learnt from ancient grimoires, which now carry them too; an element match costs 30% less as usual.

| Element | Craft | Effect |
|---|---|---|
| Fire | **Flame Lance** (20) | A lance of flame 24 blocks out that pierces up to 3 targets: `4 + 2 × Mystery` and set ablaze for `3 + Mystery` s. |
| Water | **Torrent** (18) | An 8-block cone throws everything back, puts out fires, slows, and hits for `2 + Mystery`; you get Water Breathing. |
| Earth | **Earthen Bind** (18) | Everything within `5 + Mystery` blocks is seized (Slowness III, 2 damage); you stand firm (Resistance I). |
| Wind | **Gale Step** (12) | You ride a gust forward at `1.6 + 0.3 × Mystery`, scattering what stands near, with Slow Falling. |
| Ether | **Spirit Lantern** (10) | Every living thing within 32 blocks glows for `10 + 5 × Mystery` s; you get Night Vision. |
| Imaginary Numbers | **Imaginary Shadow** (25) | A shade binds the target (20 blocks): `3 + Mystery`, then Slowness IV, Blindness and Wither for `3 + 2 × Mystery` s. |

All eleven new crafts can be chanted with any Aria, engraved into a crest by those who know them, and inscribed into gems, where they fire at Mystery `1 + prana / 100`.

## Phase 7: Familiars (done)

Everything here follows the TYPE-MOON wiki's Familiar, Jewel Magecraft, Illyasviel, Irisviel, Zouken Matou, Maiya Hisau and Trimmau pages. Familiars are "special assistants used by magi... seen as an extension of the magus", and their "magical energy cannot be produced independently and must be supplied by the magus": each draws its upkeep from your Od every second, and one left unfed or without a master comes apart within seconds.

| Familiar | Canon | Made by | Does |
|---|---|---|---|
| Amethyst Owl | "Rin Tohsaka creates owl Familiars out of [amethyst] for reconnaissance" | **Jewel Familiar** craft, using a cut amethyst | Scouts; you can share its senses. 0.3 Od/s. |
| Jade Bird | "Jade: Used to create bird Familiars by both Tokiomi Tohsaka and Rin Tohsaka" | **Jewel Familiar**, using a jade (new gem, with ore) | As the owl, smaller and quicker. 0.25 Od/s. Two jewel familiars at most. |
| Storch Ritter ×2 | Illya's Engel Lied, hair-wire storks: "autonomous beings that defend her and pursue targets automatically", able to restrain | **Engel Lied** (45 prana; her hair is her own) | Guard you, chase and restrain whatever threatens you (Slowness III); can scout. 0.5 Od/s each. |
| Zähre | "the Ibis that shoots bullets"; "she can also transform them into a Degen" | **Engel Lied** | Fires small blasts of magical energy (14-block reach). Use it with an empty hand to take it up as the **Degen**, a wire épée; sneak-use the Degen to let it fly again. 0.6 Od/s. |
| Wire Eagle | Irisviel's "Shape ist Leben!": wire "transmuted into a giant wiremesh eagle as a makeshift homunculus, capable of attacking targets"; she can "immobilize her target" | **Shape ist Leben**, using 4 gold nuggets (Einzbern alchemy shapes precious metals) | Dives at your enemies and pins them (Shadow Pinned) for 30 seconds. |
| Crest Worms | The Matou's worm familiars (Zouken: Crest Worms; attribute Absorption) | **Crest Worms** (Water), `3 + Mystery` of them | Crawl to your enemies and bite; you absorb twice the life they take as Od (and drain a magus's Od). 30 seconds. |
| Bound animals | "Actual, living animals can be turned into familiars... quick to create and easy to control" (Maiya Hisau's bats, Waver Velvet's rat) | **Familiar Binding** on a living, non-hostile animal you look at | Follow, stay or scout; you can share their senses. 0.1 Od/s; three at most. |
| Trimmau | The Volumen Hydrargyrum reprogrammed by Lord El-Melloi II and Reines into "a multi-purpose maid golem": bodyguard, tracker, worn as armour by Gray, a part that shares senses | Use the **Volumen Hydrargyrum** on a Magecraft Table with circuits open (60 prana) | Fights with quicksilver blades, tracks monsters near you (Glowing), shares her senses. Use her with an empty hand to wear her: Resistance II while worn. 0.8 Od/s. Dismissed or destroyed, she becomes the Volumen again. |

Every magus learns Jewel Familiar and Familiar Binding. Engel Lied, Shape ist Leben and Crest Worms are family secrets: they turn up in ancient grimoires.

**Controls:** `K` cycles your familiars' orders (follow, stay, scout where you look; it also takes off a worn Trimmau), and sneak-`K` dismisses them all. `L` shares the senses of your next familiar (owl, jade bird, Storch Ritter, Trimmau or a bound animal within 96 blocks): you see through its eyes, and pressing `L` past the last one returns you to your own.

Models follow the canon art: Trimmau after her FGO portrait (silver skin and wavy silver hair, maroon dress, long white apron, red bow), the Storch Ritter as the glowing dove-shaped wire bird of its FGO card and the UBW anime (each feather a wire outline full of spiral filigree), Zähre as the paler, longer-winged wire ibis of the UBW anime, Irisviel's eagle as blue filigree after her Fate/Zero art, and the crest worm after the FGO Paper Moon worm (shell plates, a ring of teeth, a horn, a forked tail). Rin's owl ("small statues of amethyst in form of Owls", Fate/stay night) follows its appearance in the Studio Deen UBW film: a carved tan-stone owl with banded brown wings that shatters when struck. Rin's jade bird follows UBW episode 12 (ufotable): a faceted, see-through violet crystal bird that hovers nose-up with its long tail hanging.

## Phase 8: Mystic Eyes (done)

After the TYPE-MOON wiki's "Mystic Eyes" page: "a form of supernatural power concentrated in the eyes", working "like Single Action spells" on magical energy. Code in `.eye` (and `.eye.zeppelin`).

### Eyes are items

- You wear one Mystic Eye in the **eye slot**: the eye button on the inventory screen, or sneak + `B`. Eyes swap freely.
- An eye must be **attuned** to your body once (ritual or transplant) before it opens for you. Inborn eyes start attuned.
- `B` opens or closes your eyes. Open eyes cost Od every second by rank and act on what you look at within 16 blocks. Open eyes are drawn over your skin's eyes at 64× the skin's resolution (iris fibres, separate lashes); the lids sweep open with a flare of light, and shut again, with the skin's own eye pixels covered by eyelid skin taken from beside them; while an eye is worn but closed, the closed lids stay on the face, in the eye's own colour (Cybele's square pupils for Petrification), and glow; the HUD shows which eye is open.
- Ranks (the Clock Tower's Noble Colors): Red 1 Od/s, Noble Color 2, Gold 4, Jewel 5, Rainbow 6.
- Eyes that need **eye contact** (Charm, Binding, Illusion, Compulsion, Enchantment) only work on a player who is looking back at you.

| Eye | Rank | Source | Effect |
|---|---|---|---|
| Charm | Red | inborn 20%, Spiritual Surgery | Hostile mobs you look at stop targeting you for 10 s |
| Binding | Noble | inborn 30% | While held in your gaze: Slowness IV and no jumping |
| Flame | Noble | inborn 12%, Lehrman ruby | After 1 s of gaze the target ignites, under Yvette's three-triangle sign |
| Precognition | Noble (passive) | inborn 10% | 25% chance to dodge a blow; after 30 s, information overload (nausea, double cost) |
| Illusion | Noble | inborn 8% | A mob loses track of players; a player gets Darkness and Nausea |
| Jinx | Noble | inborn 8% | Misfortune for 15 s: 30% of the target's blows miss |
| Retrocognition | Noble (passive) | inborn 6% | Faint trails of where creatures moved in the last minute |
| Compulsion | Noble | inborn 4%, Lehrman gold | The mob turns on the nearest other hostile |
| Distortion | Noble | inborn 1% | Twisting damage (2/s) and slowness on what you look at |
| Enchantment | Gold | inborn 1% | The mob becomes your thrall for 30 s; a player is held facing you |
| Seeing Emotions | Noble (Lehrman) | Lehrman malachite | Mobs that mean you harm show red, the rest green |
| Petrification | Jewel | Rail Zeppelin only | Stones the target in five stages and draws its life back as Od; a target looking back resists at half the rate |
| Death Perception | Rainbow | Rail Zeppelin only | Melee on what you look at does triple damage ignoring armour; the block you look at breaks at once; headaches after 20 s |

**What the eyes look like in use**, matched to canon where TYPE-MOON shows it:

- **Iris colours** follow the canon rule that "Normal Mystic Eyes shine red or green, strong ones glow a luminous Gold": Charm, Binding and Jinx red; Illusion, Precognition and Retrocognition green; Compulsion glows orange (Faker); Distortion blood-red (Fujino); Flame ruby and Seeing Emotions malachite (Yvette's jewel eyes); Enchantment gold; Petrification pale violet with square pupils; Death Perception blue.
- **Death Perception** (seen by you only): black zigzag crack-lines over whatever you look at, shifting on living things, with a faint glow at night; a dark point of death where your blow lands.
- **Petrification**: stone spreads over the victim's own model, thicker at each stage.
- **Distortion**: red and green spirals at the axis on the target, turning opposite ways.
- **Flame**: Yvette's three overlapping triangles projected on the target before it ignites.
- **Retrocognition** (you only): where creatures went in the last minute, as drifting bubbles (Karabo's Transience).
- **Seeing Emotions** (you only): a soft red or green glow over each creature.
- Gap-fills where canon shows nothing: hearts off the charmed (Charm), chain rings closing in (Binding), a green haze (Illusion), a dark cloud dripping ink (Jinx), a violet shimmer on a dodge (Precognition), a golden ring over each thrall (Enchantment). Compulsion shows only its orange eyes.

### Getting eyes

- **Inborn:** 5% of new magi awaken with Mystic Eyes, weighted as above.
- **Attunement ritual** (layout approved as a gap-fill): stand in a Ritual Circle with a **Ritual Pedestal** two blocks out on each side, each holding a reagent of the eye's tier (cut quartz or amethyst for Red; ruby or sapphire for Noble; cut diamond for Gold and above). Open your circuits, use the eye, and stay in the circle holding it for 10 s.
- **Spiritual Surgery:** the same ritual holding a cut diamond (pedestals of ruby or sapphire). "Only artificial Mystic Eyes of charm... can be produced through these methods, and it's not like their success rate is a hundred percent": 70% you get an artificial Charm eye; otherwise 5 minutes of blindness.
- **Lehrman jewel eyes:** the Magecraft Table's **Cut Eye** button cuts the item in your main hand (10 levels): ruby to Flame, gold ingot to Compulsion, malachite to Seeing Emotions (Yvette L. Lehrman's eyes). **Malachite** is a 3% extra find in copper ore.
- Artificial eyes (surgery and Lehrman) bring **Eye Rejection** when attuned: 10 minutes of slower Od regeneration.
- Inborn eyes **misfire**: about once every five minutes they open on their own and draw Od for 5 s.
- **Mystic Eye Killers** (gold nuggets, glass panes and a cut amethyst; the recipe is a gap-fill): glasses worn on the head, drawn on the face at the same resolution as the eyes (thin dark rims, near-clear lenses, in front of the skin's hat layer). They hold your own eyes shut and block others' eye-contact eyes, as Lord El-Melloi II's glasses block Faker's Compulsion.
  - Five styles, all working the same: **Shiki Tohno's** (the canon pair: thin rounded frames), **Ciel's** (thin ovals), **Mikiya Kokutou's** (thick black frames), **Touko Aozaki's** (narrow, low on the nose) and **Mash Kyrielight's** (half-rim). Any pair plus a dye restyles it: grey for Shiki's, blue for Ciel's, black for Mikiya's, orange for Touko's, purple for Mash's (styles and dyes are gap-fills).

### The Rail Zeppelin

The Mystic Eye Collection Train, halted in a forest (rare: one per 64-chunk region at most). All twelve of canon's cars stand in the Volume 4 schema's order, 202 blocks long:

- the **locomotive**, after the anime's front: a tall centre panel under one headlight, a Y-shaped ridge, two blue strips hooking inward at the foot, shoulders stepping back either side;
- the **Pandemonium Room**, walled floor to ceiling with glass cylinders full of eyes, seats facing Leandra's lectern;
- the main car **Rircapello**, after the anime still: dark armour, a ridge of swept fins, a red stripe down each flank and the round red lens **Roseeye** in it. Inside, in a chamber lit red through the lenses, stands the **Mystic Eye Projector** (canon: it pushes an eye "to its absolute limits, completely incinerating it"). Use it holding a Mystic Eye: the eye burns away and its power fires as a 64-block beam where you look, at full strength on everything in it. Flame sets alight and burns hard, Binding holds, Petrification stones, Distortion wrenches, Death Perception kills, the charming eyes beguile and Enchantment enthrals; the seeing eyes light up everything in the beam. Gap-fills: that Rircapello is the section's third car, its chamber, the reach and every eye's numbers;
- the **dining car**, booths either side of the aisle and a galley behind a partition;
- the **lobby car**, after the anime still: green wallpaper over dark wood wainscot, bookcases, cream armchairs round low tables under ceiling fans, green carpet;
- five **sleeper cars** of panelled compartments off a side corridor;
- two **freight cars**: crates and barrels in the first, and in the last a chest that may hold an eye, ending in the rear deck.

**Zeppelin guards** (a gap-fill: canon names only Rodin, Leandra and the Deputy Manager) keep Rircapello, a sleeper car and the first freight car: train crew in a darker version of Rodin's livery. They leave guests alone; strike one and every guard near it turns on you.

The carriages have recessed windows between pilasters, a belt line, cornice and a stepped roof, lamps over the doors and bellows between the cars. Gap-fills (no reference found): the carriages' sides and roofs, the dining and sleeper interiors, the Pandemonium Room's stage and red curtain, and the freight car. The Pandemonium Room's space-distorted width (canon: "twice as wide as it was long") does not fit a carriage and is left out. **Rodin**, its conductor:

The train itself never changes; the line it stands on does, picked from where it halted (gap-fills): gravel ballast and timber sleepers, a stone embankment with stone sleepers, or a disused line gone to earth and moss.

- sells five eyes from the auction, sometimes Petrification (25%) or Death Perception (10%), for emeralds and gems;
- buys three kinds of eye;
- sneak-use him holding an eye: he **transplants** it for 8 emeralds, with no ritual and no rejection ("capable of transplanting Mystic Eyes directly into a new host without risk of failure").

`/magus eyes <player> give <eye> | clear` puts an attuned eye in the slot; `/magus info` shows it.

## Phase 9: Projection & Unlimited Blade Works (done)

After the TYPE-MOON wiki's "Projection Magecraft", "Unlimited Blade Works", "Reality Marble", "Kanshou and Bakuya", "Rho Aias", "Caladbolg", "Hrunting" and "EMIYA" pages. Code in `.projection`; gap-fills are marked.

### Structural Grasp and Tracing

- A **Tracer** (Sword element or Sword Origin) reads a blade "as if viewing a blueprint": twice a second, every blade in view is recorded in an **inner armory** (up to 256). That covers what the crosshair rests on (a mob's held blade, an item frame, a dropped item), blades within 8 blocks in front of you, and your own. `N` selects the next recorded blade (sneak: the previous one).
- **Tracing** (the Projection craft cast by a Tracer) copies the selected blade from memory, one rank lower (each enchantment loses a level). A traced copy lasts until it breaks or is thrown away with `Q`; plain Projection still fades.
- **Broken Phantasm**: sneak-use a traced blade to hurl it. It detonates where it lands, with power from its damage and enchantments.

### Archer's arsenal

- **Kanshou and Bakuya**: the married falchions. Holding both grants Resistance; a thrown one flies back while you hold the other. Reinforcing the pair turns them into **Overedge** longswords while the Reinforcement lasts (canon names the form; its numbers are a gap-fill).
- **Archer's bow**: "a matte black Western-style straight bow". It looses the Noble Phantasms below as arrows.
- **Caladbolg II**: a space-twisting drill that pierces whatever it meets and detonates.
- **Hrunting**: a red bolt that keeps chasing its target while you keep aiming. Each loosing needs a longer charge (20, 25, then 30 s, canon), resetting after a minute's rest.

### Rho Aias

Chanted with an open hand: a shield of light petals in front of you that stops projectiles only. Outside Unlimited Blade Works it opens 4 petals, inside all 7. Each petal soaks one projectile up to its strength, then breaks, and every broken petal hurts your arm. It costs 2.5 times a Projection to raise, drains prana while held, and falls when your hand is no longer empty, your prana fails or a minute passes.

### Unlimited Blade Works

- Only a magus of the **Sword Origin** with at least **10 recorded blades** can open it (150 prana).
- **The aria**: eight lines, one every 1.25 s, shown from the lang file. Archer's wording is `ubw.fatemagecraft.verse_<n>`; Shirou's twilight uses `ubw.fatemagecraft.shirou_verse_<n>`, falling back to Archer's line where his is not given.
- **The marble**: a heatless fire runs out across the ground, then a 24-block sphere is drawn over the world (no blocks change), fixed where it opened. Inside is the wiki's "open, barren desert with monolithic black gears gyrating in the distance": cracked earth, swords standing nearly upright like grave markers round a small clearing, low hills rolling away at the edge with more swords on them, and great black gears turning far off in the sky (the hills and the gears' sizes are gap-fills). The landscape is random each time:
  - Shirou's burning sunset over warm earth;
  - Archer's cold ash-grey smog, with ash falling and embers drifting.
- **Inside**: Tracing is free, `B` launches a volley of five recorded swords at what you look at, and Rho Aias opens all seven petals.
- **Its limits** (gap-fills): the drain rises the longer it stands (8 prana/s, plus 1 every 10 s), it lasts 3 minutes at most, and it closes when its owner steps out.

### The Origin/Element ritual

A gap-fill you chose: canon has no way to change an Origin or Element. Stand in a Ritual Circle with four Ritual Pedestals two blocks out on each side, all holding reagents of one Origin or Element. Open your circuits and use the Azoth Dagger, then stay in the circle holding it for 20 s.

- An **Origin** replaces your old one. An **Element** is added, or, if you are sneaking when the rite begins, replaces your whole alignment.
- The reagents are spent, and you are left with Weakness II for a minute and Nausea for 10 s.

| Target | Reagents (any of) |
|---|---|
| Fire / Water / Earth | Ruby or Blaze Powder / Sapphire or Prismarine Crystals / Topaz or Clay Ball |
| Wind / Ether | Feather or Breeze Rod / Cut Amethyst or Ender Pearl |
| Sword (Element) / Hollow | Iron Ingot / Echo Shard |
| Sword (Origin) | any sword |
| Severing and Binding / Consumption | Shears or String / Rotten Flesh or Bone |
| Stagnation / Nothingness / Prohibition | Packed Ice or Clock / Glass Bottle / Iron Bars or Iron Chain |

### Grimoires and the hill of swords

- **Grimoires**: ancient grimoires of **Rho Aias** and **Unlimited Blade Works** turn up rarely in the chests that hold other grimoires. So do **blade records** of Kanshou and Bakuya, Caladbolg II, Hrunting and Archer's bow. Only a Tracer can read a blade record, and deciphering one records the blade in the armory (a gap-fill: canon's Structural Grasp needs the blade itself).
- **The hill of swords** (a gap-fill): a rare barren mound of ochre earth (coarse dirt, terracotta, packed mud, mud brick slabs on the half-steps) with rubble lying about, in plains, savanna, badlands and windswept hills. 72 blades stand in it like grave markers, thickest toward the summit. Two are Archer's Noble Phantasms, recorded on sight; three ordinary blades can be pulled free. Each hill wears one of canon's three looks of the marble, picked from where it stands (TYPE-MOON wiki, "Unlimited Blade Works"): Shirou's twilight ochre, EMIYA's soot-black earth with embers glowing in the rubble (his "haze formed from embers and wisps of black smog"), or the snow of Miyu's World's "dark winter scenery" (the blocks are gap-fills). Among the blades stand eight **great swords**, two blocks tall, upright or leaning on the slopes round the summit: broad blades with a fuller, wide guards with drooping quillons, wrapped grips (a Blockbench prop, `hill_sword`; held fast, they drop nothing). Their shape is a gap-fill.

### 3D models

Kanshou, Bakuya and Caladbolg II are Blockbench meshes measured off the wiki art (see "Textures and models"). Hrunting, Archer's bow and the Overedge forms still use their flat icons.

## Phase 10: the Holy Church & Dead Apostles (in progress)

After the TYPE-MOON wiki's "Holy Church", "Sacraments", "Black Key", "Dead Apostle" (2000 and Remake) and "The Twenty-seven Dead Apostle Ancestors" pages. Vampires follow the Tsukihime Remake's ranks; the Black Key rites come from both continuities. Code in `.church` and `.vampire`; every number is a gap-fill.

### The Church

- **Black Keys** now leave a vampire **Purified** for 10 s: the Key "call[s] forth the original laws of nature" it obeyed as a human, so the wound will not restore. Thrown at a sprint they use the **Iron Plate Effect** (1.5x damage and a heavy shove).
- **Burial rites** are engraved by crafting a Key with a reagent, and take effect on whatever the Key pierces: **Cremation** (blaze powder, bursts into flame), **Internment** (clay, turns to stone), **Mummification** (sand, withers dry), **Excarnation** (feather, crows pick the target apart).
- **Baptism Rite** (chant, no prana): "overwhelming against Spiritual Bodies" (vexes, phantoms, ghasts), barely touches the walking dead, and cannot reach a Dead Apostle or a Servant. A priest teaches it freely (sneak-use him).
- **Temple** (chant, four Black Keys): a 6-block Bounded Field for 30 s whose wall burns and throws back any vampire that touches it, in or out.
- **Ash Lock**: held in either hand it stops a projectile outright; in the main hand its blows land 5 harder. **Executor's Vestments** (chest) take 80% off projectiles, nothing off blades.
- **Executors** hunt vampires (mob or player) and magi under the Taboo effect with thrown Black Keys. **Priests** sell Keys, Ash Locks, vestments and one copy of the Temple's scripture (40 emeralds).
- **Sacrament grimoires** (Baptism Rite, Temple) are bound as scripture: black leather, silver fittings and a silver cross. Besides the rare ancient copies in dungeon chests, the church's vestry chest behind the altar holds Black Keys and candles, and about half the time one of the two Sacraments. Selling and stocking them is a gap-fill.
- **Churches** generate in plains, meadows and forests, after the wiki's stills of the Fuyuki (Kotomine) Church: a white Gothic-revival church with grey-trimmed buttresses and pointed windows, a taller nave between lean-to aisles, three pointed doorways with a statue before the middle one, and a slender tower rising from the front gable to a green copper spire, a bell and the cross. Inside, a white vault over wooden columns and beams, dark pews, and a carpeted chancel up a step before a panelled wall and a tall window, with white-clothed side tables and a pulpit. A priest keeps the altar, an Executor stands inside the door. Gap-fills: the proportions, the blocks, the statue (a block stand-in) and the bell. Repeats differ, picked from where each stands: the white Fuyuki church, a weathered mossy grey-stone church, or a warm sandstone one (the latter two are gap-fills). Behind the chancel lies the courtyard from the Fuyuki Church still: a cloister of round arches on stone piers under a windowed upper storey, round a paved garth with a fountain, potted plants and vines; doors lead out from both aisles. Where it stands and its size are gap-fills; the upper rooms stay closed (the residence is Grail War material and left out).

### Vampires

| Rank | Name | In the mod |
|------|------|-----------|
| I | The Dead (Corpse) | mindless corpse bound to a sire; burns in the sun |
| II | Ghoul | faster, stronger, mends itself on what it kills |
| III | Undead | where a turned player starts |
| IV, V | Nightkin, Nightmare | reached by blood drunk (60, 180); only weakened by the sun |
| VI | Dead Apostle | the mob; for a player, 360 blood drunk and no living sire |

- A **Dead Apostle** restores 1 to 4 health a second by the moon's phase (the **Curse of Restoration**), paid in blood it refills by biting. Villagers it kills rise as its Dead, and a player who meets its eyes is held (Mystic Eye Killers shut them out). When it dies, everything it sired dies with it and it leaves a **Vial of Black Blood**.
- **Becoming one:** killed by a Dead Apostle, a magus with 20 or more circuits rises as an Undead bound to it; anyone else's corpse rises as the Dead. Or a magus turns themself at the Ritual Circle with four vials of black blood on the pedestals (the Origin ritual's rite, Azoth Dagger in hand), and has no sire.
- **Being one:** blood drains slowly and the body breaks down at zero; sneak-use the living with an empty hand to drink (animals 6, villagers and players 15). Strength and speed rise with rank. Sunlight burns (a helmet shades you). Your blood and rank show as a red gauge on the HUD. At Rank VI you are given the Mystic Eyes of Enchantment, and villagers you drink dry rise as your Dead.
- **Lairs** generate in dark forests, taigas and swamps (canon: "a strong castle", the coffin "deep within", "enshrouded by darkness"). A dark deepslate keep with corner turrets, a parapet out on corbels, tinted slits and a portcullised gate. In the great hall the Dead stand among blackstone pillars and soul lanterns, with a soul-fire hearth and a carpet up to the lord's throne. A stair leads down to the vaulted crypt, where the coffin lies among candles and skulls with the Dead Apostle lord (160 health) and its Ghouls. The lord and its brood keep within a few blocks of their posts, out of the sun. Canon shows no lair, so its whole look is a gap-fill. Repeats differ, picked from where each stands: a deepslate keep, a blackstone keep, or a mossy grey-stone keep that looks ordinary, as canon's Dead Apostles want (all gap-fills). Beside each keep stands the hamlet it farms (canon: lairs are "close to or in a human city, town or village", which "is nothing more than a farm"): three timber cottages, each with a villager at home. The cottages are a gap-fill.

The five mobs have their own GeckoLib rigs (about 100 cubes each on one shared skeleton, with idle and walk cycles), built in Blockbench from `tools/blockbench/phase10_mobs.js` after the wiki's art: the Dead as the Remake's gaunt grey corpses, the Ghoul as the suited man with the cracked face from the Tsukihime manga, the Dead Apostle as a fair-haired gentleman in a pale suit, the Executor in the hooded coat and silver cross of Fate/Zero with Black Keys fanned in his hand, and the priest after Risei Kotomine. `tools/blockbench/phase10_fix_thin_uv.py` fits the UVs of thin faces after an export.

The item and effect icons are painted by `tools/blockbench/phase10_icons.py` (the Purified icon is the Baptism Rite's sign from the wiki).

The vestments show on the body as a black cassock, and the Excarnation Rite brings down a flock of crows (the mod's own `crow` particle) that circle the target and stoop onto it.

### Mist, the Burial Agency and the Serpent of Akasha

- **Mist and body doubles** (wiki: a Dead Apostle moves "their consciousness into body doubles ... created from their Dead familiars"; cut off, the double "returns to dust, which gives them the impression of turning into mist"). A player Dead Apostle sneak-uses one of their own Dead, for 10 blood, to look out through it and walk it; sneak to cut the flow. The double crumbles, and the body, unseen and untouchable meanwhile, reforms where it stood. A mob Dead Apostle below 30% health escapes as mist into one of its Dead (once a minute).
- **The Burial Agency** ("operates and scouts entirely on ability"): destroy a Dead Apostle lord and **Narbareck**, its head, comes to offer you the reserve (8th) seat; use her to accept. Members climb the seats canon leaves unnamed (4th at 5 Dead Apostles destroyed, 3rd at 12, 2nd at 25; a lord counts 3). Vampires and magi under Taboo are never seated. Merem Solomon (5th) and Mr. Dawn (6th) are on the roster but not yet in the game.
- **Ciel** (7th seat) hunts player Dead Apostles by night, now and then: three Black Keys at a time, and the Scripture up close. As a reserve, sneak-use a church's priest to send word, and she comes to duel you for her seat. She cannot die (as in the original Tsukihime); brought down, she yields the **7th seat and the Seventh Holy Scripture**.
- **Seventh Holy Scripture** ("an enormous pile bunker", made "to renounce the heretical doctrine of Reincarnation"): hold use to brace it for a second, release to drive the stake (4.5 blocks). It needs a reinforced body (Strength) to swing at all, and drags its bearer down otherwise. A vampire it hits loses its Restoration and half its health on top of the blow; what it kills has its soul dispersed.
- **Michael Roa Valdamjong**, the "Extra" Ancestor, wakes by chance in a villager near a player at night. He breeds the Dead like a queen bee (what his Dead kill rises as his, and feeds him) and throws Black Keys as the priest he was. Killed, he wakes again in a new host a day later. Only the Seventh Holy Scripture ends him, and then he never returns. He counts as a lord for the Agency.

Gap-fills, all mine: the blood cost and mist body of a double, the escape threshold, Narbareck coming in person, the seat ladder, the duel for Ciel's seat (the user's design), the Scripture's numbers, Roa waking in villagers, and the looks of Narbareck (manga only) and Roa beyond "originally had blonde hair". Ciel, Narbareck and Roa have GeckoLib rigs from the same `phase10_mobs.js`. The other Dead Apostle Ancestors are planned for later.

### Nrvnqsr Chaos, tenth of the Twenty-seven

Once the alchemist Fabro Rowan, now "a living mass of chaotic matter" holding 666 beasts in the Reality Marble inside his body, the Lair of the Beast King. He is "one and 666", and a boss bar counts his lives.

- **Lives:** a blow to his body costs one life, because the chaos just reforms. A bane (fire, a holy rite, a Black Key) costs four, and the Seventh Holy Scripture costs sixty. Falls and suffocation cost nothing.
- **His beasts** each carry lives: hounds and wolves (1 and 2), leopards (5), blue crows (1, flying), and the Phantasmal Species, a unicorn (30) and a winged lizard (40, flying). The Phantasmal Species shrug off half of any blow that isn't holy. When he gets serious, three crab-spiders (60 each) come out of his chest.
- **Returning chaos:** a slain beast becomes a puddle of chaos that crawls back to give him its lives. Blades only splash it; a bane destroys it, and the lives in it with it. Idle beasts rejoin him.
- **Moves:**
  - Up close, a crocodile's jaws burst from his coat.
  - At range, the **Soil of Genesis** (taught him by Roa) pins its prey and swallows it a little more each second, with a hundred of his lives away from him until it ends.
  - He **devours** what he kills: animals give 1 life, villagers 6, players 10 plus a share of a magus's circuits.
  - Pressed down to 250 lives, he condenses into the **999th Beast**. The lives it uses are spent, and when it falls he reforms with what's left.
- **Daylight:** he is weakened by day but not burned. His Mystic Eyes of Enchantment are weak.
- **Spawning: not decided yet.** For now he only appears through `/summon fatemagecraft:nrvnqsr_chaos`.

Gap-fills, all mine: the life costs, which banes end chaos, beast stats, every threshold and cooldown, and the looks of the beasts beyond "black, the crows blue". Models come from `phase10_mobs.js` (Nrvnqsr) and `tools/blockbench/chaos_beasts.js` (the beasts, on the quadruped rig; the crow and the winged lizard get wings from `add_wing`).

Left out: beast familiars, Idea Blood.

Game tests are in `VampireGameTests`; `./gradlew runGameTestServer -Pfate_tests=fatemagecraft:<selector>` runs only the tests matching a selector.

## Phase 11: the Clock Tower (done)

After the TYPE-MOON wiki's "Clock Tower", "Mage's Association", "Clock Tower magus rankings" and "Spiritual Tomb of Albion" pages. Code in `.association`; every number is a gap-fill, and so is anything the wiki does not describe (marked below).

### Joining and rising

- **Admission.** The Clock Tower does not count self-taught magi as magi, so everyone starts as an **Outsider**. A clerk at an **External Branch Chapter** runs the **Color Card Invitation**: a lineage's successor (a Magic Crest) or an outstanding talent (circuit quality 2.0+) skips the entrance exam, which asks for 3 known crafts. The ceremony reads the colour of your soul (your Elements and Origin) and registers you as a **Frame**.
- **Branch Chapters** stand near plains, forests and taigas. Canon gives each branch "limited Mystic Codes connected to major Ley Lines", the Singapore branch's being the observation sphere Luxcarta. Each is a grey stone Association office: a columned porch under a pediment, two storeys of tall windows and a hipped slate roof. Inside are the reception hall with records, benches and the clerk at his desk under a bell, and upstairs the manager's office and the patent registry. Behind it stands a tower carrying a dark observation sphere after Luxcarta, with chains running down to it and a watcher's room inside. The building and the sphere (a block stand-in) are gap-fills. Repeats differ, picked from where each stands: grey stone, London red brick, or sandstone (gap-fills).
- **Ranks** (use the clerk to be reviewed; each review raises you at most one rank):

| Rank | Needs |
|------|-------|
| Count | 4 crafts |
| Cause | 6 crafts and a Magecraft of your own: a formula engraved in your crest, or a patent |
| Pride | 8 crafts, crest tier 3, then the ceremony of death and rebirth (struck to 1 health, 5 s of darkness, reborn whole) |
| Brand | 10 crafts, crest tier 6, circuit quality 2.0; brings a lesser Color Rank |
| Grand | 12 crafts, crest tier 10, circuit quality 2.5 and Fes; brings a primary Color Rank |

- **Fes**, the honorary rank, comes for a Reality Marble or Mystic Eyes of Gold rank or above. **Color Ranks**: red, blue and yellow above orange, purple, green and black; you get the one nearest the colour of your first Element.
- **Departments.** Everyone starts in General Fundamentals (Mystile); from Count, sneak-use a clerk for the prospectus (or `/magus enroll <department>`). Each of the twelve keeps its canon second name, Lord and Faction. Teaching (gap-fill): Mineralogy, Zoology, Creation, Curses, Spiritual Evocation and Botany make their field's crafts 20% cheaper to chant; General Fundamentals studies 25% faster; Lore reads ancient tomes at full speed; Astromancy chants 20% cheaper at night; Individual Fundamentals favours your Origin's crafts; Modern Magecraft Theory engraves for a level less; Archaeology finds Albion's bubbles twice as often.
- **Patents.** File a crest formula at a clerk for 5 emeralds (one holder per formula on the server; `/magus patent <craft>`). Royalties: an emerald a day per patent (a week banked at most) plus one each time another magus chants it where the Association can see, paid when you visit a clerk. **The observation spheres** watch for that: a patented formula chanted by anyone but its holder within 256 blocks of a branch chapter (or the Clock Tower) is observed. The holder is owed a royalty and told who chanted it and near which branch, and a pale glow and glyphs mark the chanter. A chant far from any branch goes unseen and owes nothing. Canon gives the branches their spheres "to help enforce magecraft copyright"; that every branch watches like Luxcarta, the radius, and paying only for observed chants are gap-fills.

### Sealing Designation

- Two gifts that cannot be studied (a Reality Marble, Gold-rank Mystic Eyes or better, a crest at tier 10) bring a **Sealing Designation**, announced by the Carillon Observatory's bell. In your own Workshop you are a **Hermit** and left alone; anywhere else you are a **Philosopher**, and now and then a squad of two **Enforcers** comes for you. A contribution of 48 emeralds at a clerk lifts the seal (24 at the Observatory itself; `/magus revoke`).
- **Heretic magi** roam the overworld at night. Slain, they leave their crests, which clerks buy back as bounties (6 emeralds a tier), as freelance Enforcers do.

### The Clock Tower and the Spiritual Tomb of Albion

- **The campus** is rare: a college town about 125 blocks across, its walled quad in the middle of a ring road. Canon describes the town as "a normal old university", "a juxtaposition of contemporary and medieval architecture", with dormitories, "over a hundred research buildings" and "the business districts". All on one ground level: Three plans, picked from the site (gap-fills): as laid out, with the library and the dining hall trading sides, or with that and the north row's laboratories and colleges trading places too.
  - **Mystile**, which looks like Big Ben (canon), after the wiki's Case Files still. A slim honey-stone shaft with vertical panelling and corner piers rises to a clock stage standing proud under wide cornices, with four clock faces. Above are an arcaded belfry with its bell, gilt-tipped pinnacles, and a steep dark spire with gilded dormers to a gilt finial. Inside, a stair spirals up the walls from the registry desk to the clock room, and a ladder goes on to the bell.
  - **The quad**: a turreted gatehouse, a fountain plaza, trees, hedges, lamps and ivy. The lecture hall (dais, blackboard, benches) and the records hall of the Department of Policies (four ranks of stacks) are buttressed Gothic ranges with paired lancets under hood moulds. At the back are a two-storey dormitory with dormers, an oriel and a common room, and the sealed shaft toward Albion.
  - **The town**: a high street of shops north of the gate (shopfronts under striped awnings, bay windows, flats above), two red-brick Victorian laboratories, a contemporary glass-and-concrete office building, and a Gothic library with galleries, reading tables and a librarian. There are also a dining hall with three long tables, a high table, the twelve Departments' banners and a common room, and two college houses with dormers and gardens.

  Two clerks work in the quad and a librarian in the library. The Bounded Field turns ordinary people dizzy and slow. The plan and every building but Mystile are gap-fills, and so are the Departments' banner colours.
- **Bubbles of Albion**: deep underground (below y 0), now and then a pocket of the Tomb surfaces beside a magus: a cavern walled in the dragon's bone, with crystals and a cache (gems, echo shards, dragon's breath, rarely a nether star). It rumbles 30 s before it sinks back and fills in.
- **The Tomb itself** (dimension `fatemagecraft:albion`): campus clerks let magi of Count and above down. Od Vena is a cave world thick with Mana (80%), fossils and gems. At its centre are three places, all inside the dragon's corpse:
  - **Magisfair**, the mining city. A great cavern spanned by ribs of the dragon's bone holds a ring of two-storey miners' houses with balconies, lamp posts, rails out to timbered mine mouths with ore heaps, and the Management Branch's office with its clerk. At its middle stands the Composite Workshop **Criegula**: many magi's workshops under one roof round the Magecraft Table, with chimneys going up into the dark.
  - The **Ancient Heart**: the dragon's red heart on a stepped hearth ringed with magma, its arteries running into walls nothing can break, under a band of runes, with braziers.
  - The **Carillon Observatory** inside the dragon's skull: fangs along the jaw, the two eyes alight with slit pupils, points of light in the bone vault, and a council ring of seats round a table under the great bell.

  A ladder shaft joins them. Between the places it runs through **Od Vena**, its walls threaded with the glowing green Magic Circuits fused into the earth (canon). Halfway between Magisfair and the Heart, a landing off the shaft leads into the **Od Vena labyrinth**: corridors three wide through the leyline rock, lit by its veins, with dragon bones in the walls and amethyst in some dead ends, sealed all round against the cave world's water (a gap-fill). Albion's bubbles near the surface show the same bone ribs. The layout, the city's buildings, the heart's form and the council ring are gap-fills. Coming back up costs 16 emeralds, or nothing for a Pride or higher (the permit); `/magus albion descend|ascend`. Canon does not describe Albion's Magical Beasts, so there are none yet.

The clerk, the Enforcer and the heretic magus have GeckoLib rigs on the Phase 10 skeleton, built by `tools/blockbench/phase11_mobs.js` (gap-fill designs: canon shows none of them; the Enforcer dresses after Bazett). Promotions, the rebirth, a designation and the descent use the mod's own glyph and shockwave effects.

Game tests are in `AssociationGameTests`. The test server loads no datapack dimensions, so Albion's places are tested by building them in the test world; the screenshot tour visits the real dimension.

## Phase 12: the Matou (done)

After the TYPE-MOON wiki's "Matou", "Zouken Matou", "Sakura Matou", "Kariya Matou", "Shinji Matou" and "Byakuya Matou" pages. Code in `.matou`. The Matou's Grail pieces (the Book of False Attendant, Crest Worms binding a Servant) came with the Holy Grail War; the five Matou characters wait for later (see ROADMAP.md).

### Absorption

- The Matou attribute is Absorption, "to bind something to one's self". **Shadow Tendril** (Sakura's spell): a shadow spear that stabs what you look at (14 blocks), holds it fast (heavy Slowness and Weakness, 4 s) and drains its prana into you: a magus loses mana, then Od; any other creature gives up life force as prana (gap-fill). Range, damage, hold and drain are gap-fills, and so is the craft's Water element.
- **Crest Worms** in the body (kept through death) bar Curses: a carrier cannot chant Gandr, as Zouken cannot.
- Implantation turns the element to **Water**, as it did Sakura's (gap-fill: canon has only her case, so every carrier becomes Water alone).

### Worms

- The Matou's worms "can evolve into several other types". **Crest Worms** come from the Crest Worms craft: pick up one of your own empty-handed to keep it (gap-fill); use one to let it loose for 30 s. Breed them in a **Worm Jar** (16 worms) or a **Worm Pit** (64, three times faster). Put two or more in, then feed them. **Meat** breeds a Crest Worm, **glistering melon** a **healing worm**, a **fermented spider eye** a **Lust Worm**, **bone** a **Spine Worm**, **string** a **cocoon**. A pit of 32 or more worms cocoons a Giant Worm instead. Use the jar empty-handed to take the brood, or a worm. Feeds, rates and capacities are gap-fills.
- **Cocoons** hatch for whoever set them down: a Crest Worm cocoon into a **Blade Wing Worm** (Kariya's flying worms, wings like blades), a pit cocoon into a car-sized **Giant Worm** that crushes and throws. Both are familiars that feed on your prana. Hatching takes 1 and 2 minutes (gap-fills).
- A **healing worm** closes the wounds of whoever it is put on (8 health and Regeneration; gap-fill).
- A **Lust Worm** does only its non-sexual canon behaviour: put on a creature, it feeds on it and cripples it (Slowness, Weakness, Hunger on players). On a grown animal that can breed it also starts love mode, like breeding food. On villagers it only feeds and cripples.
- **Illusions do not work** on the worms: Mystic Eyes of Illusion cannot reach them.
- The Blade Wing and Giant Worms borrow the Crest Worm's rig until their own models are made.

### Crest Worm implantation

- The Crest Worms are the Matou Magic Crest, carved into the body. Two ways in: crouch on a **Worm Pit** that holds 16 or more worms for 5 s (the Matou way; it puts in 16), or crouch on a **Ritual Circle** and use a stack of Crest Worms you bred (the self-made way; the whole stack goes in). A quarter of the worms merge into the nerves. A body holds 64 at most. Doses, times and shares are gap-fills.
- **What they give:** forced magic: one circuit per two worms, and a non-magus is awakened. Shadow Tendril and the Crest Worms craft are carved into the body. The element turns to Water, and Gandr is barred.
- **What they cost:** a weaker body that slowly decays: one heart-half of max health per 8 worms and one more per day carried, at most 14. The worms eat 0.05 prana per worm each second; starved, they eat your flesh (1 damage every 5 s). The first 5 minutes are painful acclimatization (damage, Nausea, Slowness every 3 s). All numbers are gap-fills.
- **They take the Magic Crest's place:** a crest bearer cannot be implanted, and a carrier cannot graft a crest (gap-fill).
- **The Baptism Rite** burns out every worm but the ones in the nerves, for every carrier within its reach, the singer too. The circuits those worms forced go with them. Canon cut Kariya's worms off with Command Spells, which wait for the Grail War; using the Rite is the gap-fill.

### The Matou house

- **The Matou residence** (rare, in forests, dark forests, plains and taigas), after the wiki's "Matou residence" stills: a dark slate-blue two-storey Western mansion under a hipped slate roof with dormers and tall chimneys. A round tower with a conical roof stands at its front corner, a glass conservatory against its side, and ivy grows up its front. Inside are a hall with a stair up, a drawing room by a soul-fire hearth, bedrooms and Zouken's study upstairs, soul lanterns and cobwebs. The rooms and furniture are gap-fills. Some houses are overgrown, the ivy across the whole front and the stone cracked (a gap-fill). Round it lies the garden from the anime still: golden-leaved poplars, yellowed hedges along the front, a lawn strewn with fallen leaves and a flagstone terrace before the steps (where the trees stand is a gap-fill). A few of the pit's worms live on its floor, three Crest Worms and a Blade Wing Worm, with no master: they crawl about their spots and bite back only at whoever strikes them, so the pit can still be used (a gap-fill; canon's worms are Zouken's, and he is left out).
- **The library** on the ground floor: shelves round the walls, a lectern and a chest of the family's books. It always holds the Shadow Tendril and Crest Worms grimoires and the **Matou Alchemy Notes**, plus Crest Worms, healing worms and paper.
- **The worm pit** beneath, as in the concept art: a tall square chamber, its walls a grid of small niches (some holding worm jars or soul lamps), a skylight above, and a straight stone stair running from the drawing room's floor down the wall. Its floor is Worm Pits of 20 worms each, enough to be implanted the Matou way, with Giant Worm cocoons by the walls.
- **Matou Alchemy Notes** (Shinji's alchemy, which needs no magical energy): hold them with a material in the other hand and use them to work one item of it the way a furnace would (raw iron to iron, sand to glass). No prana and no circuits needed, so anyone can use them. What the alchemy does is a gap-fill.

### Worm puppets

- **Spine Worms** (bred on **bone**): Zouken moved a corpse with a worm in place of its spinal cord. Use one where a creature died in the last 30 s (within 4 blocks of where you look): its body rises as your puppet for 5 minutes, then falls apart. A corpse that falls again drops nothing.
- **Living puppets**: put a Crest Worm on a living creature and it burrows in and binds it as your puppet for good.
- Only a magus carrying Crest Worms can make puppets. Puppets defend their master like thralls, follow them, and never turn on them or on each other. Players and bosses cannot be made puppets, and a puppet has one master. Binding Servants waits for the Grail War. Windows, lengths and the item mechanics are gap-fills.

### The body of worms

- Zouken replaced his body with worms. Here (gap-fill), a carrier already full of Crest Worms (64) who goes into the pit again, or works the self-made ritual again, **becomes worms** and is handed the **Main-Body Worm** that holds their soul.
- **Hide it**: set it down anywhere. Until then a fatal blow kills as usual. Crouch and use it empty-handed to take it up again; only its owner can.
- **Struck down**, the body scatters into **Blood Worms** instead of dying: unseen, powerless (heavy Weakness) and hard to hurt. Come within 2.5 blocks of a living creature (not a boss, not your own puppet) and you **devour** it and take shape again at full health.
- **Destroy the Main-Body Worm** (any way, by anyone) and its owner dies, and is a worm body no more. A worm missing from where it was hidden is noticed as soon as its chunk is loaded.
- **The soul decays** a stage each day; from the third day on it brings fits of Nausea and Weakness. **Sunlight burns** the worms (2 damage every 2 s, as the vampires' sunlight test). The Church does not count a worm body a vampire: Executors and the Burial Agency leave them be.
- Reach, decay pace and damage are gap-fills.

### Models and effects

- **Blade Wing Worm** and **Giant Worm**: GeckoLib rigs built in Blockbench (`tools/blockbench/blade_wing_worm_rig.bbmodel`, `giant_worm_rig.bbmodel`). The Blade Wing Worm follows the wiki's Blade Wing Insect art (an armoured, black-and-white banded flier with blade wings and a bladed tail); it hovers and flies. The Giant Worm follows the wiki's "giant, chitinous, spider-like and the size of a car", with a toothed round mouth; it idles and walks.
- **Shadow Tendril** has its own effect: a dark ribbon that shoots out from the caster, writhing and tapering to a spear point, then draws back (look is a gap-fill).
- Icons and block textures are drawn by `tools/blockbench/phase12_icons.py` and passed through Blockbench. Crest Worms follow the Heaven's Feel look (pale segmented grubs, round toothed mouths); the other worms, the cocoons, the jar and the alchemy notes are gap-fills.
- The screenshot tour visits the house, the worm pit, the worms, the Shadow Tendril and the icons (`50_` to `53_`).

Game tests are in `MatouGameTests`.

## Mystic Codes, materials and blocks (done)

After the TYPE-MOON wiki's "Mystic Code" list and the pages behind it. Code in `.material` (and later `.mysticcode`); game tests in `MysticCodeGameTests`. Every recipe and number is a gap-fill.

### Materials and ritual ingredients

- **Cinnabar and mercury.** Volumen Hydrargyrum is "created from mercury filled with Magecraft" (Kayneth's page). Canon names no source for a magus's mercury, so Cinnabar Ore (stone and deepslate, Y 8 to 40) drops cinnabar, which smelts to a **Flask of Mercury** [gap-fill]. Volumen's recipe now takes four flasks where it took glass.
- **A magus's blood.** "A magus's body is a first-rate catalyst": fluids hold magical energy after leaving the body, drinking a magus's blood replenishes mana, and Rin drips her blood onto her jewels ("Magical Energy", "Rin Tohsaka"). Sneak-use a glass bottle with circuits open to draw a **Vial of Blood**: 4 health, and up to 20 Od goes into it. Used with a gem (or any Mystic Code that holds Od) in the other hand, the blood is dripped on it and its prana goes into the stone. Otherwise it is drunk, and its prana comes back as Mana. [gap-fill numbers]
- **Bone Chalk** (two bone meal and a vial of blood, makes 4): Kairi Sisigou draws his circles "in chalk made from bone dust and magi's blood". Used for drawn circles in the blocks step.
- **Dragon Bone.** The Spiritual Tomb is the Dragon of Albion's corpse fused with the earth, so the bubbles of Albion and the Carillon Observatory are now walled in **Dragon Bone** blocks instead of vanilla bone, and the bubbles' caches hold dragon bone. Its look is a gap-fill.
- **Ether Clump Fragment** (rare, in the bubbles' caches): Albion's miners found the six parts of an Age-of-Gods Ether Clump, from which the El-Melloi made their Magical Energy Reactors. It is used by the Lords' Mystic Codes later.
- **Animal Eyeball:** Sisigou's grenades use "animal eyeballs"; an animal slain by a magus leaves one a quarter of the time [gap-fill].

Left out: dragon fossils (canon never names them as a material) and monkey hands (no monkeys). Icons come from `tools/blockbench/materials_icons.py`.

### Blocks

- **Bone-Chalk Circle.** Use Bone Chalk on the ground to draw Sisigou's circle: chalk of bone dust and the drawer's blood around a crystal ball. It is a Ritual Circle in every way (modes, prana, the rites of Phases 8 to 12), but drawn in its maker's own blood it is worked into the land in 3 seconds instead of 10. Erased, it leaves nothing. [gap-fill: the speed-up and the look; canon shows no picture of it]
- **Jewel Pendulum** (Tohsaka; gold, string, a ruby and dark oak, makes a pair). The wiki's Tohsaka jewel tools include an heirloom jewel bob "with ink running down the string", used "like a fax". Sneak-use one pendulum and then another with an empty hand to tie them together. Use a written book on one, and ink runs down its string as the letter is written out at the other, where anyone can take it (one letter waits at a time; the sender keeps theirs). Both pendulums must be loaded. [gap-fill: the linking and the book as the message]
- **Dragon Bone Bricks**, stairs and slab, cut from Albion's dragon bone (crafting or the stonecutter). [gap-fill]

Left out: mercury magic circles (no canon), Holy Shroud banners (canon shrouds are relic cloths, never banners), and Tohsaka or Einzbern furniture beyond the pendulum (canon lists none).

### Tohsaka Mystic Codes

- **Tokiomi's Jewel Staff** (wiki: a staff topped with a jewel holding magical energy stored "for many years"; it "allowed him to cast powerful spells quickly" and "was not used up after a single use", unlike Rin's jewels). Filled like a gem (infusion or blood), up to 1500 prana. Held in either hand, it pays a craft's whole cost from its jewel when it holds enough, sparing the circuits and their heat, and every chant needs half the verses. It never breaks.
- **Kirei's Azoth Sword** (wiki: Tokiomi made it for Kirei from Tohsaka heirloom jewels "in much the same manner" as his staff, "AZOTH" carved in the jewel; anyone fills it and sets it off with "läßt"; it is a wand for drawing magic circles; slaying something like a Servant can make it crumble). Crafted from the Azoth Dagger and Tohsaka jewels; it keeps the Dagger's powers and the Origin ritual. It holds 1000 prana. A sneaking stab with 50 or more in it releases all of it into the wound for `prana × 0.12` more, and a Servant or anything of 100+ health slain that way crumbles the sword. Sneak-use on the ground with open circuits draws a Ritual Circle for 20 prana.
- **The Jeweled Sword Zelretch** is now made on Kirei's Azoth Sword: Rin filled the Azoth Sword with ten jewels as the base of the Jeweled Sword. Eight gems fit around it in the grid, so the nether star is gone from the recipe.
- **Rin's Pendant** (wiki: a 100-year-old heirloom, the household's greatest jewel, holding about ten years of magical energy, enough to revive someone near death; drained, an ordinary expensive jewel). It holds 3000 prana, which takes days of infusion. Full, use it on a player or villager at 4 health or less: they are made whole and their effects cleared, and it becomes the **Spent Pendant**. Whole or spent, it is Archer's catalyst in the Holy Grail War.

Gap-fills: every capacity and number, the halved Aria, the release on a sneaking stab, which kills crumble the sword, the pendant's threshold, all recipes, and the jewels' red (the wiki text gives no colour; the anime's).

### The Thompson Contender and the Origin Bullets

After the wiki's "Thompson Contender" (Origin Bullet redirects there) and "Kiritsugu Emiya" pages.

- **Thompson Contender:** a break-open single-shot pistol in .30-06 with walnut grip and forearm. Use it empty to break it open and chamber one round: the one in your other hand first, then a **.30-06 Round** (copper, gunpowder and an iron nugget, makes 4), then an Origin Bullet. Use it loaded to fire 64 blocks: a round hits for 12, and the chamber is empty again.
- **Origin Bullets:** Kiritsugu's first and second ribs on both sides were ground to dust, condensed with a craft that preserves his soul, and sealed as the cores of 66 bullets. In the mod a magus whose Origin is **Severing and Binding** (the user's gap-fill: no one else can) sneak-uses a Vial of Blood standing in a Ritual Circle with open circuits. The ribs are gone for good (4 max health, permanently), and the 66 bullets are all there will ever be; the rite cannot be done twice.
- Fired from the Contender, an Origin Bullet strikes as the Origin's own craft: a magus defending with magecraft has their circuits "severed" and "bound" back useless (the more prana in them, the worse), and anything else takes a Severed wound that will not heal. The Origin's signature craft stays as it was.

Gap-fills: the trigger and health cost of the rite, every number, the loading order, both recipes. Kiritsugu's Double Accel pairs with it: see Time Alteration.

### Church and Association codes

- **Shroud of Magdalene** (wiki: Caren's shroud binds men so they cannot move, reaching out "as if it has its own will"; it does not work on women and harms no one). Use it on a target up to 12 blocks off to bind it for 10 seconds (no movement, no jumping). It slides off entities tagged `#fatemagecraft:female` (witches, Ciel, Narbareck); Minecraft players have no sex, so it always takes a player [gap-fill].
- **Shroud of Martin** (wiki: it seals a "certain event" or returns it to normal; round Shirou's arm it held Archer's arm back for years). Held in the off-hand, every harmful effect on you is sealed away: it neither ticks nor runs out, and it comes back exactly as it was when you put the shroud away [gap-fill: how the sealing plays].
- Priests offer both shrouds (30 emeralds each) only to members of the Burial Agency [gap-fill].
- **Fragarach** (wiki: Bazett's Answerer, a grey lead ball made by pouring blood on it and leaving it a month in the basement; it floats behind its user and, when the enemy's strongest attack begins, rewrites time so that it struck first, through the heart; it cannot stop what "remains alive after it has been killed", and it burns the user's hand). Use it with open circuits to raise it, primed, behind you. The next blow on you of 10 or more from a living attacker never lands, and the attacker takes a blow through the heart; the ball is spent and your hand burns for 2. Nrvnqsr's lives, Roa's reincarnation and totems answer it as they answer any killing blow. Enforcers carry one now and then (5%). Players can make them too (the user's gap-fill): an **Unworked Fragarach** (an iron ingot for the lead and a vial of blood) laid on a Ritual Pedestal in your own Workshop becomes Fragarach when you take it up 30 days later.
- **Magical Energy Reactors** (wiki: the old El-Melloi Supreme Mystic Code, three reactors giving "an inexhaustible supply of Magical Energy", made from the six parts of an Age-of-Gods Ether Clump found in Albion; Kayneth still powered his Hyatt workshop with them). Each takes two Ether Clump fragments. Placed in its owner's Workshop while the owner holds the **Grand** rank, a reactor pours 20 prana a second into each of the owner's Bounded Fields there, and 20 Mana into the owner while they stand inside. Its look is a gap-fill; the wiki describes none.
- **Gemini** (wiki: the Meluastea family's Supreme Mystic Code, "Denied Uniqueness": old machinery in a suitcase; the Lord feeds it his blood and it copies nearly any inanimate object by Alteration, never from nothing: a copy needs an equal amount of material). Only a Grand can work it. Sneak-use with an item in the other hand to analyse it; use to make a lasting copy, paid with the materials of one crafting of it, a vial of blood and 3 levels. Items no crafting recipe makes, and the unique ones (the Seventh Scripture, Rin's Pendant, Fragarach, Origin Bullets, Magic Crests), cannot be copied.

Gap-fills: every number, the Grand rank as a Lord's standing, the recipes (the reactor, Gemini, the unworked ball), the recipe as Gemini's measure of material, the shrouds' red (from the wiki's images).

### Case Files and Apocrypha codes

- **Add** (wiki: Gray's cube in a bird cage with a rude, honest pseudo-personality, made by Morgan; only the holder of the Blackmore Magic Crest can use it; its weapon forms are the scythe, best at absorbing magical energy, the great shield that lets absorbed energy out as flame, the jet-driven hammer, the fastest halberd, a bow of magical-energy arrows, a boomerang and a grappling hook; it consumes spiritual bodies and magical energy to strengthen Gray). Sneak-use cycles the cage and the forms, each with its own weight (the halberd reaches further). Use: the bow fires an arrow of prana (8 prana), the boomerang cuts through everything on a 16-block line, the hook pulls you to where it bites, the shield lets out a cone of flame (15), the hammer smashes everything within 3 blocks (10). A spiritual body slain by the scythe is consumed: Strength and Speed for 30 s and 20 Od. Add bonds with the first magus to wield it, standing in for the Blackmore crest, and is found very rarely in Albion's bubbles [both gap-fills]. Left out: the Rhongomyniad stages, the Round Table's restraints, the imitation Excalibur and Kay's spirit.
- **Primeval Battery** (wiki: the Galliasta family's Mystic Code, descended from the Baghdad Battery; Atrum laces its electricity with his magical energy and it strikes as lightning like a hand or a dragon). Fill it (300); use spends 30 for a 24-block bolt of 10.
- **Waver's cigars** (wiki, quoting the Case Files material book: kinds for defence, for setting up Bounded Fields, for calming the mind and for activating Magic Circuits). Defence: Resistance I for a minute. Bounded Field: for two minutes a circle you work takes half the time. Calm: your circuits cool at once. Circuits: they open without an Aria. Made from paper, dried kelp and an ingredient per blend [gap-fill: tobacco does not exist].
- **Melvin's Tuning Set** (wiki: in the novel a tuning fork and medicine painted on Yvette's neck raise her Magic Crest output by 20% for a while; the violin playing itself is the anime's). Used on another magus who carries a crest, their chanted crafts gain 20% Mystery for 3 minutes.
- **Bronze-Link Manipulators** (wiki: Fiore's four spider-like arms of a mana-conducting alloy, possessed by four dog spirits, moving on their own or at her called command: Jupiter deflects projectiles, Mars fires mana bullets like a machine gun, Saturn crushes). Held in either hand, Jupiter turns projectiles away for 2 prana a point from its store (400). Sneak-use switches between Mars (five bullets of 2 at the aimed target) and Saturn (14 to everything within 4 blocks); use gives the command (12). Made by sneak-using Unbound Manipulators in a Ritual Circle with four of your tamed wolves near: their spirits go into the arms [gap-fill: the rite].
- **Kairi Sisigou's arms** (wiki: a sawed-off side-by-side whose parts are ritually treated so he need not aim, firing human fingers that join Gandr's curse to force, homing on body heat to the heart, two shots then reload; grenades of a magus's heart packed with its teeth and nails, a dark-red shrivelled mass whose shrapnel kills as if by poison, and grenades of animal eyeballs). Heretic magi now leave a **Magus's Finger** or three, a **Magus's Heart** and **Teeth and Nails** [gap-fill]. A finger and gunpowder make a **Finger Shell**. The **shotgun** loads two; each shot finds the nearest living thing ahead within 24 blocks without aiming, for 8, then a burst of curse (4 more, Weakness and Wither). **Heart Grenades** (heart, teeth and nails, gunpowder) burst for 10 and poison within 3 blocks; **Eyeball Grenades** (two animal eyeballs and gunpowder) for 5, and blind. Neither breaks blocks.
- **Istari Dog Robot** (wiki: Heine Istari's metallic dog, made by Istari alchemy, that sniffs out scents, wavelengths and traces of magic; the wiki says no more). Set it down from its item, tame to you; it follows and sits as a wolf does. Sneak-use it with an empty hand to set it sniffing: it finds the nearest trace of magic within 64 blocks (another magus's Bounded Field anchor, a magus with open circuits, a heretic magus), runs toward it, marks it, and tells you how far and which way. It has its own GeckoLib rig with idle and walk cycles.

Skipped, with reasons: Mystic Locks (the wiki has only the name), Salamander Skin Gloves (no canon look or effect), Erosion (Morgan and Gray's plot, an FGO design). Gap-fills: every number and recipe, the forms of the cigars' effects, Mystery as a crest's output, what the dog smells.

### Models, icons and effects

- **3D held models** (OBJ meshes, flat icons in inventories): Tokiomi's staff, the Thompson Contender, Sisigou's shotgun and Add's cage, built by `tools/blockbench/mystic_code_meshes.py` through `copilot_bridge.py` (the Phase 9 mesh pipeline driven over the blockbench-copilot bridge). Kirei's Azoth Sword shows the Azoth Dagger's 3D model, after the same canon art. Each was approved on a Blockbench review card; `audit_obj.py` finds no distorted, off-scale or collapsed faces.
- **The Istari dog** is a 105-cube GeckoLib rig on a three-segment quadruped skeleton (`tools/blockbench/istari_dog_rig.bbmodel`), steel panels, rivets and joint discs, glowing eyes and nose sensor, a green stone at the collar; idle and walk cycles.
- **Icons and block textures** come from `tools/blockbench/materials_icons.py` (its `direct` mode writes them when Blockbench's port-3000 plugin is not running); the bone-chalk circle from `ritual_circle.py`.
- Every effect uses the mod's own particles and rendered effects (motes, sparks, shards, glyphs, curse smoke, ink drops, beams and shockwaves).
- The screenshot tour's `mystic_codes` section shows the blocks and the dog, the codes in hand, the Primeval Battery's bolt and the icons.

Left for the asset audit: Add shows its cage in every form (the weapon forms have no models of their own), the Jewel Pendulum and Magical Energy Reactor are simple hand-written block models, and the Bronze-Link arms do not show on the body.

## Alchemy and puppetry (done)

After the TYPE-MOON wiki's "Alchemy", "Einzbern", "Homunculus", "Atlas" and "Touko Aozaki" pages. Code in `.alchemy` and `magecraft/craft` (`Transmutation`, `AtlasCrafts`); game tests in `AlchemyGameTests`. Every recipe and number is a gap-fill.

### Transmutation (Mineralogy)

- Hold the matter and chant: base metals become noble at a loss (3 copper to 1 iron, 4 iron to 1 gold), cinnabar gives up its mercury, a gold ingot becomes nuggets, stone and planks are reshaped into stairs. The batch grows with Mystery, and so does the cost.
- With an empty hand it changes a block's state: water boils away, lava cools to obsidian, ice melts, stone melts to lava.
- Sneak with an Od vessel (a gem, a Blood Vial) in the other hand: the held matter is broken down into prana for the vessel (diamond 40, emerald 30, gold 10 and so on).
- Learned from ancient grimoires; part of Mineralogy's department list.

### Einzbern homunculi

- **Homunculus Cultivation Tank** (iron, glass, a gold ingot). Its maker picks the design with an empty hand (maid or magical energy battery), then fills it with 4 gold ingots, a Blood Vial of their own blood (standing in for canon's seed: Orlocke made his from his own blood) and a bottle of **Spirits** (the Einzbern brew alcohol for their magecraft). It grows for a day, then the homunculus steps out.
- Grown in the maker's own Workshop it is of **Einzbern grade** and lives on; elsewhere it is mass-made **Yggdmillennia grade** and lasts three days (canon: two months).
- Every homunculus has one of canon's four defects: small stature, a short lifespan, lower intellect (it will not obey "stay") or no reproduction.
- A **maid** follows and fights with an axe (canon: Leysritt's halberd); a **battery** follows and pours 2 Od a second into its maker.

### Atlas thought magecraft

- **Thought Acceleration**: for 10 s × Mystery the magus foresees. Projectiles coming at them show their path, and the next melee blows (one per point of Mystery) are read in advance and sidestepped.
- **Memory Partition**: for 60 s × Mystery the mind divides into rooms, 2 at first and up to Sion's 7 with practice (canon's record is 8). A blow no longer breaks a chant, and each finished chant is also kept whole in a free room, released later with the chant key and no aria (prana is still paid).
- Their texts drop from heretic magi, 1 in 10 (a renegade Atlas alchemist is a gap-fill).

### Puppetry (Touko Aozaki)

- **Doll-maker's Bench** (a crafting table, an iron ingot, 2 string). It builds what you hold out to it, from parts in your inventory and some Od:
  - an empty hand: a **Combat Puppet** (4 planks, 2 string, an iron ingot, 10 Od). Canon: Touko mass-produces puppets "to serve as disposable fodder".
  - a Mystic Eye: an **Eye Automaton** (4 planks, 2 string, 2 iron ingots, the eye, 20 Od). Canon: "automata equipped with Mystic Eyes". It gazes at its master's foes with the eye's power, one second of gaze each second (contact eyes need a player to look back); receptive eyes and the Eyes of Death Perception do nothing in a doll. Broken, it leaves its eye behind, no longer attuned.
  - a ruby: the **Brass Bird** (2 rubies for its eyes, 4 copper ingots, 15 Od): "a mechanical bird puppet Familiar made of brass and with eyes of rubies". A scout: send it out with the familiar order key and see through it with the share-senses key.
  - a Blood Vial: a **Puppet Body** (8 clay, 2 gold ingots, a diamond, 50 Od).
- Puppets are items until used; set down, they are familiars (at most 6), and they turn back into items when picked up with an empty hand or dismissed.
- **Puppet Body**: "the next Touko simply awakens". Place it anywhere; it works only for its maker, and placing another forgets the last. When its maker dies (after their Magic Crest has had its chance) they wake in it at full health and keep what they carried; the body is used up. "The further away ... the greater a blank in her memory": they lose experience levels and Od in proportion to the distance, all of it at 2,000 blocks or across dimensions. Broken, a body drops nothing.
- **Projection Machine** (leather, an iron ingot, glass panes, a lantern): Touko's orange suitcase with a projector inside, shaping "an Ether Clump in the form of a monstrous cat that cannot be destroyed unless the suitcase is destroyed". Use it to project or withdraw the cat; sneak-use to switch its mode: **Run** (quick claws), **Devour** (heavy, holding bites) or **Spoil** (it envelops you and heals 1 health a second). Every blow on the cat wears the case instead; the case breaking, or leaving your inventory, ends the cat.

### Models and icons

- **GeckoLib rigs** built with the Blockbench copilot: the homunculus (94 cubes, after Leysritt's art: white habit and headdress, dark bodice, long skirt with black hem, red eyes), the combat puppet (81 cubes, after Touko's scythe puppet in the Case Files manga: pale ball-jointed mannequin, spiky hair, scythe), which the eye automaton shares with glowing eyes, the brass bird (56 cubes, after the Case Files art: openwork lattice wings, fan tail, reel housing, ruby eyes; perched idle and flapping flight) and the Ether Clump cat (67 cubes, after the anime still: shadow-red, glowing yellow eyes). Sources: `tools/blockbench/*_rig.bbmodel`.
- The **Projection Machine** has a 3D held model (`projection_machine_3d.bbmodel`) and a flat icon in inventories. Icons and the tank, bench and body textures come from `tools/blockbench/alchemy_icons.py`.
- The screenshot tour's `alchemy` section shows the blocks, the homunculus and the puppets, the case in hand, and the icons.

Left for the asset audit: the cultivation tank and the puppet body are simple hand-written block models (canon shows neither), the eye automaton's eyes read dark at a distance, and the maid's axe is not drawn on the rig. Left out, as approved: the Grail-tied pieces, Atlas's Seven Superweapons and Etherlite, the Six Sources bloodline traits, the Sealed Box and the Aoko Puppet.

## Time Alteration (done)

After the TYPE-MOON wiki's "Time Manipulation", "Kiritsugu Emiya", "Norikata Emiya" and "Doctor Heartless" pages. Code in `.emiya` (`TimeAlter`, `Avalon`, `NorikataRemainsItem`, `Heartless`); game tests in `EmiyaGameTests` (`time_alter_*`).

Canon: the Emiya family's Time Manipulation is a Bounded Field "that can be regarded as a type of Reality Marble". It can only stagnate or accelerate time, never reverse it. Norikata used it at great size, by ritual. Kiritsugu shrank it to his own body (Innate Time Control), so it needs no ritual. When the field drops, "the world's own adjustment" forcibly corrects the incorrect time inside the flesh.

### Innate Time Control

Four chanted crafts, "Time alter" and the degree. Studying any of them in a grimoire teaches all four.
- **Double Accel** (20 prana): for 3 s × Mystery you move and swing twice as fast, trailing gold afterimages.
- **Triple Accel** (35) and **Square Accel** (50): three and four times as fast. Canon: without Avalon "Double Accel is his limit". In the mod you can force them, but the correction usually kills you [gap-fill].
- **Triple Stagnate** (15): for 10 s × Mystery the body runs at a third of its speed. You are slowed and your breath lasts three times as long. Your eyes take in three times the light (Night Vision). Nothing more than 4 blocks away can find you (Volumen could not pick out his heartbeat).
- **Release alter**: chanting a Time Alter craft again while the field is up ends it, at no cost.
- **The World's correction**: when the field ends, a `world_correction` hit that armour does not stop: 1.5 / 4 / 8 health per second spent at Double / Triple / Square Accel, 0.5 after stagnating. Then Slowness and Weakness (torn vessels, fractured limbs) for as long again, longer after higher degrees.
- **The Contender**: under Time Alter it breaks open and reloads at your body's speed (20 ticks ÷ the degree), so you can dodge, reload and fire an Origin Bullet in one burst, as Kiritsugu did against Kayneth [gap-fill].
- **Learning**: an ancient grimoire of the Emiya research turns up in chests, rarely (1 in the family-secret weight) [gap-fill: canon passes it through the Emiya Magic Crest, which the Association took with Norikata's body].

### Avalon

Only as far as Innate Time Control needs it. Use it to seal it in your body, as Kiritsugu did. The World's correction can no longer take you below 1 health: the rest is healed at once, with Regeneration II, and the pain (Slowness, Weakness) stays. A killing blow is undone once while 40% of your Od remains, and that Od burns. It leaves the body only when you die, falling where you fell. It turns up very rarely in Albion's bubbles.
Gap-fills: canon Avalon runs on King Arthur's magical energy through a Servant's contract. Without Artoria near as its holder's Servant, it burns its holder's Od instead (2 per health mended). Where it is found is also a gap-fill. With the Holy Grail War it is also Artoria's catalyst, heals fully with her near, and is her Noble Phantasm, the Everdistant Utopia (see the Holy Grail War below).

### Norikata's remains and Doctor Heartless

- **Norikata Emiya's Remains**: "his brain, eyes, nervous system, and Magic Circuits in a jar". Whoever holds it works Innate Time Control through Norikata's own circuits, without knowing the craft. Use raises the chosen degree at Single-Action Mystery and pays its prana. Sneak-use picks the degree, and use while altered is Release alter. The correction still lands on your body [gap-fill: that anyone can use it, and how].
- **Doctor Heartless**, the former Dean of Modern Magecraft Theory: tall, fiery red hair, pale skin, a suit "as blue as the sea", a congenial smile. He is found at most once a world, digging in one of Albion's bubbles (1 in 12), smuggling out what he finds. When the bubble closes he withdraws through it. His Fairy-given eyes steal a foe's sight for 3 s, every 12 s. Through the jar he Double-Accels when a foe closes in, and the World corrects him for it. Below half health he drinks a mana potion. He fires Gandr. Slain, he leaves the jar.
- Gap-fills: where and how often he is found, every number, the Gandr (canon names no attack craft for him), the potion's healing. Left out (a Servant, with the Holy Grail War): Faker, the Shadow Ascension, and accelerating a Heroic Spirit into a Divine Spirit with the jar. Also left out: his life as Kurou Adashino and his apprentices.

### Norikata's field

Time Alteration at full size, as Norikata worked it before Kiritsugu shrank it into his body: two more modes of a consecrated **Ritual Circle** (or Sisigou's bone-chalk circle). Sneak-use cycles to them only when the circle's owner knows Time Alteration. Code in `.emiya.TimeField`; game test `time_alter_field`.
- **Time Accel** (gold circle, 2 prana a second × the circle's upkeep): the ground within reach (16 blocks, 4 up and down) lives twice as fast. Each second it gets one more second of random ticks, so crops, saplings and grass grow at double speed, and the young of animals grow up twice as fast.
- **Time Stagnate** (pale blue circle, 1.5 prana a second): nothing inside ages, like Norikata's hundred flowers that "never age or wither". Crops do not grow and the young do not grow up. Intruders (hostile mobs, other players) crawl under heavy Slowness and Mining Fatigue; the owner moves freely.
- Gap-fills: canon gives the field no mechanics, only that it is large and needs a ritual. Everything here, the numbers and the slowing of intruders, is a gap-fill. A field never alters players' own time (that is Innate Time Control) and brings no World's correction, because the field itself, not a body, holds the wrong time.

### Models and icons

- **3D held models** (OBJ meshes, flat icons in inventories) for Avalon (the Fate/stay night scabbard: pale gold, blue bands interlaced down it, a gold throat) and Norikata's jar (glass, preserving fluid, a brass lid), from `tools/blockbench/emiya_meshes.py`. Icons and the two effect icons come from `tools/blockbench/emiya_icons.py`.
- **Heartless's GeckoLib rig** (82 cubes) is the Association clerk's suit rig with his hair, colours and smile (`tools/blockbench/phase11_mobs.js`, `heartless_rig.bbmodel`).
- The screenshot tour's `time_alter` section shows Double Accel's afterimages with Avalon and the jar in hand, Heartless, the icons, and the two time circles (textures from `tools/blockbench/ritual_circle.py`).

Left for the asset audit: the jar's contents are only half seen through the glass in Blockbench's viewport, and the held models are small in third person.

## Runes (done)

After the TYPE-MOON wiki's "Runes" and "Cú Chulainn (Lancer)" pages. Code in `.magecraft.craft.Runes`, with the Enforcer's runes in `.association.Enforcer`; game tests in `RuneGameTests` (`runes_*`).

Canon: Rune Magecraft comes from Scandinavia and was made by Odin. "Once engraved they make the meaning of the letters a reality." Bazett carves them "so efficiently that use in the middle of combat is possible", so every rune is carved in one verse at most (a longer Aria is sung at Single-Line). Touko Aozaki recovered "the 24 Runes of the Futhark", and "the rights to [them] were sold throughout the Clock Tower".

### Learning runes

- **Touko's Futhark rights**: an Association member buys them from a clerk for 16 emeralds (the clerk's chat offer, or `/magus futhark`) and learns every rune of the Futhark below at once [gap-fill: the price and which runes it holds].
- **Grimoires**: each rune also turns up alone in an ancient grimoire in chests (weight 1). The Rune of Resurrection, the Barrier of All Runes, Ath nGabla and Runic Armour come only that way.

### The runes

| Rune | Prana | What it does |
|---|---|---|
| **Ansuz** | 14 | A burst of flame where you look (Cú's "heat・flame attacks"): 4 × Mystery damage and fire, 2 blocks + half the Mystery across. |
| **Sowilo** | 12 | Carved on a foe, it is "bathed in flames, ignoring any internal resistance spells": a burn that fire resistance does not stop. With no foe in sight, the Sun scatters the darkness of magecraft round you (Shadow Pinned, Misfortune, Darkness, Blindness lifted, 8 blocks). |
| **Kenaz** | 8 | Bazett's sight: Night Vision, and creatures within 24 blocks glow. |
| **Berkanan** | 8 | Cú's tracking rune, carved on a stone (one stone used): the creature you look at, or the nearest hostile within 48, glows through walls for a minute. |
| **Eihwaz** | 8 | Bazett's hardened gloves: bare-handed blows strike 3 harder per degree for a minute. |
| **Leg Rune** | 8 | "Inscribed into both of her legs": Speed II for 30 s. |
| **Look-Away Rune** | 10 | Even Touko "go[es] unnoticed": creatures drop you as a target and cannot fix on you until you strike. |
| **Heel Ward** | 10 | Scratched with the heel "to stop a potential attack": the next blow a creature aims at you is stopped. |
| **Ice Thorns** | 12 | "Thorns of Ice" bind the creature you look at: rooted and frozen for 3 s, 3 × Mystery damage. |
| **Healing Rune** | 12 | Heals 6 × Mystery. |
| **Tiwaz** | 14 | Touko's "Rune of divine protection" as a Bounded Field: a dome 3 blocks round you for 20 s. Blows from anyone standing outside break on it until it has taken 20; hostile creatures that walk in are pushed out. |

Not in the rights:
- **Rune of Resurrection** (60): Bazett's "Noble Phantasm-class" rune. Carved beforehand, it raises you whole "as soon as [your] heart stops", once.
- **Barrier of All Runes** (30): Cú carves "all of his runes onto the ground" for a field able "to block a great Noble Phantasm". You need at least 6 Futhark runes; it stands 5 blocks round you for 30 s and holds 15 per rune you know (165 with all 11). As canon has it, it "was unable to stop the encroachment of the Shadow": the Matou Shadow Tendril passes both barriers.
- **Ath nGabla** (no prana: "a spell for death-matches" that carries no energy of its own): aim at a foe and Algiz, Nauthiz, Ansuz and Inguz are carved round you both. For a minute neither of you can leave the ring, a creature bound by it fights you, and no one else's blows reach either of you. Needs Ansuz.
- **Runic Armour** (20): Cú "inscribes his armor with runic protections". Every piece of armour you wear is carved (it glows, and says so). One carved piece is "a counter measure against Mystic Eyes, even those as potent as Mystic Eyes of Petrification": no Mystic Eye, a player's or an eye automaton's, takes hold of you. Each piece also turns aside 10% of magic damage.

### The Rune Lens and the runestone

- **Rune Lens**: "by using thin crystalline lenses, Touko is able to amplify the power of her carved runes tens of millions of times." Held in the off hand, it doubles the Mystery of every rune carved through it, from an Aria or a gem; each rune wears it (64 uses). Crafted from an amethyst shard and two glass panes.
- **Runestones**: a powered runestone field (Tiwaz engraved), in any mode but Dormant, drives the Dead and Ghouls out of its radius every second at no extra cost.

### Enforcers

Enforcers fight as Bazett does. Every 5 s in a fight they carve a rune: Leg Rune, Eihwaz and a Heel Ward first, the Heel Ward again once broken, then Ansuz or Ice Thorns at their quarry, and a Healing Rune once when below half health. Up close they punch with the hardened gloves; at range they still fire Gandr.

### Icons

The Rune Lens and the Sowilo, Eihwaz, Look-Away and Heel Ward effect icons come from `tools/blockbench/rune_icons.py`. The screenshot tour's `runes` section shows the Barrier of All Runes, an Enforcer and a heretic bound by Ath nGabla, carved armour, the effects and the icons.

Gap-fills: every number (costs, durations, damage, holds, sizes), the price of the rights and the runes in them, the lens's factor and wear, how much carved armour softens and that one piece wards off the eyes, the Dead ward, Ath nGabla's ring and its rules beyond canon's two, and the Enforcers' rune order. Barriers and duels live in memory and end if the server restarts. Left out: Primordial Runes, the death rune, the Thule Society, Touko's primordial replica stones, the Rune Explosion, Mannaz puppeteering, and Lancer reinforcing his spear with runes.

## The True Magics (done, but the Third)

After the TYPE-MOON wiki's "Magic", "First Magic", "Second Magic", "Fifth Magic", "Aoko Aozaki", "Yumina", "Ether", "Kaleidostick", "Magical Ruby" and "Magical Sapphire" pages. Code in `.magic` (the rules and the ways in), `.magic.second`, `.magic.fifth` and `.magic.first`; game tests in `MagicGameTests` (`magic_*`).

Canon: Magic is "the actualization of events that are impossible to reproduce in a certain era ... even if given an infinite amount of time and resources", reached at the Swirl of the Root by a path no one has taken before. Using it is a crime against humanity and the planet, so the Counter Force strikes back (it hurled lightning at Aoko the first time). A Magic does not die with its Magician: it passes to an heir. Avalon blocks all five.

### The rules every Magic shares

- One Magician to a Magic, and one Magic to a Magician, kept for the whole world.
- The first time a Magician uses their Magic (opening a path counts), lightning strikes them out of the sky: 14 damage, never below 1 health, since Aoko lived through it.
- A body with Avalon sealed in it turns any Magic away.
- A Magician names an heir, who inherits at their death and learns its workings; with no heir the Magic goes back to the Root, to be reached again.

### The ways in

- **The Aozaki path, to the Fifth**: the Aozaki head "found a path to the Swirl of the Root but did not take it himself, wanting a successor to take the path", and Aoko opened it in a duel with Touko. Carry the **Aozaki Testament** (rare in Albion's bubbles) and defeat a magus (a player, an Enforcer or a heretic magus).
- **Zelretch's assignment, to the Second**: **Zelretch's Treasure Chest**, "granted to the Tohsaka House", turns up in Albion's bubbles holding Magical Ruby, Magical Sapphire and the **Jeweled Sword Blueprints**. Carry the blueprints while firing Shirou's projected Jeweled Sword for 4000 pulses (about ten minutes): the Second, and Zelretch's original sword.
- **The Root ritual**: a magus of Brand rank or above, sneaking with an Ether Clump on their own consecrated ritual circle at midnight under a full moon, with 64 cut gems and 8 Ether Clumps on Ritual Pedestals within 6 blocks, is given a Magic no one holds (not the Third, which waits for the Holy Grail War). The only way to the First and the Fourth.
- **Ether Clumps** also form when a magus's chant is broken by a hit (a quarter of the time): "a failed materialization attempt of Ether ... mainly when there is some sort of failure on the part of the magus".

### The Second Magic, Kaleidoscope

- **Jeweled Sword Kischur Zelretch Schweinorg**, the original: "the greatest treasure of humanity", using the Multi-Dimensional Refraction Phenomenon for "functionally endless" mana. It never wears, hits 2.5 times as hard and twice as wide as Shirou's projection (the older "replica", which canon places in Heaven's Feel, Day 15), and shimmers to tell them apart. Others bear the replica's strain; its Magician sneaks and holds use for the **Magic Square**, the ether cannon that pushed back the Crimson Moon's falling moon.
- **Zelretch's Treasure Chest**: carried, it opens on six rows kept inside it (its Second-Magic spatial distortion).
- **Magical Ruby and Magical Sapphire** (Prisma Illya): a contract in a drop of blood that only the stick can end; while it is in its master's inventory, a Magical Girl flies and has Strength, Resistance, Regeneration and mana from parallel worlds at a limited rate (5% of capacity a second). Use fires a shot of pure mana, sneak-use presses an A-rank barrier close (Resistance IV, 3 s); parted 30 s, the transformation comes undone. Ruby and Sapphire each speak on contract, transformation and refusal.
- **Parallel World Transfer** (the Magician's working): crosses between the overworld and a mirror world (the same land, where nothing anyone built has happened), to the same place, for 8 cut gems: Zelretch moves himself into jewels in the other world, and the body left behind turns back into jewels.
- **Observation Room** (the Magician's working): a jet-black sphere dotted with points of light, a wooden chair floating at its centre; the Magician goes in and comes back to where they left.

### The Fifth Magic, Magic Blue

- **Aoko's magic bullets** (only her simplest circuits fire them): **Snap** (rapid, 4 × Mystery), **Draw** (an artillery shot with a blast), **Starmine: Convergent Launch** (3000 degrees: a burning blast at long range).
- **Unfinished Blue: Retrogalaxy - Redshift**: the future self for a minute on borrowed time. A villager or player within 8 blocks lends it (nausea and slowness, their memories jumbled), or else 10 of the Magician's levels; the circuits stay full and the bullets hit twice as hard.
- **Retrograde Canal**: returns a player (the one aimed at, or the Magician) to where and as they were 5 seconds ago, averting a death as Aoko did for Soujuurou.

### The First Magic, and the Fourth

- **Ether Clump**: clay-like and inert, it only carries magical energy. The First's Magician works **Denial of Nothingness** (4 clumps out of nothing, an explosion of matter) and presses a clump to a block to make it that block, for 5 mana a point of hardness (no unbreakable blocks, none that hold contents).
- On promotion to **Cause** the Clock Tower tells of Yumina and the First's true nature, as canon has it.
- **The Fourth**: canon says only that "it definitely exists". Reached by the Root ritual, it is a Magician's title and the Counter Force's attention, with no power anyone can name.

### Models and icons

Icons for Ruby, Sapphire, the Treasure Chest, the Ether Clump, the Aozaki Testament and the blueprints come from `tools/blockbench/magic_icons.py`; the Kaleidosticks' 3D held models (after Silver Link's Prisma Illya sheets) from `tools/blockbench/magic_meshes.py`. The original Jeweled Sword shares the projection's model, as canon art does. The screenshot tour's `kaleidoscope` section shows the items, the Observation Room and the mirror world.

Gap-fills: every number; the form of each way in (the Testament and its duel, the assignment's pulses, the ritual's rank, hour and offering), the loot; one mirror world; the Magic Square as a sneak-use; the Kaleidosticks' consent and "parted" meaning out of the inventory; the lender of Redshift's time; the rewind's span; both First workings; clumps from broken chants; the Testament's and blueprints' looks; every spoken line. Left out: the Third (with the Holy Grail War), the women-only Kaleidostick contract, Class Cards, Prism Trance, Zwei, the gags, the hovering book, observing and rewriting outcomes, the white flower field (light only), Force to Fourth, the Starbows, Set: Octogram, rewinding broken blocks, shaped clumps sinking back to clay, Ploy Kickshaws.

## Necromancy (done)

After the TYPE-MOON wiki's "Necromancy", "Kairi Sisigou" and "Bersac Blackmore" pages. Code in `.necromancy` (`DeathGround`, `RaisedDead`, `CobbledMonster`, `Psychoscopy`, `CrestPlunder`, `SpiritCrafts`); game tests in `NecromancyGameTests` (`necromancy_*`).

Canon: Necromancy is "a Magecraft System that involves corpses", under Spiritual Evocation and Curses. Necromancers raise "simple zombies" and give "birth to cobbled monsters", sometimes "having to battle their own rampaging creations", and are "most attuned with areas 'drenched by the deaths of human beings'". "The corpses of magi are more useful than regular corpses." Every craft below is taught by ancient grimoires.

### Ground drenched by death

Every death soaks into the ground of its chunk, saved with the world: a human being's (players, villagers, illagers, witches, the mod's human folk) counts 4 times, a violent one (killed by someone, or blown apart) twice, and it halves every game week. Necromancy worked there gains up to double Mystery (at 50). `/magus deathground` reads the ground you stand on.

### The raised dead and cobbled monsters

- **Raise Corpse** (20 prana): the freshest body that died within 30 s and 12 blocks rises as a zombie (a husk, so the sun does not burn it) and serves you for good: it follows, takes up your fights and whatever you strike, attacks monsters, and never turns on you, your dead, villagers or other players unless they fight. A human being's body rises named "Corpse of ...". Health and blows follow the Mystery. You hold four of the dead at a time; a weak casting (under 1.25 Mystery) may raise one that answers to no one.
- **Cobble the Dead** (40 prana): standing on a drawn circle (Sisigou's bone-chalk circle or a Ritual Circle), 2 to 6 fresh bodies are sewn into one Cobbled Monster that rises before you: taller, slow, hard to knock back, holding one of the four places. Human bodies count double. Parts you carry go in: rotten flesh (up to 8) and a magus's heart for bulk, magus's fingers (up to 4) for its blows, bones (up to 10) for an armoured hide, eyeballs (up to 2) to see further.

### Psychoscopy

"The thoughts left behind in a corpse form a never-ending loop of the moment immediately before death ... the more violent the death, the more powerful those remaining senses become."
- Every death, a player's too, leaves residual thoughts where it fell (the latest 256 per world): its death message, whether violent or a human being's, and where its killer stood. They last a day, three times as long when violent, twice again for a human being.
- **Psychoscopy** (8 prana) replays those within 8 blocks: the body's shape in pale light, a red trail from where the killer stood, and the moment and how long ago. A human being's violent death leaves a reader under 1.5 Mystery reeling (Nausea).
- **Erase Residual Thoughts** (12 prana): "To be able to erase all traces of a spirit, one would have to be a fellow necromancer": wipes every trace within 8 blocks.

### Plundering Magic Crests

Sisigou "wanders from battlefield to battlefield recovering the corpses of Magi and plundering their Magic Crests". Slain heretic magi, and players on worlds without keepInventory, already leave their crests. **Plunder Magic Crest** (15 prana) cuts the rest from a fresh body within 12 blocks: an Enforcer's (lineage "Enforcer", generation 1 to 3), or a slain player's where inventories are kept, if you could have harmed them (PvP on, not a teammate). The player loses it and is told who took it; you get a crest to graft.

### The gravekeepers' raven and the shrunken heads

- **Quoth the Raven** (15 prana), Bersac Blackmore's: a raven spirit's caw, "a shockwave of magical energy powerful enough to topple the skeletal minions". Every undead or vampiric creature within 8 blocks takes 8 × Mystery and is thrown down; the living and your own dead are spared.
- **Bite and Curse!** (10 prana), Singapore's necromancy: "the caster can send the head flying at a target and have it bite down on them". A **Shrunken Head** bites whoever you look at within 20 blocks (a light wound, poison, Misfortune: the modern spell is "a worthless shadow") and comes back. A **Blindfolded Shrunken Head**, held, instead lets cursed spirits out of its mouth in a cone (wound, Weakness, Misfortune). A head is a zombie or player head and two string; black wool blindfolds it.

### Icons and the tour

The two heads' icons come from `tools/blockbench/necromancy_icons.py`. The screenshot tour's `necromancy` section shows the dead raised and a cobbled monster on a bone-chalk circle with a death replayed, the raven's caw over a skeleton, and the parts and heads.

Gap-fills: every number; the chunk as the area of drenched ground and its weights; that corpses rise as husks, the limit of four and the rampage odds; the cobbled monster's circle, parts and what each gives; how long residual thoughts last and the replay's look; that Enforcers carry crests and the rule for players; what the bite and the spirits do and how a head is made. Fresh bodies are kept in memory and a restart loses the last half-minute's. Left out, on the ROADMAP: Kirei raised as Rasputin, the Corpse King, Codrington's Black Dogs.

## The departments' crafts (done)

Four of the Clock Tower's twelve departments had no crafts of their own field; this section gives three of them theirs, after the TYPE-MOON wiki's "Astromancy Magecraft", "Waver Velvet" and "Karmaglyph Meluastea Deluc" pages. Each department's crafts are chanted at 80% of the prana by its students (Phase 11) and turn up in ancient grimoires. Code in `.astromancy.Astromancy`, `.association.ModernTheory` and `.association.Archaeology`; game tests in `DepartmentGameTests` (`departments_*`), which also check that every craft a department names exists.

- **Spiritual Evocation and Curses**: Necromancy "falls under two other Magecraft Systems, Spiritual Evocation and Curses", so both teach the six necromancy crafts; Quoth the Raven is Spiritual Evocation's alone.
- **Lore** stays without crafts: canon calls it "a heretic scholarship ... dealing with otherworldly artifacts" and names no magecraft of its own. It keeps its perk (ancient tomes read at full speed).

### Astromancy

"Focusing on aspects such as predicting the future and observing the stars."
- **Zodiac Knives** (three iron ingots, a stick, an amethyst shard), Flueger's: the twelve signs engraved on knives he handles "like cards". Both crafts below need them carried.
- **Fortune of the Twelve Knives** (6 prana): the knives spin round you like a constellation; everything within 32 blocks that means you harm (hostile creatures, anything hunting you) glows for 20 s, and you are told how many and the nearest.
- **Turn of Fate** (20 prana): "a future where an opponent's attack doesn't hit": for 30 s, the next blow anyone aims at you (arrows and spells too) misses.
- **Zodiac Stones** (smooth stone and glowstone dust, makes 2) and **Animusphere: Meteor Shower** (60 prana), Olga Marie's: up to 12 stones carried are spent, one meteor each, falling one after another round where you look, each a blast that breaks no blocks. The Animusphere chant shows as it is cast. Half again as strong at night, and a quarter stronger for each other magus within 8 blocks with circuits open ("with support from the other train passengers").

### Modern Magecraft Theory

Lord El-Melloi II "only witnessed Luvia's Gandr once and he easily deciphered" it; "by understanding Magecraft, all he is doing is destroying it".
- **Decipher Magecraft** (12 prana): aim at a magus seen casting in the last minute (a player's chant, a heretic's or Enforcer's Gandr, an Enforcer's Ansuz or Ice Thorns): you learn that craft, and for ten minutes their magic does half against you. The True Magics' workings cannot be deciphered.
- **Teaching**: a magus studying a grimoire within 16 blocks of a member of the department learns 1.5 times as fast (every graduate of his reaches Brand or Pride within a decade).

### Archaeology

Lord Karmaglyph "carries concealed in his person a diverse array of treasures".
- **Phantasm Overload** (30 prana): the treasure in your main hand (a Mystic Code, a Noble Phantasm, or the Azoth Dagger, Black Key, Ash Lock, Fragarach, Gemini, Sisigou's shotgun or a Jeweled Sword) is overloaded: for 10 s your blows strike twice as hard and your chants are twice as strong; then it "will burn to ashes".
- **Ether Jewel** (20 prana): a magus of the Ether element drains a cut gem and fills it with Ether; carried, it "disables an enemy's spell before it can reach him", once. Blows go through.
- **Chew a Jewel** (10 prana): "chew a jewel to fly": a cut gem spent on a leap forward and a slow, floating fall.

### Icons and the tour

Icons for the knives, the stone, the Ether Jewel and the Turn of Fate and Phantasm Overload effects come from `tools/blockbench/department_icons.py`. The screenshot tour's `departments` section shows a meteor shower by night, the two effects, and the items.

Gap-fills: every number; what a fortune shows and that Turn of Fate spares one blow; the knives' and stones' recipes; the night and helper bonuses; that deciphering teaches the craft outright, the halving and its length; the classroom's reach and speed; what counts as a treasure; that only the Ether element fills a jewel, and one jewel stops one spell; the flight as a leap. What a magus was seen casting, who is deciphered and the meteors still falling are kept in memory and lost on a restart. Left out: Planetary Roar and Planetary Aeon (Lostbelt-scale), and filing patents on deciphered crafts (it would let one player take another's royalties).

## Witchcraft (done)

Black Magic's witchcraft, after the TYPE-MOON wiki's "Black Magic", "Department of Botany" and "May Riddell Archelot" pages: a Magecraft System "that focuses on sacrifices", covering "life, herbalism, medicines, curses, karma ... and pharmaceuticals". Its crafts are taught by Botany and Curses (Phase 11) and turn up in grimoires. Code in `.witchcraft` (`Sacrifice`, `WitchCrafts`, `Herbalism`, `WitchCauldronBlock`, `BroomFlight`, `GoblinNest`); game tests in `WitchcraftGameTests` (`witchcraft_*`).

### Sacrifice

Ayaka Sajyou was told to "perform a ritual sacrifice every morning", and used her own blood when she could not kill the pigeons. **Sacrifice** (4 prana), in your own Workshop once a day: the creature you look at, or your own blood if you look at none, fills the store of power the witch's crafts spend. Every life taken ties a knot in the family's thread of curses; knots loosen with time, but a thick thread weakens all your chants ("sacrificing too many people can cause a magus family to gradually decline"). Your own blood ties no knot.

### Witch crafts and curses

- **Raven Feather** (6 prana): Ayaka's "basic Witchcraft", a magical bullet shot from a feather (Minecraft has no ravens, so any feather).
- Beryl Gut's list, spending sacrificed power: **Hunt Prey** (the target glows and is slowed), **Concealment** (creatures hunting you lose you), **Lethal Poison**, **Amplify Pain** (the Amplified Pain effect: every hurt worse), **Loan of Misfortune** (your bad luck passed to the victim).
- Curses rebound: "that curse will eventually rain down upon the curser on a whim", so some minutes after a curse it may come back on you, weaker.
- **Curse Return** (15 prana), Halri Vorzak's way of "reflecting" curses: while the effect lasts, curses and Gandr aimed at you turn back on whoever cast them.

### Herbalism

- **Mandrake root** and **belladonna** drop from wild grass; with a cauldron they make the **Witch's Cauldron**.
- A glass bottle used on the cauldron with heat below it (fire, a lit campfire, magma or lava) brews the first medicine whose herbs you carry: **anti-aging medicine** (two mandrake roots, belladonna, a golden apple), **witch's ointment** (two belladonna, a mandrake root, a slime ball), **healing medicine** (a mandrake root, a glistering melon slice; heals and regenerates).
- Botany's anti-aging medicine "is in high demand": the Association buys every one you carry at your clerk review, 16 emeralds each.
- The ointment: "gravity can be reduced to about 1/6 of normal by using an ointment of witches". Three minutes of a sixth of gravity, and falls hurt a sixth as much.

### Broom flight

"The broom is an item that enables hovering, and the source of propulsion varies depending on the magi." Hold a **broom** (two sticks, three wheat, string) with circuits open and you hover: you sink slowly, or hold your height under the ointment, and sneak to come down. The propulsions, taught by Botany and Curses:
- **Jet Method** (12 prana): "maximum air speed transiently", a burst where you look.
- **Ether Sail** (3 prana): "low-cost", a steady glide where you look for 30 s.
- **Touko Travel** (6 prana), Touko Aozaki's patented Anchor Attraction Ascension: an anchor planted up to 96 blocks where you look pulls you to it "like being pulled by a retracting elastic band", on your own prana. The patent is Touko's from the start (Phase 11 patents): each flight pays her a one-emerald royalty.

### May's Goblin Nest

May Riddell Archelot's spell "whose exact nature is unknown": she kept dry in the rain, kept a helicopter steady in its turbulence, and got her calls through when every phone line was cut. **Goblin Nest** (5 prana, Botany) raises the ward for a minute: a green canopy shows over you in the rain, and the rain, which buffets broom riders, leaves you steady. While it is up, `/magus goblin <player> <message>` carries your message and coordinates to anyone, in any world.

### Icons and the tour

Icons for the herbs, medicines, ointment, broom and the three effects, and the cauldron's soot-black iron, come from `tools/blockbench/witchcraft_icons.py`. The screenshot tour's `witchcraft` section shows the cauldron over a campfire, a broom hover in the rain under Goblin Nest, and the effects.

Gap-fills: every number; the rite needing the Workshop, once a day, and the decline as weaker chants; what each curse does in game and the rebound chance; the feather; the herbs (mandrake and belladonna, from real flying-ointment recipes), that they grow in grass, every recipe and the heat; the medicines' effects and price; anyone (not only women) hovering, the open circuits, Ether Sail as a glide, Touko's royalty; rain buffeting brooms, the ward's length and the command (Minecraft has no phone lines to cut). Sacrificed power, curse rebounds, flights and wards are kept in memory and lost on a restart. Left out: see the ROADMAP.

## Magical Workshops (done)

The Phase 5 Workshop Core, grown into the canon Workshop, after the TYPE-MOON wiki's "Magical Workshop" and "Bounded Field" pages. A Workshop is a territory "seen as alternative worlds created for the purpose of the practice of magecraft": "if a Magic Crest is an artificial organ, then a Magical Workshop is like an artificial world", made "after years, decades, generations of labour". A Bounded Field "separate[s] its inside from the outside", and the first kind, wards on "a magus' mansion or land", are "designed as defensive measures against other magi". Code in `field/WorkshopService` and `field/WorkshopBlockEntity`, the canon places in `field/places`; game tests in `ModGameTests` (`workshop_bonus` from Phase 5, `workshop_intruder`, `workshop_age`, `workshop_inheritance`, `workshop_cut_off`, `workshop_earth_heavens`, `workshop_theft`, `workshop_fortified`, `workshop_guards`, `workshop_wilderness`) and `PlaceGameTests` (`workshop_tohsaka_residence`, `workshop_garan_no_dou`, `workshop_twin_towers_of_iselma`, `workshop_adra_castle`); `-Pfate_tests=fatemagecraft:workshop_*` runs all 14.

### Intruders and invitations

"The moment they operated within another magus's Workshop, the Mysteries and magecraft they could employ would be severely limited; the very land and air would be against them." A magus in another's active Workshop, neither owner nor guest, casts at ×1.5 prana and ×0.6 Mystery, and is told so on entering. `/magus workshop invite <player>` lets a guest in unharmed; `/magus workshop uninvite <player>` turns the land on them again. Invitations are saved with the core.

### Age and inheritance

Each core counts its age from the claim: new, established (3 days), old (10) and historical (30 Minecraft days). Every tier adds a little both ways: more Mana, Od and savings for the owner, a heavier toll on intruders. Using the core shows the tier and the days. A Workshop is "designed to suit or honing a family's magecraft", so it passes with the Magic Crest: a crest dropped at its bearer's death or plundered carries their Workshop, and whoever grafts it inherits the core, its age kept.

### Communication cut off

"Any magical means of communication would naturally be cut off within a historical Workshop." Across the walls of a historical Workshop (one end in, the other out or in another world), familiar senses, Bounded Field alarms and May's Goblin Nest messages do not get through. The owner and invited guests are exempt.

### Earth or Heavens

"Many magi prefer to have their Magical Workshops either underground or at the highest possible point. It is a difference on whether you want to channel the power of the Earth or the power of the Heavens." A core with more than 12 blocks over it (or anywhere in Albion) is a Workshop of the Earth: Od regenerates a further +0.5 and intruders pay +0.25 prana at −0.1 Mystery. A core at y 150 or more under open sky is a Workshop of the Heavens: +0.2 ambient Mana, and its owner's Astromancy ×1.25. The kind is shown on claiming and in the status.

### Theft

"It is possible for a magus to steal other's Workshop." Sneak-use another's core while its owner is away (offline or outside), circuits open, with none of the owner's Bounded Fields left inside: the seizure rite runs 60 seconds within 4 blocks of the core at 2 prana a second, and the core is yours, its age kept and its guests turned out. The owner is warned when it begins, unless a historical Workshop's walls cut the warning off, and learns of the loss when next they come by.

### Fortified and wilderness Workshops

Kayneth's Workshop was "protected by twenty-four layers of bounded barriers, a countless amount of summoned monsters, various traps". Each of the owner's powered Bounded Fields inside is a layer: intruders pay +0.05 prana and lose 0.01 Mystery per layer, up to 24. Familiars told to stay inside and the owner's raised dead attack uninvited intruders. "The technique of using a large area in the wilderness as a Magical Workshop is an old tradition in Europe": on open, wild ground the owner sneak-uses their own core to spread it 48 blocks out and 24 up and down, with every bonus, both ways, at half strength.

### The canon Workshops

Four places from the wiki's list generate in the Overworld (and with `/place structure`), each an unowned core already historical, claimable by the first magus to find it:
- **Tohsaka residence** (`tohsaka_residence`): the two-story Western mansion, Tokiomi's workshop in the basement round the Summoning Circle, four Jewel Barriers (repelling) at the garden's corners.
- **Garan no Dou** (`garan_no_dou`): Touko Aozaki's half-built office building, two Runestones (hiding, repelling) on its ruined first floor.
- **Twin Towers of Iselma** (`twin_towers_of_iselma`): the Sun and Moon towers.
- **Adra Castle** (`adra_castle`): Michael's round hall above, a Ritual Circle (hiding) at the top of the hidden stair down to the core, underground.

### The tour

No new items, blocks or effects, so no new icons. The screenshot tour's `workshops` section shows a magus intruding in another's Workshop, a historical core's status, a Workshop of the Earth and one of the Heavens, and Tokiomi's basement; the four places also have `60_terrain_*` and `61_variant_*` shots.

Gap-fills: every number (the intruder toll, tiers and their days, Earth and Heavens bonuses, layers, the rite's length, reach and cost, the wilderness size and thinning); invitations for ordinary magi (canon names them for a Dead Apostle's lair); that only players count as intruders; the Workshop passing with the Crest; which means of communication count, and the owner and guests being exempt; how deep or high a core must be; the theft rite and its conditions; a layer being any powered field; guards being familiars and raised dead; the places' layouts, fields and core spots past what the wiki describes. Left out: see the ROADMAP.

## Spatial magecraft (done)

Bounded Fields that shut space, bend it and crush it, after the TYPE-MOON wiki's "Souren Araya", "Bounded Field", "Displacement Magecraft" and "Spatial Transportation" pages. Canon makes moving through space "magecraft in the realm of Magic", so here it works only inside a magus's own territory. Code in `field` (`Isolation`, `Displacement`, `SpatialTransfer`, `Hounouden`, `SourenAraya`, `places/OgawaApartmentPiece`) and `magecraft/craft` (`RokudouKyoukai`, `SpatialIsolation`, `DisplacementCrafts`, `SpatialTransportation`, `Shuku`); game tests in `SpatialGameTests` (`spatial_*`, 25 tests).

### Rokudou Kyoukai

Araya's "three layered Bounded Field that completely surrounds his person and hides his presence". **Rokudou Kyoukai** (45 prana, Origin of Stillness only) raises three rings that follow the caster: whatever stands inside the outer one is "completely frozen in place", and the caster is hidden from those outside. The field is "constantly crumbling with the passage of time", so the layers fall one by one from the outside in, and it takes time to recreate. The chant names the six: Fugu, Kongou, Dakatsu, Taiten, Chougyou, Ouken.

### Barriers isolated from space

Araya "subdued Shiki by imprisoning her within a barrier isolated from space". A Bounded Field in the new **ISOLATE** mode lets nothing cross it either way: no living thing walks through, no projectile flies through, and no blow lands across it. Only its owner passes. **Spatial Isolation** shuts a small cage of it round one target. Touko calls it a "mistake to imprison Shiki within a barrier isolated from space rather than locking her physically": a blow struck across it with the Mystic Eyes of Death Perception open cuts it down, and its owner feels the pain.

### Displacement (Flash Air)

Displacement is "a practice of substituting something with something else", in which every replacement degrades.
- **Shape Replacement** turns the tool in hand into the next tool of its material and wears it each time; the fourth swap leaves warped scrap. A block you look at steps down a ladder of shapes until it is gravel.
- The Ainsworth crafts come only from their rare grimoire (dropped by heretic magi):
  - **Door Displacement**: they "change the relations of doors and windows", so two marked doors are linked, and walking into one sets you out of the other.
  - **Projectile Displacement**: a short guard that places "hostile projectiles behind the enemy".
- The **DISPLACE** field mode: "trying to enter it will warp a person so they immediately exit on the other side of the field".

### Spatial Transportation and spatial alteration

"Medea requires the use of her Temple to utilize it", and Araya can do it within his field "due to it being like a part of his body". **Spatial Transportation** moves the owner of an established Workshop to the spot they look at inside it, and works nowhere else. Kayneth's floor had "mystical spatial alteration", and here an old Workshop turns intruders who walk inward back along their path. Its owner and invited guests are never turned back.

### Hounouden Rokujyuyonshou and Shuku

Araya "collected 64 families and led them to 64 different types of death, symbolizing the 64 hexagrams". A claimed Workshop counts the deaths within it. Its owner sees each stage, and at 64 it becomes Hounouden: "the embodiment of his internal world", ringed in yin and yang, and its owner is put under a Sealing Designation. Inside it the owner has "instant teleportation anywhere within his Bounded Field", with no tier gate and no cooldown, and "omniscience of any occurrences within the building". They can also cast **Shuku**, "the ability to crush space itself", which folds the aimed target's space inward in the Ryougi's black and white. The building "is linked to his body", so a field of his inside it that another breaks hurts him.

### The Ogawa Apartment and Souren Araya

The Ogawa Apartment generates in plains and meadows. It is a ten-storey cylinder round a ladder shaft. Puppet residents live in the west wing, the east wing is sealed, and a sewer runs beneath. On the 10th floor, above a taijitu floor, stands a Workshop already Hounouden. **Souren Araya** waits there. He holds whoever closes in with Rokudou Kyoukai, shuts players in isolated space, and uses Shuku and transfers inside his Hounouden. Each time a body dies he "switches to a spare Puppet body". A Śarīra in his left arm resists Death Perception, but a Death Perception blow to "the Line of Death in his left shoulder" finishes a body. His last body drops the texts for Rokudou Kyoukai, Spatial Isolation and Shuku.

### Icons and the tour

None of these crafts adds an item, block or effect, and the mod draws no icons for crafts. The one new picture is **Souren Araya's spawn egg**, his black coat spotted with Rokudou Kyoukai's pale blue, from `tools/blockbench/spawn_eggs.py`. The Ainsworth texts use the ordinary written grimoire. The screenshot tour's `spatial` section shows the following:
- an ISOLATE field beside a caged pig
- Shape Replacement's worn row of blocks
- a DISPLACE field
- a transfer within a Workshop
- Hounouden with Shuku
- Rokudou Kyoukai raised
- the Ogawa Apartment at dusk
- Araya on its top floor

Gap-fills:
- Every number: radii, timings, costs, cage size, pain, door range, guard length, grimoire chance, tiers, cooldowns, damage, Araya's stats and spare bodies.
- Rokudou Kyoukai needing the Stillness Origin.
- The owner passing their own barrier.
- Shape Replacement's ladders and scrap.
- Who passes DISPLACE.
- Workshop tier as what lets space be bent, and what spatial alteration does.
- Any 64 deaths counting, rather than 64 families.
- What omniscience reports.
- The apartment's size, rooms, residents, sewer and floor.
- Where on Araya the arm and shoulder lie.
- The texts dropping only from his last body.

Left out: see the ROADMAP.

## The Holy Grail War (done)

The Fifth Holy Grail War of Fate/stay night, after the TYPE-MOON wiki's "Holy Grail War", "Servant", "Command Spell", "Spiritual Evocation" and each hero's page: seven Servants with their Noble Phantasms, Masters who are players or NPCs, the War as a world event, the tainted Grail and the Third Magic it holds. Every Noble Phantasm is also open to a plain magus through rituals on a magic circle. Code in `grail` (and `magic/third` for Heaven's Feel); game tests in `GrailGameTests` (`grail_*`), `ModGameTests` (`magic_third`, `magic_third_einzbern`) and `PlaceGameTests` (`workshop_ryuudou_temple`, `workshop_einzbern_castle`).

### Summoning and catalysts

The **Summoning Circle** (mercury, a blood vial and bone meal, or Waver's way: the blood of three chickens and bone meal) is drawn three blocks across: a ring of purification round four purging circles round a ward of summoning. An awakened magus with open circuits uses it and pays 60% of their Od. The Servant stands on the circle and three Command Spells appear. The catalyst in hand draws its hero: **Avalon** (Artoria), **Rin's Pendant**, whole or spent (EMIYA), the **Rune-Engraved Earring** (Cú Chulainn), the **Etrurian temple mirror** (Medusa), the **literature from Colchis** (Medea), the **Axe-Sword temple slab** (Heracles) and, in a tainted world, the **Avesta** (Angra Mainyu). The catalysts turn up in Albion's bubbles. With no catalyst the summoner's own affinity decides, always the same hero for the same magus. Sasaki Kojirou comes only through Medea (below).

### Command Spells and orders

Three seals on the back of the hand, shown right of the hotbar; they throb below 30% health. The Command Spell key (`U`) opens the **orders**. Each order burns a seal: *come to me* (from any distance or dimension), *be strengthened*, *stand down*, *burn as energy* (Od and Mana full, circuits cooled), *the Book of False Attendant* (a book and a Crest Worm: whoever else carries it commands the Servant, as Shinji did) and *cut the worms* (frees a Servant held by Crest Worms, and the Master's own worms). The same screen has the Master's own orders, which cost magical energy and no seal: release the Servant's Noble Phantasm, a second one where the Servant has it (Artoria's Avalon), spirit form or materialize. A Servant costs upkeep every second, from Mana and then Od (a quarter in spirit form). A Master who cannot pay leaves it weakened, and after a minute it fades. A Master who dies loses the seals to the Grail.

### The seven Servants

Each has its own player-shaped body and skin on a shared GeckoLib rig, canon Fate/stay night parameters (health from Endurance, damage from Strength, speed from Agility, Magic Resistance turning aside magecraft) and its Noble Phantasms. Released ones cost the Master magical energy; the rest fire on their own in a fight.
- **Saber, Artoria**: **Excalibur** (a golden torrent 64 blocks long; 120 energy), **Invisible Air** (Strike Air in a fight), **Avalon: the Everdistant Utopia** (10 seconds where nothing harms her; only when her Master has Avalon sealed inside them). With her as your Servant, a sealed Avalon heals you.
- **Archer, EMIYA**: **Unlimited Blade Works** (the swords of his hill fall on every foe within 30 blocks), **Caladbolg II** from his bow at range, and **Rho Aias** raised before his Master against volleys and strong projectiles.
- **Lancer, Cú Chulainn**: **Gáe Bolg**, both of them. The thrust strikes the heart before the blow, and only luck saves its target; the hurled one splits into spearheads. **Protection from Arrows** turns aside anything shot at him. He holds the spear in his hand.
- **Rider, Medusa**: **Bellerophon** (a white comet 50 blocks down her line), **Breaker Gorgon** (Cybele's petrifying gaze, by Mana rank), **Blood Fort Andromeda** (a crimson dome that dissolves those without Magic Resistance), and her chained nail-dagger.
- **Caster, Medea**: **Rule Breaker** (undoes magecraft and severs a Servant's contract, taking the Servant and its seals), Rain of Light at range, Atlas and Trofa up close, and **Territory Creation**: in her Master's own Workshop she makes a Temple that drains the people in it. She calls **Assassin, Sasaki Kojirou**, to a summoning circle, which becomes his gate: **Tsubame Gaeshi**, three cuts at once, costs nothing.
- **Berserker, Heracles**: **God Hand** (twelve lives; a blow that killed him once never works again; weak blows do nothing) and the axe-sword's sweep. He is drawn 1.4 times a player's size.

### Partial Access and Trance Mediumship

A magus borrows a Noble Phantasm by **Partial Access**: sneak empty-handed on a Summoning Circle with circuits open, with the hero's catalyst on a Ritual Pedestal within 4 blocks and the rite's offerings on the others (for example Excalibur: 4 diamonds and 4 glowstone dust). It can fail, which is likelier with poor circuits. If it works, a borrowed Noble Phantasm sits in your hand until its time runs out. Every Servant's Noble Phantasm has a rite. **Trance Mediumship** takes in the whole hero for 60 seconds: the same gesture with twice the first rite's offerings and three blood vials. It needs at least 50 circuits of quality 1.5 and works far less often (at most 60%). While it lasts you have the hero's parameters, its moves on your blows and one release of its Noble Phantasm. A failure, and the strain after a success, burn the circuits.

### NPC Masters

The Fifth War's Masters (Rin with Archer, Shinji with Rider through the Book of False Attendant, Illya with Berserker, Kuzuki with Caster and Kojirou, Kirei or Bazett with Lancer, Shirou with Saber) and common magi in nine looks. They pay their Servant's upkeep, order its Noble Phantasm, spend Command Spells to save it and fight in their own canon way. Spawn eggs, or `/summon fatemagecraft:npc_master ~ ~ ~ {profile:"rin"}`.

### The War

`/grailwar start` (op; `status` and `end` beside it), or the game rule `fatemagecraft:grail_war_cycle_days` (0, the default, means no War comes by itself). The War centres on the nearest Ryuudou Temple, else the nearest Church (the Overseer's), else where it was called, 160 blocks across. The Grail chooses awakened magi in the region first and marks them with Command Spells. Every other class gets an NPC Master, canon ones rarely; NPC Illya and Kuzuki are placed in their own homes when Einzbern Castle or Ryuudou Temple stands near. NPC pairs hunt their rivals. A Master who lost their Servant is sheltered at the Church. A status bar counts the Masters left. Fallen Servants go into the Lesser Grail, and when one seat stands the Grail manifests at the centre in a pillar of light.

### The taint

The game rule `fatemagecraft:grail_tainted` (on by default, as in canon) decides the Grail's state. A tainted Grail pours its **black mud**, All the World's Evils, round the centre: it burns and curses the living and dries away. The mud blackens Artoria into **Saber Alter** (Excalibur Morgan), and a tainted world admits **Avenger, Angra Mainyu** (Verg Avesta sends wounds back to their dealer). How a Grail comes to be tainted in play is not built yet; for now it is a world setting.

### The Third Magic

Heaven's Feel, three ways in: a clean Grail grants it to its player winner; a tainted Grail grants it twisted, cursed and burning; or the **Einzbern rite**, where your own homunculus is a Lesser Grail that takes in the souls of seven Servants and is offered on your consecrated circle. Its workings: the soul outlives the body (death does not take); a soul goes into a new body (a recently dead player into a Puppet Body or homunculus); and the Dress of Heaven, a toggle that keeps Od and Mana full.

### The places

**Ryuudou Temple** on Mount Enzou (forests, meadows, windswept hills): a long stone stairway up the mountain to the gate where Kojirou stands, the main hall with its Workshop Core (Caster's Temple), the bell tower and the lake. Under it is the Great Cavern with the **Greater Grail**. **Einzbern Castle** in the snowy forests: three floors in a コ round Illya's cold courtyard and flowerbed, towers, the lobby's grand stair, the wine cellar, and Illya's workshop with homunculus tanks. Both generate already historical, ready to be claimed.

### Models and the tour

Every Servant and canon Master is modelled in Blockbench (`tools/blockbench/servant_*`, `master_*`). The screenshot tour's `grail` section shows each of them, their Noble Phantasms, the rites, the War, the mud, the Third Magic and the places (`63_*` shots).

Gap-fills: every number and every rite's offerings, the Command Spell seal's look, the orders' effects, the War's centre, radius, cycle and hunting, the mud's look and reach, the Third's forms and the twisted prize, the places' layouts. Each is listed in ROADMAP.md's Grail War steps. Left out: the Fourth War, the other classes, Servants' Reality Marbles, Sakura as the Black Grail; see the ROADMAP.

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

`/magus info [player]`. The rest need op and take the target player first, e.g. `/magus craft @s learn fatemagecraft:jewel_barrier`: `reroll <player>`, `circuits <player> <n>`, `quality <player> <q>`, `origin <player> <origin>`, `element <player> add|remove <element>`, `crest <player> grant <tier> <lineage>|remove`, `od <player> fill`, `craft <player> learn|forget <id>`, `vessel <player> fill` (fills the held gem or Mystic Code). `/grailwar start|status|end` (op) starts, shows or calls off a Holy Grail War.

## Visual effects

The mod uses no vanilla particles, and the status effects it applies hide vanilla's effect swirls (their HUD icons stay). Everything goes through `vfx/MagicFx` (server side), all in HD:

- **Custom particles** (`registry/ModParticles`, `client/vfx/MagicParticle`), each with its own 64x64 sprite sheet: `circuit_spark`, `prana_mote`, `gem_shard`, `aria_glyph` (all tinted per use), `mercury_drop`, `curse_smoke`, and in place of vanilla's: `heart` (Charm), `jinx_cloud` and `ink_drop` (Jinx), `stone_chip` (Petrification), `flame_wisp` (Flame Lance), `water_drop` (Torrent).
- **Rendered effects** (`network/VfxPayload` → `client/vfx/VfxRenderer`, drawn through `SubmitCustomGeometryEvent`):
  - A magic circle under a chanting magus. Two counter-rotating rune circles last exactly as long as the chant and stop early if it's cancelled or broken.
  - The Jeweled Sword's prismatic beam, a camera-facing ribbon from the hand to the target.
  - Shockwave rings and flashes for Jewel Burst and Jewel Barrier.
- **Gandr bolt** (`client/vfx/GandrRenderer`): a tumbling 3D orb, a crimson halo and a tapering curse trail. The glow fades in over the first few blocks so it doesn't cover the caster's view.
- **Black Key** (`client/vfx/BlackKeyRenderer`): the 3D blade flies point-first along its velocity.

## Textures and models

Every texture and model is made in Blockbench (with its MCP plugin running at `http://localhost:3000/bb-mcp`; the repo's `.mcp.json` points Claude Code at it):

| Assets | Size |
|---|---|
| Gem icons, Magic Crest, grimoires, ores | 32x32 (field gems 16x16) |
| Copilot-built blocks (Runestone, Jewel Barrier, Workshop Core, Magecraft Table) | 1 px per model unit (64x256 or 128x128); the drawn circles 128x128 |
| Mob effect icons (Shadow Pinned, Crest Rejection, Severed, Taboo) | 18x18 |
| Familiars (Trimmau 256x256 entity texture), jade, Degen | 32x32 |
| Mystic Code icons, all 3D-model textures | 64x64 |
| Rendered VFX textures (magic circle, aria ring, shockwave; glow, beam; Gandr trail) | 256x256; 128x128; 128x64 |
| Particle sprites | 64x64, anti-aliased |

3D models. Round, curved and organic shapes are Blockbench meshes, exported as OBJ and loaded with NeoForge's OBJ loader (`"loader": "neoforge:obj"`). Boxy ones are Blockbench cubes with per-face UVs into a material atlas.

- The **Azoth Dagger**, **Black Key** and **Jeweled Sword Zelretch** are meshes: lens-section blades swept to a point on the sprite diagonal, lathed grips and pommels, and swept guards. Their blades' outlines are measured off the wiki's straight-on drawings ("Azoth.png", "Black keys.png"). **Volumen Hydrargyrum** is a lathed glass test tube, two thirds quicksilver, with a cork stopper. All four show their flat 64x64 icon in inventories and their 3D model everywhere else (hands, ground, item frames), through a `display_context` select in `items/*.json`.
- The **8 gems** work the same way, all in the one cut every jewel has in Ufotable's UBW jewel scenes (wiki "Rin jewel nullify.gif", "Rin jewel attacks.gif"): an oval stone with a big flat table, one ring of trapezoid crown facets and a deep pavilion. They share the `gem_oval_3d` mesh through a `#gem` texture variable, and their 32x32 icons show the same cut.
- The **Gandr bolt** is a sphere mesh, a hazy black orb.
- The **familiars** are GeckoLib models built and keyframed in Blockbench's GeckoLib format (`geckolib/models|animations/entity/familiar/`). Each is a full model with its own cubes and texture.
  - Trimmau is a full GeckoLib model (205 cubes, 256 px texture) built with the Blockbench copilot workflow from the TYPE-MOON wiki art: layered maid dress, pleated A-line skirt and apron, long silver hair on its own bone, closed-eyed face. She stands with folded hands (idle) and walks with them folded, skirt, apron and hair swaying. Source: `tools/blockbench/trimmau_rig.bbmodel`.
  - Rin's owl is a full GeckoLib model too (101 cubes, 128×256 texture), after the Deen UBW film: tan stone body and facial disc, oval eyes, small ear tufts, and broad three-segment wings of overlapping secondaries and primaries with dark tips. Idle folds the wings along the body, breathes and swivels the head; flight tilts forward and beats the spread wings, forearm and primaries trailing each stroke. Source: `tools/blockbench/amethyst_owl_rig.bbmodel`.
  - The jade bird is a full GeckoLib model (66 cubes): a low-poly violet crystal after UBW episode 12, with a diamond-section body, faceted head, swept two-part wings of ordered facet strips with jagged trailing edges, and a long tapering tail. It hovers nose-up with slow wingbeats (idle) and glides almost level with gentle beats (flight). Source: `tools/blockbench/jade_bird_rig.bbmodel`.
  - The Storch Ritter is a full GeckoLib model (36 plates and cages): a dove-shaped bird of see-through wire, every feather a pointed wire outline with spiral filigree, the body and head rounded wire cages, the tail a feather fan. Its texture is drawn by `tools/blockbench/wire_filigree.py` from the saved UV layout, transparent between the wires, and a glowmask makes the wire full-bright. It hovers on slow beats (idle) and flies nearly level. Source: `tools/blockbench/storch_ritter_rig.bbmodel`.
  - Zähre is a full GeckoLib model in the same wire style (50 plates and cages), after the UBW anime: pale blue-white, with long broad gliding wings (a scalloped covert row over long secondaries, six rooted primaries), a feather-fan tail, a small cage head and a curved ibis bill. It glides in place on almost still wings (idle) and flies on slow deep beats. Source: `tools/blockbench/zahre_rig.bbmodel`.
  - The crest worm is a full GeckoLib model (130 cubes) after the FGO Paper Moon worm: a broad pale sea-green hood over a wide dark maw with ten long ivory fangs and an inner ring set in a dark-red gum, a long slim horn, whisker tendrils, a darker teal-grey ribbed body of four plated segments, and a thin tail stalk ending in a curved fork. It stays flat on the ground: a sideways wave runs head to tail as it crawls, and its head sweeps about at rest. Source: `tools/blockbench/crest_worm_rig.bbmodel`.
  - Irisviel's wire eagle is a full GeckoLib model in the same wire style (63 plates and cages), after "Irisviel alchemy" and the Fate/Zero anime: blue-white wire, broad raptor wings of covert rows, secondaries and six rooted primaries, a feather-fan tail, cage body and head, a hooked beak, and feathered legs with talons. It glides in place on slow shallow beats (idle) and flies nearly level on slow deep beats. Source: `tools/blockbench/wire_eagle_rig.bbmodel`.
- The blocks are built with the Blockbench copilot workflow in the Java block format (arbitrary rotations, 26.3) and finished by `finish_block_model.py`; their collision shapes match:
  - **Runestone** (35 cubes, `runestone.bbmodel`): a smooth rounded dark stone, its lens profile stacked from 16-sided discs, carved on top with Tiwaz (↑) in the mode colour.
  - **Jewel Barrier** (154 cubes, `jewel_barrier.bbmodel`): the wiki's armillary sphere of steel-blue rings (front, side, two meridians and the X across the front, each ring 16 rotated segments) with the red jewel at its bottom pole, on a dark ridged goblet pedestal.
  - **Ritual Circle** (`ritual_circle.bbmodel`): one plane drawn by `ritual_circle.py` after the FGO sealing circle (outer ring, emblems on the quarters, a square through them, a script band, a pentagram), cut out and full-bright, one texture per mode.
  - **Workshop Core** (17 cubes, `workshop_core.bbmodel`): a low round dark-stone dais with the sealing circle glowing on top in its own red-pink.
  - **Magecraft Table** (71 cubes, `magecraft_table.bbmodel`): the Einzbern workshop table of UBW episode 15 ("Einzbern Workshop"): a tan cloth draping to the floor in folds, two steel trays of instruments, a lidded porcelain jar, a stoppered glass bottle, a leather case and a bandage roll.

Pipeline (in `tools/blockbench/`):

- `art.py`: procedural pixel-art designs: faceted gems, blades drawn in blade space, a mercury sphere with environment reflections, runes, magic circles, smoke and more.
- `preview_art.py`: renders every design to one preview sheet without Blockbench, for fast iteration.
- `meshes.py`: the mesh builder behind every mesh model.
  - Primitives: lathe (profiles spun about an axis), sweep (sections carried along a path with parallel-transport frames) and slab (outlines with thickness, ear-clipped).
  - UVs are at one texel density per model. Faces unwrap flat, or upright so texture rows run down the model, into their role's swatch. The designed exceptions are blade gradients, sphere reflections and eye or mouth decals.
  - Builds and exports through Blockbench's Generic Model format, then writes the OBJ, MTL and loader JSON.
- `mesh_assets.py`: the gems, blades, Volumen and Gandr meshes (`mesh_assets.py gems` or `codes`).
- `familiars.py`: the jade gem and ore, and the Degen.
- `wire_filigree.py`: the Einzbern wire birds' textures and glowmasks, drawn from each model's saved UV layout.
- Copilot workflow (the `blockbench-copilot` MCP server, sosadly/blockbench-mcp): references from the TYPE-MOON wiki, a palette sampled from them, rig and layered geometry from its generators, `compare_reference`, `audit_complexity` and `check_rig` gates, cel texturing, generated and measured animations, and your review in the MCP Copilot panel at each milestone. Exported with the GeckoLib plugin's exporters. Used for every familiar. References come from the TYPE-MOON wiki, including its anime screenshots (File pages).
- `build_assets.py`: Blockbench paints every texture with its own brush (HD ones over 32x32 go in as one image import, since a brush call per colour would run to thousands), exports them into the mod and checks each pixel against the design. It then builds the item 3D models from cubes, exports them with the Java block codec, and writes the item definitions and particle sprite lists. `build_assets.py textures` or `build_assets.py models` runs one half; `build_assets.py textures:item/grimoire,mob_effect` repaints only the paths with those prefixes (into a separate `.bbmodel`).
- `finish_block_model.py`: turns a copilot block export into the mod's model and texture (the `#gem` mode variable on named parts, full-bright parts, cutout).
- `ritual_circle.py`: draws the sealing circle for the Ritual Circle (one per mode) and the Workshop Core.
- `bb_client.py`: a small MCP client for Blockbench. Vanilla bases (stone, deepslate, dark oak) are read from the Minecraft jar the Gradle build downloads; run any `gradlew` task once first.
- The `*.bbmodel` files are the editable Blockbench sources.
- `audit_obj.py`: the same UV audit for the OBJ meshes (image pixels per model unit along every edge), skipping declared designed mappings by object name.
- `audit_models.py`: UV audit of every exported model, following blockbench-texturing's UV-scale guidance. It measures pixels per model unit along U and V for every face, and reports distorted, off-scale or collapsed faces. Deliberate mappings are listed as declared exceptions with reasons: blade cross-section gradients, and sphere slices that sample their own height band.
- `audit_visual.py`: rebuilds each model in Blockbench and renders perspective, north, east and top views. It renders them again with an orientation-coded checker swapped in, writing contact sheets to `tools/blockbench/audit/`.

Canon references come from the [TYPE-MOON wiki](https://typemoon.fandom.com/wiki/Fate_series):
- **Azoth Sword** (wiki "Azoth.png"): a white-to-violet blade with a dark plate engraved in red at its base, an olive braided grip whose wrap climbs over the blade, a dark guard with round end discs, and the red jewel carved "AZOTH" in a dark cup.
- **Black Key** (wiki "Black keys.png"): a needle blade with a centre ridge, a single straight crimson guard carved with black script, and a ringed crimson grip with no pommel.
- **Volumen Hydrargyrum:** the test tube Kayneth carries it in in the Fate/Zero anime (ep. 7) and his FGO Craft Essence (the novels use a porcelain vase); the cork stopper is assumed.
- **Jeweled Sword Zelretch** (FGO Craft Essence, Ufotable UBW art): a faceted prismatic crystal blade set in a rough cluster of dark crystal, on a slender dark steel grip with a flared pommel.
- **Gandr:** "a hazy black orb".
- **Grimoire:** a heavy clasped codex in oxblood leather with brass corners (after Caster's spellbook in Fate/Zero); written tomes carry a gold magic circle.

The screenshot tour (`tools/screenshots/run_tour.py`, 43 shots) covers the HUD, chant circle, items, blocks, 3D items in hand and on the ground, a Black Key in flight, Gandr, the beam, a jewel burst, grimoires in hand, the lineage screen, the Workshop core, a Runestone in each mode, a Jewel Barrier and a Ritual Circle, a Flame Lance, the Origin effect icons, every familiar, a view shared through the owl, the circuits on the arm, the Mystic Eye ritual with Rodin, open and closed Mystic Eyes, seven eyes' effects on a villager, the Mystic Eye Killers worn in each style, and the Rail Zeppelin.

## Testing

Three automated layers, none of which needs anyone at the keyboard:

| Layer | Command | Covers |
|---|---|---|
| Game tests | `./gradlew runGameTestServer` | 84 in-world tests with mock players: chant timing, crests, costs, every craft, guard windows, beam pulses, real click/damage paths, grimoire study and writing, founding, engraving, refining, splitting, preservation, graft rejection, all three field modes, field upkeep, the Workshop bonuses, every Origin craft and passive, Origin Awakening, all six elemental crafts, and every familiar (upkeep and starving, orders, sense sharing, jewel familiars, Engel Lied and the Degen, guards defending, crest worms absorbing, binding a bat, Trimmau worn and dismissed, Shape ist Leben). Expect `All 84 required tests passed`. A single test runs with `-Pfate_tests=fatemagecraft:<name>`. |
| Headless server | `python tools/rcon/run_scenarios.py` | Starts the `headlessServer` run (`run-server/`, fresh flat world), plays `tools/rcon/scenarios.json` over RCON: Gandr and Black Key projectiles, Reinforced armour, Projection fading on the ground, ore loot, ancient grimoires in dungeon chests, block drops for the table, stone and core, jade ore, and a masterless familiar coming apart. Filters: `run_scenarios.py gandr`; `--keep-world`; `--attach` to an already running server. |
| Screenshot tour | `python tools/screenshots/run_tour.py` | Starts the `screenshotTour` client (`run-screenshots/`), which builds a flat creative world, plays a scripted tour and quits. 43 shots land in `run-screenshots/screenshots/tour_*.png`: HUD, circuits, chanting, every item texture, creative tab, Gandr machine gun, Tracing, Zelretch beam, Volumen, jewel burst, grimoires, the lineage screen, the Workshop and the field anchors, a Flame Lance, the Origin effects, the familiars, the owl's eyes, the circuits on the arm, Mystic Eyes and the Rail Zeppelin. A game window shows for about a minute. |
| Part of the tour | `python tools/screenshots/run_tour.py church lair` | Plays only the named sections (the `section("...")` names in `ScreenshotTour`; the structures are `zeppelin`, `ubw`, `hill`, `church`, `lair`, `clock_tower`, `albion`, `branch`, `matou`) after the setup. `terrain` plays in a normal world instead and looks at each overworld structure where it generated naturally, from two opposite corners, in well under a minute, and lists the shots it made. Same as `./gradlew runScreenshotTour -Pfate_tour=church,lair`. |

All three need `JAVA_HOME` pointing at a JDK 25. The runners are plain Python 3 (standard library only). `run-server/` and `run-screenshots/` are separate from `run/`, so your own worlds and options are never touched.

The repo lives in OneDrive on the main dev machine, and OneDrive turns generated files into cloud placeholders Gradle cannot read. Set `fate_out_dir` in `~/.gradle/gradle.properties` (e.g. `fate_out_dir=C:/Users/you/FATE-dev`) and `build/`, `run/`, `run-server/` and `run-screenshots/` all live there instead; the runners read the same setting. Without it they stay in the repo, and the runners delete `build/classes` and `build/resources` before each run.

## Build

```bash
JAVA_HOME=/path/to/jdk25 ./gradlew build
```
