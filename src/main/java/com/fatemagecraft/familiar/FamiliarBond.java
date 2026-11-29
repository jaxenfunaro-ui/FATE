package com.fatemagecraft.familiar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Attached to a living animal a magus has bound as a familiar. TYPE-MOON wiki: "Actual, living
 * animals can be turned into familiars as well and magi prefer this type... since they are quick to
 * create and are easy to control" (cats, dogs, birds; Maiya Hisau's bats, Waver Velvet's rat).
 */
public record FamiliarBond(UUID owner, int order, Vec3 post) {
    public static final UUID NOBODY = new UUID(0, 0);
    public static final FamiliarBond NONE = new FamiliarBond(NOBODY, 0, Vec3.ZERO);

    public static final Codec<FamiliarBond> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(FamiliarBond::owner),
            Codec.INT.optionalFieldOf("order", 0).forGetter(FamiliarBond::order),
            Vec3.CODEC.optionalFieldOf("post", Vec3.ZERO).forGetter(FamiliarBond::post)
    ).apply(i, FamiliarBond::new));

    public boolean bound() { return !NOBODY.equals(owner); }

    public FamiliarEntity.Order orderEnum() {
        return FamiliarEntity.Order.values()[Math.floorMod(order, FamiliarEntity.Order.values().length)];
    }
}
