package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.grail.MasterProfile;
import com.fatemagecraft.grail.NpcMaster;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * NPC Masters on the Servants' player-shaped rig and animations ({@code entity/servant}): a Master may have its own
 * body on those bones ({@code geckolib/models/entity/master_<profile>}) and wears its skin
 * ({@code textures/entity/master/<profile>.png}; a common magus one of {@link MasterProfile#magusBody} in {@code magus_<look>.png}). Illya is drawn at her
 * profile's scale, a child's size, like her hitbox [gap-fill: one scale of the shared rig].
 */
public class NpcMasterRenderer extends GeoEntityRenderer<NpcMaster, NpcMasterRenderer.State> {
    public static class State extends LivingEntityRenderState implements GeoRenderState {}

    static final DataTicket<String> SKIN = DataTicket.create("fatemagecraft_master_skin", String.class);
    static final DataTicket<String> BODY = DataTicket.create("fatemagecraft_master_body", String.class);
    static final DataTicket<Float> SCALE = DataTicket.create("fatemagecraft_master_scale", Float.class);
    private static final Identifier RIG = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "entity/servant");
    private static final Map<String, Identifier> SKINS = new HashMap<>(), RIGS = new HashMap<>();

    public NpcMasterRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.5f;
    }

    static String skinName(NpcMaster e) {
        return e.profile() == MasterProfile.MAGUS ? "magus_" + e.look() : e.profile().id();
    }

    static String bodyName(NpcMaster e) {
        return e.profile() == MasterProfile.MAGUS ? MasterProfile.magusBody(e.look()) : e.profile().id();
    }

    @Override
    public State createRenderState(NpcMaster entity, Void relatedObject) { return new State(); }

    @Override
    public void extractRenderState(NpcMaster e, State s, float partialTick) {
        s.addGeckolibData(SKIN, skinName(e));
        s.addGeckolibData(BODY, bodyName(e));
        s.addGeckolibData(SCALE, e.profile().scale);
        super.extractRenderState(e, s, partialTick);
    }

    @Override
    public void scaleModelForRender(com.geckolib.renderer.base.RenderPassInfo<State> info, float widthScale, float heightScale) {
        float k = info.getGeckolibData(SCALE) instanceof Float f ? f : 1f;
        super.scaleModelForRender(info, widthScale * k, heightScale * k);
    }

    static Identifier skin(String name) {
        return SKINS.computeIfAbsent(name, n -> {
            Identifier own = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/entity/master/" + n + ".png");
            return Minecraft.getInstance().getResourceManager().getResource(own).isPresent()
                    ? own : Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/entity/servant/base.png");
        });
    }

    static Identifier rig(String name) {
        return RIGS.computeIfAbsent(name, n -> Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID,
                "geckolib/models/entity/master_" + n + ".geo.json")).isPresent() ? Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "entity/master_" + n) : RIG);
    }

    static final class Model extends GeoModel<NpcMaster> {
        @Override public Identifier getModelResource(GeoRenderState s) { return rig(s.getOrDefaultGeckolibData(BODY, "magus")); }

        @Override public Identifier getTextureResource(GeoRenderState s) { return skin(s.getOrDefaultGeckolibData(SKIN, "magus_0")); }

        @Override public Identifier getAnimationResource(NpcMaster e) { return RIG; }

        @Override
        public void addAdditionalStateData(NpcMaster e, Object relatedObject, GeoRenderState s) {
            s.addGeckolibData(SKIN, skinName(e));
            s.addGeckolibData(BODY, bodyName(e));
        }
    }
}
