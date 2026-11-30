package com.fatemagecraft.client;

import com.fatemagecraft.projection.ArmoryPayload;
import com.fatemagecraft.projection.EmbeddedBlade;
import com.fatemagecraft.projection.ProjectionRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Phase 9 on the client: the armory key and the renderers for thrown and planted blades. */
public final class ProjectionClient {
    private ProjectionClient() {}

    /** 解析 — select the next blade in your inner armory (sneak for the previous one). */
    public static final KeyMapping NEXT_BLADE = new KeyMapping("key.fatemagecraft.next_blade", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_N, FateMagecraftClient.CATEGORY);

    /** Inside Unlimited Blade Works: launch a volley of swords at what you are looking at. */
    public static final KeyMapping LAUNCH_BLADES = new KeyMapping("key.fatemagecraft.launch_blades", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_B, FateMagecraftClient.CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> { e.register(NEXT_BLADE); e.register(LAUNCH_BLADES); });
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(ProjectionRegistry.PHANTASM.get(), ThrownBladeRenderer::new);
            e.registerEntityRenderer(ProjectionRegistry.MARRIED_BLADE.get(), ThrownBladeRenderer::new);
            e.registerEntityRenderer(ProjectionRegistry.CALADBOLG_ARROW.get(), ThrownBladeRenderer::new);
            e.registerEntityRenderer(ProjectionRegistry.HRUNTING_BOLT.get(), ThrownBladeRenderer::new);
            e.registerEntityRenderer(ProjectionRegistry.EMBEDDED_BLADE.get(), PlantedBladeRenderer::new);
            e.registerEntityRenderer(ProjectionRegistry.RHO_AIAS.get(), RhoAiasRenderer::new);
            e.registerEntityRenderer(ProjectionRegistry.LAUNCHED_BLADE.get(), ThrownBladeRenderer::new);
            e.registerEntityRenderer(ProjectionRegistry.REALITY_MARBLE.get(), RealityMarbleRenderer::new);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            while (NEXT_BLADE.consumeClick()) {
                if (mc.player != null) ClientPacketDistributor.sendToServer(new ArmoryPayload(mc.player.isShiftKeyDown() ? -1 : 1));
            }
            while (LAUNCH_BLADES.consumeClick()) {
                if (mc.player != null) ClientPacketDistributor.sendToServer(new ArmoryPayload(0));
            }
        });
    }

    /** Direction a held sword's blade points in its item model: up and to the right. */
    private static final Vector3f BLADE_AXIS = new Vector3f(1, 1, 0).normalize();

    public static class BladeState extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public Vec3 direction = new Vec3(0, 0, 1);
        public float yaw, tilt;
    }

    /** A thrown or loosed blade in flight (Broken Phantasm, Kanshou/Bakuya, Caladbolg II, Hrunting), point first along its path. */
    public static class ThrownBladeRenderer<T extends net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile> extends EntityRenderer<T, BladeState> {
        private final ItemModelResolver items;

        public ThrownBladeRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.items = context.getItemModelResolver();
        }

        @Override public BladeState createRenderState() { return new BladeState(); }

        @Override
        public void extractRenderState(T entity, BladeState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            items.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.NONE, entity);
            Vec3 v = entity.getDeltaMovement();
            state.direction = v.lengthSqr() > 1e-6 ? v.normalize() : state.direction;
        }

        @Override
        public void submit(BladeState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            pose.pushPose();
            Vec3 d = state.direction;
            pose.rotate(new Quaternionf().rotationTo(BLADE_AXIS, new Vector3f((float) d.x, (float) d.y, (float) d.z)));
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
            super.submit(state, pose, collector, camera);
        }
    }

    /** A blade planted point-down in the ground, leaning a little. */
    public static class PlantedBladeRenderer extends EntityRenderer<EmbeddedBlade, BladeState> {
        private final ItemModelResolver items;

        public PlantedBladeRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.items = context.getItemModelResolver();
        }

        @Override public BladeState createRenderState() { return new BladeState(); }

        @Override
        public void extractRenderState(EmbeddedBlade entity, BladeState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            items.updateForNonLiving(state.item, entity.blade(), ItemDisplayContext.NONE, entity);
            state.yaw = entity.getYRot();
            state.tilt = entity.tilt();
        }

        @Override
        public void submit(BladeState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            pose.pushPose();
            pose.rotate(new Quaternionf().rotationY((float) Math.toRadians(-state.yaw)));
            pose.rotate(new Quaternionf().rotationX((float) Math.toRadians(state.tilt)));
            pose.translate(0, 0.45, 0);   // a third of the blade sunk below the surface
            pose.rotate(new Quaternionf().rotationTo(BLADE_AXIS, new Vector3f(0, -1, 0)));
            pose.scale(1.4f, 1.4f, 1.4f);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
            super.submit(state, pose, collector, camera);
        }
    }
}
