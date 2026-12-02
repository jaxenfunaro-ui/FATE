# Fate: Magecraft — full audit (December 2026)

Audited at commit `c40b482` (Phases 1–10, 177 Java files, about 20.8k lines; 357 JSON files; 164 textures). Every Java file was read by one of eight area reviews (core, magecraft, items, fields and familiars, Mystic Eyes, projection, Church and vampires, client). The top findings were then checked against the code and the decompiled 26.3 / NeoForge sources, and many were reproduced on a real server.

## How it was tested

| Check | Before | After |
|---|---|---|
| `./gradlew build` | clean | clean |
| `./gradlew runGameTestServer` | 2–3 of 83 tests failed per run, a different set each time | all 84 pass, 3 runs in a row (8 earlier runs during the fix also clean) |
| `python tools/rcon/run_scenarios.py` (headless server) | 10/10 | 10/10 |
| Screenshot tour (real client, software Vulkan) | 65/65 shots; no model, shader or atlas errors | not re-run |
| Normal world, seed 20261201 | all four structures locate and generate; one priest and one Executor per church; lair lord at 160 HP; one Rodin per train | — |
| Loot, live server | malachite from every copper ore; no Fortune on gem ores | malachite 8 of 300 rolls (3%); ruby ore with Fortune III drops 1–4 |

The game tests can now run one at a time (`-Pfate_tests=fatemagecraft:<name>`). Before, a lone test could never start, because its surrounding chunks never began ticking.

## Fixed in this audit

**Critical**
- **Multiplayer clients disconnected or crashed near Bounded Fields and Workshop Cores.** `FieldRegistry.remove` called `remove()` on the immutable `Set.of()`. Clients never register fields, so unloading a chunk with an anchor or core, or breaking one, threw. Single-player hid it.
- **Stacked gems.** Od infusion charged a whole stack (up to 16 gems) for the Od of one. Inscription at the table did the same for one inscription cost, and pouring a stack into a field drained every gem for the credit of one. All three now require a single gem.
- **Projected copies became permanent real items:**
  - two hollow copies repaired in the crafting grid;
  - a traced copy's enchantments moved onto a real item at the anvil;
  - copies ground for XP.

  The anvil and grindstone now refuse projections, anything crafted from a projection is itself a projection, and projected items cannot found a lineage or become Zähre.
- **Mystic Eye lids could crash every client rendering a player** who was re-added with the same entity id (respawn, leaving and re-entering range): the lid openness left 0..1 and indexed past an array. It is now clamped.
- **Loot tables used pre-26.3 keys (`functions`, `conditions`), which the game ignores:**
  - malachite dropped from every copper ore instead of 3%;
  - the Rail Zeppelin chest's 30% eye roll and emerald counts didn't apply;
  - Fortune didn't work on the eight gem ores.

**High**
- **Spectators and dead players could open circuits, chant, cast and use Mystic Eyes**, and a dead player's open eyes kept working from the corpse. Every client-to-server handler now requires a living, non-spectating player, and dying or spectating closes the circuits, the chant, queued Gandr bolts and the eyes.
- **Blood drinking paid out on every click**, whether or not the bite landed: PvP-protected players, creative players and armour stands all counted, so Rank VI took seconds. Blood now comes only from a bite that lands, which also limits bites to vanilla's 10-tick rhythm.
- **Black Keys applied their pin, Purified, burial rite and Iron Plate shove even when the hit was refused.** That bypassed PvP-off, the Ash Lock and invulnerability frames.
- **Mystic Eyes could be used for free by blinking**: Od was charged at the end of each second, so reopening within 19 ticks never paid. It is now charged at the start of each second.
- **Gaze eyes ignored PvP and teams.** Flame set PvP-protected players on fire, and fire damage has no attacker, so it could kill them.
- **The Volumen Hydrargyrum:**
  - blocked spells and explosions; it now stops only blows and projectiles, as documented;
  - charged a flat 6 Od per projectile and deleted the projectile, including other players' tridents.
- **Volumen duplication:** Trimmau's death dropped one Volumen, and she could drop a second while her death animation played.
- **Worn Trimmau:**
  - she fell through the world when her wearer died or teleported, and the Volumen was lost in the void;
  - her hitbox sat on the wearer, so the wearer's crosshair always hit her and they couldn't mine, attack or place blocks.
- **Alarm fields never rang the owner's bell.** `gameTime - Long.MIN_VALUE` overflowed negative.
- **Familiar Binding accepted any non-hostile mob**: other players' pets, villagers, golems, the Priest and Rodin. FOLLOW then teleported them to the binder. Binding is now limited to animals that aren't someone else's pet.
- **Magic Crest Preservation ran after the vampire death handler**, so a magus the crest saved was still turned, or raised as the Dead.
- **Overedge never ended**: +4 damage and +1 reach stayed on Kanshou and Bakuya permanently after one Reinforcement.
- **The armory recorded a new "blade" every half-second while an Azoth Dagger was infused**, filling all 256 slots for good. Volatile components are no longer part of a blade's identity.
- **Spells counted as melee** for Reinforcement's damage bonus, the Consumption passive, Death Perception's triple damage and the Ash Lock's +5 (the spells name the caster as the direct source). These now require a real blow.

**Medium and low**
- **Velocity changes never reached the affected player** (`needsSync` only reaches other clients in 26.3): Shadow Pinned, Stillness, Earthen Bind, Jewel Burst, the Temple wall and the jump lock. Shadow Pinned also now takes all movement and jump, so it pins instead of slowing.
- **A failed Spiritual Surgery burst the cut diamond.**
- **Ritual Pedestal items were deleted** when the block was blown up or replaced by a command.
- **Gem and Black Key cooldowns landed on `minecraft:air`** when the stack emptied.
- **Sneak-throwing with exactly two Black Keys** threw one and used up both.
- **A death could keep the previous Od and Mana**: the reset could run before NeoForge's attachment copy.
- **Closing circuits mid-chant** left the chant circle spinning for everyone nearby.
- **The Origin/Element ritual and `/magus element add`** didn't teach the new craft until the next login.
- **Animations were frozen:** HUD, Od pulse, arm-glow shimmer and overheat flicker (float precision of epoch milliseconds).
- **A server could send VFX payloads** large or long enough to hang a client. Payload values are now bounded on the client.
- **Flaky game tests:**
  - chunks around a test plot never ticked;
  - test players could randomly roll Sword and Trace;
  - two tests scheduled steps unsafely;
  - one test was passing only because its zombie took fall damage.

`gametest/ModGameTests#auditRegressions` covers the stacked gems, blood drinking, the Volumen's damage types, Overedge, and projected crest Cores.

## Open findings (not fixed)

These need a design decision, a bigger change, or a client to test against. Each line names the place to look.

**Needs a decision**
- **Traced copies never fade.** The README said 2 min × Mystery (it now matches the code); the Phase 9 commits say they stay until broken or dismissed. They can be handed to other players through chests, item frames and thrown Kanshou (`Projected.NEVER`).
- **Mystic Codes are projectable.** The Azoth Dagger and Jeweled Sword are in `#minecraft:swords`. A projected Zelretch replica works and refills Mana; a traced one is permanent.
- **Petrification kills anything**, bosses included (`Float.MAX_VALUE`). Enchantment thralls have no cap or type filter.
- **Rodin and the Priest are one-shot:**
  - neither restocks;
  - zombies and raiders target both, nothing defends them, and nothing respawns them.
- **There is no cure for vampirism**, and the README doesn't say so.
- **The ritual turns a player straight to Rank VI.** The rank table says Rank VI needs 360 blood drunk and no living sire.
- **The Baptism Rite** does 6 × Mystery to every undead within 8 blocks, through walls, for no prana. The README says it "barely touches" the walking dead.
- **Milk clears** Crest Rejection, Eye Rejection, Severed and Taboo.
- **`/magus info <player>` is open to every player** and shows another player's full state.

**Bugs left open**
- **Default key conflicts:** G (chant) and L (share senses) collide with vanilla 26.3's Quick Actions (G) and Advancements (L).
- **The Magecraft Table screen lists only the first 7 crafts**, with no scrolling. Crafts learnt later can never be engraved or written (`MagecraftTableScreen.MAX_ROWS`).
- **Cut Eye can't cut a ruby (Flame eye):** a ruby in hand takes the gem branch and never opens the screen (`MagecraftTableBlock.useItemOn`).
- **The lair's cellar is sealed:**
  - the hall's floor layer covers the ladder;
  - the four Dead spawn inside the floor (`LairPiece`, hall box at y 0).

  Reported at high confidence for the layout, but not checked in a world.
- **Six Rail Zeppelin sleeper beds can't be used**, and every north/south facing in the train is reversed (`RailZeppelinPiece`).
- **`beard_thin` terrain adaptation is computed at y 64**, not at the structure's real height, for all four structures (pieces are created at y 64 and moved later). The Rail Zeppelin also does no terrain or biome check along its 122-block length.
- **Rho Aias, Unlimited Blade Works and Temple charge their cost before checking they can work** (blade count, Tracing, an empty hand, four Black Keys).
- **Craft side effects ignore whether the damage was allowed** (PvP off, Nothingness):
  - Imaginary Shadow's Wither and Flame Lance's fire;
  - Origin Bullet closing circuits.

  Area crafts also hit the caster's own familiars, pets and mount.
- **The Volumen and Trimmau lose their stored Od and name on reprogramming.** A projected Degen is refused, but the Degen bypasses Engel Lied's replace, so the Zähre count can grow.
- **Familiar caps only count familiars loaded within 96 blocks.** Order cycling reads an arbitrary first familiar, so scouts may never be recalled. Familiars re-path almost every tick.
- **A starved Bounded Field flickers back on every few seconds** and re-notifies its owner, instead of going dormant.
- **Charm, Illusion, Compulsion, Enchantment and People-Clearing don't affect brain-driven mobs** (piglins, hoglins, wardens, breezes, creakings): `setTarget` doesn't clear their `ATTACK_TARGET` memory.
- **Client memory:**
  - circuit glow textures (about 12 MB each) are created per player seen and never freed (`CircuitArmGlow.LAYERS`);
  - eye face textures (about 51 MB, bounded) are painted on the render thread.
- **Network traffic:**
  - the full MagusData is sent 4 times a second while anything changes, and carries the live mutable object across threads;
  - the armory (up to 256 stacks) and vampire state go to every tracking client;
  - client-to-server payloads have no rate limit;
  - `MagicFx.stream` sends one packet per particle.
- **Static per-player maps are not cleared on server stop:** `LineageService.OPEN_TABLES`, `UnlimitedBladeWorks.LAST_VOLLEY`, `RealityMarbleEntity.MARBLES`, `RhoAiasEntity.HELD`, `EyeService` thralls and the `ManaDensity` chunk cache. In single-player, a marble open at Save & Quit can stay "open" in the next world.
- **Missing assets:**
  - item textures for the Ash Lock, the Vial of Black Blood and the Executor's Vestments;
  - effect icons for Purified and Excarnation;
  - no loot tables for any mob;
  - the Ritual Circle is in no mineable tag.
- **README out of date:**
  - it has no Phase 9 section;
  - the grimoire chest chance is now 60%, not 56%;
  - church biomes include taiga, and lair biomes include forest;
  - the "empty hand" rule for opening the table no longer holds;

## Notes for running the client headless

The screenshot tour runs in a Linux container without a GPU. It needs three settings:
- `earlyWindowControl = false` in `run-screenshots/config/fml.toml`;
- `VK_ICD_FILENAMES` pointing at a Vulkan software driver (lavapipe), so the game falls back from OpenGL to Vulkan;
- `onboardAccessibility:false` in `run-screenshots/options.txt`, because a fresh game directory shows the accessibility onboarding screen and the tour waits for the title screen forever.
