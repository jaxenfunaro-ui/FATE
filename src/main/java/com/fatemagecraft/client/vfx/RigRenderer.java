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
        super(context, new DefaultedEntityGeoModel<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, rig)));
        this.shadowRadius = 0.5f;
    }

    @Override
    public State createRenderState(T entity, Void relatedObject) {
        return new State();
    }
}
