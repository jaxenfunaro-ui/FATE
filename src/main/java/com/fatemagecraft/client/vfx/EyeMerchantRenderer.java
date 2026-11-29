package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.zeppelin.EyeMerchant;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/**
 * Rodin, the Rail Zeppelin's conductor, drawn with GeckoLib from his Blockbench rig
 * ({@code geckolib/models|animations/entity/eye_merchant}, {@code textures/entity/eye_merchant.png}).
 */
public class EyeMerchantRenderer extends GeoEntityRenderer<EyeMerchant, EyeMerchantRenderer.State> {
    public static class State extends LivingEntityRenderState implements GeoRenderState {}

    public EyeMerchantRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "eye_merchant")));
        this.shadowRadius = 0.5f;
    }

    @Override
    public State createRenderState(EyeMerchant entity, Void relatedObject) {
        return new State();
    }
}
