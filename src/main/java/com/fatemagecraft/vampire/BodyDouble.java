package com.fatemagecraft.vampire;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A Dead Apostle's body double (TYPE-MOON wiki, "Dead Apostle"): "they accomplish this by
 * transferring their consciousness into body doubles, which all Dead Apostles can create from
 * their Dead familiars ... Once it has served its purpose, they cut the magical energy flow and it
 * returns to dust, which gives them the impression of turning into mist."
 * <p>A player Dead Apostle sneak-uses one of their own Dead to look out through it and walk it;
 * sneaking cuts the flow. Meanwhile their body is mist: unseen and untouchable, and it reforms
 * where it stood. The blood cost and the mist body are a gap-fill.
 */
public final class BodyDouble {
    public static final float BLOOD_COST = 10f;
    public static final int MIST = 0xA8A8B4, DUST = 0x6E6050;

    private record Ride(TheDead dead, Vec3 origin, ResourceKey<Level> dimension) {}
    // shortcut: rides live only in memory; a server stop mid-ride leaves the player at the double, which is harmless.
    private static final Map<UUID, Ride> RIDES = new HashMap<>();

    private BodyDouble() {}

    public static boolean riding(ServerPlayer p) { return RIDES.containsKey(p.getUUID()); }

    public static boolean enter(ServerPlayer p, TheDead dead) {
        VampireState s = Vampirism.state(p);
        if (s.rank() < Vampirism.DEAD_APOSTLE || riding(p) || !dead.isAlive() || dead instanceof Ghoul
                || !p.getUUID().equals(dead.sire()) || s.blood() < BLOOD_COST) return false;
        p.setData(ModAttachments.VAMPIRE, s.withBlood(s.blood() - BLOOD_COST));
        MagicFx.motes(p.level(), p.position().add(0, 1, 0), 40, 0.6, 0.04, MIST);
        RIDES.put(p.getUUID(), new Ride(dead, p.position(), p.level().dimension()));
        dead.possess(p);
        p.setCamera(dead);
        return true;
    }

    /** Each tick: keep the body hidden while the double lives; end the ride once the camera comes home. */
    public static void tick(ServerPlayer p) {
        Ride r = RIDES.get(p.getUUID());
        if (r == null) return;
        if (!p.isAlive() || !r.dead.isAlive() || p.getCamera() != r.dead) {
            release(p);
            return;
        }
        if (p.tickCount % 10 == 0) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false, false));
    }

    /** The double walks where its master looks and steps. */
    static void steer(TheDead dead, ServerPlayer p) {
        dead.setYRot(p.getYRot());
        dead.setYHeadRot(p.getYRot());
        dead.setYBodyRot(p.getYRot());
        dead.setXRot(p.getXRot());
        var in = p.getLastClientInput();
        float forward = in.forward() == in.backward() ? 0 : in.forward() ? 1 : -1;
        float right = in.left() == in.right() ? 0 : in.right() ? 1 : -1;
        if (forward != 0 || right != 0) dead.getMoveControl().strafe(forward, right);
        if (in.jump()) dead.getJumpControl().jump();
    }

    /** Cuts the flow: the double crumbles to dust and the body reforms where it stood. */
    public static void release(ServerPlayer p) {
        Ride r = RIDES.remove(p.getUUID());
        if (r == null) return;
        if (r.dead.isAlive()) {
            if (r.dead.level() instanceof ServerLevel sl)
                MagicFx.motes(sl, r.dead.position().add(0, 1, 0), 30, 0.4, 0.02, DUST);
            r.dead.possess(null);
            r.dead.discard();
        }
        p.setCamera(p);
        ServerLevel home = p.level().getServer().getLevel(r.dimension);
        if (home != null) p.teleportTo(home, r.origin.x, r.origin.y, r.origin.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.removeEffect(MobEffects.INVISIBILITY);
        MagicFx.motes(p.level(), p.position().add(0, 1, 0), 40, 0.6, 0.04, MIST);
    }
}
