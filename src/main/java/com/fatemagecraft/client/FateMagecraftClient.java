package com.fatemagecraft.client;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.network.ChantPayload;
import com.fatemagecraft.network.MagusSyncPayload;
import com.fatemagecraft.network.ToggleCircuitsPayload;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import com.fatemagecraft.registry.ModEntities;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@Mod(value = FateMagecraft.MOD_ID, dist = Dist.CLIENT)
public final class FateMagecraftClient {

    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "magecraft"));

    /** 回路起動 — open/close Magic Circuits. */
    public static final KeyMapping TOGGLE_CIRCUITS = new KeyMapping(
            "key.fatemagecraft.toggle_circuits", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_V, CATEGORY);

    /** 詠唱 — start the selected chant, or cancel it. */
    public static final KeyMapping CHANT = new KeyMapping(
            "key.fatemagecraft.chant", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_G, CATEGORY);
    public static final KeyMapping NEXT_CRAFT = new KeyMapping(
            "key.fatemagecraft.next_craft", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_H, CATEGORY);
    public static final KeyMapping NEXT_ARIA = new KeyMapping(
            "key.fatemagecraft.next_aria", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_J, CATEGORY);

    /** 使い魔 — cycle your familiars' orders (follow, stay, scout); sneak to dismiss them all. */
    public static final KeyMapping FAMILIAR_ORDER = new KeyMapping(
            "key.fatemagecraft.familiar_order", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_K, CATEGORY);
    /** Share a familiar's senses: look through the next one, then back through your own eyes. */
    public static final KeyMapping SHARE_SENSES = new KeyMapping(
            "key.fatemagecraft.share_senses", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_L, CATEGORY);

    public FateMagecraftClient(IEventBus modBus) {
        modBus.addListener(FateMagecraftClient::registerKeys);
        modBus.addListener(FateMagecraftClient::registerPayloadHandlers);
        modBus.addListener(FateMagecraftClient::registerGuiLayers);
        modBus.addListener(FateMagecraftClient::registerRenderers);
        // Open Mystic Eyes over the player's face (EyeFaceLayer).
        modBus.addListener((net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent e) ->
                e.registerAvatarEntityModifier(new net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier() {
                    @Override
                    public <T extends net.minecraft.world.entity.Avatar & net.minecraft.client.entity.ClientAvatarEntity> void accept(T avatar, net.minecraft.client.renderer.entity.state.AvatarRenderState state) {
                        com.fatemagecraft.client.vfx.EyeFaceLayer.extract(avatar, state);
                        com.fatemagecraft.client.vfx.CircuitBodyLayer.extract(avatar, state);
                    }
                }));
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers e) -> {
            for (var skin : e.getSkins()) {
                net.minecraft.client.renderer.entity.player.AvatarRenderer<?> r = e.getPlayerRenderer(skin);
                if (r != null) {
                    r.addLayer(new com.fatemagecraft.client.vfx.EyeFaceLayer(r));
                    r.addLayer(new com.fatemagecraft.client.vfx.CircuitBodyLayer(r));
                    addStoneLayer(r);
                }
            }
            // Petrification shows on every living model; villager-likes get stand-ins without hat and brim.
            var villagerScale = net.minecraft.client.model.geom.builders.MeshTransformer.scaling(0.9375F);   // as vanilla's villager layer
            for (var type : e.getEntityTypes()) {
                if (type == net.minecraft.world.entity.EntityTypes.VILLAGER || type == net.minecraft.world.entity.EntityTypes.WANDERING_TRADER)
                    addStoneLayer(e.getRenderer(type),
                            new net.minecraft.client.model.npc.VillagerModel(com.fatemagecraft.client.vfx.StoneLayer.hatless(
                                    net.minecraft.client.model.geom.builders.LayerDefinition.create(net.minecraft.client.model.npc.VillagerModel.createBodyModel(), 64, 64).apply(villagerScale))),
                            type == net.minecraft.world.entity.EntityTypes.VILLAGER ? new net.minecraft.client.model.npc.BabyVillagerModel(com.fatemagecraft.client.vfx.StoneLayer.hatless(
                                    net.minecraft.client.model.geom.builders.LayerDefinition.create(net.minecraft.client.model.npc.BabyVillagerModel.createBodyModel(), 64, 64))) : null);
                else if (type == net.minecraft.world.entity.EntityTypes.ZOMBIE_VILLAGER)
                    addStoneLayer(e.getRenderer(type),
                            new net.minecraft.client.model.monster.zombie.ZombieVillagerModel<>(com.fatemagecraft.client.vfx.StoneLayer.hatless(
                                    net.minecraft.client.model.monster.zombie.ZombieVillagerModel.createBodyLayer())),
                            new net.minecraft.client.model.monster.zombie.BabyZombieVillagerModel<>(com.fatemagecraft.client.vfx.StoneLayer.hatless(
                                    net.minecraft.client.model.monster.zombie.BabyZombieVillagerModel.createBodyLayer())));
                else addStoneLayer(e.getRenderer(type));
            }
        });
        modBus.addListener((net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent e) ->
                e.registerEntityModifier(new com.google.common.reflect.TypeToken<net.minecraft.client.renderer.entity.LivingEntityRenderer<
                                net.minecraft.world.entity.LivingEntity, net.minecraft.client.renderer.entity.state.LivingEntityRenderState, ?>>() {},
                        (entity, state) -> {
                            int stage = com.fatemagecraft.client.vfx.VfxRenderer.stoneStage(entity.getId());
                            state.setRenderData(com.fatemagecraft.client.vfx.StoneLayer.STAGE, stage > 0 ? stage : null);
                        }));
        modBus.addListener(FateMagecraftClient::registerParticles);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent e) ->
                e.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "sacrament"), SacramentTome.MAP_CODEC));
        ProjectionClient.register(modBus);   // Phase 9: armory key, thrown and planted blades
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) ->
                e.register(com.fatemagecraft.registry.ModMenus.EYES.get(), com.fatemagecraft.client.screen.EyeScreen::new));
        NeoForge.EVENT_BUS.addListener(EyeClient::onScreenInit);
        NeoForge.EVENT_BUS.addListener(com.fatemagecraft.client.vfx.VfxRenderer::tick);
        NeoForge.EVENT_BUS.addListener(com.fatemagecraft.client.vfx.VfxRenderer::submit);
        NeoForge.EVENT_BUS.addListener(com.fatemagecraft.client.vfx.EyeVfx::tick);
        NeoForge.EVENT_BUS.addListener(com.fatemagecraft.client.vfx.EyeVfx::submit);
        NeoForge.EVENT_BUS.addListener(FateMagecraftClient::onClientTick);
        // Sharing a familiar's senses: you see what it sees, not your own hands.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderHandEvent e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getCameraEntity() != null && mc.getCameraEntity() != mc.player) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(com.fatemagecraft.client.vfx.CircuitArmGlow::onRenderArm);
        NeoForge.EVENT_BUS.addListener(VesselTooltips::onTooltip);
        com.fatemagecraft.client.dev.ScreenshotTour.register();
    }

    private static void addStoneLayer(net.minecraft.client.renderer.entity.@org.jspecify.annotations.Nullable EntityRenderer<?, ?> r) {
        addStoneLayer(r, null, null);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addStoneLayer(net.minecraft.client.renderer.entity.@org.jspecify.annotations.Nullable EntityRenderer<?, ?> r,
                                      net.minecraft.client.model.@org.jspecify.annotations.Nullable EntityModel adult,
                                      net.minecraft.client.model.@org.jspecify.annotations.Nullable EntityModel baby) {
        if (r instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer lr)
            lr.addLayer(new com.fatemagecraft.client.vfx.StoneLayer(lr, adult, baby));
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(TOGGLE_CIRCUITS);
        event.register(CHANT);
        event.register(NEXT_CRAFT);
        event.register(NEXT_ARIA);
        event.register(FAMILIAR_ORDER);
        event.register(SHARE_SENSES);
        event.register(EyeClient.TOGGLE_EYES);
        event.register(GrailClient.COMMAND_SPELL);
    }

    private static boolean hasRig(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context, String rig) {
        return context.getResourceManager().getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath(
                com.fatemagecraft.FateMagecraft.MOD_ID, "geckolib/models/entity/" + rig + ".geo.json")).isPresent();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T extends com.fatemagecraft.vampire.TheDead> net.minecraft.client.renderer.entity.EntityRenderer<T, ?> vampire(
            net.minecraft.client.renderer.entity.EntityRendererProvider.Context context, String rig) {
        return hasRig(context, rig) ? new com.fatemagecraft.client.vfx.RigRenderer<>(context, rig)
                : (net.minecraft.client.renderer.entity.EntityRenderer) new net.minecraft.client.renderer.entity.ZombieRenderer(context);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BLACK_KEY.get(), com.fatemagecraft.client.vfx.BlackKeyRenderer::new);
        event.registerEntityRenderer(ModEntities.GANDR.get(), com.fatemagecraft.client.vfx.GandrRenderer::new);
        event.registerEntityRenderer(ModEntities.SISIGOU_GRENADE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.SERVANT.get(), com.fatemagecraft.client.vfx.ServantRenderer::new);
        event.registerEntityRenderer(ModEntities.NPC_MASTER.get(), com.fatemagecraft.client.vfx.NpcMasterRenderer::new);
        event.registerEntityRenderer(ModEntities.ISTARI_DOG.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, "istari_dog"));
        event.registerEntityRenderer(ModEntities.HOMUNCULUS.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "homunculus") ? "homunculus" : "eye_merchant"));
        event.registerEntityRenderer(ModEntities.EYE_MERCHANT.get(), com.fatemagecraft.client.vfx.EyeMerchantRenderer::new);
        event.registerEntityRenderer(ModEntities.ZEPPELIN_GUARD.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, "zeppelin_guard", "eye_merchant"));
        // Phase 10 mobs: each uses its own Blockbench rig once it is exported, and a stand-in until then
        // (the vampires wear the vanilla zombie, the clergy borrow Rodin's rig).
        event.registerEntityRenderer(ModEntities.THE_DEAD.get(), c -> vampire(c, "the_dead"));
        event.registerEntityRenderer(ModEntities.GHOUL.get(), c -> vampire(c, "ghoul"));
        event.registerEntityRenderer(ModEntities.DEAD_APOSTLE.get(), c -> vampire(c, "dead_apostle"));
        event.registerEntityRenderer(ModEntities.MICHAEL_ROA.get(), c -> vampire(c, hasRig(c, "michael_roa") ? "michael_roa" : "dead_apostle"));
        event.registerEntityRenderer(ModEntities.EXECUTOR.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "executor") ? "executor" : "eye_merchant"));
        event.registerEntityRenderer(ModEntities.ENFORCER.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "enforcer") ? "enforcer" : "eye_merchant"));
        event.registerEntityRenderer(ModEntities.HEARTLESS.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "heartless") ? "heartless" : "heretic_magus"));
        event.registerEntityRenderer(ModEntities.HERETIC_MAGUS.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "heretic_magus") ? "heretic_magus" : "eye_merchant"));
        // Souren Araya wears Kirei's NPC-Master rig (a tall, robust man in a long dark coat) under his own texture
        event.registerEntityRenderer(ModEntities.SOUREN_ARAYA.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, "souren_araya", "master_kirei", "servant"));
        event.registerEntityRenderer(ModEntities.ASSOCIATION_CLERK.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "association_clerk") ? "association_clerk" : "eye_merchant"));
        event.registerEntityRenderer(ModEntities.PRIEST.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "priest") ? "priest" : "eye_merchant"));
        event.registerEntityRenderer(ModEntities.CIEL.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "ciel") ? "ciel" : "eye_merchant"));
        event.registerEntityRenderer(ModEntities.NARBARECK.get(), c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "narbareck") ? "narbareck" : "eye_merchant"));
        // The Temple is drawn by its VFX rings; the entity itself has no body.
        event.registerEntityRenderer(ModEntities.TEMPLE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.NRVNQSR_CHAOS.get(), c -> vampire(c, hasRig(c, "nrvnqsr_chaos") ? "nrvnqsr_chaos" : "dead_apostle"));
        event.registerEntityRenderer(ModEntities.CHAOS_PUDDLE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);   // its chaos smoke is all there is to see
        ModEntities.CHAOS_BEASTS.forEach((kind, type) -> event.registerEntityRenderer(type.get(),
                c -> new com.fatemagecraft.client.vfx.RigRenderer<>(c, hasRig(c, "chaos_" + kind.id) ? "chaos_" + kind.id : "eye_merchant")));
        event.registerEntityRenderer(ModEntities.ALBION_BUBBLE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerBlockEntityRenderer(com.fatemagecraft.registry.ModBlockEntities.RITUAL_PEDESTAL.get(), com.fatemagecraft.client.vfx.PedestalRenderer::new);
        com.fatemagecraft.familiar.FamiliarTypes.all().values().forEach(h ->
                event.registerEntityRenderer(h.get(), com.fatemagecraft.client.vfx.FamiliarRenderer::new));
    }

    private static void registerParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        using(event, com.fatemagecraft.registry.ModParticles.CIRCUIT_SPARK.get(), com.fatemagecraft.client.vfx.MagicParticle.Style.CIRCUIT_SPARK);
        using(event, com.fatemagecraft.registry.ModParticles.PRANA_MOTE.get(), com.fatemagecraft.client.vfx.MagicParticle.Style.PRANA_MOTE);
        using(event, com.fatemagecraft.registry.ModParticles.GEM_SHARD.get(), com.fatemagecraft.client.vfx.MagicParticle.Style.GEM_SHARD);
        using(event, com.fatemagecraft.registry.ModParticles.ARIA_GLYPH.get(), com.fatemagecraft.client.vfx.MagicParticle.Style.ARIA_GLYPH);
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.MERCURY_DROP.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.MERCURY_DROP));
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.CURSE_SMOKE.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.CURSE_SMOKE));
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.HEART.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.HEART));
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.JINX_CLOUD.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.JINX_CLOUD));
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.INK_DROP.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.INK_DROP));
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.STONE_CHIP.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.STONE_CHIP));
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.FLAME_WISP.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.FLAME_WISP));
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.CROW.get(), com.fatemagecraft.client.vfx.CrowParticle.Provider::new);
        event.registerSpriteSet(com.fatemagecraft.registry.ModParticles.WATER_DROP.get(),
                s -> new com.fatemagecraft.client.vfx.MagicParticle.Plain(s, com.fatemagecraft.client.vfx.MagicParticle.Style.WATER_DROP));
    }

    private static void using(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event,
                              net.minecraft.core.particles.ParticleType<net.minecraft.core.particles.ColorParticleOption> type,
                              com.fatemagecraft.client.vfx.MagicParticle.Style style) {
        event.registerSpriteSet(type, s -> new com.fatemagecraft.client.vfx.MagicParticle.Tinted(s, style));
    }

    private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(MagusSyncPayload.TYPE, FateMagecraftClient::handleSync);
        event.register(com.fatemagecraft.network.VfxPayload.TYPE, com.fatemagecraft.client.vfx.VfxRenderer::handle);
        event.register(com.fatemagecraft.network.FamiliarPayloads.ViewThrough.TYPE, (payload, ctx) -> {
            Minecraft mc = Minecraft.getInstance();
            var e = payload.entity() < 0 || mc.level == null ? null : mc.level.getEntity(payload.entity());
            mc.setCameraEntity(e != null ? e : mc.player);
        });
        event.register(com.fatemagecraft.network.OpenTablePayload.TYPE,
                (payload, ctx) -> Minecraft.getInstance().gui.setScreen(new com.fatemagecraft.client.screen.MagecraftTableScreen()));
    }

    private static void handleSync(MagusSyncPayload payload, IPayloadContext ctx) {
        var player = Minecraft.getInstance().player;
        if (player != null) ModAttachments.get(player).copyFrom(payload.data());
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.EFFECTS,
                Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "magus_hud"), MagusHud::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "command_spells"), GrailClient::render);
    }

    /**
     * Your own circuit glow, drawn locally and only when the camera is outside your head; in first
     * person the cloud would sit on the camera and cover the view. The server sends it to others.
     */
    private static void ownCircuitParticles(Minecraft mc) {
        var player = mc.player;
        if (mc.level == null || mc.isPaused() || player.tickCount % 4 != 0 || mc.options.getCameraType().isFirstPerson()) return;
        var data = ModAttachments.get(player);
        if (!data.isAwakened() || !data.circuitsActive()) return;
        var spark = net.minecraft.core.particles.ColorParticleOption.create(com.fatemagecraft.registry.ModParticles.CIRCUIT_SPARK.get(),
                0xFF000000 | com.fatemagecraft.magus.circuit.CircuitController.circuitColor(data));
        var rnd = player.getRandom();
        for (int i = 0; i < com.fatemagecraft.magus.circuit.CircuitController.circuitParticleCount(data); i++) {
            mc.level.addParticle(spark, player.getX() + rnd.nextGaussian() * 0.22, player.getY(0.55) + rnd.nextGaussian() * 0.45,
                    player.getZ() + rnd.nextGaussian() * 0.22, 0, 0.02, 0);
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        boolean inGame = Minecraft.getInstance().player != null;
        if (inGame) ownCircuitParticles(Minecraft.getInstance());
        while (TOGGLE_CIRCUITS.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(ToggleCircuitsPayload.INSTANCE);
        }
        while (CHANT.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(new ChantPayload(ChantPayload.Action.TOGGLE));
        }
        while (NEXT_CRAFT.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(new ChantPayload(ChantPayload.Action.NEXT_CRAFT));
        }
        while (NEXT_ARIA.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(new ChantPayload(ChantPayload.Action.NEXT_ARIA));
        }
        Minecraft mc = Minecraft.getInstance();
        EyeClient.onKeys(mc);
        GrailClient.onKeys(mc);
        while (FAMILIAR_ORDER.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(new com.fatemagecraft.network.FamiliarPayloads.Command(
                    mc.player.isShiftKeyDown() ? com.fatemagecraft.network.FamiliarPayloads.Command.DISMISS
                            : com.fatemagecraft.network.FamiliarPayloads.Command.ORDER, -1));
        }
        while (SHARE_SENSES.consumeClick()) {
            if (inGame) {
                var cam = mc.getCameraEntity();
                ClientPacketDistributor.sendToServer(new com.fatemagecraft.network.FamiliarPayloads.Command(
                        com.fatemagecraft.network.FamiliarPayloads.Command.SENSES, cam == null || cam == mc.player ? -1 : cam.getId()));
            }
        }
        // The shared view ends when the familiar is gone.
        if (inGame && mc.getCameraEntity() != null && mc.getCameraEntity() != mc.player && !mc.getCameraEntity().isAlive())
            mc.setCameraEntity(mc.player);
    }
}
