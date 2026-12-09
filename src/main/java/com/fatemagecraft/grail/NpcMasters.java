package com.fatemagecraft.grail;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;

/**
 * Bringing in {@link NpcMaster}s: {@link #spawn} for the War (step 13) and anything else that places one;
 * a spawn egg draws one by {@link #pick}; an operator names one with
 * {@code /summon fatemagecraft:npc_master ~ ~ ~ {profile:"rin"}}.
 */
public final class NpcMasters {
    private NpcMasters() {}

    /** Chance a drawn Master is one of the Fifth War's own, not a common magus [gap-fill: canon rare, magi common]. */
    public static final float CANON_CHANCE = 0.15f;

    /** A Master: canon rarely, a common magus mostly. */
    public static MasterProfile pick(RandomSource r) {
        if (r.nextFloat() >= CANON_CHANCE) return MasterProfile.MAGUS;
        MasterProfile[] canon = java.util.Arrays.stream(MasterProfile.values()).filter(MasterProfile::canon).toArray(MasterProfile[]::new);
        return canon[r.nextInt(canon.length)];
    }

    /**
     * Places an NPC Master of {@code profile} at {@code pos} with its Servant summoned and bound beside it: a canon
     * Master's own, a common magus's drawn by affinity (never Sasaki Kojirou, who is Caster's to summon).
     */
    public static NpcMaster spawn(ServerLevel level, BlockPos pos, MasterProfile profile) { return spawn(level, pos, profile, null); }

    /** As {@link #spawn(ServerLevel, BlockPos, MasterProfile)}, a common magus drawing {@code kind} if not null (the War's free class). */
    public static NpcMaster spawn(ServerLevel level, BlockPos pos, MasterProfile profile, ServantKind kind) {
        NpcMaster m = com.fatemagecraft.registry.ModEntities.NPC_MASTER.get().create(level, EntitySpawnReason.EVENT);
        if (m == null) return null;
        m.setProfile(profile, level.getRandom().nextInt(MasterProfile.MAGUS_LOOKS));
        m.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        level.addFreshEntity(m);
        if (kind != null && profile.servant == null) m.summon(kind);
        summonFor(m);
        return m;
    }

    /** Its Servant, if it has none yet. */
    static void summonFor(NpcMaster m) {
        if (m.summoned) return;
        MasterProfile p = m.profile();
        m.summon(p.servant != null ? p.servant : Summoning.BY_AFFINITY.get(m.getRandom().nextInt(Summoning.BY_AFFINITY.size())));
    }
}
