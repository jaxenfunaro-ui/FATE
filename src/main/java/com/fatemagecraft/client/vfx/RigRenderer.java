package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * A mob drawn with GeckoLib from its Blockbench rig: {@code geckolib/models|animations/entity/<rig>}
 * and {@code textures/entity/<rig>.png}. Used by the Phase 10 clergy and vampires.
 */
public class RigRenderer<T extends LivingEntity & GeoAnimatable> extends GeoEntityRenderer<T, RigRenderer.State> {
    public static class State extends LivingEntityRenderState implements GeoRenderState {}

    public RigRenderer(EntityRendererProvider.Context context, String rig) {
        this(context, rig, rig);
    }

    /** Another mob's rig and animations under this one's texture ({@code textures/entity/<rig>.png}). */
    public RigRenderer(EntityRendererProvider.Context context, String rig, String body) {
        this(context, rig, body, body);
    }

    /** Another mob's rig, a third's animations, this one's texture. */
    public RigRenderer(EntityRendererProvider.Context context, String rig, String body, String animations) {
        super(context, new DefaultedEntityGeoModel<T>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, rig))
                .withAltModel(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, body))
                .withAltAnimations(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, animations)));
        this.shadowRadius = 0.5f;
    }

    @Override
    public State createRenderState(T entity, Void relatedObject) {
        return new State();
    }
}
