package com.fatemagecraft.church;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.vampire.DeadApostle;
import com.fatemagecraft.vampire.Vampirism;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Burial Agency (埋葬機関, TYPE-MOON wiki "Burial Agency"): the Church's "special Inquisitors",
 * "seven main members including the leader, and an eighth member, an exceptional candidate from the
 * Church, is in reserve". It "operates and scouts entirely on ability. Anyone can become a member
 * if they have the power and the will to destroy heretics ... Faith is a secondary condition".
 * <p>Seats held by canon's named members: 1 Narbareck (leader), 5 Merem Solomon, 6 Mr. Dawn,
 * 7 Ciel. Seats 2, 3 and 4 are unnamed in canon, and are the ones a player climbs into. Gap-fills:
 * destroying a Dead Apostle lord is the proof of power that brings Narbareck; the kill counts that
 * raise a member; a reserve may take the 7th seat by besting Ciel.
 */
public final class BurialAgency {
    public static final int RESERVE = 8, CIEL = 7;
    /** Kills needed for each unnamed seat, from the lowest up. */
    public static final int[][] LADDER = {{4, 5}, {3, 12}, {2, 25}};
    public static final int LORD_KILLS = 3;

    private BurialAgency() {}

    public static AgencyState state(ServerPlayer p) { return p.getData(ModAttachments.AGENCY); }

    public static Component seatName(int seat) {
        return Component.translatable("agency.fatemagecraft.seat." + seat);
    }

    /** Power, not faith: but the Church does not seat its own quarry. */
    public static boolean eligible(ServerPlayer p) {
        return !state(p).member() && !Vampirism.isVampiric(p) && !p.hasEffect(ModEffects.TABOO);
    }

    /** A Dead Apostle has fallen to {@code p}: a member counts it; a lord's slayer is sought out by Narbareck. */
    public static void slew(ServerPlayer p, DeadApostle apostle) {
        AgencyState s = state(p);
        if (s.member()) {
            p.setData(ModAttachments.AGENCY, s.withKills(s.kills() + (apostle.isLord() ? LORD_KILLS : 1)));
            climb(p);
        } else if (apostle.isLord() && eligible(p)) recruit(p);
    }

    /** Narbareck comes to see the one who destroyed a lord. */
    public static @Nullable Narbareck recruit(ServerPlayer p) {
        ServerLevel level = p.level();
        Narbareck n = ModEntities.NARBARECK.get().create(level, EntitySpawnReason.EVENT);
        if (n == null) return null;
        Vec3 at = p.position().add(p.getLookAngle().multiply(3, 0, 3));
        n.snapTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
        n.invite(p);
        level.addFreshEntity(n);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.agency_sought").withStyle(ChatFormatting.DARK_PURPLE));
        return n;
    }

    /** Baptized and seated in reserve ("they will baptize the members"). */
    public static boolean join(ServerPlayer p) {
        if (!eligible(p)) return false;
        p.setData(ModAttachments.AGENCY, new AgencyState(RESERVE, 0));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.agency_joined", seatName(RESERVE)).withStyle(ChatFormatting.DARK_PURPLE));
        return true;
    }

    /** Chance each night-time second that Ciel comes for a player Dead Apostle: about one night in eight. */
    public static final int HUNT_ODDS = 3000;

    /** A reserve member sends word through a priest, and Ciel comes to settle the 7th seat. */
    public static @Nullable Ciel challenge(ServerPlayer p) {
        if (state(p).seat() != RESERVE || !p.level().getEntitiesOfClass(Ciel.class, p.getBoundingBox().inflate(96)).isEmpty()) return null;
        Ciel ciel = send(p, true, 6);
        if (ciel != null) p.sendSystemMessage(Component.translatable("message.fatemagecraft.ciel_duel").withStyle(ChatFormatting.DARK_PURPLE));
        return ciel;
    }

    /** By night Ciel sometimes comes for a player Dead Apostle. */
    public static void huntChance(ServerPlayer p) {
        ServerLevel level = p.level();
        if (Vampirism.state(p).rank() < Vampirism.DEAD_APOSTLE || level.isBrightOutside()
                || p.getRandom().nextInt(HUNT_ODDS) != 0
                || !level.getEntitiesOfClass(Ciel.class, p.getBoundingBox().inflate(96)).isEmpty()) return;
        send(p, false, 14);
    }

    public static @Nullable Ciel send(ServerPlayer p, boolean duel, double distance) {
        ServerLevel level = p.level();
        Ciel ciel = ModEntities.CIEL.get().create(level, EntitySpawnReason.EVENT);
        if (ciel == null) return null;
        double a = p.getRandom().nextDouble() * Math.PI * 2;
        double x = p.getX() + Math.cos(a) * distance, z = p.getZ() + Math.sin(a) * distance;
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        ciel.snapTo(x, Math.max(y, p.getY()), z, 0, 0);
        ciel.sendFor(p, duel);
        level.addFreshEntity(ciel);
        return ciel;
    }

    /** Ciel yields: the 7th seat, and the Seventh Holy Scripture with it. */
    public static void ceded(ServerPlayer p) {
        p.setData(ModAttachments.AGENCY, state(p).withSeat(CIEL));
        ItemStack scripture = new ItemStack(com.fatemagecraft.registry.ModItems.SEVENTH_SCRIPTURE.get());
        if (!p.getInventory().add(scripture)) p.spawnAtLocation(p.level(), scripture);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.ciel_yields", seatName(CIEL)).withStyle(ChatFormatting.DARK_PURPLE));
    }

    /**
     * Rises to the highest unnamed seat its kills have earned; never down, and never into a named
     * seat. The 7th, won from Ciel with her Scripture, is kept.
     */
    public static void climb(ServerPlayer p) {
        AgencyState s = state(p);
        if (s.seat() == CIEL) return;
        int seat = s.seat();
        for (int[] rung : LADDER)
            if (s.kills() >= rung[1] && (seat == RESERVE || rung[0] < seat)) seat = rung[0];
        if (seat == s.seat()) return;
        p.setData(ModAttachments.AGENCY, s.withSeat(seat));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.agency_seat", seatName(seat)).withStyle(ChatFormatting.DARK_PURPLE));
    }
}
