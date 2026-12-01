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
 * The Church's priest and Executor.
 * shortcut: both borrow Rodin's rig (eye_merchant) until their cassocks are modelled (Phase 10 step 8).
 */
public class ChurchmanRenderer<T extends LivingEntity & GeoAnimatable> extends GeoEntityRenderer<T, ChurchmanRenderer.State> {
    public static class State extends LivingEntityRenderState implements GeoRenderState {}

    public ChurchmanRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "eye_merchant")));
        this.shadowRadius = 0.5f;
    }

    @Override
    public State createRenderState(T entity, Void relatedObject) {
        return new State();
    }
}
