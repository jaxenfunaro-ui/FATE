package com.fatemagecraft.grail;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

/**
 * A Master's contract with a Servant, kept on the Master.
 *
 * @param kind    the Servant, or empty for no contract
 * @param body    the materialized Servant's entity; empty while it is in spirit form
 * @param health  its health, carried through spirit form
 * @param standDown game time until which it may not fight (a Command Spell's order)
 */
public record ServantBond(Optional<ServantKind> kind, Optional<UUID> body, float health, long standDown) {
    public static final ServantBond NONE = new ServantBond(Optional.empty(), Optional.empty(), 0, 0);

    private static final Codec<ServantKind> KIND = Codec.STRING.xmap(s -> ServantKind.valueOf(s), ServantKind::name);

    public static final MapCodec<ServantBond> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            KIND.optionalFieldOf("kind").forGetter(ServantBond::kind),
            UUIDUtil.CODEC.optionalFieldOf("body").forGetter(ServantBond::body),
            Codec.FLOAT.optionalFieldOf("health", 0f).forGetter(ServantBond::health),
            Codec.LONG.optionalFieldOf("stand_down", 0L).forGetter(ServantBond::standDown)
    ).apply(i, ServantBond::new));

    public boolean bound() { return kind.isPresent(); }
    public boolean spirit() { return bound() && body.isEmpty(); }

    public ServantBond withBody(Optional<UUID> b, float h) { return new ServantBond(kind, b, h, standDown); }
    public ServantBond withStandDown(long t) { return new ServantBond(kind, body, health, t); }
    public ServantBond withKind(ServantKind k) { return new ServantBond(Optional.of(k), body, health, standDown); }
}
