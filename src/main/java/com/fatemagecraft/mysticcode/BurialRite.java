package com.fatemagecraft.mysticcode;

import com.fatemagecraft.network.VfxPayload;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The burial rites engraved on a Black Key (TYPE-MOON wiki, "Black Key"): "special throwing
 * techniques that can be applied by engraving them with spells". Each takes effect "upon being
 * pierced". Cremation and Internment are in both continuities; Mummification and Excarnation are
 * the original Tsukihime's. Durations and strengths are a gap-fill.
 */
public enum BurialRite implements StringRepresentable {
    /** 火葬式典: "causes the target to burst into flames". */
    CREMATION("cremation", 0xFF8A3A),
    /** 土葬式典: "causes petrification". */
    INTERNMENT("internment", 0x9A9488),
    /** 風葬式典: "desiccates the target". */
    MUMMIFICATION("mummification", 0xD8C89A),
    /** 鳥葬式典: "causes countless crows to descend upon the target". */
    EXCARNATION("excarnation", 0x2A2430);

    public static final Codec<BurialRite> CODEC = StringRepresentable.fromEnum(BurialRite::values);
    public static final StreamCodec<ByteBuf, BurialRite> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], BurialRite::ordinal);
    public static final int TICKS = 100;

    private final String name;
    public final int color;

    BurialRite(String name, int color) {
        this.name = name;
        this.color = color;
    }

    @Override public String getSerializedName() { return name; }

    public void apply(ServerLevel level, LivingEntity target) {
        Vec3 mid = target.position().add(0, target.getBbHeight() * 0.5, 0);
        switch (this) {
            case CREMATION -> {
                target.igniteForSeconds(8);
                MagicFx.sparks(level, mid, 24, 0.3, 0.5, 0.3, color);
            }
            case INTERNMENT -> {
                target.addEffect(new MobEffectInstance(ModEffects.PETRIFYING, TICKS, 2, false, false, true));
                MagicFx.eye(VfxPayload.Kind.STONE, target, 0, 3, TICKS);   // the body's stone layer, as Cybele draws it
            }
            case MUMMIFICATION -> {
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, TICKS, 1, false, false, true));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, TICKS * 2, 1, false, false, true));
                MagicFx.motes(level, mid, 20, 0.4, 0.03, color);
            }
            case EXCARNATION -> {
                target.addEffect(new MobEffectInstance(ModEffects.EXCARNATION, TICKS, 0, false, false, true));
                MagicFx.crows(level, target, 6);   // the first of them descend at once
            }
        }
    }
}
