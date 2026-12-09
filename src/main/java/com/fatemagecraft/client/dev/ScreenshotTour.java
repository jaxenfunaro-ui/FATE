package com.fatemagecraft.client.dev;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.network.ChantPayload;
import com.fatemagecraft.network.ToggleCircuitsPayload;
import com.fatemagecraft.registry.ModCreativeTabs;
import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Dev-only scripted play-through that saves screenshots and quits, so visual checks need no one
 * at the keyboard. Enabled only by {@code -Dfatemagecraft.screenshotTour=true}, which the
 * {@code runScreenshotTour} Gradle task sets (game directory {@code run-screenshots/}).
 *
 * <p>From the title screen it creates a fresh flat creative world, then runs {@link #script()}: a
 * list of steps, each after a delay in ticks. Commands run on the integrated server as the console
 * (full permission). Shots land in {@code run-screenshots/screenshots/tour_*.png}, and a
 * {@code tour_done.txt} marker is written when the tour finishes.
 */
public final class ScreenshotTour {
    private ScreenshotTour() {}

    public static final String PROPERTY = "fatemagecraft.screenshotTour";
    private static final Logger LOG = LogUtils.getLogger();

    /** One step of the tour, tagged with the section the script was in when it was added. */
    private record Step(int delay, Runnable action, String section) {
        Step(int delay, Runnable action) { this(delay, action, current); }
    }

    /**
     * The sections to play, from {@code -Dfatemagecraft.tourOnly=church,lair} (the Gradle property
     * {@code fate_tour}); empty plays the whole tour. Setup and the finish always run.
     */
    public static final String ONLY = "fatemagecraft.tourOnly";
    private static String current = "setup";

    private static void section(String name) { current = name; }

    /** {@code -Dfatemagecraft.tourWorld=normal} (Gradle {@code fate_tour_world}): a normal world, for the terrain section. */
    private static final boolean NORMAL_WORLD = "normal".equals(System.getProperty("fatemagecraft.tourWorld"));

    private static boolean worldRequested;
    private static List<Step> steps;
    private static int index;
    private static int wait;
    private static int settleTicks;

    public static boolean enabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    public static void register() {
        if (!enabled()) return;
        LOG.info("[{}] screenshot tour enabled", FateMagecraft.MOD_ID);
        NeoForge.EVENT_BUS.addListener(ScreenshotTour::onTick);
        NeoForge.EVENT_BUS.addListener(ScreenshotTour::onFrame);
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!worldRequested) {
            if (mc.gui.screen() instanceof TitleScreen) createWorld(mc);
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (steps == null) {
            // Let chunks load and the first sync arrive before touching anything.
            if (++settleTicks < 60) return;
            steps = script();
            String only = System.getProperty(ONLY, "");
            if (!only.isBlank()) {
                var keep = java.util.Set.of(only.split(","));
                steps = steps.stream().filter(st -> st.section().equals("setup") || st.section().equals("done") || keep.contains(st.section())).toList();
                LOG.info("[{}] tour limited to {}", FateMagecraft.MOD_ID, keep);
            }
            index = 0;
            wait = 0;
        }
        if (index >= steps.size()) return;
        if (wait-- > 0) return;
        Step step = steps.get(index++);
        try {
            step.action().run();
        } catch (RuntimeException e) {
            LOG.error("[{}] tour step {} failed", FateMagecraft.MOD_ID, index, e);
        }
        wait = index < steps.size() ? steps.get(index).delay() : 0;
    }

    private static void createWorld(Minecraft mc) {
        worldRequested = true;
        mc.options.pauseOnLostFocus = false; // the window may not have focus while the tour runs
        mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
        mc.options.tutorialStep = TutorialSteps.NONE; // no "Move with WASD" toast
        var settings = new LevelSettings("Fate Tour", GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("fate-tour-" + System.currentTimeMillis(), settings,
                new WorldOptions(20261128L, NORMAL_WORLD, false),
                // Classic flat: bedrock, dirt, grass with the surface at y = -61. (The "test" preset is
                // 67 layers of sandstone, which would bury a player standing at y = -60.)
                // -Pfate_tour_world=normal: real terrain instead, for the terrain section
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(NORMAL_WORLD ? WorldPresets.NORMAL : WorldPresets.FLAT)
                        .value().createWorldDimensions(),
                new TitleScreen());
    }

    // =====================================================================================
    // The tour
    // =====================================================================================

    private static List<Step> script() {
        List<Step> s = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();

        // ---- setup: a quiet stage at noon, a known magus, items in the hotbar ----
        section("setup");
        s.add(new Step(0, () -> {
            cmd("gamerule send_command_feedback false");
            cmd("time set 6000");
            cmd("gamerule advance_time false");
            cmd("weather clear");
            cmd("tp @p 0.5 -60 0.5 0 12");
            cmd("magus circuits @p 30");
            cmd("magus quality @p 1.2");
            cmd("clear @p");
            give("fatemagecraft:cut_quartz", "fatemagecraft:cut_amethyst", "fatemagecraft:topaz",
                    "fatemagecraft:cut_emerald", "fatemagecraft:sapphire",
                    "fatemagecraft:ruby[fatemagecraft:jewel_charge={stored_od:400}]",
                    "fatemagecraft:cut_diamond[fatemagecraft:jewel_charge={stored_od:1000}]",
                    "fatemagecraft:magecraft_table", "fatemagecraft:black_key 16");
            mc.player.getInventory().setSelectedSlot(8);
        }));
        s.add(shot(40, "01_hud_idle_hotbar"));

        // ---- circuits open, seen from behind ----
        section("circuits");
        s.add(new Step(2, () -> {
            send(ToggleCircuitsPayload.INSTANCE);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        s.add(shot(60, "02_circuits_open"));

        // ---- Full Aria of Reinforcement: mid-chant, then the result ----
        section("aria");
        s.add(new Step(2, () -> {
            send(new ChantPayload(ChantPayload.Action.NEXT_ARIA)); // Single-Line → Full Aria
            send(new ChantPayload(ChantPayload.Action.TOGGLE));
        }));
        s.add(shot(50, "03_full_aria_chanting"));
        s.add(shot(70, "04_reinforced_body"));

        // ---- every item: survival inventory, then the creative tab ----
        section("items");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("gamemode survival @p");
            give("fatemagecraft:magic_crest", "fatemagecraft:azoth_dagger", "fatemagecraft:jeweled_sword_zelretch",
                    "fatemagecraft:volumen_hydrargyrum", "fatemagecraft:ruby_ore", "fatemagecraft:deepslate_ruby_ore",
                    "fatemagecraft:sapphire_ore", "fatemagecraft:deepslate_sapphire_ore", "fatemagecraft:topaz_ore",
                    "fatemagecraft:deepslate_topaz_ore");
        }));
        s.add(new Step(10, () -> mc.gui.setScreen(new InventoryScreen(mc.player))));
        s.add(shot(10, "05_inventory_all_items"));
        s.add(new Step(2, () -> {
            mc.gui.setScreen(null);
            cmd("gamemode creative @p");
        }));
        s.add(new Step(10, () -> {
            selectCreativeTab(ModCreativeTabs.MAGECRAFT.get());
            mc.gui.setScreen(new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true));
        }));
        s.add(shot(10, "06_creative_tab"));

        // ---- Gandr machine gun at a pig ----
        section("gandr");
        s.add(new Step(2, () -> {
            mc.gui.setScreen(null);
            cmd("clear @p");
            cmd("summon pig 0.5 -60 7.5 {NoAI:1b}");
            cmd("tp @p 0.5 -60 0.5 0 9");
            cmd("magus circuits @p 60");
            mc.player.getInventory().setSelectedSlot(0);
            send(new ChantPayload(ChantPayload.Action.NEXT_CRAFT)); // Reinforcement → Projection
            send(new ChantPayload(ChantPayload.Action.NEXT_CRAFT)); // → Gandr
            send(new ChantPayload(ChantPayload.Action.NEXT_ARIA));  // Full Aria → Single-Action
        }));
        s.add(new Step(10, () -> send(new ChantPayload(ChantPayload.Action.TOGGLE))));
        s.add(shot(14, "07_gandr_machine_gun"));

        // ---- Tracing an enchanted blade from the off-hand ----
        section("tracing");
        s.add(new Step(30, () -> {
            cmd("kill @e[type=pig]");
            cmd("magus element @p add sword");
            cmd("item replace entity @p weapon.offhand with minecraft:diamond_sword[enchantments={sharpness:3}]");
            cmd("tp @p 0.5 -60 0.5 0 20");
            send(new ChantPayload(ChantPayload.Action.NEXT_CRAFT)); // Gandr → Reinforcement
            send(new ChantPayload(ChantPayload.Action.NEXT_CRAFT)); // → Projection
        }));
        s.add(new Step(10, () -> send(new ChantPayload(ChantPayload.Action.TOGGLE))));
        s.add(shot(20, "08_traced_sword"));

        // ---- Jeweled Sword Zelretch beam (hold use) ----
        section("zelretch");
        s.add(new Step(2, () -> {
            cmd("item replace entity @p weapon.offhand with air");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:jeweled_sword_zelretch");
            cmd("tp @p 0.5 -60 0.5 0 0");
        }));
        s.add(new Step(10, () -> mc.options.keyUse.setDown(true)));
        s.add(shot(20, "09_zelretch_beam"));
        s.add(new Step(2, () -> mc.options.keyUse.setDown(false)));

        // ---- Volumen Hydrargyrum on Auto-Guard, orbiting ----
        section("volumen");
        s.add(new Step(10, () -> {
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:volumen_hydrargyrum[fatemagecraft:mystic_code={stored_od:800,active:1b,mode:1}]");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(30, "10_volumen_guard"));

        // ---- Jewel discharge: a charged Ruby thrown at a zombie ----
        section("jewel");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("summon zombie 0.5 -60 6.5 {NoAI:1b}");
            cmd("tp @p 0.5 -60 0.5 0 10");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:ruby[fatemagecraft:jewel_charge={stored_od:400}]");
        }));
        s.add(new Step(10, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)));
        s.add(shot(3, "11_jewel_burst"));

        // ---- blocks in the world: the Magecraft Table and all six ores ----
        section("blocks");
        s.add(new Step(40, () -> {
            cmd("kill @e[type=!player]");
            cmd("item replace entity @p weapon.mainhand with air");
            cmd("setblock 0 -60 4 fatemagecraft:magecraft_table");
            cmd("setblock -3 -60 5 fatemagecraft:ruby_ore");
            cmd("setblock -3 -59 5 fatemagecraft:deepslate_ruby_ore");
            cmd("setblock 3 -60 5 fatemagecraft:sapphire_ore");
            cmd("setblock 3 -59 5 fatemagecraft:deepslate_sapphire_ore");
            cmd("setblock -1 -60 7 fatemagecraft:topaz_ore");
            cmd("setblock 1 -60 7 fatemagecraft:deepslate_topaz_ore");
            cmd("tp @p 0.5 -58.6 0.5 0 28");
        }));
        s.add(shot(30, "12_blocks"));

        // ---- 3D Mystic Codes in hand (first person, then third person) ----
        section("codes");
        s.add(new Step(2, () -> {
            cmd("tp @p 0.5 -60 0.5 0 10");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:jeweled_sword_zelretch");
            cmd("item replace entity @p weapon.offhand with fatemagecraft:azoth_dagger");
        }));
        s.add(shot(20, "13_held_codes_first_person"));
        s.add(new Step(2, () -> {
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:black_key");
            cmd("item replace entity @p weapon.offhand with fatemagecraft:volumen_hydrargyrum");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(20, "14_held_codes_third_person"));

        // ---- dropped gems and codes as 3D items on the ground ----
        section("dropped");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("item replace entity @p weapon.offhand with air");
            cmd("tp @p 0.5 -60 0.5 0 40");
            String[] drops = {"cut_quartz", "cut_diamond", "cut_amethyst", "cut_emerald", "ruby", "sapphire", "topaz",
                    "azoth_dagger", "volumen_hydrargyrum"};
            for (int i = 0; i < drops.length; i++) {
                double x = -1.6 + (i % 5) * 0.8, z = 2.2 + (i / 5) * 0.9;
                cmd("summon item " + x + " -60 " + z + " {PickupDelay:32767s,Age:-32768s,NoGravity:1b,Item:{id:\"fatemagecraft:" + drops[i] + "\",count:1}}");
            }
        }));
        s.add(shot(30, "15_dropped_3d_items"));

        // ---- a Black Key in flight, point first ----
        section("black_key");
        s.add(new Step(2, () -> {
            cmd("kill @e[type=item]");
            cmd("tp @p 0.5 -60 0.5 90 5");
            cmd("summon fatemagecraft:black_key -2 -58.6 2.5 {Motion:[0.0,0.0,-0.08],NoGravity:1b}");
        }));
        s.add(shot(6, "16_black_key_flight"));

        // ---- Phase 4: grimoires in hand, then the Magecraft Table's lineage screen ----
        section("grimoires");
        s.add(new Step(10, () -> {
            cmd("tp @p 0.5 -60 0.5 0 10");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:grimoire[fatemagecraft:grimoire={craft:\"fatemagecraft:gandr\",ancient:true}]");
            cmd("item replace entity @p weapon.offhand with fatemagecraft:grimoire");
        }));
        s.add(shot(20, "17_grimoires"));
        s.add(new Step(4, () -> {
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayers().getFirst();
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                for (var c : java.util.List.of(com.fatemagecraft.registry.ModMagecraft.REINFORCEMENT, com.fatemagecraft.registry.ModMagecraft.PROJECTION,
                        com.fatemagecraft.registry.ModMagecraft.GANDR, com.fatemagecraft.registry.ModMagecraft.JEWEL_BURST))
                    d.learn(c.getId());
                d.setCrest(new com.fatemagecraft.magus.MagicCrest(4, "Tohsaka", java.util.List.of(
                        com.fatemagecraft.registry.ModMagecraft.GANDR.getId(), com.fatemagecraft.registry.ModMagecraft.JEWEL_HEALING.getId()), 260));
                d.setBloodline("Tohsaka");
                sp.giveExperienceLevels(12);
                com.fatemagecraft.network.MagusSync.sendNow(sp);
            });
        }));
        s.add(new Step(10, () -> mc.gui.setScreen(new com.fatemagecraft.client.screen.MagecraftTableScreen())));
        s.add(shot(10, "18_lineage_table_screen"));
        s.add(new Step(2, () -> mc.gui.setScreen(null)));

        // ---- Phase 5: a Workshop core and the three field anchors (runestones in each mode) ----
        section("workshop");
        s.add(new Step(10, () -> {
            cmd("item replace entity @p weapon.mainhand with air");
            cmd("item replace entity @p weapon.offhand with air");
            cmd("fill -4 -60 3 4 -58 8 air");
            cmd("setblock 0 -60 5 fatemagecraft:workshop_core");
            String[] modes = {"off", "alarm", "repel", "conceal"};
            for (int i = 0; i < modes.length; i++)
                cmd("setblock " + (-3 + i * 2) + " -60 3 fatemagecraft:bounded_field_stone[mode=" + modes[i] + "]");
            cmd("setblock -2 -60 6 fatemagecraft:jewel_barrier[mode=alarm]");
            cmd("setblock 2 -60 6 fatemagecraft:ritual_circle[mode=conceal]");
            cmd("tp @p 0.5 -59.2 -0.8 0 30");
        }));
        s.add(shot(30, "19_workshop_and_fields"));

        // ---- Phase 6: a Flame Lance, then the Origin effects in the inventory ----
        section("flame");
        s.add(new Step(10, () -> {
            cmd("fill -4 -60 3 4 -58 8 air");
            cmd("summon pig 0.5 -60 6.5 {NoAI:1b,Tags:[\"lance\"]}");
            cmd("summon pig 0.5 -60 9.5 {NoAI:1b,Tags:[\"lance\"]}");
            cmd("tp @p 0.5 -60 0.5 0 5");
        }));
        s.add(new Step(6, () -> {
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayers().getFirst();
                com.fatemagecraft.registry.ModMagecraft.FLAME_LANCE.get().perform(sp, sp.level(),
                        com.fatemagecraft.registry.ModAttachments.get(sp), 2f);
            });
        }));
        s.add(shot(2, "20_flame_lance"));
        s.add(new Step(30, () -> {
            cmd("kill @e[tag=lance]");
            cmd("effect give @p fatemagecraft:severed 60");
            cmd("effect give @p fatemagecraft:taboo 60");
            cmd("effect give @p fatemagecraft:crest_rejection 60");
            cmd("effect give @p fatemagecraft:shadow_pinned 60");
            cmd("gamemode survival @p");
        }));
        s.add(new Step(10, () -> {
            mc.gui.setScreen(new InventoryScreen(mc.player));
        }));
        s.add(shot(10, "21_origin_effects"));

        // ---- Phase 7: the familiars, held still in a line; then Trimmau; then the owl's eyes ----
        section("familiars");
        s.add(new Step(4, () -> {
            mc.gui.setScreen(null);
            cmd("effect clear @p");
            cmd("gamemode creative @p");
            cmd("kill @e[type=!player]");
            cmd("tp @p 0.5 -60 -3.5 0 12");
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayers().getFirst();
                var kinds = com.fatemagecraft.familiar.FamiliarKind.values();
                for (int i = 0; i < kinds.length; i++) {
                    var at = new net.minecraft.world.phys.Vec3(-4.5 + i * 1.5, -60 + (kinds[i].flying ? 1.2 : 0), 2.5);
                    var f = com.fatemagecraft.familiar.FamiliarEntity.spawn(sp.level(),
                            com.fatemagecraft.familiar.FamiliarTypes.of(kinds[i]), sp, at);
                    f.setOrder(com.fatemagecraft.familiar.FamiliarEntity.Order.STAY, at);
                    f.setYRot(180); f.yBodyRot = 180; f.yHeadRot = 180;
                }
            });
        }));
        s.add(shot(40, "22_familiars"));
        s.add(new Step(2, () -> cmd("tp @p 2.5 -60 -0.2 0 15")));
        s.add(shot(20, "23_trimmau"));
        s.add(new Step(2, () -> {
            var owl = mc.level.getEntitiesOfClass(com.fatemagecraft.familiar.FamiliarEntity.class,
                    mc.player.getBoundingBox().inflate(20), f -> f.kind() == com.fatemagecraft.familiar.FamiliarKind.AMETHYST_OWL);
            if (!owl.isEmpty()) {
                var o = owl.getFirst();
                var server = mc.getSingleplayerServer();
                int id = o.getId();
                server.execute(() -> {   // turn the owl back toward the line so its view shows the familiars
                    var so = server.overworld().getEntity(id);
                    if (so instanceof com.fatemagecraft.familiar.FamiliarEntity f) {
                        f.setOrder(com.fatemagecraft.familiar.FamiliarEntity.Order.STAY, f.position().add(0.01, 0, 0));
                        f.setYRot(-90); f.yBodyRot = -90; f.yHeadRot = -90; f.setXRot(10);
                    }
                });
                mc.setCameraEntity(o);
            }
        }));
        s.add(shot(10, "24_owl_senses"));
        s.add(new Step(2, () -> {
            mc.setCameraEntity(mc.player);
            cmd("kill @e[type=!player]");
        }));
        s.add(new Step(2, () -> {
            mc.gui.setScreen(null);
            cmd("effect clear @p");
            cmd("gamemode creative @p");
        }));

        // ---- your own circuits on the bare arm, first person: idle, mid-chant, overheating ----
        section("arm");
        s.add(new Step(2, () -> {
            cmd("clear @p");
            cmd("tp @p 0.5 -60 0.5 0 10");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (!com.fatemagecraft.registry.ModAttachments.get(mc.player).circuitsActive()) send(ToggleCircuitsPayload.INSTANCE);
        }));
        s.add(shot(30, "25_circuits_arm_idle"));
        s.add(new Step(2, () -> {
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> com.fatemagecraft.magecraft.AriaChant.start(server.getPlayerList().getPlayer(uuid),
                    com.fatemagecraft.registry.ModMagecraft.REINFORCEMENT.get(), com.fatemagecraft.magus.AriaTier.FULL_ARIA));
        }));
        s.add(shot(35, "26_circuits_arm_chanting"));
        s.add(new Step(2, () -> {
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> com.fatemagecraft.registry.ModAttachments.get(server.getPlayerList().getPlayer(uuid)).setCircuitHeat(130));
        }));
        s.add(shot(10, "27_circuits_arm_overheat"));
        // Seen from outside: the same circuits on the player model, as other players see them.
        s.add(new Step(2, () -> {
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> com.fatemagecraft.registry.ModAttachments.get(server.getPlayerList().getPlayer(uuid)).setCircuitHeat(0));
            server.execute(() -> com.fatemagecraft.registry.ModAttachments.get(server.getPlayerList().getPlayer(uuid)).clearAria());
            cmd("tp @p 0.5 -60 0.5 180 10");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(30, "27_circuits_body_third_person"));
        s.add(new Step(2, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        s.add(shot(10, "27_circuits_body_back"));

        // ---- Phase 8: Mystic Eyes: the attunement ritual and Rodin; open eyes; the Killers; the Rail Zeppelin ----
        section("eyes");
        s.add(new Step(2, () -> {
            cmd("clear @p");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("setblock 40 -60 0 fatemagecraft:ritual_circle");
            for (String at : new String[]{"40 -60 -2", "42 -60 0", "40 -60 2", "38 -60 0"}) {
                cmd("setblock " + at + " fatemagecraft:ritual_pedestal");
                cmd("data merge block " + at + " {item:{id:\"fatemagecraft:ruby\",count:1}}");
            }
            cmd("summon fatemagecraft:eye_merchant 43.5 -60 -1.5 {Rotation:[120f,0f]}");
            cmd("tp @p 40.5 -59.4 -5.5 -10 30");
        }));
        s.add(shot(40, "28_eye_ritual_and_rodin"));
        s.add(new Step(2, () -> {
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayer(uuid);
                com.fatemagecraft.eye.EyeService.setEye(sp, com.fatemagecraft.eye.EyeService.eyeItem(com.fatemagecraft.eye.MysticEyeType.ENCHANTMENT,
                        com.fatemagecraft.eye.EyeBond.NONE.attunedTo(uuid)));
                com.fatemagecraft.registry.ModAttachments.get(sp).setOd(com.fatemagecraft.registry.ModAttachments.get(sp).odMax());
                com.fatemagecraft.eye.EyeService.toggle(sp);
            });
            cmd("tp @p 40.5 -60 -8.5 0 0");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(30, "29_mystic_eyes_open"));
        s.add(new Step(2, () -> {   // the same eye, closed: the lids stay over the skin's eyes
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> com.fatemagecraft.eye.EyeService.toggle(server.getPlayerList().getPlayer(uuid)));
        }));
        s.add(shot(20, "29_mystic_eyes_closed"));
        // Each eye's effect on a villager (the tour world is peaceful) held four blocks ahead, seen through the caster's eyes.
        // One villager for all of them (a kill's death puff would cloud the next shot); harmless eyes first.
        s.add(new Step(2, () -> {
            cmd("summon minecraft:villager 40.5 -60 -4.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> {   // circuits off: their overheat particles crowd a first-person view
                var d = com.fatemagecraft.registry.ModAttachments.get(server.getPlayerList().getPlayer(uuid));
                d.setCircuitHeat(0);
                d.setCircuitsActive(false);
            });
        }));
        String[][] eyeShots = {{"SEEING_EMOTIONS", "20"}, {"BINDING", "20"}, {"ENCHANTMENT", "30"}, {"DEATH_PERCEPTION", "20"},
                {"PETRIFICATION", "70"}, {"DISTORTION", "30"}, {"FLAME", "30"}};
        for (String[] es : eyeShots) {
            com.fatemagecraft.eye.MysticEyeType type = com.fatemagecraft.eye.MysticEyeType.valueOf(es[0]);
            s.add(new Step(2, () -> {
                cmd("tp @p 40.5 -60 -8.5 0 0");
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                var server = mc.getSingleplayerServer();
                var uuid = mc.player.getUUID();
                server.execute(() -> {
                    var sp = server.getPlayerList().getPlayer(uuid);
                    com.fatemagecraft.eye.EyeService.setEye(sp, com.fatemagecraft.eye.EyeService.eyeItem(type,
                            com.fatemagecraft.eye.EyeBond.NONE.attunedTo(uuid)));
                    com.fatemagecraft.registry.ModAttachments.get(sp).setOd(com.fatemagecraft.registry.ModAttachments.get(sp).odMax());
                    if (!com.fatemagecraft.eye.EyeService.state(sp).active()) com.fatemagecraft.eye.EyeService.toggle(sp);
                });
            }));
            s.add(shot(Integer.parseInt(es[1]), "29_eye_" + type.getSerializedName()));
        }
        s.add(new Step(2, () -> {
            cmd("kill @e[type=minecraft:villager]");
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayer(uuid);
                if (com.fatemagecraft.eye.EyeService.state(sp).active()) com.fatemagecraft.eye.EyeService.toggle(sp);
            });
            cmd("tp @p 40.5 -60 -8.5 0 0");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(new Step(2, () -> cmd("item replace entity @p armor.head with fatemagecraft:mystic_eye_killers")));
        s.add(shot(20, "30_mystic_eye_killers"));
        for (String style : new String[]{"ciel", "mikiya", "touko", "mash"}) {   // the other styles
            s.add(new Step(2, () -> cmd("item replace entity @p armor.head with fatemagecraft:mystic_eye_killers_" + style)));
            s.add(shot(10, "30_mystic_eye_killers_" + style));
        }
        section("zeppelin");
        s.add(stage("96 0 304 208", "92.5 -44 -22.5"));
        s.add(new Step(40, () -> {
            cmd("item replace entity @p armor.head with air");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("place structure fatemagecraft:rail_zeppelin 100 -60 0");
            cmd("gamemode spectator @p");
            cmd("tp @p 92.5 -44 -22.5 -25 25");
        }));
        s.add(new Step(40, () -> onServer(sp -> viewTrain(sp, -13, 12, -12, 4, 3, 34))));
        s.add(shot(40, "31_rail_zeppelin"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, 4.5, 5.2, 25.2, 4.5, 4, 37))));
        s.add(shot(20, "31_rail_zeppelin_auction"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, 4.5, 5.6, 41.5, 4.5, 3.3, 47.5))));
        s.add(shot(20, "31_rail_zeppelin_rircapello"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, -12, 9, 47.5, 4.5, 6, 47.5))));
        s.add(shot(20, "31_rail_zeppelin_rircapello_flank"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, 4.5, 5.6, 57.2, 4.5, 3.5, 69))));
        s.add(shot(20, "31_rail_zeppelin_dining"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, 4.5, 5.4, 73.5, 4.5, 3.5, 82))));
        s.add(shot(20, "31_rail_zeppelin_lobby"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, 4.2, 6.4, 92.9, 6.2, 3, 91.2))));
        s.add(shot(20, "31_rail_zeppelin_sleeper"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, 4.5, 5.4, 169.5, 4.5, 3.5, 175))));
        s.add(shot(20, "31_rail_zeppelin_freight_guard"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, 4.5, 5.5, -7, 4.5, 5, 3))));
        s.add(shot(20, "31_rail_zeppelin_face"));
        s.add(new Step(2, () -> onServer(sp -> viewTrain(sp, -9, 6.5, 52, 4, 4, 62))));
        s.add(shot(20, "31_rail_zeppelin_side"));

        // ---- Phase 9: Rho Aias, then Unlimited Blade Works (the fire, both landscapes, a volley) ----
        section("ubw");
        s.add(new Step(2, () -> {
            cmd("gamemode creative @p");
            cmd("clear @p");
            cmd("magus origin @p sword");
            cmd("tp @p 200.5 -60 200.5 0 -8");   // clear of the Rail Zeppelin, which runs out to x 222
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServer(sp -> {
                for (var item : java.util.List.of(net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.Items.DIAMOND_SWORD,
                        net.minecraft.world.item.Items.NETHERITE_SWORD, net.minecraft.world.item.Items.GOLDEN_SWORD,
                        com.fatemagecraft.projection.ProjectionRegistry.KANSHOU.get(), com.fatemagecraft.projection.ProjectionRegistry.BAKUYA.get(),
                        com.fatemagecraft.projection.ProjectionRegistry.CALADBOLG.get(), com.fatemagecraft.projection.ProjectionRegistry.HRUNTING.get(),
                        net.minecraft.world.item.Items.IRON_AXE, net.minecraft.world.item.Items.TRIDENT))
                    com.fatemagecraft.projection.StructuralGrasp.grasp(sp, new net.minecraft.world.item.ItemStack(item));
                com.fatemagecraft.projection.RhoAias.open(sp, com.fatemagecraft.registry.ModAttachments.get(sp));
            });
        }));
        s.add(shot(15, "32_rho_aias"));
        s.add(new Step(2, () -> onServer(sp -> {
            var shield = com.fatemagecraft.projection.RhoAiasEntity.heldBy(sp);
            if (shield != null) shield.discard();
            com.fatemagecraft.projection.RealityMarbleEntity.start(sp, false).setLandscape(com.fatemagecraft.projection.RealityMarbleEntity.TWILIGHT);
        })));
        s.add(shot(225, "33_ubw_fire"));
        s.add(shot(60, "34_ubw_twilight"));
        s.add(new Step(2, () -> onServer(sp -> com.fatemagecraft.projection.UnlimitedBladeWorks.launch(sp))));
        s.add(shot(5, "35_ubw_launch"));
        s.add(new Step(30, () -> onServer(sp -> com.fatemagecraft.projection.RealityMarbleEntity.start(sp, true)
                .setLandscape(com.fatemagecraft.projection.RealityMarbleEntity.EMBERS))));
        s.add(shot(30, "36_ubw_embers"));
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 200.5 -60 200.5 -30 -20");
        }));
        s.add(shot(20, "37_ubw_sky_first_person"));

        // ---- Phase 9: the Origin/Element ritual (four feathers: Wind) ----
        section("origin_ritual");
        s.add(new Step(2, () -> {
            onServer(sp -> {
                var m = com.fatemagecraft.projection.RealityMarbleEntity.of(sp);
                if (m != null) m.discard();
            });
            cmd("setblock 240 -60 0 fatemagecraft:ritual_circle");
            for (String at : new String[]{"240 -60 -2", "242 -60 0", "240 -60 2", "238 -60 0"})
                cmd("setblock " + at + " fatemagecraft:ritual_pedestal");
            cmd("tp @p 240.5 -60 0.5 30 10");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        s.add(new Step(5, () -> onServer(sp -> {
            var level = sp.level();
            for (var pos : com.fatemagecraft.eye.EyeRitual.pedestals(new net.minecraft.core.BlockPos(240, -60, 0)))
                if (level.getBlockEntity(pos) instanceof com.fatemagecraft.eye.RitualPedestalBlockEntity be)
                    be.setItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER));
            com.fatemagecraft.registry.ModAttachments.get(sp).setCircuitsActive(true);
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.AZOTH_DAGGER.get()));
            com.fatemagecraft.magus.OriginRitual.begin(sp);
        })));
        s.add(shot(60, "38_origin_ritual"));

        // ---- Phase 9: the hill of swords ----
        section("hill");
        s.add(stage("288 0 312 24", "299.5 -57 -7"));
        s.add(new Step(40, () -> {
            cmd("place structure fatemagecraft:hill_of_swords 288 -60 0");
            cmd("tp @p 299.5 -57 -7 0 22");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        s.add(shot(60, "39_hill_of_swords"));

        // ---- Phase 9: Archer's 3D arsenal in hand ----
        section("arsenal");
        s.add(new Step(2, () -> {
            cmd("tp @p 330.5 -60 0.5 180 10");
            onServer(sp -> {
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(com.fatemagecraft.projection.ProjectionRegistry.KANSHOU.get()));
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,
                        new net.minecraft.world.item.ItemStack(com.fatemagecraft.projection.ProjectionRegistry.BAKUYA.get()));
            });
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(20, "40_falchions_held"));
        s.add(new Step(2, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)));
        s.add(shot(10, "40_falchions_first_person"));
        s.add(new Step(2, () -> onServer(sp -> {
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.item.ItemStack(com.fatemagecraft.projection.ProjectionRegistry.CALADBOLG.get()));
            sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        })));
        s.add(shot(40, "40_caladbolg_first_person"));
        s.add(new Step(2, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        s.add(shot(20, "40_caladbolg_held"));
        s.add(new Step(2, () -> onServer(sp -> {
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.item.ItemStack(com.fatemagecraft.projection.ProjectionRegistry.HRUNTING.get()));
            sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,
                    new net.minecraft.world.item.ItemStack(com.fatemagecraft.projection.ProjectionRegistry.ARCHERS_BOW.get()));
        })));
        s.add(shot(40, "40_hrunting_and_bow_held"));
        s.add(new Step(2, () -> onServer(sp -> {
            for (var hand : net.minecraft.world.InteractionHand.values()) {
                var blade = new net.minecraft.world.item.ItemStack(hand == net.minecraft.world.InteractionHand.MAIN_HAND
                        ? com.fatemagecraft.projection.ProjectionRegistry.KANSHOU.get() : com.fatemagecraft.projection.ProjectionRegistry.BAKUYA.get());
                blade.set(com.fatemagecraft.projection.ProjectionRegistry.OVEREDGE.get(), net.minecraft.util.Unit.INSTANCE);
                sp.setItemInHand(hand, blade);
            }
        })));
        s.add(shot(40, "40_overedge_held"));
        s.add(new Step(2, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)));
        s.add(shot(40, "40_overedge_first_person"));

        // ---- Phase 10: the church and the Dead Apostle's lair ----
        section("church");
        s.add(stage("400 0 424 40", "380.5 -52 -18"));
        s.add(new Step(40, () -> {
            cmd("difficulty easy");   // the tour world is peaceful, where vampires cannot stand
            cmd("gamerule spawn_mobs false");
            cmd("place structure fatemagecraft:church 400 -60 0");
            cmd("tp @p 380.5 -52 -18 -42 8");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        s.add(shot(60, "41_church"));
        // the west front, from the forecourt: behind the Executor (inside the door), facing the altar
        s.add(new Step(2, () -> cmd("execute at @e[type=fatemagecraft:executor,limit=1,sort=nearest] facing entity @e[type=fatemagecraft:priest,limit=1,sort=nearest] feet run tp @p ^ ^3 ^-22 ~ -14")));
        s.add(shot(30, "41_church_facade"));
        // from just inside the door down the aisle to the altar, then from the altar back
        s.add(new Step(2, () -> cmd("execute at @e[type=fatemagecraft:priest,limit=1,sort=nearest] facing entity @e[type=fatemagecraft:executor,limit=1,sort=nearest] feet run tp @p ^ ^1.2 ^9 facing entity @e[type=fatemagecraft:priest,limit=1,sort=nearest]")));
        s.add(shot(30, "41_church_nave"));
        s.add(new Step(2, () -> cmd("execute at @e[type=fatemagecraft:priest,limit=1,sort=nearest] run tp @p ~ ~3 ~ facing entity @e[type=fatemagecraft:executor,limit=1,sort=nearest]")));
        s.add(shot(30, "41_church_altar"));
        // the courtyard behind the chancel, from the garth's south end looking back at the church
        s.add(new Step(2, () -> cmd("execute at @e[type=fatemagecraft:priest,limit=1,sort=nearest] facing entity @e[type=fatemagecraft:executor,limit=1,sort=nearest] feet run tp @p ^ ^1 ^-15 facing entity @e[type=fatemagecraft:priest,limit=1,sort=nearest] eyes")));
        s.add(shot(30, "41_church_courtyard"));
        section("lair");
        s.add(stage("462 -10 512 32", "466.5 -46 -13"));
        s.add(new Step(40, () -> {
            // the flat world is too shallow for the cellar: raise the ground under the lair and its hamlet first
            cmd("difficulty easy");   // as the church sets it, for a run of this section alone
            cmd("fill 462 -60 -10 512 -52 32 minecraft:stone");
            cmd("place structure fatemagecraft:dead_apostle_lair 480 -51 0");
            cmd("tp @p 466.5 -46 -13 -43 2");
        }));
        s.add(shot(60, "42_lair"));
        s.add(new Step(2, () -> cmd("tp @p 487.5 -30 -24 0 30")));   // the keep and its hamlet from above the lane
        s.add(shot(30, "42_lair_hamlet"));
        s.add(new Step(2, () -> onServer(sp -> viewLair(sp, false))));
        s.add(shot(30, "42_lair_hall"));
        s.add(new Step(2, () -> onServer(sp -> viewLair(sp, true))));
        s.add(shot(30, "42_lair_cellar"));
        section("phase10_mobs");
        // the Phase 10 mobs in a row, under a roof so the sun leaves the vampires be
        s.add(new Step(2, () -> {
            cmd("fill 519 -61 2 533 -61 9 minecraft:glowstone");
            cmd("fill 519 -55 2 533 -55 9 minecraft:smooth_stone");
            cmd("fill 519 -60 9 533 -56 9 minecraft:calcite");
            String[] mobs = {"the_dead", "ghoul", "dead_apostle", "executor", "priest"};
            for (int i = 0; i < mobs.length; i++)
                cmd("summon fatemagecraft:" + mobs[i] + " " + (521.5 + i * 2.5) + " -60 7.5 {NoAI:1b,PersistenceRequired:1b,Invulnerable:1b,Rotation:[180f,0f]}");
            cmd("tp @p 526.5 -59.6 0.5 0 2");
        }));
        s.add(shot(40, "44_church_and_vampire_mobs"));
        s.add(new Step(2, () -> cmd("tp @p 523.5 -59.6 4.2 0 2")));
        s.add(shot(20, "44_vampires_close"));
        s.add(new Step(2, () -> cmd("tp @p 529.2 -59.6 4.2 0 2")));
        s.add(shot(20, "44_clergy_close"));
        // the blood gauge of a vampire player
        s.add(new Step(2, () -> onServer(sp -> com.fatemagecraft.vampire.Vampirism.turn(sp, com.fatemagecraft.vampire.Vampirism.NIGHTKIN, null))));
        s.add(shot(30, "43_vampire_hud"));
        // the Phase 10 icons: the three items in the hotbar, the two effects at the top right
        s.add(new Step(2, () -> {
            cmd("clear @p");
            give("fatemagecraft:ash_lock", "fatemagecraft:executor_vestments", "fatemagecraft:black_blood 4", "fatemagecraft:black_key 8");
            // a Sacrament's scripture beside an ordinary written grimoire
            give("fatemagecraft:grimoire[fatemagecraft:grimoire={craft:\"fatemagecraft:temple\",author:\"The Holy Church\"}]",
                    "fatemagecraft:grimoire[fatemagecraft:grimoire={craft:\"fatemagecraft:gandr\",author:\"Dev\"}]");
            cmd("effect give @p fatemagecraft:purified 60");
            cmd("effect give @p fatemagecraft:excarnation 60");
        }));
        s.add(shot(30, "45_phase10_icons"));
        s.add(new Step(2, () -> cmd("effect clear @p")));
        // the vestments as worn, and the Excarnation Rite's crows on a villager
        s.add(new Step(2, () -> {
            cmd("item replace entity @p armor.chest with fatemagecraft:executor_vestments");
            cmd("tp @p 526.5 -60 4.5 180 8");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(20, "46_vestments_worn"));
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("item replace entity @p armor.chest with minecraft:air");
            cmd("summon minecraft:villager 526.5 -60 4.5 {NoAI:1b,Invulnerable:1b,Tags:[\"crowbait\"]}");
            cmd("tp @p 526.5 -59 0 0 12");
            onServer(sp -> sp.level().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, sp.getBoundingBox().inflate(8),
                    v -> v.entityTags().contains("crowbait")).forEach(v -> com.fatemagecraft.mysticcode.BurialRite.EXCARNATION.apply(sp.level(), v)));
        }));
        s.add(shot(14, "46_excarnation_crows"));
        // the Phase 10 extras: Ciel, Narbareck and Michael Roa, with the Seventh Holy Scripture in hand
        s.add(new Step(2, () -> {
            cmd("tp @e[tag=crowbait] 526 -200 4");   // out of sight: a kill would leave its death puff in the shot
            String[] extras = {"ciel", "narbareck", "michael_roa"};
            for (int i = 0; i < extras.length; i++)
                cmd("summon fatemagecraft:" + extras[i] + " " + (523.5 + i * 3) + " -60 4.5 {NoAI:1b,PersistenceRequired:1b,Invulnerable:1b,Rotation:[180f,0f]}");
            cmd("clear @p");
            give("fatemagecraft:seventh_scripture");
            cmd("tp @p 526.5 -59.6 -1.5 0 4");
        }));
        s.add(shot(30, "47_agency_and_roa"));
        // Nrvnqsr Chaos and the beasts of his chaos, on open ground at night
        s.add(new Step(2, () -> {
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("time set midnight");
            cmd("fill 500 -61 20 552 -61 60 minecraft:grass_block");
            cmd("fill 500 -60 20 552 -50 60 minecraft:air");
            cmd("summon fatemagecraft:nrvnqsr_chaos 526.5 -60 36.5 {NoAI:1b,PersistenceRequired:1b,Invulnerable:1b,Rotation:[180f,0f]}");
            String[][] beasts = {{"chaos_hound", "521.5", "33.5"}, {"chaos_wolf", "531.5", "33.5"}, {"chaos_leopard", "518.5", "38.5"},
                    {"chaos_unicorn", "535", "39"}, {"chaos_crab_spider", "513", "44"}, {"chaos_wyrm", "540", "45"},
                    {"chaos_beast_999", "526.5", "47"}, {"chaos_crow", "524", "31"}};
            for (String[] b : beasts)
                cmd("summon fatemagecraft:" + b[0] + " " + b[1] + " " + (b[0].equals("chaos_crow") || b[0].equals("chaos_wyrm") ? "-57" : "-60") + " " + b[2]
                        + " {NoAI:1b,PersistenceRequired:1b,Invulnerable:1b,Rotation:[180f,0f]}");
            cmd("effect give @p minecraft:night_vision 60 0 true");
            cmd("tp @p 526.5 -56.5 26 0 10");
        }));
        s.add(shot(40, "48_nrvnqsr_chaos"));
        s.add(new Step(2, () -> {
            onServer(sp -> sp.setData(com.fatemagecraft.registry.ModAttachments.VAMPIRE, com.fatemagecraft.vampire.VampireState.HUMAN));
            cmd("difficulty peaceful");
        }));

        // ---- Phase 11: the Clock Tower campus, and down into the Spiritual Tomb of Albion ----
        section("clock_tower");
        s.add(stage("588 -4 720 128", "770 20 -70"));
        s.add(new Step(40, () -> {
            cmd("place structure fatemagecraft:clock_tower 600 -60 0");
            cmd("tp @p 770 20 -70 facing 654 -50 62");
        }));
        s.add(shot(60, "48_clock_tower_campus"));
        s.add(new Step(2, () -> onServer(sp -> viewMystile(sp, 0))));
        s.add(shot(30, "48_clock_tower_mystile"));
        s.add(new Step(2, () -> onServer(sp -> viewMystile(sp, 2))));
        s.add(shot(30, "48_clock_tower_high_street"));
        s.add(new Step(2, () -> onServer(sp -> viewMystile(sp, 1))));
        s.add(shot(30, "48_clock_tower_stair"));
        s.add(new Step(2, () -> {
            String[] magi = {"association_clerk", "enforcer", "heretic_magus"};
            for (int i = 0; i < magi.length; i++)
                cmd("summon fatemagecraft:" + magi[i] + " " + (760.5 + i * 3) + " -60 4.5 {NoAI:1b,PersistenceRequired:1b,Invulnerable:1b,Rotation:[180f,0f]}");
            cmd("tp @p 763.5 -59.4 -1.5 0 4");
        }));
        s.add(shot(40, "48_association_magi"));
        section("albion");
        s.add(new Step(2, () -> onServer(com.fatemagecraft.association.AlbionTomb::travelDown)));
        s.add(shot(240, "49_albion_magisfair"));
        s.add(new Step(2, () -> {
            cmd("execute in fatemagecraft:albion run tp @p 0 74 -18 facing 0 61 10");
            onServer(sp -> {   // hold the camera up in the cavern's air
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
            });
        }));
        s.add(shot(60, "49_albion_magisfair_city"));
        s.add(new Step(2, () -> cmd("execute in fatemagecraft:albion run tp @p 8.5 44 -0.5 0 70")));
        s.add(shot(60, "49_albion_od_vena"));
        // in the labyrinth's first cell, looking down whichever corridor runs furthest (the maze is not known here)
        s.add(new Step(2, () -> onServer(sp -> {
            var tomb = sp.level().getServer().getLevel(com.fatemagecraft.association.AlbionTomb.LEVEL);
            if (tomb == null) return;
            var cell = new net.minecraft.core.BlockPos(8, 37, 5);
            net.minecraft.core.Direction best = net.minecraft.core.Direction.SOUTH;
            int far = -1;
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                int n = 0;
                while (n < 30 && tomb.getBlockState(cell.relative(d, n + 1)).isAir()) n++;
                if (n > far) { far = n; best = d; }
            }
            var eye = net.minecraft.world.phys.Vec3.atBottomCenterOf(cell.relative(best.getOpposite())).add(0, -1, 0);
            sp.teleportTo(tomb, eye.x, eye.y, eye.z, java.util.Set.of(), best.toYRot(), 5, false);
        })));
        s.add(shot(60, "49_albion_od_vena_labyrinth"));
        s.add(new Step(2, () -> cmd("execute in fatemagecraft:albion run tp @p 7 16 -7 facing 0 17 0")));
        s.add(shot(80, "49_albion_ancient_heart"));
        s.add(new Step(2, () -> cmd("execute in fatemagecraft:albion run tp @p 0 -33 -11 facing 0 -30 13")));
        s.add(shot(80, "49_albion_observatory"));
        s.add(new Step(2, () -> cmd("execute in minecraft:overworld run tp @p 0 -59 0")));

        // ---- the Association's External Branch Chapter, with its observation sphere ----
        section("branch");
        s.add(stage("1000 0 1024 24", "982 -40 -20"));
        s.add(new Step(40, () -> {
            cmd("place structure fatemagecraft:branch_chapter 1000 -60 0");
            cmd("tp @p 982 -40 -20 facing 1007 -50 10");
        }));
        s.add(shot(60, "48_branch_chapter"));
        s.add(new Step(2, () -> onServer(ScreenshotTour::viewBranch)));
        s.add(shot(30, "48_branch_chapter_reception"));

        // ---- Phase 12: the Matou house, its worm pit, the worms and the Shadow Tendril ----
        section("matou");
        s.add(new Step(2, () -> {
            cmd("forceload add 776 -20 890 40");   // the commands below need the chunks loaded, the player just back from Albion
            cmd("tp @p 826 -43 -16");
        }));
        s.add(new Step(60, () -> {
            cmd("time set noon");
            // the flat world is too shallow for the pit beneath the house: raise the ground first
            for (int y = -60; y <= -46; y += 5)   // in slabs: one fill may set at most 32768 blocks
                cmd("fill 780 " + y + " -16 846 " + Math.min(y + 4, -46) + " 46 minecraft:stone");
            cmd("fill 780 -45 -16 846 -45 46 minecraft:grass_block");
            cmd("place structure fatemagecraft:matou_house 800 -44 0");
            cmd("tp @p 845 -28 -22 facing 812 -38 12");
            onServer(sp -> {   // hold the camera up, off the raised ground
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
            });
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        s.add(new Step(20, () -> onServer(ScreenshotTour::viewMatouHouse)));
        s.add(shot(60, "50_matou_house"));
        s.add(new Step(2, () -> {
            cmd("effect give @p minecraft:night_vision 60 0 true");
            onServer(ScreenshotTour::viewWormPit);
        }));
        s.add(shot(40, "50_matou_worm_pit"));
        section("worms");
        // the worm familiars, held still, beside the Phase 12 blocks
        s.add(new Step(2, () -> {
            cmd("effect clear @p");
            cmd("tp @p 868.5 -60 -2.5 0 10");
            onServer(sp -> {
                var kinds = new com.fatemagecraft.familiar.FamiliarKind[]{com.fatemagecraft.familiar.FamiliarKind.CREST_WORM,
                        com.fatemagecraft.familiar.FamiliarKind.BLADE_WING_WORM, com.fatemagecraft.familiar.FamiliarKind.GIANT_WORM};
                double[][] at = {{864.5, -60, 4.5}, {867.5, -58.5, 4.5}, {872.5, -60, 6.5}};
                for (int i = 0; i < kinds.length; i++) {
                    var pos = new net.minecraft.world.phys.Vec3(at[i][0], at[i][1], at[i][2]);
                    var f = com.fatemagecraft.familiar.FamiliarEntity.spawn(sp.level(), com.fatemagecraft.familiar.FamiliarTypes.of(kinds[i]), sp, pos);
                    f.setOrder(com.fatemagecraft.familiar.FamiliarEntity.Order.STAY, pos);
                    f.setYRot(180f);
                    f.setYBodyRot(180f);
                    f.setYHeadRot(180f);
                }
            });
            cmd("setblock 862 -60 2 fatemagecraft:worm_jar");
            cmd("setblock 862 -61 4 fatemagecraft:worm_pit");
            cmd("setblock 862 -60 6 fatemagecraft:worm_cocoon");
            cmd("setblock 877 -60 3 fatemagecraft:giant_worm_cocoon");
            cmd("setblock 866 -60 1 fatemagecraft:soul_worm");
        }));
        s.add(shot(40, "51_matou_worms"));
        // the Shadow Tendril reaching for a pig
        s.add(new Step(2, () -> {
            cmd("kill @e[type=!minecraft:player,distance=..30]");
            cmd("summon minecraft:pig 885.5 -60 8.5 {NoAI:1b,Invulnerable:1b}");   // off to the side: the camera behind the player would hide it
            cmd("tp @p 880.5 -60 0.5 0 0");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServer(sp -> com.fatemagecraft.vfx.MagicFx.tendril(sp, new net.minecraft.world.phys.Vec3(885.5, -59.5, 8.5), 90));
        }));
        s.add(shot(30, "52_shadow_tendril"));
        // the Phase 12 icons in the hotbar
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("clear @p");
            give("fatemagecraft:crest_worm 8", "fatemagecraft:healing_worm 2", "fatemagecraft:lust_worm 2", "fatemagecraft:spine_worm 2",
                    "fatemagecraft:soul_worm", "fatemagecraft:alchemy_notes", "fatemagecraft:worm_jar", "fatemagecraft:worm_cocoon",
                    "fatemagecraft:giant_worm_cocoon");
            cmd("tp @p 880.5 -60 -6 180 20");
        }));
        s.add(shot(30, "53_phase12_icons"));

        // ---- the Mystic Codes, materials and blocks ----
        section("mystic_codes");
        s.add(new Step(2, () -> {   // go there first: blocks only set where chunks are loaded
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1200.5 -58.4 0.5 0 30");
        }));
        s.add(new Step(40, () -> {
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("clear @p");
            cmd("setblock 1200 -60 6 fatemagecraft:bone_chalk_circle[mode=alarm]");
            cmd("setblock 1198 -60 6 fatemagecraft:ritual_circle[mode=repel]");
            cmd("setblock 1202 -60 6 fatemagecraft:jewel_pendulum");
            cmd("setblock 1204 -60 6 fatemagecraft:energy_reactor");
            cmd("setblock 1196 -60 7 fatemagecraft:dragon_bone");
            cmd("setblock 1196 -59 7 fatemagecraft:dragon_bone_bricks");
            cmd("setblock 1197 -60 8 fatemagecraft:dragon_bone_brick_stairs[facing=west]");
            cmd("setblock 1195 -60 8 fatemagecraft:dragon_bone_brick_slab");
            cmd("setblock 1206 -60 8 fatemagecraft:cinnabar_ore");
            cmd("setblock 1206 -59 8 fatemagecraft:deepslate_cinnabar_ore");
            cmd("summon fatemagecraft:istari_dog 1201 -60 3.5 {NoAI:1b,Rotation:[200f,0f]}");
        }));
        s.add(shot(40, "54_mystic_codes_blocks"));
        // the 3D codes in hand: Tokiomi's staff and the Contender, then Add and Sisigou's shotgun
        s.add(new Step(2, () -> {
            cmd("tp @p 1200.5 -60 -6 0 0");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:tokiomi_staff");
            cmd("item replace entity @p weapon.offhand with fatemagecraft:thompson_contender");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(30, "55_mystic_codes_held"));
        s.add(new Step(2, () -> {
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:sisigou_shotgun");
            cmd("item replace entity @p weapon.offhand with fatemagecraft:add");
        }));
        s.add(shot(20, "56_mystic_codes_held_2"));
        // the Primeval Battery's bolt at a pig
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);   // in third person the player would hide pig and bolt
            cmd("item replace entity @p weapon.offhand with air");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:primeval_battery");
            cmd("summon minecraft:pig 1200.5 -60 -1.5 {NoAI:1b,Invulnerable:1b}");   // the tour world is peaceful: a zombie would vanish
            cmd("tp @p 1200.5 -60 -6.5 0 12");
        }));
        s.add(new Step(10, () -> onServer(sp -> {
            var battery = sp.getMainHandItem();
            com.fatemagecraft.registry.ModItems.PRIMEVAL_BATTERY.get().setStoredOd(battery, 300);
            com.fatemagecraft.registry.ModItems.PRIMEVAL_BATTERY.get().strike(sp, battery);
        })));
        s.add(shot(1, "57_primeval_battery_bolt"));
        // the section's icons in the hotbar
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("kill @e[type=minecraft:pig,distance=..40]");
            cmd("clear @p");
            give("fatemagecraft:mercury", "fatemagecraft:blood_vial", "fatemagecraft:rins_pendant", "fatemagecraft:fragarach 3",
                    "fatemagecraft:shroud_of_magdalene", "fatemagecraft:gemini", "fatemagecraft:cigar_field 4",
                    "fatemagecraft:heart_grenade 2", "fatemagecraft:istari_dog");
            cmd("tp @p 1200.5 -60 -6 180 20");
        }));
        s.add(shot(30, "58_mystic_codes_icons"));

        // ---- Alchemy and puppetry: the tank, the bench, the puppet body, the homunculus and Touko's puppets ----
        section("alchemy");
        s.add(new Step(2, () -> {   // go there first: blocks only set where chunks are loaded
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1300.5 -58.4 0.5 0 30");
        }));
        s.add(new Step(40, () -> {
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("clear @p");
            cmd("setblock 1296 -60 8 fatemagecraft:homunculus_tank");
            cmd("setblock 1298 -60 8 fatemagecraft:doll_bench");
            cmd("setblock 1304 -60 8 fatemagecraft:puppet_body");
            cmd("summon fatemagecraft:homunculus 1297 -60 5.5 {NoAI:1b,Rotation:[200f,0f]}");
            onServer(sp -> {
                // the cat lives only while its master carries the case
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.PROJECTION_MACHINE.get()));
                var kinds = new com.fatemagecraft.familiar.FamiliarKind[]{com.fatemagecraft.familiar.FamiliarKind.COMBAT_PUPPET,
                        com.fatemagecraft.familiar.FamiliarKind.EYE_AUTOMATON, com.fatemagecraft.familiar.FamiliarKind.BRASS_BIRD,
                        com.fatemagecraft.familiar.FamiliarKind.ETHER_CAT};
                double[][] at = {{1299.5, -60, 5.5}, {1301.5, -60, 5.5}, {1300.5, -58, 8.5}, {1304, -60, 4.5}};
                for (int i = 0; i < kinds.length; i++) {
                    var pos = new net.minecraft.world.phys.Vec3(at[i][0], at[i][1], at[i][2]);
                    var f = com.fatemagecraft.familiar.FamiliarEntity.spawn(sp.level(), com.fatemagecraft.familiar.FamiliarTypes.of(kinds[i]), sp, pos);
                    f.setOrder(com.fatemagecraft.familiar.FamiliarEntity.Order.STAY, pos);
                    f.setYRot(180f);
                    f.setYBodyRot(180f);
                    f.setYHeadRot(180f);
                    if (kinds[i] == com.fatemagecraft.familiar.FamiliarKind.EYE_AUTOMATON)
                        f.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, com.fatemagecraft.eye.EyeService.eyeItem(
                                com.fatemagecraft.eye.MysticEyeType.BINDING, com.fatemagecraft.eye.EyeBond.NONE));
                }
            });
            cmd("tp @p 1300.5 -57 -4.5 0 18");   // back far enough to frame the blocks and all four
        }));
        s.add(shot(40, "59_alchemy_creatures"));
        // the Projection Machine in hand
        s.add(new Step(2, () -> {
            cmd("tp @p 1300.5 -60 -6 0 0");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:projection_machine");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(30, "59_alchemy_held"));
        // the section's icons in the hotbar
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("clear @p");
            give("fatemagecraft:spirits", "fatemagecraft:homunculus_tank", "fatemagecraft:doll_bench", "fatemagecraft:combat_puppet 4",
                    "fatemagecraft:eye_automaton", "fatemagecraft:brass_bird", "fatemagecraft:puppet_body", "fatemagecraft:projection_machine");
            cmd("tp @p 1300.5 -60 -6 180 20");
        }));
        s.add(shot(30, "59_alchemy_icons"));

        // ---- Time Alteration: Double Accel's afterimages, Avalon and Norikata's jar in hand, Heartless ----
        section("time_alter");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1400.5 -60 -6 0 0");
        }));
        s.add(new Step(30, () -> {
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("clear @p");
            cmd("summon fatemagecraft:heartless 1402.5 -60 -9.5 {NoAI:1b,Rotation:[20f,0f]}");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:avalon");
            cmd("item replace entity @p weapon.offhand with fatemagecraft:norikata_remains");
            onServer(sp -> com.fatemagecraft.emiya.TimeAlter.alter(sp, 2, 3f));
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(20, "60_time_alter"));
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            onServer(com.fatemagecraft.emiya.TimeAlter::release);
            cmd("kill @e[type=fatemagecraft:heartless]");
            cmd("clear @p");
            give("fatemagecraft:avalon", "fatemagecraft:norikata_remains", "fatemagecraft:heartless_spawn_egg",
                    "fatemagecraft:thompson_contender", "fatemagecraft:origin_bullet 6");
            cmd("tp @p 1400.5 -60 -6 180 20");
        }));
        s.add(shot(30, "60_time_alter_icons"));
        s.add(new Step(30, () -> {   // Norikata's field on two ritual circles: Accel (gold), Stagnate (pale blue)
            cmd("clear @p");
            cmd("setblock 1398 -60 -10 fatemagecraft:ritual_circle[mode=time_accel]");
            cmd("setblock 1402 -60 -10 fatemagecraft:ritual_circle[mode=time_stagnate]");
            cmd("tp @p 1400.5 -57.5 -6 180 42");
        }));
        s.add(shot(20, "60_time_field"));

        // ---- Runes: Cú's barrier, an Enforcer and a heretic bound by Ath nGabla, rune-carved armour, the effects and icons ----
        section("runes");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1500.5 -60 -6 0 0");
        }));
        s.add(new Step(30, () -> {
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("clear @p");
            cmd("summon fatemagecraft:enforcer 1498.5 -60 -12.5 {NoAI:1b,Rotation:[-90f,0f]}");
            cmd("difficulty easy");   // the tour world is peaceful, where no heretic stands
            cmd("summon fatemagecraft:heretic_magus 1503.5 -60 -12.5 {NoAI:1b,Rotation:[90f,0f]}");
            cmd("item replace entity @p armor.chest with minecraft:iron_chestplate");
            cmd("item replace entity @p armor.head with minecraft:iron_helmet");
            cmd("item replace entity @p weapon.offhand with fatemagecraft:rune_lens");
            onServer(sp -> {
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                com.fatemagecraft.magecraft.craft.Runes.futhark().forEach(d::learn);
                var lvl = sp.level();
                com.fatemagecraft.registry.ModMagecraft.RUNE_ARMOUR.get().perform(sp, lvl, d, 1f);
                com.fatemagecraft.registry.ModMagecraft.RUNE_BARRIER.get().perform(sp, lvl, d, 1f);
                var enforcer = lvl.getEntitiesOfClass(com.fatemagecraft.association.Enforcer.class, sp.getBoundingBox().inflate(20)).stream().findFirst();
                var heretic = lvl.getEntitiesOfClass(com.fatemagecraft.association.HereticMagus.class, sp.getBoundingBox().inflate(20)).stream().findFirst();
                if (enforcer.isPresent() && heretic.isPresent()) {
                    com.fatemagecraft.magecraft.craft.Runes.AthNGabla.bind(lvl, enforcer.get(), heretic.get(), 1200);
                    enforcer.get().runeTurn(heretic.get());
                }
            });
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        s.add(shot(10, "61_runes_barrier_and_duel"));
        s.add(new Step(10, () -> {   // the rune effects (Sowilo only briefly: it burns)
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("effect give @p fatemagecraft:eihwaz 60");
            cmd("effect give @p fatemagecraft:look_away 60");
            cmd("effect give @p fatemagecraft:heel_ward 60");
            cmd("effect give @p fatemagecraft:sowilo 3");
            cmd("gamemode survival @p");
        }));
        s.add(new Step(10, () -> mc.gui.setScreen(new InventoryScreen(mc.player))));
        s.add(shot(10, "61_runes_effects"));
        s.add(new Step(2, () -> {
            mc.gui.setScreen(null);
            cmd("gamemode creative @p");
            cmd("effect clear @p");
            cmd("clear @p");
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("difficulty peaceful");
            give("fatemagecraft:rune_lens", "fatemagecraft:enforcer_spawn_egg");
            cmd("tp @p 1500.5 -60 -6 180 20");
        }));
        s.add(shot(30, "61_runes_icons"));

        // ---- the Second Magic: the Observation Room, the mirror world (True Magics step 4) ----
        section("kaleidoscope");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1600.5 -60 -6 0 0");
        }));
        s.add(new Step(10, () -> {   // the True Magics' items: Ruby held in hand, the rest in the hotbar
            cmd("clear @p");
            give("fatemagecraft:magical_ruby", "fatemagecraft:magical_sapphire", "fatemagecraft:jeweled_sword_kischur",
                    "fatemagecraft:treasure_chest", "fatemagecraft:ether_clump", "fatemagecraft:aozaki_testament",
                    "fatemagecraft:jeweled_sword_blueprints", "fatemagecraft:jeweled_sword_zelretch");
            mc.player.getInventory().setSelectedSlot(0);
        }));
        s.add(shot(30, "62_true_magic_items"));
        s.add(new Step(2, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        s.add(shot(20, "62_kaleidostick_held"));
        s.add(new Step(2, () -> { mc.options.setCameraType(CameraType.FIRST_PERSON); cmd("clear @p"); }));
        s.add(new Step(20, () -> onServer(sp -> {
            var server = sp.level().getServer();
            server.overworld().setData(com.fatemagecraft.registry.ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
            com.fatemagecraft.magic.MagicService.grant(sp, com.fatemagecraft.magic.TrueMagic.SECOND);
            com.fatemagecraft.magic.MagicService.use(sp, com.fatemagecraft.magic.TrueMagic.SECOND, null);   // the Counter Force's one strike, out of the way
            sp.setHealth(sp.getMaxHealth());
            com.fatemagecraft.magic.second.Kaleidoscope.observe(sp);
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(sp.level(), 0.5, 30, -4.5, java.util.Set.of(), 0, -10, false);
        })));
        s.add(shot(80, "62_observation_room"));
        s.add(new Step(2, () -> onServer(sp -> {
            com.fatemagecraft.magic.second.Kaleidoscope.observe(sp);   // back to where the Magician left
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.RUBY.get(), com.fatemagecraft.magic.second.Kaleidoscope.JEWELS));
            com.fatemagecraft.magic.second.Kaleidoscope.transfer(sp);
        })));
        s.add(shot(300, "62_mirror_world"));
        s.add(new Step(2, () -> onServer(sp -> {
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.RUBY.get(), com.fatemagecraft.magic.second.Kaleidoscope.JEWELS));
            boolean back = com.fatemagecraft.magic.second.Kaleidoscope.transfer(sp);
            com.mojang.logging.LogUtils.getLogger().info("[tour] kaleidoscope: back from the mirror world: {} in {}", back, sp.level().dimension());
            sp.level().getServer().overworld().setData(com.fatemagecraft.registry.ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
            cmd("execute in minecraft:overworld run tp @p 0 -59 0");
        })));

        // ---- Necromancy: the raised dead, a cobbled monster, a death replayed, the raven's caw, the heads ----
        section("necromancy");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1600.5 -60 -6 180 10");   // facing north, toward where the dead will lie
        }));
        s.add(new Step(80, () -> {   // let the chunks load first: the dead only rise where the world is
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("clear @p");
            cmd("difficulty easy");   // the tour world is peaceful, where the dead cannot rise
            cmd("setblock 1600 -60 -6 fatemagecraft:bone_chalk_circle");
            onServer(sp -> {   // four deaths, a murder among them for Psychoscopy
                var lvl = sp.level();
                var src = lvl.damageSources().playerAttack(sp);
                double[][] at = {{1598.5, -11.5}, {1600.5, -12}, {1602.5, -11.5}, {1601.5, -9.5}};
                var kinds = java.util.List.of(net.minecraft.world.entity.EntityTypes.VILLAGER, net.minecraft.world.entity.EntityTypes.COW,
                        net.minecraft.world.entity.EntityTypes.PIG, net.minecraft.world.entity.EntityTypes.COW);
                for (int k = 0; k < at.length; k++) {
                    var e = kinds.get(k).create(lvl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    e.snapTo(at[k][0], -60, at[k][1], 0, 0);
                    lvl.addFreshEntity(e);
                    e.hurtServer(lvl, src, 1000f);
                }
            });
        }));
        s.add(new Step(20, () -> onServer(sp -> {
            var lvl = sp.level();
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.MAGUS_HEART.get()));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE, 8));
            com.fatemagecraft.registry.ModMagecraft.RAISE_CORPSE.get().perform(sp, lvl, d, 2f);
            com.fatemagecraft.registry.ModMagecraft.COBBLE_THE_DEAD.get().perform(sp, lvl, d, 2f);
            com.fatemagecraft.registry.ModMagecraft.PSYCHOSCOPY.get().perform(sp, lvl, d, 2f);
            for (var m : com.fatemagecraft.necromancy.RaisedDead.raisedBy(sp)) m.setNoAi(true);   // hold still for the shot
        })));
        s.add(new Step(10, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        s.add(shot(10, "63_necromancy_raised"));
        s.add(new Step(10, () -> {   // the raven's caw over a skeleton
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            cmd("summon minecraft:skeleton 1603.5 -60 -10.5 {NoAI:1b}");
        }));
        s.add(new Step(10, () -> onServer(sp -> com.fatemagecraft.registry.ModMagecraft.QUOTH_THE_RAVEN.get().perform(sp, sp.level(),
                com.fatemagecraft.registry.ModAttachments.get(sp), 1f))));
        s.add(shot(3, "63_necromancy_raven"));
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("setblock 1600 -60 -6 air");
            cmd("difficulty peaceful");
            cmd("clear @p");
            give("fatemagecraft:shrunken_head", "fatemagecraft:blindfolded_head", "fatemagecraft:magus_heart",
                    "fatemagecraft:magus_finger 4", "fatemagecraft:bone_chalk", "fatemagecraft:animal_eyeball 2");
            cmd("tp @p 1600.5 -60 -6 180 20");
        }));
        s.add(shot(30, "63_necromancy_icons"));

        // ---- the departments' crafts: Olga's meteor shower by night, the effects, the items ----
        section("departments");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1700.5 -60 -6 180 25");   // facing north over open ground
        }));
        s.add(new Step(80, () -> {   // let the chunks load first
            cmd("kill @e[type=!minecraft:player,distance=..40]");
            cmd("clear @p");
            cmd("difficulty peaceful");   // night falls: nothing should spawn into the shot
            cmd("time set midnight");
            cmd("give @p fatemagecraft:zodiac_knives");
            cmd("give @p fatemagecraft:zodiac_stone 12");
        }));
        s.add(new Step(10, () -> onServer(sp -> {
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            com.fatemagecraft.registry.ModMagecraft.FORTUNE.get().perform(sp, sp.level(), d, 1f);
            com.fatemagecraft.astromancy.Astromancy.call(sp, sp.level(), sp.position().add(0, 0, -12), 12,
                    com.fatemagecraft.astromancy.Astromancy.strength(sp, sp.level(), 1f));
        })));
        s.add(new Step(2, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        s.add(shot(40, "64_departments_meteors"));
        s.add(new Step(20, () -> {   // Turn of Fate and Phantasm Overload, in the inventory
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("time set day");
            cmd("kill @e[type=!minecraft:player,distance=..300]");   // night spawns the vampiric too, which Peaceful keeps
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:azoth_dagger");
            onServer(sp -> {
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                com.fatemagecraft.registry.ModMagecraft.TURN_OF_FATE.get().perform(sp, sp.level(), d, 1f);
                com.fatemagecraft.registry.ModMagecraft.PHANTASM_OVERLOAD.get().perform(sp, sp.level(), d, 1f);
            });
            cmd("gamemode survival @p");
        }));
        s.add(new Step(10, () -> mc.gui.setScreen(new InventoryScreen(mc.player))));
        s.add(shot(10, "64_departments_effects"));
        s.add(new Step(2, () -> {
            mc.gui.setScreen(null);
            cmd("gamemode creative @p");
            cmd("effect clear @p");
            cmd("clear @p");
            cmd("kill @e[type=!minecraft:player,distance=..300]");
            give("fatemagecraft:zodiac_knives", "fatemagecraft:zodiac_stone 12", "fatemagecraft:ether_jewel 3", "fatemagecraft:azoth_dagger");
            cmd("tp @p 1700.5 -60 -6 180 20");
        }));
        s.add(shot(30, "64_departments_icons"));

        // ---- Witchcraft: the cauldron, the broom in the rain under Goblin Nest, the curse effects ----
        section("witchcraft");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1700.5 -60 -6 180 25");
        }));
        s.add(new Step(60, () -> {
            cmd("kill @e[type=!minecraft:player,distance=..60]");
            cmd("clear @p");
            cmd("time set day");
            cmd("weather clear");
            cmd("setblock 1700 -60 -9 minecraft:campfire");
            cmd("setblock 1700 -59 -9 fatemagecraft:witch_cauldron");
            cmd("item replace entity @p weapon.mainhand with fatemagecraft:broom");
            give("fatemagecraft:mandrake_root 8", "fatemagecraft:belladonna 8", "fatemagecraft:healing_medicine 2",
                    "fatemagecraft:anti_aging_medicine", "fatemagecraft:witch_ointment 2");
        }));
        s.add(shot(30, "65_witchcraft_cauldron"));
        s.add(new Step(10, () -> {   // hovering on the broom in the rain, the goblins' canopy overhead
            cmd("weather rain");
            cmd("tp @p 1700.5 -54 -6 180 10");
            onServer(sp -> {
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                d.setCircuitsActive(true);
                com.fatemagecraft.registry.ModMagecraft.GOBLIN_NEST.get().perform(sp, sp.level(), d, 1f);
            });
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        s.add(shot(20, "65_witchcraft_broom"));
        s.add(new Step(10, () -> {   // Amplified Pain, Curse Return and the ointment, in the inventory
            cmd("weather clear");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1700.5 -60 -6 180 25");
            cmd("effect give @p fatemagecraft:amplified_pain 120");
            cmd("effect give @p fatemagecraft:curse_return 120");
            cmd("effect give @p fatemagecraft:witch_ointment 120");
            cmd("gamemode survival @p");
        }));
        s.add(new Step(10, () -> mc.gui.setScreen(new InventoryScreen(mc.player))));
        s.add(shot(10, "65_witchcraft_effects"));
        s.add(new Step(2, () -> {
            mc.gui.setScreen(null);
            cmd("gamemode creative @p");
            cmd("effect clear @p");
            cmd("clear @p");
            cmd("setblock 1700 -59 -9 minecraft:air");
            cmd("setblock 1700 -60 -9 minecraft:air");
        }));

        // ---- Magical Workshops: an intruder weakened, a historical core, Earth and Heavens, Tokiomi's basement ----
        section("workshops");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("forceload add 1880 -30 2010 50");
            cmd("tp @p 1900.5 -60 -4 180 20");
        }));
        s.add(new Step(60, () -> {   // another magus's Workshop, its Jewel Barriers repelling: the land and air turn on the player
            cmd("kill @e[type=!minecraft:player,distance=..60]");
            cmd("clear @p");
            cmd("time set day");
            cmd("weather clear");
            cmd("setblock 1900 -60 -12 fatemagecraft:workshop_core");
            cmd("setblock 1896 -60 -10 fatemagecraft:jewel_barrier[mode=repel]");
            cmd("setblock 1904 -60 -10 fatemagecraft:jewel_barrier[mode=repel]");
        }));
        s.add(new Step(10, () -> onServer(sp -> {
            if (!(sp.level().getBlockEntity(new net.minecraft.core.BlockPos(1900, -60, -12)) instanceof com.fatemagecraft.field.WorkshopBlockEntity w)) return;
            // gap-fill: a stand-in owner who is never online, so the Workshop stays active against the player
            w.claim(net.neoforged.neoforge.common.util.FakePlayerFactory.get(sp.level(),
                    new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("tour-workshop-owner".getBytes()), "Kayneth")));
            com.fatemagecraft.registry.ModAttachments.get(sp).setCircuitsActive(true);
            com.fatemagecraft.field.WorkshopService.refresh(sp);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        })));
        s.add(shot(20, "66_workshops_intruder"));
        s.add(new Step(10, () -> onServer(sp -> {   // the player's own, thirty days old: historical
            if (!(sp.level().getBlockEntity(new net.minecraft.core.BlockPos(1900, -60, -12)) instanceof com.fatemagecraft.field.WorkshopBlockEntity w)) return;
            w.abandon();
            com.fatemagecraft.field.WorkshopService.claim(sp, w);
            w.setAge(com.fatemagecraft.field.places.PlacePiece.HISTORICAL);
            com.fatemagecraft.field.WorkshopService.status(sp, w);
        })));
        s.add(shot(20, "66_workshops_historical"));
        s.add(new Step(10, () -> {   // dug in under a dozen blocks of stone: a Workshop of the Earth
            cmd("setblock 1896 -60 -10 air");
            cmd("setblock 1904 -60 -10 air");
            cmd("fill 1890 -60 -22 1910 -45 -2 minecraft:stone replace air");
            cmd("fill 1892 -60 -20 1908 -57 -4 air replace minecraft:stone");
            cmd("setblock 1900 -60 -12 fatemagecraft:workshop_core");   // kept by the fills above (not stone)
            for (int x : new int[]{1894, 1900, 1906}) cmd("setblock " + x + " -57 -12 minecraft:lantern[hanging=true]");
            cmd("setblock 1900 -60 -18 fatemagecraft:ritual_circle[mode=conceal]");
            cmd("tp @p 1900.5 -60 -5 180 15");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        s.add(new Step(10, () -> onServer(sp -> {
            if (!(sp.level().getBlockEntity(new net.minecraft.core.BlockPos(1900, -60, -12)) instanceof com.fatemagecraft.field.WorkshopBlockEntity w)) return;
            com.fatemagecraft.field.WorkshopService.claim(sp, w);   // the status line is too long to show the kind: say it alone
            sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.fatemagecraft.workshop_claimed_"
                    + w.kind().name().toLowerCase(java.util.Locale.ROOT)).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
        })));
        s.add(shot(20, "66_workshops_earth"));
        s.add(new Step(10, () -> {   // high under open sky: a Workshop of the Heavens
            cmd("fill 1895 159 -17 1905 159 -7 minecraft:smooth_stone");
            cmd("setblock 1900 160 -12 fatemagecraft:workshop_core");
            cmd("setblock 1897 160 -9 fatemagecraft:bounded_field_stone[mode=alarm]");
            cmd("setblock 1903 160 -9 fatemagecraft:bounded_field_stone[mode=alarm]");
            cmd("tp @p 1900.5 160 -7.5 180 35");
        }));
        s.add(new Step(10, () -> onServer(sp -> {
            if (!(sp.level().getBlockEntity(new net.minecraft.core.BlockPos(1900, 160, -12)) instanceof com.fatemagecraft.field.WorkshopBlockEntity w)) return;
            com.fatemagecraft.field.WorkshopService.claim(sp, w);   // the status line is too long to show the kind: say it alone
            sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.fatemagecraft.workshop_claimed_"
                    + w.kind().name().toLowerCase(java.util.Locale.ROOT)).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        })));
        s.add(shot(20, "66_workshops_heavens"));
        s.add(new Step(2, () -> {   // tidy up, then the Tohsaka residence on raised ground (the flat world is too shallow for its cellar)
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("fill 1895 159 -17 1905 160 -7 air");
            cmd("fill 1890 -60 -22 1910 -45 -2 air");
            cmd("tp @p 1985 -36 -16");
        }));
        s.add(new Step(40, () -> {
            for (int y = -60; y <= -50; y += 5)   // in slabs: one fill may set at most 32768 blocks
                cmd("fill 1940 " + y + " -20 2000 " + Math.min(y + 4, -50) + " 40 minecraft:stone");
            cmd("fill 1940 -49 -20 2000 -49 40 minecraft:grass_block");
            cmd("place structure fatemagecraft:tohsaka_residence 1960 -48 0");
            cmd("effect give @p minecraft:night_vision 60 0 true");
        }));
        s.add(new Step(20, () -> onServer(ScreenshotTour::viewTohsakaBasement)));
        s.add(shot(40, "66_workshops_tohsaka_basement"));
        s.add(new Step(2, () -> onServer(sp -> {
            com.fatemagecraft.registry.ModAttachments.get(sp).setWorkshop(null);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            cmd("effect clear @p");
            cmd("forceload remove 1880 -30 2010 50");
        })));

        // ---- Spatial magecraft: a barrier isolated from space, Flash Air, a transfer, Hounouden and Shuku, Rokudou Kyoukai, the Ogawa Apartment ----
        section("spatial");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("forceload add 2100 -50 2250 60");
            cmd("tp @p 2150.5 -60 4.5 180 20");
        }));
        s.add(new Step(60, () -> {   // a runestone set to ISOLATE, a vindicator shut inside; beside it a pig in a cast cage
            cmd("kill @e[type=!minecraft:player,x=2150,y=-60,z=0,distance=..60]");
            cmd("clear @p");
            cmd("time set day");
            cmd("weather clear");
            cmd("difficulty easy");   // the tour world is peaceful, where the vindicators would vanish
            cmd("gamerule spawn_mobs false");
            cmd("setblock 2147 -60 -6 fatemagecraft:bounded_field_stone[mode=isolate]");
            cmd("summon minecraft:vindicator 2148.5 -60 -4.5 {NoAI:1b}");
            cmd("summon minecraft:pig 2156.5 -60 -3.5 {NoAI:1b}");
        }));
        s.add(new Step(5, () -> onServer(sp -> {
            var level = sp.level();
            if (!(level.getBlockEntity(new net.minecraft.core.BlockPos(2147, -60, -6)) instanceof com.fatemagecraft.field.BoundedFieldBlockEntity be)) return;
            be.claim(sp);
            be.setPrana(200);
            level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(2154, -61, -6, 2159, -57, -1),
                    e -> e.getType() == net.minecraft.world.entity.EntityTypes.PIG).forEach(pig -> com.fatemagecraft.field.Isolation.cage(level, pig, sp));
            com.fatemagecraft.field.Isolation.wall(level, be.center(), be.radius());
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        })));
        s.add(shot(10, "67_spatial_isolation"));
        s.add(new Step(5, () -> {   // Shape Replacement: a pickaxe turned axe in hand, a row of stone bricks worn further down their ladder
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("kill @e[type=!minecraft:player,x=2150,y=-60,z=0,distance=..60]");
            cmd("setblock 2147 -60 -6 air");
            cmd("tp @p 2150.5 -60 4.5 180 30");
            for (int k = 0; k < 7; k++) cmd("setblock " + (2147 + k) + " -60 0 minecraft:stone_bricks");
            cmd("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe");
        }));
        s.add(new Step(5, () -> onServer(sp -> {
            var level = sp.level();
            for (int k = 0; k < 7; k++)
                for (int i = 0; i < k; i++)
                    com.fatemagecraft.magecraft.craft.DisplacementCrafts.ShapeReplacement.swapBlock(sp, level, new net.minecraft.core.BlockPos(2147 + k, -60, 0));
            com.fatemagecraft.registry.ModMagecraft.SHAPE_REPLACEMENT.get().perform(sp, level, com.fatemagecraft.registry.ModAttachments.get(sp), 1f);
        })));
        s.add(shot(8, "67_spatial_shape_replacement"));
        s.add(new Step(5, () -> {   // a DISPLACE field: the vindicator that walks in is set out past the far edge
            cmd("fill 2147 -60 0 2153 -60 0 air");
            cmd("clear @p");
            cmd("setblock 2150 -60 -8 fatemagecraft:bounded_field_stone[mode=displace]");
            cmd("summon minecraft:vindicator 2150.5 -60 -3.5 {NoAI:1b}");
        }));
        s.add(new Step(5, () -> onServer(sp -> {
            var level = sp.level();
            if (!(level.getBlockEntity(new net.minecraft.core.BlockPos(2150, -60, -8)) instanceof com.fatemagecraft.field.BoundedFieldBlockEntity be)) return;
            be.claim(sp);
            be.setPrana(200);
            for (var v : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(2148, -61, -6, 2153, -57, -1),
                    e -> e.getType() == net.minecraft.world.entity.EntityTypes.VINDICATOR))
                com.fatemagecraft.field.Displacement.displace(v, v.position().add(0, 0, be.radius()));
            com.fatemagecraft.field.Displacement.shimmer(level, be.center().add(0, 1, 0));
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        })));
        s.add(shot(4, "67_spatial_displace"));
        s.add(new Step(5, () -> {   // the player's own established Workshop: a transfer across it
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("kill @e[type=!minecraft:player,x=2150,y=-60,z=0,distance=..60]");
            cmd("setblock 2150 -60 -8 air");
            cmd("setblock 2150 -60 -6 fatemagecraft:workshop_core");
        }));
        s.add(new Step(5, () -> onServer(sp -> {
            if (!(sp.level().getBlockEntity(new net.minecraft.core.BlockPos(2150, -60, -6)) instanceof com.fatemagecraft.field.WorkshopBlockEntity w)) return;
            com.fatemagecraft.field.WorkshopService.claim(sp, w);
            w.setAge(com.fatemagecraft.field.WorkshopBlockEntity.TIER_DAYS[com.fatemagecraft.field.SpatialTransfer.TRANSFER_TIER] * com.fatemagecraft.field.WorkshopBlockEntity.DAY);
            com.fatemagecraft.field.SpatialTransfer.transfer(sp, new net.minecraft.world.phys.Vec3(2150.5, -60, -1.5));
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        })));
        s.add(shot(3, "67_spatial_transfer"));
        s.add(new Step(5, () -> {   // the same Workshop after 64 deaths: Hounouden, and Shuku crushing a vindicator's space
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 2150.5 -60 6.5 180 15");
            cmd("summon minecraft:vindicator 2150.5 -60 -1.5 {NoAI:1b}");
        }));
        s.add(new Step(5, () -> onServer(sp -> {
            var level = sp.level();
            if (!(level.getBlockEntity(new net.minecraft.core.BlockPos(2150, -60, -6)) instanceof com.fatemagecraft.field.WorkshopBlockEntity w)) return;
            w.setDeaths(com.fatemagecraft.field.Hounouden.DEATHS);
            com.fatemagecraft.field.Hounouden.ring(level, net.minecraft.world.phys.Vec3.atCenterOf(w.getBlockPos()).add(0, 0.2, 0), 6);
            level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(2148, -61, -4, 2153, -57, 1),
                    e -> e.getType() == net.minecraft.world.entity.EntityTypes.VINDICATOR)
                    .forEach(v -> com.fatemagecraft.magecraft.craft.Shuku.fold(level, v.getBoundingBox().getCenter()));
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        })));
        s.add(shot(3, "67_spatial_hounouden_shuku"));
        s.add(new Step(5, () -> {   // Rokudou Kyoukai: the three layers raised round the player, a vindicator held still in the outer one
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("kill @e[type=!minecraft:player,x=2150,y=-60,z=0,distance=..60]");
            cmd("setblock 2150 -60 -6 air");
            cmd("tp @p 2150.5 -60 4.5 180 20");
            cmd("summon minecraft:vindicator 2150.5 -60 0.5 {NoAI:1b}");
        }));
        s.add(new Step(5, () -> onServer(sp -> {
            com.fatemagecraft.registry.ModAttachments.get(sp).setWorkshop(null);
            com.fatemagecraft.magecraft.craft.RokudouKyoukai.raise(sp, sp.level(), sp.level().getGameTime());
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        })));
        s.add(shot(5, "67_spatial_rokudou_kyoukai"));
        s.add(new Step(2, () -> onServer(sp -> {   // let the field go, so it does not follow the player to the Ogawa Apartment
            try {
                Field f = com.fatemagecraft.magecraft.craft.RokudouKyoukai.class.getDeclaredField("RAISED");
                f.setAccessible(true);
                ((java.util.Map<?, ?>) f.get(null)).remove(sp.getUUID());
            } catch (ReflectiveOperationException e) { LOG.warn("Rokudou Kyoukai left standing", e); }
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("kill @e[type=!minecraft:player,x=2150,y=-60,z=0,distance=..60]");
            cmd("difficulty peaceful");   // night falls at the apartment: nothing should spawn into the shot
            cmd("tp @p 2210 -36 -40");
        })));
        s.add(new Step(40, () -> {   // the Ogawa Apartment on raised ground (its sewer needs depth the flat world lacks)
            for (int y = -60; y <= -50; y += 5)
                cmd("fill 2180 " + y + " -20 2240 " + Math.min(y + 4, -50) + " 40 minecraft:stone");
            cmd("fill 2180 -49 -20 2240 -49 40 minecraft:grass_block");
            cmd("place structure fatemagecraft:ogawa_apartment 2196 -48 0");
            cmd("time set 13000");
        }));
        s.add(new Step(20, () -> onServer(sp -> viewOgawa(sp, false))));
        s.add(shot(30, "67_spatial_ogawa_apartment"));
        s.add(new Step(5, () -> onServer(sp -> viewOgawa(sp, true))));
        s.add(shot(20, "67_spatial_ogawa_top_floor"));
        s.add(new Step(2, () -> {
            cmd("effect clear @p");
            cmd("time set day");
            cmd("forceload remove 2100 -50 2250 60");
        }));

        // ---- the Holy Grail War: Command Spells on the back of the hand ----
        section("grail");
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("tp @p 1700.5 -60 -6 0 0");
            cmd("clear @p");
            onServer(com.fatemagecraft.grail.CommandSpells::grant);
        }));
        s.add(shot(20, "63_command_spells"));
        s.add(new Step(2, () -> onServer(sp -> com.fatemagecraft.grail.CommandSpells.spend(sp, com.fatemagecraft.grail.CommandSpells.Order.PRANA))));
        s.add(shot(20, "63_command_spells_spent"));
        s.add(new Step(10, () -> cmd("setblock 1700 -60 -2 fatemagecraft:summoning_circle")));
        s.add(shot(20, "63_summoning_circle"));
        s.add(new Step(2, () -> onServer(sp -> {   // the Summoning Ritual, Avalon as catalyst
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setCircuitsActive(true);
            d.setOd(d.odMax());
            com.fatemagecraft.grail.Summoning.summon(sp, new net.minecraft.core.BlockPos(1700, -60, -2),
                    new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.AVALON.get()));
        })));
        s.add(shot(4, "63_summoning"));
        s.add(new Step(30, () -> onServer(sp -> {   // the Servant (the shared body and base skin until each Servant's own)
            var e = com.fatemagecraft.grail.Servants.body(sp);
            if (e != null) { e.snapTo(sp.getX(), sp.getY(), sp.getZ() + 3.5, 180, 0); e.setYHeadRot(180); e.setNoAi(true); }
        })));
        s.add(shot(30, "63_servant"));
        s.add(new Step(2, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            if (e != null) { e.setNoAi(false); e.triggerAnim("action", "attack"); }
        })));
        s.add(shot(6, "63_servant_attack"));
        s.add(new Step(10, () -> {   // a golem down the field, then Excalibur at it, the Master paying
            cmd("summon minecraft:iron_golem 1718.5 -60 3.5 {NoAI:1b}");
            cmd("tp @p 1694.5 -56.5 -9 -20 18");   // above her, so the beam crosses the grass and not the horizon
        }));
        s.add(new Step(10, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            var golem = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(30), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).stream().findFirst();
            if (e != null && golem.isPresent()) { e.snapTo(1700.5, -60, -1.5, 0, 0); e.setNoAi(true); e.setTarget(golem.get()); }
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setOd(d.odMax());
            com.fatemagecraft.grail.Servants.releaseNoblePhantasm(sp);
        })));
        s.add(shot(4, "63_excalibur"));
        s.add(new Step(10, () -> {   // a magus's borrowed Noble Phantasms (Partial Access)
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("clear @p");
            onServer(sp -> {
                for (var it : java.util.List.of(com.fatemagecraft.registry.ModItems.BORROWED_INVISIBLE_AIR.get(), com.fatemagecraft.registry.ModItems.BORROWED_EXCALIBUR.get())) {
                    var st = new net.minecraft.world.item.ItemStack(it);
                    st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                    sp.getInventory().add(st);
                }
            });
            mc.player.getInventory().setSelectedSlot(1);
            cmd("tp @p 1700.5 -60 -6 0 0");
        }));
        s.add(shot(20, "63_partial_access"));
        s.add(new Step(10, () -> onServer(sp -> {   // Archer: Saber goes back, EMIYA is called in her place
            com.fatemagecraft.grail.Servants.astralize(sp);
            sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
            com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.EMIYA);
            mc.execute(() -> mc.player.getInventory().setSelectedSlot(8));   // the client owns the selected slot
            var e = com.fatemagecraft.grail.Servants.body(sp);
            if (e != null) { e.snapTo(sp.getX(), sp.getY(), sp.getZ() + 3.5, 180, 0); e.setYHeadRot(180); e.setNoAi(true); }
        })));
        s.add(shot(30, "63_archer"));
        s.add(new Step(10, () -> {   // two golems down the field, then Unlimited Blade Works at them
            cmd("summon minecraft:iron_golem 1714.5 -60 8.5 {NoAI:1b}");
            cmd("summon minecraft:iron_golem 1688.5 -60 10.5 {NoAI:1b}");
            cmd("tp @p 1700.5 -57 -12 0 18");
        }));
        s.add(new Step(12, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            if (e != null) { e.snapTo(1700.5, -60, -4.5, 0, 0); e.setNoAi(true); e.setTarget(null); }
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setOd(d.odMax());
            com.fatemagecraft.grail.Servants.releaseNoblePhantasm(sp);
        })));
        s.add(shot(5, "63_unlimited_blade_works"));
        s.add(new Step(10, () -> {   // a magus's borrowed hill of swords
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            onServer(sp -> {
                com.fatemagecraft.grail.Servants.astralize(sp);
                var st = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BORROWED_UNLIMITED_BLADE_WORKS.get());
                st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                sp.getInventory().setItem(2, st);
            });
            mc.player.getInventory().setSelectedSlot(2);
            cmd("tp @p 1700.5 -60 -6 0 0");
        }));
        s.add(shot(20, "63_partial_access_ubw"));
        s.add(new Step(10, () -> onServer(sp -> {   // Lancer: Cu Chulainn is called in Archer's place
            com.fatemagecraft.grail.Servants.astralize(sp);
            sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
            com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.CU_CHULAINN);
            mc.execute(() -> mc.player.getInventory().setSelectedSlot(8));   // the client owns the selected slot
            var e = com.fatemagecraft.grail.Servants.body(sp);
            if (e != null) { e.snapTo(sp.getX(), sp.getY(), sp.getZ() + 3.5, 180, 0); e.setYHeadRot(180); e.setNoAi(true); }
        })));
        s.add(shot(30, "63_lancer"));
        s.add(new Step(10, () -> {   // three golems down the field, then the Soaring Spear at them
            cmd("summon minecraft:iron_golem 1700.5 -60 16.5 {NoAI:1b}");
            cmd("summon minecraft:iron_golem 1703.5 -60 18.5 {NoAI:1b}");
            cmd("summon minecraft:iron_golem 1697.5 -60 19.5 {NoAI:1b}");
            cmd("tp @p 1701.5 -57.5 -13 0 10");   // behind Lancer, down his line
        }));
        s.add(new Step(12, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            var foe = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(60), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM)
                    .stream().min(java.util.Comparator.comparingDouble(g -> g.distanceToSqr(1700.5, -60, 17.5))).orElse(null);
            if (e != null) { e.snapTo(1700.5, -60, -4.5, 0, 0); e.setNoAi(true); e.setTarget(foe); }
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setOd(d.odMax());
            com.fatemagecraft.grail.Servants.releaseNoblePhantasm(sp);
        })));
        s.add(shot(4, "63_gae_bolg"));
        s.add(new Step(10, () -> {   // a magus's borrowed Gae Bolg
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            onServer(sp -> {
                com.fatemagecraft.grail.Servants.astralize(sp);
                var st = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BORROWED_GAE_BOLG.get());
                st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                sp.getInventory().setItem(2, st);
            });
            mc.player.getInventory().setSelectedSlot(2);
            cmd("tp @p 1700.5 -60 -6 0 0");
        }));
        s.add(shot(20, "63_partial_access_gae_bolg"));
        s.add(new Step(10, () -> onServer(sp -> {   // Rider: Medusa is called in Lancer's place
            sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(200), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());   // strays from earlier shots
            com.fatemagecraft.grail.Servants.astralize(sp);
            sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
            com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.MEDUSA);
            mc.execute(() -> mc.player.getInventory().setSelectedSlot(8));   // the client owns the selected slot
            var e = com.fatemagecraft.grail.Servants.body(sp);
            if (e != null) { e.snapTo(sp.getX(), sp.getY(), sp.getZ() + 3.5, 180, 0); e.setYHeadRot(180); e.setNoAi(true); }
        })));
        s.add(shot(30, "63_rider"));
        s.add(new Step(10, () -> {   // three golems down the field, then Bellerophon's charge through them
            cmd("summon minecraft:iron_golem 1700.5 -60 16.5 {NoAI:1b}");
            cmd("summon minecraft:iron_golem 1703.5 -60 22.5 {NoAI:1b}");
            cmd("summon minecraft:iron_golem 1698.5 -60 28.5 {NoAI:1b}");
            cmd("tp @p 1722.5 -56 12 90 10");   // beside her line, to see the comet cross the field
        }));
        s.add(new Step(12, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            var foe = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(60), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM)
                    .stream().min(java.util.Comparator.comparingDouble(g -> g.distanceToSqr(1700.5, -60, 16.5))).orElse(null);
            if (e != null) { e.snapTo(1700.5, -60, -4.5, 0, 0); e.setNoAi(true); e.setTarget(foe); }
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setOd(d.odMax());
            com.fatemagecraft.grail.Servants.releaseNoblePhantasm(sp);
        })));
        s.add(shot(4, "63_bellerophon"));
        s.add(new Step(10, () -> {   // a crowd round her: Blood Fort Andromeda
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("summon minecraft:iron_golem 1704.5 -60 3.5 {NoAI:1b}");   // the tour is on Peaceful: golems, set on her, stand in for a crowd
            cmd("summon minecraft:iron_golem 1696.5 -60 4.5 {NoAI:1b}");
            cmd("summon minecraft:iron_golem 1700.5 -60 8.5 {NoAI:1b}");
            cmd("tp @p 1700.5 -55 -10 0 25");
        }));
        s.add(new Step(12, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            var crowd = sp.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM);
            if (e != null) {
                e.snapTo(1700.5, -60, 3.5, 180, 0); e.setNoAi(true); e.airReady = 0;
                crowd.forEach(g -> g.setTarget(e));
                if (!crowd.isEmpty()) e.setTarget(crowd.get(0));
            }
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setOd(d.odMax());
            if (e != null) com.fatemagecraft.grail.Servants.combatTick(e);
        })));
        s.add(shot(4, "63_blood_fort_andromeda"));
        s.add(new Step(10, () -> {   // a magus's borrowed Bellerophon
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            onServer(sp -> {
                com.fatemagecraft.grail.Servants.astralize(sp);
                var st = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BORROWED_BELLEROPHON.get());
                st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                sp.getInventory().setItem(2, st);
            });
            mc.player.getInventory().setSelectedSlot(2);
            cmd("tp @p 1700.5 -60 -6 0 0");
        }));
        s.add(shot(20, "63_partial_access_bellerophon"));
        s.add(new Step(10, () -> onServer(sp -> {   // Caster: Medea is called in Rider's place
            sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());   // strays from earlier shots
            com.fatemagecraft.grail.Servants.astralize(sp);
            sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
            com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.MEDEA);
            mc.execute(() -> mc.player.getInventory().setSelectedSlot(8));   // the client owns the selected slot
            var e = com.fatemagecraft.grail.Servants.body(sp);
            if (e != null) { e.snapTo(sp.getX(), sp.getY(), sp.getZ() + 3.5, 180, 0); e.setYHeadRot(180); e.setNoAi(true); }
        })));
        s.add(shot(30, "63_caster"));
        s.add(new Step(10, () -> {   // a golem down the field, then High-Speed Divine Words' Rain of Light on it
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("summon minecraft:iron_golem 1700.5 -60 14.5 {NoAI:1b}");
            cmd("tp @p 1711.5 -56 6 90 15");   // beside her line, to see the beams cross the field
        }));
        s.add(new Step(12, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            var foe = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(60), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM)
                    .stream().findFirst().orElse(null);
            if (e != null && foe != null) {
                e.snapTo(1700.5, -60, 1.5, 0, 0); e.setNoAi(true); e.setTarget(foe); e.airReady = 0;
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                d.setOd(d.odMax());
                com.fatemagecraft.grail.Servants.combatTick(e);
            }
        })));
        s.add(shot(2, "63_rain_of_light"));
        s.add(new Step(10, () -> {   // Caster calls Assassin to the circle, his gate
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("setblock 1700 -60 -2 fatemagecraft:summoning_circle");
            cmd("tp @p 1700.5 -59 -9 0 10");
            onServer(sp -> {
                var e = com.fatemagecraft.grail.Servants.body(sp);
                if (e != null) { e.snapTo(1703, -60, -1.5, 135, 0); e.setYHeadRot(135); }
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                d.setOd(d.odMax());
                com.fatemagecraft.grail.Summoning.summon(sp, new net.minecraft.core.BlockPos(1700, -60, -2), net.minecraft.world.item.ItemStack.EMPTY);
                sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == com.fatemagecraft.grail.ServantKind.SASAKI_KOJIROU)
                        .forEach(k -> { k.setNoAi(true); k.snapTo(1700.5, -60, -1.5, 180, 0); k.setYHeadRot(180); });
            });
        }));
        s.add(shot(20, "63_kojirou_summoned"));
        s.add(new Step(10, () -> {   // a magus's borrowed Rule Breaker
            onServer(sp -> {
                sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == com.fatemagecraft.grail.ServantKind.SASAKI_KOJIROU).forEach(k -> k.discard());
                com.fatemagecraft.grail.Servants.astralize(sp);
                var st = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BORROWED_RULE_BREAKER.get());
                st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                sp.getInventory().setItem(2, st);
            });
            mc.player.getInventory().setSelectedSlot(2);
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("tp @p 1700.5 -60 -6 0 0");
        }));
        s.add(shot(20, "63_partial_access_rule_breaker"));
        s.add(new Step(10, () -> {   // Assassin: Caster calls Kojirou back to his gate, and stands aside unseen
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("setblock 1700 -60 -2 fatemagecraft:summoning_circle");
            cmd("tp @p 1700.5 -59 -6.5 0 8");
            mc.player.getInventory().setSelectedSlot(8);
            onServer(sp -> {
                sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());   // strays from earlier shots
                com.fatemagecraft.grail.Servants.materialize(sp);
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                d.setOd(d.odMax());
                com.fatemagecraft.grail.Summoning.summon(sp, new net.minecraft.core.BlockPos(1700, -60, -2), net.minecraft.world.item.ItemStack.EMPTY);
                com.fatemagecraft.grail.Servants.astralize(sp);
                sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == com.fatemagecraft.grail.ServantKind.SASAKI_KOJIROU)
                        .forEach(k -> { k.setNoAi(true); k.snapTo(1700.5, -60, -1.5, 180, 0); k.setYHeadRot(180); });
            });
        }));
        s.add(shot(20, "63_assassin"));
        s.add(new Step(10, () -> {   // a golem comes up to the gate; seen from the side
            cmd("summon minecraft:iron_golem 1700.5 -60 1.5 {NoAI:1b}");
            cmd("tp @p 1706.5 -58.5 0 90 12");
        }));
        s.add(new Step(12, () -> onServer(sp -> {
            var foe = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(60), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM)
                    .stream().min(java.util.Comparator.comparingDouble(g -> g.distanceToSqr(1700.5, -60, 1.5))).orElse(null);
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == com.fatemagecraft.grail.ServantKind.SASAKI_KOJIROU).forEach(k -> {
                if (foe == null) return;
                k.snapTo(1700.5, -60, -1.5, 0, 0); k.setYHeadRot(0); k.setYBodyRot(0); k.setTarget(foe); k.npReady = 0; k.airReady = 0;
                com.fatemagecraft.grail.Servants.combatTick(k);
            });
        })));
        s.add(shot(1, "63_tsubame_gaeshi"));
        s.add(new Step(10, () -> {   // a magus's borrowed Monohoshi Zao
            onServer(sp -> {
                sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == com.fatemagecraft.grail.ServantKind.SASAKI_KOJIROU).forEach(k -> k.discard());
                sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());
                var st = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BORROWED_MONOHOSHI_ZAO.get());
                st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                sp.getInventory().setItem(2, st);
            });
            mc.player.getInventory().setSelectedSlot(2);
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("tp @p 1700.5 -60 -6 0 0");
        }));
        s.add(shot(20, "63_partial_access_tsubame_gaeshi"));
        s.add(new Step(10, () -> {   // Berserker: Heracles with the axe-sword, a head taller than the rest
            mc.player.getInventory().setSelectedSlot(8);
            cmd("tp @p 1700.5 -59 -9.5 0 4");
            onServer(sp -> {
                com.fatemagecraft.grail.Servants.astralize(sp);
                sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
                sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());
                com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.HERACLES);
                var e = com.fatemagecraft.grail.Servants.body(sp);
                if (e != null) { e.setNoAi(true); e.snapTo(1700.5, -60, -3.5, 180, 0); e.setYHeadRot(180); e.setYBodyRot(180); }
            });
        }));
        s.add(shot(30, "63_berserker"));
        s.add(new Step(10, () -> {   // God Hand: struck down by a great blow, he rises again; seen from the side
            cmd("summon minecraft:iron_golem 1700.5 -60 0.5 {NoAI:1b}");
            cmd("tp @p 1708 -58.5 -2 90 10");
        }));
        s.add(new Step(6, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            var foe = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(60), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).stream().findFirst().orElse(null);
            if (e == null || foe == null) return;
            e.snapTo(1700.5, -60, -3.5, 0, 0); e.setYHeadRot(0); e.setYBodyRot(0);
            e.damageCooldownTime = 0;
            e.hurtServer(sp.level(), sp.level().damageSources().mobAttack(foe), e.getHealth() + 40);
        })));
        s.add(shot(1, "63_god_hand"));
        s.add(new Step(10, () -> {   // a magus's borrowed God Hand
            onServer(sp -> {
                com.fatemagecraft.grail.Servants.astralize(sp);
                sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
                sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());
                var st = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BORROWED_GOD_HAND.get());
                st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                sp.getInventory().setItem(2, st);
            });
            mc.player.getInventory().setSelectedSlot(2);
            cmd("tp @p 1700.5 -60 -6 0 0");
        }));
        s.add(shot(20, "63_partial_access_god_hand"));
        s.add(new Step(10, () -> {   // Trance Mediumship: Avalon and the heavier offerings round the circle
            onServer(sp -> sp.getInventory().setItem(2, net.minecraft.world.item.ItemStack.EMPTY));
            String[][] laid = {{"1702 -60 -2", "fatemagecraft:avalon", "1"}, {"1698 -60 -2", "minecraft:diamond", "8"},
                    {"1700 -60 0", "minecraft:glowstone_dust", "8"}, {"1702 -60 0", "fatemagecraft:blood_vial", "3"}};
            for (String[] l : laid) {
                cmd("setblock " + l[0] + " fatemagecraft:ritual_pedestal");
                cmd("data merge block " + l[0] + " {item:{id:\"" + l[1] + "\",count:" + l[2] + "}}");
            }
            cmd("tp @p 1700.5 -59 -6.5 0 30");
        }));
        s.add(new Step(6, () -> onServer(sp -> {
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setCircuitQuantity(60);
            d.setCircuitQuality(2.5f);
            d.setOd(d.odMax());
            d.setMana(d.manaCapacity());
            com.fatemagecraft.grail.SpiritualEvocation.perform(sp, new net.minecraft.core.BlockPos(1700, -60, -2), 0f);
        })));
        s.add(shot(8, "63_trance_mediumship"));
        s.add(new Step(10, () -> {   // the magus, Artoria within, releases Excalibur from their own hand
            for (String at : new String[]{"1702 -60 -2", "1698 -60 -2", "1700 -60 0", "1702 -60 0"}) cmd("setblock " + at + " minecraft:air");
            cmd("summon minecraft:iron_golem 1700.5 -60 14.5 {NoAI:1b}");
            cmd("summon minecraft:iron_golem 1702.5 -60 22.5 {NoAI:1b}");
            cmd("tp @p 1700.5 -60 -6 0 0");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        s.add(new Step(4, () -> onServer(sp -> com.fatemagecraft.grail.TranceMediumship.release(sp))));
        s.add(new Step(2, () -> cmd("tp @p 1700.5 -60 -6 -50 20")));   // turned aside, so the beam crosses the frame
        s.add(shot(4, "63_trance_excalibur"));
        s.add(new Step(2, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            onServer(sp -> {
                com.fatemagecraft.grail.TranceMediumship.end(sp, false);
                sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());
            });
        }));
        s.add(new Step(2, () -> onServer(sp -> {
            com.fatemagecraft.grail.Servants.astralize(sp);
            sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
        })));
        s.add(new Step(2, () -> onServer(com.fatemagecraft.grail.CommandSpells::lose)));
        s.add(new Step(10, () -> {   // NPC Masters: the Fifth War's seven in a row, their Servants sent away
            cmd("tp @p 1700.5 -59 -9.5 0 8");
            onServer(sp -> {
                var level = sp.level();
                var canon = java.util.Arrays.stream(com.fatemagecraft.grail.MasterProfile.values()).filter(com.fatemagecraft.grail.MasterProfile::canon).toList();
                for (int i = 0; i < canon.size(); i++) {
                    var m = com.fatemagecraft.grail.NpcMasters.spawn(level, new net.minecraft.core.BlockPos(1694 + 2 * i, -60, 0), canon.get(i));
                    if (m == null) continue;
                    m.setNoAi(true); m.snapTo(1694.5 + 2 * i, -60, 0.5, 180, 0); m.setYHeadRot(180); m.setYBodyRot(180);
                }
                level.getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
            });
        }));
        s.add(shot(20, "63_npc_masters"));
        s.add(new Step(4, () -> onServer(sp -> {   // the common magi, every look, their Servants sent away
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.NPC_MASTER.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
            for (int i = 0; i < com.fatemagecraft.grail.MasterProfile.MAGUS_LOOKS; i++) {
                var m = com.fatemagecraft.grail.NpcMasters.spawn(sp.level(), new net.minecraft.core.BlockPos(1693, -60, 0), com.fatemagecraft.grail.MasterProfile.MAGUS);
                if (m == null) continue;
                m.setProfile(com.fatemagecraft.grail.MasterProfile.MAGUS, i);
                m.setNoAi(true); m.snapTo(1693.1 + 1.6 * i, -60, 0.5, 180, 0); m.setYHeadRot(180); m.setYBodyRot(180);
            }
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
        })));
        s.add(shot(20, "63_npc_magus"));
        s.add(new Step(4, () -> {   // Bazett orders Gáe Bolg at a golem; she keeps back behind Lancer
            cmd("summon minecraft:iron_golem 1700.5 -60 16.5 {NoAI:1b}");
            cmd("tp @p 1695.5 -59 -9.5 -25 12");
        }));
        s.add(new Step(4, () -> onServer(sp -> {
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.NPC_MASTER.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
            var m = com.fatemagecraft.grail.NpcMasters.spawn(sp.level(), new net.minecraft.core.BlockPos(1699, -60, -4), com.fatemagecraft.grail.MasterProfile.BAZETT);
            if (m == null) return;
            m.setNoAi(true); m.snapTo(1699.5, -60, -3.5, 0, 0); m.setYHeadRot(0); m.setYBodyRot(0);
            var l = m.servantEntity();
            if (l != null) { l.setNoAi(true); l.snapTo(1701.5, -60, 1.5, 0, 0); l.setYHeadRot(0); l.setYBodyRot(0); }
        })));
        s.add(new Step(6, () -> onServer(sp -> {
            var m = sp.level().getEntities(com.fatemagecraft.registry.ModEntities.NPC_MASTER.get(), e -> e.distanceToSqr(sp) < 400).stream().findFirst().orElse(null);
            var foe = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(60), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).stream().findFirst().orElse(null);
            if (m == null || foe == null || m.servantEntity() == null) return;
            m.servantEntity().setTarget(foe);
            m.orderNoblePhantasm(m.servantEntity(), foe);
        })));
        s.add(shot(3, "63_npc_master_fight"));
        s.add(new Step(2, () -> onServer(sp -> {
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.NPC_MASTER.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
            sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());
        })));

        s.add(new Step(4, () -> {   // the Holy Grail War begins around the player: Masters placed in a ring, the status bar up
            cmd("tp @p 1700.5 -59 -12.5 0 6");
            onServer(sp -> com.fatemagecraft.grail.HolyGrailWar.start(sp.level(), new net.minecraft.core.BlockPos(1700, -60, 6), 20));
        }));
        s.add(shot(50, "63_grail_war_begins"));
        s.add(new Step(4, () -> {   // the last seat stands: the Grail manifests at the centre (a clean Grail for this shot)
            cmd("tp @p 1700.5 -59 -14.5 0 -22");
            onServer(sp -> sp.level().getGameRules().set(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get(), false, sp.level().getServer()));
            onServer(sp -> com.fatemagecraft.grail.HolyGrailWar.end(sp.level()));
        }));
        s.add(shot(6, "63_grail_manifests"));
        s.add(new Step(2, () -> onServer(sp -> {
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.NPC_MASTER.get(), e -> e.distanceToSqr(sp) < 2500).forEach(e -> e.discard());
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), e -> e.distanceToSqr(sp) < 2500).forEach(e -> e.discard());
            sp.level().getServer().overworld().setData(com.fatemagecraft.registry.ModAttachments.GRAIL_WAR, com.fatemagecraft.grail.HolyGrailWar.State.NONE);
            com.fatemagecraft.grail.CommandSpells.lose(sp);
            sp.level().getServer().overworld().setData(com.fatemagecraft.registry.ModAttachments.GRAIL_SPELLS, com.fatemagecraft.grail.GrailSpells.NONE);
        })));
        // the tainted Grail (step 14): the black mud pours out and burns; Saber swallowed by it; Avenger
        s.add(new Step(4, () -> {
            cmd("tp @p 1700.5 -55 -9 0 28");
            onServer(sp -> {
                var level = sp.level();
                level.getGameRules().set(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get(), true, level.getServer());
                com.fatemagecraft.grail.HolyGrailWar.manifestVfx(level, new net.minecraft.world.phys.Vec3(1700.5, -59.8, 6.5));
                com.fatemagecraft.grail.BlackMudBlock.pour(level, new net.minecraft.core.BlockPos(1700, -60, 6));
            });
        }));
        s.add(shot(12, "63_black_mud"));
        s.add(new Step(10, () -> {
            cmd("tp @p 1700.5 -59 -13.5 0 8");
            onServer(sp -> {
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                d.setCircuitsActive(true);
                d.setOd(d.odMax());
                sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
                com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.ARTORIA);
                var e = com.fatemagecraft.grail.Servants.body(sp);
                if (e == null) return;
                sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(300), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).forEach(g -> g.discard());
                com.fatemagecraft.grail.BlackMudBlock.swallow(sp.level(), e);   // swallowed by the mud, then stood out of it, so she is not drawn burning
                e.snapTo(1700.5, -60, -9.5, 180, 0); e.setYHeadRot(180); e.setYBodyRot(180); e.setNoAi(true);
                e.clearFire();
            });
        }));
        s.add(shot(30, "63_saber_alter"));
        s.add(new Step(10, () -> {   // Excalibur Morgan down the field
            cmd("summon minecraft:iron_golem 1718.5 -60 6.5 {NoAI:1b}");
            cmd("tp @p 1719 -58.5 -14 37 4");   // off to the side, so the beam crosses the view
        }));
        s.add(new Step(10, () -> onServer(sp -> {
            var e = com.fatemagecraft.grail.Servants.body(sp);
            var golem = sp.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(40), g -> g.getType() == net.minecraft.world.entity.EntityTypes.IRON_GOLEM).stream().findFirst();
            if (e != null && golem.isPresent()) { e.snapTo(1700.5, -60, -9.5, 0, 0); e.clearFire(); e.setTarget(golem.get()); }
            var d = com.fatemagecraft.registry.ModAttachments.get(sp);
            d.setOd(d.odMax());
            com.fatemagecraft.grail.Servants.releaseNoblePhantasm(sp);
        })));
        s.add(shot(4, "63_excalibur_morgan"));
        s.add(new Step(10, () -> {   // Angra Mainyu, Avenger
            discardGolems();   // `kill` leaves golems standing on this server: discard them
            cmd("fill 1686 -62 -8 1714 -57 20 minecraft:air replace fatemagecraft:black_mud");
            cmd("tp @p 1700.5 -60 -6 0 0");
            onServer(sp -> {
                com.fatemagecraft.grail.Servants.astralize(sp);
                sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
                com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.ANGRA_MAINYU);
                var e = com.fatemagecraft.grail.Servants.body(sp);
                if (e != null) { e.snapTo(1700.5, -60, -2.5, 160, 0); e.setYHeadRot(160); e.setYBodyRot(160); e.setNoAi(true); }
            });
        }));
        s.add(shot(30, "63_angra_mainyu"));
        s.add(new Step(10, () -> {   // a magus's borrowed Excalibur Morgan and Verg Avesta
            onServer(sp -> {
                com.fatemagecraft.grail.Servants.astralize(sp);
                sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
                sp.getInventory().clearContent();
                for (var it : java.util.List.of(com.fatemagecraft.registry.ModItems.BORROWED_VERG_AVESTA.get(), com.fatemagecraft.registry.ModItems.BORROWED_EXCALIBUR_MORGAN.get())) {
                    var st = new net.minecraft.world.item.ItemStack(it);
                    st.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), sp.level().getGameTime() + 6000);
                    sp.getInventory().add(st);
                }
            });
            mc.player.getInventory().setSelectedSlot(1);
        }));
        s.add(shot(20, "63_partial_access_excalibur_morgan"));
        s.add(new Step(2, () -> cmd("clear @p")));
        // the Third Magic, Heaven's Feel (step 15): a clean Grail grants it; the Dress of Heaven, white and twisted; a soul into a vessel; the Einzbern rite
        s.add(new Step(4, () -> {
            cmd("tp @p 1740.5 -60 0.5 180 -10");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            onServer(sp -> {
                var o = sp.level().getServer().overworld();
                o.setData(com.fatemagecraft.registry.ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
                o.getGameRules().set(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get(), false, o.getServer());
                var seat = new com.fatemagecraft.grail.HolyGrailWar.Seat(com.fatemagecraft.grail.ServantClass.SABER, java.util.Optional.of(sp.getUUID()), true, false, false);
                o.setData(com.fatemagecraft.registry.ModAttachments.GRAIL_WAR, new com.fatemagecraft.grail.HolyGrailWar.State(com.fatemagecraft.grail.HolyGrailWar.Phase.UNDERWAY,
                        java.util.List.of(seat), new net.minecraft.core.BlockPos(1740, -60, -4), 20, 6, 0, java.util.Optional.empty()));
                com.fatemagecraft.grail.HolyGrailWar.end(sp.level());
            });
        }));
        s.add(shot(6, "63_third_granted"));
        s.add(new Step(40, () -> onServer(sp -> com.fatemagecraft.magic.third.HeavensFeel.dress(sp))));
        s.add(new Step(3, () -> onServer(sp -> com.fatemagecraft.magic.third.HeavensFeel.aura(sp.level(), sp, false, 5))));   // the Dress at its fullest for the shot
        s.add(shot(2, "63_dress_of_heaven"));
        s.add(new Step(4, () -> onServer(sp -> {   // the twisted Dress: the same Magic held through All the World's Evils
            com.fatemagecraft.magic.third.HeavensFeel.dress(sp);
            var o = sp.level().getServer().overworld();
            o.setData(com.fatemagecraft.registry.ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
            com.fatemagecraft.magic.MagicService.grant(sp, com.fatemagecraft.magic.TrueMagic.THIRD, true);
            com.fatemagecraft.magic.third.HeavensFeel.dress(sp);
            sp.clearFire();
        })));
        s.add(new Step(3, () -> onServer(sp -> com.fatemagecraft.magic.third.HeavensFeel.aura(sp.level(), sp, true, 5))));   // the Dress at its fullest for the shot
        s.add(shot(2, "63_dress_of_heaven_twisted"));
        s.add(new Step(4, () -> {
            onServer(sp -> {
                com.fatemagecraft.magic.third.HeavensFeel.dress(sp);
                sp.removeAllEffects();
                sp.clearFire();
                sp.setHealth(sp.getMaxHealth());
            });
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            cmd("setblock 1740 -60 -4 fatemagecraft:puppet_body");
            cmd("tp @p 1740.5 -60 0.5 180 20");
        }));
        s.add(new Step(6, () -> onServer(sp -> com.fatemagecraft.magic.third.HeavensFeel.vesselVfx(sp.level(), sp.position().add(0, 1.2, 0),
                new net.minecraft.world.phys.Vec3(1740.5, -60, -3.5), false))));
        s.add(shot(4, "63_soul_into_vessel"));
        s.add(new Step(4, () -> {   // the Einzbern rite: a homunculus Lesser Grail with seven souls by its maker's consecrated circle
            cmd("setblock 1740 -60 -4 minecraft:air");
            cmd("setblock 1740 -60 1 fatemagecraft:ritual_circle");   // under the player, who consecrates it
            cmd("tp @p 1740.5 -60 1.5 180 0");
            onServer(sp -> {
                var level = sp.level();
                level.getServer().overworld().setData(com.fatemagecraft.registry.ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
                if (level.getBlockEntity(new net.minecraft.core.BlockPos(1740, -60, 1)) instanceof com.fatemagecraft.field.BoundedFieldBlockEntity be) {
                    be.claim(sp);
                    for (int i = 0; i < com.fatemagecraft.field.FieldAnchor.RITUAL_SECONDS; i++) be.second(level);
                }
                sp.setData(com.fatemagecraft.registry.ModAttachments.ASSOCIATION, com.fatemagecraft.association.Admission.state(sp).withRank(com.fatemagecraft.association.MagusRank.BRAND));
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                d.setOd(d.odMax());
                d.setMana(d.manaCapacity());
                var hom = com.fatemagecraft.registry.ModEntities.HOMUNCULUS.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (hom == null) return;
                hom.snapTo(1740.5, -60, -3.5, 0, 0);
                level.addFreshEntity(hom);
                hom.born(sp, com.fatemagecraft.alchemy.Homunculus.Design.MAID, true);
                hom.setSouls(com.fatemagecraft.magic.third.HeavensFeel.LESSER_GRAIL_SOULS);
                com.fatemagecraft.magic.third.HeavensFeel.einzbernRite(sp, hom);
            });
        }));
        s.add(shot(6, "63_einzbern_rite"));
        s.add(new Step(2, () -> {
            cmd("setblock 1740 -60 1 minecraft:air");
            onServer(sp -> {
                var o = sp.level().getServer().overworld();
                o.setData(com.fatemagecraft.registry.ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
                o.setData(com.fatemagecraft.registry.ModAttachments.GRAIL_WAR, com.fatemagecraft.grail.HolyGrailWar.State.NONE);
                o.setData(com.fatemagecraft.registry.ModAttachments.GRAIL_SPELLS, com.fatemagecraft.grail.GrailSpells.NONE);
                o.getGameRules().set(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get(), true, o.getServer());
                com.fatemagecraft.grail.CommandSpells.lose(sp);
            });
        }));
        s.add(new Step(10, () -> {   // step 16: Artoria releases Avalon, the Everdistant Utopia, its holder her Master
            cmd("tp @p 1700.5 -59 -9.5 0 10");
            onServer(sp -> {
                sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
                com.fatemagecraft.grail.Servants.contract(sp, com.fatemagecraft.grail.ServantKind.ARTORIA);
                var e = com.fatemagecraft.grail.Servants.body(sp);
                if (e != null) { e.snapTo(1700.5, -60, -4.5, 180, 0); e.setNoAi(true); }
                com.fatemagecraft.emiya.Avalon.seal(sp);
                var d = com.fatemagecraft.registry.ModAttachments.get(sp);
                d.setOd(d.odMax());
                com.fatemagecraft.grail.Servants.releaseSecond(sp);
            });
        }));
        s.add(shot(3, "63_avalon_utopia"));
        s.add(new Step(2, () -> onServer(sp -> {
            sp.level().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), e -> e.distanceToSqr(sp) < 400).forEach(e -> e.discard());
            sp.setData(com.fatemagecraft.registry.ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
            sp.getPersistentData().remove("fatemagecraft:avalon");
        })));
        s.add(new Step(4, () -> {   // step 16: the Greater Grail in the Great Cavern under Ryuudou Temple (built on a raised floor: the flat world is too shallow)
            cmd("forceload add 1758 -32 1802 32");
            cmd("fill 1758 -21 -32 1802 -20 32 minecraft:stone");
            cmd("effect give @p minecraft:night_vision 60 0 true");
        }));
        s.add(new Step(20, () -> onServer(sp -> {
            var level = sp.level();
            var p = new com.fatemagecraft.field.places.RyuudouTemplePiece(level.getRandom(), 1760, -30);
            ryuudou = p;
            p.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                    new net.minecraft.world.level.levelgen.structure.BoundingBox(1700, level.getMinY(), -100, 1870, level.getMaxY(), 90),
                    net.minecraft.world.level.ChunkPos.containing(new net.minecraft.core.BlockPos(1760, 0, -30)), new net.minecraft.core.BlockPos(1760, -20, -30));
            var g = p.grail();
            var at = p.lookout();
            sp.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(g));
        })));
        s.add(shot(30, "63_greater_grail"));
        s.add(new Step(10, () -> onServer(sp -> view(sp, ryuudou, new int[]{16, com.fatemagecraft.field.places.RyuudouTemplePiece.SUMMIT + 2, com.fatemagecraft.field.places.RyuudouTemplePiece.CZ - 2}, new int[]{16, com.fatemagecraft.field.places.RyuudouTemplePiece.SUMMIT + 3, com.fatemagecraft.field.places.RyuudouTemplePiece.CZ + 4}))));
        s.add(shot(20, "63_ryuudou_hall"));
        s.add(new Step(4, () -> {   // Einzbern Castle, built the same way on a raised floor
            cmd("forceload add 1818 -34 1866 16");
            cmd("fill 1818 -21 -34 1866 -20 16 minecraft:stone");
        }));
        s.add(new Step(20, () -> onServer(sp -> {
            var level = sp.level();
            einzbern = new com.fatemagecraft.field.places.EinzbernCastlePiece(level.getRandom(), 1822, -30);
            einzbern.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                    new net.minecraft.world.level.levelgen.structure.BoundingBox(1760, level.getMinY(), -100, 1930, level.getMaxY(), 90),
                    net.minecraft.world.level.ChunkPos.containing(new net.minecraft.core.BlockPos(1822, 0, -30)), new net.minecraft.core.BlockPos(1822, -20, -30));
            view(sp, einzbern, new int[]{15, 1, 28}, new int[]{21, 4, 33});
        })));
        s.add(shot(20, "63_einzbern_lobby"));
        s.add(new Step(4, () -> onServer(sp -> view(sp, einzbern, new int[]{20, 9, 6}, new int[]{20, 3, 26}))));
        s.add(shot(20, "63_einzbern_courtyard"));
        s.add(new Step(4, () -> onServer(sp -> view(sp, einzbern, new int[]{12, -5, 28}, new int[]{4, -4, 32}))));
        s.add(shot(20, "63_einzbern_cellar"));
        s.add(new Step(4, () -> onServer(sp -> view(sp, einzbern, new int[]{30, 1, 15}, new int[]{36, 2, 15}))));
        s.add(shot(20, "63_einzbern_workshop"));
        s.add(new Step(2, () -> {
            cmd("effect clear @p");
            cmd("forceload remove 1758 -32 1802 32");
            cmd("forceload remove 1818 -34 1866 16");
        }));

        // ---- every overworld structure as it generated naturally on real ground (normal world only) ----
        section("terrain");
        if (NORMAL_WORLD) {
            s.add(new Step(2, () -> cmd("gamemode spectator @p")));
            for (String name : new String[]{"rail_zeppelin", "hill_of_swords", "church", "dead_apostle_lair", "branch_chapter", "matou_house", "clock_tower",
                    "tohsaka_residence", "garan_no_dou", "twin_towers_of_iselma", "adra_castle", "ryuudou_temple", "einzbern_castle"}) {
                s.add(new Step(2, () -> onServer(sp -> locate(sp, name))));
                s.add(new Step(260, () -> onServer(sp -> viewStructure(sp, false))));
                s.add(shot(40, "60_terrain_" + name + "_a"));
                s.add(new Step(2, () -> onServer(sp -> viewStructure(sp, true))));
                s.add(shot(40, "60_terrain_" + name + "_b"));
            }
        }

        // ---- every structure's variants side by side (flat world): picked from the corner, so each sits in a chunk of its own variant ----
        section("variants");
        if (!NORMAL_WORLD) {
            Object[][] kinds = {   // name, span, variants
                    {"rail_zeppelin", 122, 3}, {"hill_of_swords", 23, 3}, {"church", 37, 3}, {"dead_apostle_lair", 15, 3},
                    {"branch_chapter", 20, 3}, {"matou_house", 25, 2}, {"clock_tower", 125, 3},
                    {"tohsaka_residence", 23, 1}, {"garan_no_dou", 17, 1}, {"twin_towers_of_iselma", 52, 1}, {"adra_castle", 52, 1},
                    {"ryuudou_temple", 48, 1}, {"einzbern_castle", 41, 1}};
            int row = 1600;
            for (Object[] kind : kinds) {
                String name = (String) kind[0];
                int span = (int) kind[1], n = (int) kind[2], gap = Math.max(span, 32) + 24, z = row;
                for (int k = 0; k < n; k++) {
                    int cx = (1600 + k * gap) >> 4, cz = z >> 4;
                    while (com.fatemagecraft.util.GroundedPiece.variant(cx << 4, cz << 4, n) != k) cx++;
                    int x0 = cx << 4, z0 = cz << 4, k1 = k;
                    double mx = x0 + span / 2.0, mz = z0 + span / 2.0, far = Math.max(span, 32) * 0.7;
                    s.add(new Step(2, () -> {
                        cmd("forceload add " + (x0 - 16) + " " + (z0 - 16) + " " + (x0 + span + 16) + " " + (z0 + span + 16));
                        cmd("time set noon");
                        cmd("tp @p " + mx + " -40 " + mz);
                    }));
                    s.add(new Step(40, () -> {
                        cmd("place structure fatemagecraft:" + name + " " + (x0 + 1) + " -60 " + (z0 + 1));
                        cmd("tp @p " + (mx + far) + " " + (-60 + far * 0.6 + 6) + " " + (mz + far) + " facing " + mx + " -54 " + mz);
                        onServer(sp -> {
                            sp.getAbilities().flying = true;
                            sp.onUpdateAbilities();
                        });
                    }));
                    s.add(shot(60, "61_variant_" + name + "_" + k1));
                }
                row += Math.max(span, 32) + 64;
            }
        }

        // ---- done ----
        section("done");
        s.add(new Step(20, () -> {
            try {
                Files.writeString(new File(mc.gameDirectory, "screenshots/tour_done.txt").toPath(), "ok\n");
            } catch (IOException e) {
                LOG.error("could not write tour marker", e);
            }
            LOG.info("[{}] screenshot tour finished", FateMagecraft.MOD_ID);
            mc.stop();
        }));
        return s;
    }

    // =====================================================================================
    // Helpers
    // =====================================================================================

    private static String pendingShot;
    private static int pendingFrames;

    /** Clears toasts now and captures after two fully rendered frames (see {@link #onFrame}). */
    private static Step shot(int delay, String name) {
        return new Step(delay, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.gui.toastManager().clear();
            pendingShot = name;
            pendingFrames = 2;
            var p = mc.player;
            LOG.info("[{}] shot {} at {} {} {} in {}", FateMagecraft.MOD_ID, name,
                    "%.1f".formatted(p.getX()), "%.1f".formatted(p.getY()), "%.1f".formatted(p.getZ()), mc.level.dimension().identifier());
        });
    }

    private static void onFrame(RenderFrameEvent.Post event) {
        if (pendingShot == null || --pendingFrames > 0) return;
        Minecraft mc = Minecraft.getInstance();
        String name = pendingShot;
        pendingShot = null;
        Screenshot.grab(mc.gameDirectory, "tour_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                msg -> LOG.info("[{}] screenshot {}: {}", FateMagecraft.MOD_ID, name, msg.getString()));
    }

    /** Runs a command on the integrated server as the console. */
    /** Runs on the integrated server with the tour's player. */
    /** Every iron golem in the tour's level, gone (stand-in foes of earlier shots). */
    private static void discardGolems() {
        onServer(sp -> sp.level().getEntities(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, g -> true).forEach(net.minecraft.world.entity.Entity::discard));
    }

    private static void onServer(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> action) {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        var uuid = mc.player.getUUID();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(uuid)));
    }

    /**
     * Puts the spectator's eye at train-local (x, y, z) looking at local (tx, ty, tz) (the axes of
     * RailZeppelinPiece). The piece is randomly turned, so it is found from Rodin, who stands still
     * at local (4.5, 3, 79.5) of a piece whose corner is (96, 0): 79 blocks in when the nose is at
     * the low end, 122 when it is at the high end.
     */
    private static void viewTrain(net.minecraft.server.level.ServerPlayer sp, double x, double y, double z, double tx, double ty, double tz) {
        var rodin = sp.level().getEntitiesOfClass(com.fatemagecraft.eye.zeppelin.EyeMerchant.class,
                sp.getBoundingBox().inflate(200)).stream().filter(e -> e.getX() > 95 && e.getZ() > -1).findFirst().orElse(null); // not the ritual scene's Rodin
        if (rodin == null) return;
        boolean alongX = Math.abs(rodin.getX() - 96) > Math.abs(rodin.getZ());
        double sign = (alongX ? rodin.getX() - 96 : rodin.getZ()) > 100 ? -1 : 1;
        var along = alongX ? new net.minecraft.world.phys.Vec3(sign, 0, 0) : new net.minecraft.world.phys.Vec3(0, 0, sign);
        var across = alongX ? new net.minecraft.world.phys.Vec3(0, 0, 1) : new net.minecraft.world.phys.Vec3(1, 0, 0);
        java.util.function.Function<double[], net.minecraft.world.phys.Vec3> at = p -> rodin.position()
                .add(along.scale(p[2] - 79.5)).add(across.scale(p[0] - 4.5)).add(0, p[1] - 3, 0);
        var eye = at.apply(new double[]{x, y, z});
        var d = at.apply(new double[]{tx, ty, tz}).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(sp.level(), eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
    }

    /**
     * Stands the camera just inside the lair's gate, looking up the carpet to the throne, or in the
     * crypt below it, looking at the lord before the coffin. The piece is randomly turned, so it is
     * found by its blocks: the gate by the portcullis's top bar, the throne as the blackstone stair.
     */
    private static void viewLair(net.minecraft.server.level.ServerPlayer sp, boolean crypt) {
        var level = sp.level();
        var region = net.minecraft.core.BlockPos.betweenClosedStream(new net.minecraft.core.BlockPos(470, -52, -10), new net.minecraft.core.BlockPos(500, -46, 20));
        java.util.List<net.minecraft.core.BlockPos> bars = new java.util.ArrayList<>();
        net.minecraft.core.BlockPos throne = null;
        for (var p : (Iterable<net.minecraft.core.BlockPos>) region::iterator) {
            var st = level.getBlockState(p);
            if (st.is(net.minecraft.world.level.block.Blocks.IRON_BARS)) bars.add(p.immutable());
            if (st.is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_STAIRS)) throne = p.immutable();
        }
        var gate = bars.stream().max(java.util.Comparator.comparingInt(net.minecraft.core.BlockPos::getY)).orElse(null);
        if (gate == null || throne == null) return;
        var dir = new net.minecraft.world.phys.Vec3(throne.getX() - gate.getX(), 0, throne.getZ() - gate.getZ()).normalize();
        var g = net.minecraft.world.phys.Vec3.atBottomCenterOf(gate);
        // hall: eye 2 above the floor (the top bar is 3 up), a block in; crypt: eye 3 above its floor, 8 lower
        var eye = crypt ? g.add(dir.scale(1)).add(0, -6, 0) : g.add(dir.scale(1.2)).add(0, -1, 0);
        var target = crypt ? g.add(dir.scale(5)).add(0, -7.5, 0) : net.minecraft.world.phys.Vec3.atCenterOf(throne).add(0, 1, 0);
        var d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(level, eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
    }

    /**
     * Loads a structure's ground and brings the player to it before the next step builds there, so
     * a section also works played alone (-Pfate_tour), when the player has not come that way.
     */
    private static Step stage(String area, String at) {
        return new Step(2, () -> {
            cmd("forceload add " + area);
            cmd("time set noon");   // daylight whatever an earlier stop left
            cmd("tp @p " + at);
            onServer(sp -> {   // hold the camera where each step puts it, as in the full tour
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
            });
        });
    }

    /**
     * From just inside the campus gate, looking up at Mystile. The piece is randomly turned: the
     * tower is found by its bell, the gate as the way away from the sealed shaft's iron bars.
     */
    private static void viewMystile(net.minecraft.server.level.ServerPlayer sp, int mode) {
        var level = sp.level();
        net.minecraft.core.BlockPos bell = null;
        double bx = 0, bz = 0;
        int bars = 0;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(588, -61, -4, 720, 0, 128)) {
            var st = level.getBlockState(p);
            if (st.is(net.minecraft.world.level.block.Blocks.BELL)) bell = p.immutable();
        }
        if (bell == null) return;
        // the sealed shaft's grate: the iron bars on the quad's floor close behind the tower (not the office roof's railing)
        for (var p : net.minecraft.core.BlockPos.betweenClosed(bell.getX() - 25, bell.getY() - com.fatemagecraft.association.CampusPiece.BELL_Y,
                bell.getZ() - 25, bell.getX() + 25, bell.getY() - com.fatemagecraft.association.CampusPiece.BELL_Y, bell.getZ() + 25))
            if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.IRON_BARS)) { bx += p.getX(); bz += p.getZ(); bars++; }
        if (bell == null || bars == 0) return;
        var dir = new net.minecraft.world.phys.Vec3(bell.getX() - bx / bars, 0, bell.getZ() - bz / bars).normalize();
        double ground = bell.getY() - com.fatemagecraft.association.CampusPiece.BELL_Y;
        boolean inside = mode == 1;
        // outside: from just inside the gate up at the tower; inside: from the registry desk up the stair
        var eye = new net.minecraft.world.phys.Vec3(bell.getX() + 0.5, ground + 2, bell.getZ() + 0.5).add(dir.scale(inside ? 1.5 : 19))
                .add(inside ? net.minecraft.world.phys.Vec3.ZERO : new net.minecraft.world.phys.Vec3(-dir.z, 0, dir.x).scale(3.5));   // beside the fountain, not behind it
        if (mode == 2) eye = new net.minecraft.world.phys.Vec3(bell.getX() + 0.5, ground + 4, bell.getZ() + 0.5).add(dir.scale(60));   // up the high street, north of the gate
        var d = (inside ? eye.add(dir.scale(-2.5)).add(0, 12, 0)
                : new net.minecraft.world.phys.Vec3(bell.getX() + 0.5, ground + (mode == 2 ? 30 : 40), bell.getZ() + 0.5)).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(level, eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
    }

    /** Inside the branch's door, looking up the runner to the clerk at his desk (found by the porch columns and the clerk). */
    private static void viewBranch(net.minecraft.server.level.ServerPlayer sp) {
        var level = sp.level();
        double px = 0, pz = 0, py = 0;
        int n = 0;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(990, -62, -10, 1034, -40, 34))
            if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.QUARTZ_PILLAR)) { px += p.getX(); pz += p.getZ(); py = Math.min(py == 0 ? p.getY() : py, p.getY()); n++; }
        var clerk = level.getEntitiesOfClass(com.fatemagecraft.association.AssociationClerk.class, sp.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
        if (n == 0 || clerk == null) return;
        var porch = new net.minecraft.world.phys.Vec3(px / n + 0.5, py, pz / n + 0.5);
        var dir = new net.minecraft.world.phys.Vec3(clerk.getX() - porch.x, 0, clerk.getZ() - porch.z).normalize();
        var eye = porch.add(dir.scale(4.5)).add(0, 2.2, 0);
        var d = clerk.position().add(0, 1.4, 0).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(level, eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
    }

    /** Before the Matou house's front, a little above it (found by its front door and the worm pits under its middle). */
    private static void viewMatouHouse(net.minecraft.server.level.ServerPlayer sp) {
        var level = sp.level();
        net.minecraft.core.BlockPos door = null;
        double px = 0, pz = 0;
        int n = 0;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(790, -62, -10, 836, -40, 36)) {
            var st = level.getBlockState(p);
            if (st.is(net.minecraft.world.level.block.Blocks.DARK_OAK_DOOR)) door = p.immutable();
            if (st.is(com.fatemagecraft.registry.ModBlocks.WORM_PIT.get())) { px += p.getX(); pz += p.getZ(); n++; }
        }
        if (door == null || n == 0) return;
        var front = new net.minecraft.world.phys.Vec3(door.getX() + 0.5 - px / n - 0.5, 0, door.getZ() + 0.5 - pz / n - 0.5).normalize();
        var at = net.minecraft.world.phys.Vec3.atBottomCenterOf(door);
        var eye = at.add(front.scale(22)).add(0, 9, 0);
        var d = at.add(0, 6, 0).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(level, eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
    }

    /** From the head of the stair down into the Matou worm pit, looking over the worms (found by the stair and the pits). */
    private static void viewWormPit(net.minecraft.server.level.ServerPlayer sp) {
        var level = sp.level();
        net.minecraft.core.BlockPos top = null;
        double px = 0, py = 0, pz = 0;
        int n = 0;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(790, -62, -10, 836, -40, 36)) {
            var st = level.getBlockState(p);
            if (st.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICK_STAIRS) && (top == null || p.getY() > top.getY())) top = p.immutable();
            if (st.is(com.fatemagecraft.registry.ModBlocks.WORM_PIT.get())) { px += p.getX(); py = p.getY(); pz += p.getZ(); n++; }
        }
        if (top == null || n == 0) return;
        var eye = net.minecraft.world.phys.Vec3.atCenterOf(top).add(0, -1.5, 0);
        var d = new net.minecraft.world.phys.Vec3(px / n + 0.5, py + 1, pz / n + 0.5).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(level, eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
    }

    /** From beside the Workshop Core in Tokiomi's cellar, looking at the Summoning Circle on its floor. */
    private static void viewTohsakaBasement(net.minecraft.server.level.ServerPlayer sp) {
        var level = sp.level();
        net.minecraft.core.BlockPos core = null, circle = null;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(1950, -60, -10, 1995, -45, 35)) {
            var st = level.getBlockState(p);
            if (st.is(com.fatemagecraft.registry.ModBlocks.WORKSHOP_CORE.get())) core = p.immutable();
            else if (st.is(com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get())) circle = p.immutable();
        }
        if (core == null || circle == null) return;
        var eye = net.minecraft.world.phys.Vec3.atCenterOf(core).add(0, 1.6, 0);
        var d = net.minecraft.world.phys.Vec3.atBottomCenterOf(circle).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(level, eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
    }

    /**
     * Looks at the Ogawa Apartment the spatial section placed: from outside, south of it at dusk, or ({@code top}) on
     * the 10th floor towards Araya, whom it makes raise his field and cage the player. The piece may be turned, so the
     * centre is found from Araya and his Workshop Core, which stands 2 blocks nearer the centre (8 from it).
     */
    private static void viewOgawa(net.minecraft.server.level.ServerPlayer sp, boolean top) {
        var level = sp.level();
        var araya = level.getEntitiesOfClass(com.fatemagecraft.field.SourenAraya.class,
                new net.minecraft.world.phys.AABB(2170, -60, -30, 2250, 0, 50), e -> e.isAlive());
        if (araya.isEmpty()) return;
        var a = araya.get(0);
        net.minecraft.core.BlockPos core = null;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(a.blockPosition().offset(-3, -1, -3), a.blockPosition().offset(3, 1, 3)))
            if (level.getBlockState(p).is(com.fatemagecraft.registry.ModBlocks.WORKSHOP_CORE.get())) core = p.immutable();
        if (core == null) return;
        var in = net.minecraft.world.phys.Vec3.atBottomCenterOf(core).subtract(a.position()).multiply(1, 0, 1).normalize();
        var centre = a.position().add(in.scale(8));
        net.minecraft.world.phys.Vec3 at = top ? a.position().add(in.scale(16)) : new net.minecraft.world.phys.Vec3(centre.x, -42, centre.z + 48);
        sp.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 0, 0, false);
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
        sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, top ? a.position() : centre.add(0, -20, 0));
        if (top) {
            sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 600, 0, false, false));
            a.spatialTick(level, level.getGameTime(), sp);
        }
    }

    /** The structure the terrain section is looking at: its start chunk and key. */
    private static net.minecraft.core.BlockPos found;
    private static net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure> foundStructure;

    /** Finds the nearest naturally generated structure of this name and flies the player high over it, so its chunks generate. */
    private static void locate(net.minecraft.server.level.ServerPlayer sp, String name) {
        var level = sp.level();
        var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, name)));
        var hit = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder),
                net.minecraft.core.BlockPos.ZERO, 150, false);
        found = hit == null ? null : hit.getFirst();
        foundStructure = holder;
        LOG.info("[{}] terrain: {} at {}", FateMagecraft.MOD_ID, name, found);
        if (found != null) sp.teleportTo(level, found.getX(), 220, found.getZ(), java.util.Set.of(), 0, 90, false);
    }

    /** Looks at the located structure across a diagonal of its pieces' box, from one corner or the opposite one. */
    private static void viewStructure(net.minecraft.server.level.ServerPlayer sp, boolean opposite) {
        if (found == null) return;
        var level = sp.level();
        var start = level.getChunk(found.getX() >> 4, found.getZ() >> 4).getStartForStructure(foundStructure.value());
        if (start == null || !start.isValid()) return;
        net.minecraft.world.level.levelgen.structure.BoundingBox box = null;
        for (var piece : start.getPieces()) box = box == null ? piece.getBoundingBox() : box.encapsulate(piece.getBoundingBox());
        double cx = (box.minX() + box.maxX() + 1) / 2.0, cz = (box.minZ() + box.maxZ() + 1) / 2.0;
        double span = Math.max(32, Math.max(box.getXSpan(), box.getZSpan()));   // stand back from the small ones too
        int ground = box.minY();   // built by now, so the boxes stand on the ground they were given
        double sx = opposite ? 1 : -1;
        var eye = new net.minecraft.world.phys.Vec3(cx + sx * span * 0.6, ground + Math.min(span * 0.35, 40) + 8, cz + sx * span * 0.6);
        var d = new net.minecraft.world.phys.Vec3(cx, ground + 2, cz).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        sp.teleportTo(level, eye.x, eye.y - sp.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
    }

    /** The step-16 places built for the grail section's interior shots. */
    private static com.fatemagecraft.field.places.PlacePiece ryuudou, einzbern;

    /** Stands at {@code from} in {@code piece}'s local frame, looking at {@code to}. */
    private static void view(net.minecraft.server.level.ServerPlayer sp, com.fatemagecraft.field.places.PlacePiece piece, int[] from, int[] to) {
        if (piece == null) return;
        var a = piece.world(from[0], from[1], from[2]);
        sp.getAbilities().flying = true;   // a view in mid-air must not fall
        sp.onUpdateAbilities();
        sp.teleportTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5);
        sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(piece.world(to[0], to[1], to[2])));
    }

    private static void cmd(String command) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
    }

    private static void give(String... items) {
        for (String item : items) cmd("give @p " + item);
    }

    private static void send(net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        ClientPacketDistributor.sendToServer(payload);
    }

    /** The creative screen opens on its last tab; point it at ours (dev-only reflection). */
    private static void selectCreativeTab(CreativeModeTab tab) {
        try {
            Field f = CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
            f.setAccessible(true);
            f.set(null, tab);
        } catch (ReflectiveOperationException e) {
            LOG.warn("could not preselect the creative tab", e);
        }
    }
}
