package com.fatemagecraft.projection;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.util.Aim;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Unlimited Blade Works (無限の剣製): the Reality Marble of a magus whose Origin is the Sword. Its
 * eight-line aria is sung, a heatless fire runs out across the ground, and the world inside
 * becomes a wasteland where countless swords stand like grave markers under great turning gears
 * (TYPE-MOON wiki). Inside, every blade the magus has recorded can be traced without cost, swords
 * can be launched in volleys, and Rho Aias opens all seven petals.
 *
 * <p>Gap-fills (the approved Phase 9 design): it needs {@value #MIN_BLADES} recorded blades, it is
 * fixed where it opens, it covers a sphere of {@value RealityMarbleEntity#RADIUS} blocks drawn over
 * the world (no block changes), and its prana drain rises the longer it stands, for at most
 * {@value RealityMarbleEntity#MAX_OPEN_TICKS} ticks.
 */
public final class UnlimitedBladeWorks extends Magecraft {
    public static final float COST = 150f;
    public static final int MIN_BLADES = 10;
    public static final int VOLLEY = 5, VOLLEY_COOLDOWN = 30;
    private static final Map<UUID, Long> LAST_VOLLEY = new WeakHashMap<>();

    public UnlimitedBladeWorks() {
        super(Element.SWORD, COST, Target.SELF);
    }

    @Override public boolean chantable() { return true; }
    @Override public @Nullable Origin origin() { return Origin.SWORD; }
    @Override public float castCost(CastContext.Preview preview) { return COST; }

    @Override
    public void cast(CastContext ctx) {
        begin(ctx.caster());
    }

    @Override
    public void discharge(JewelContext ctx) {
        ctx.caster().sendOverlayMessage(Component.translatable("message.fatemagecraft.ubw_no_gem").withStyle(ChatFormatting.GRAY));
    }

    /** Starts the eight-line aria. Returns the marble (still being sung), or null when the magus has too few blades. */
    public static @Nullable RealityMarbleEntity begin(ServerPlayer caster) {
        int blades = ProjectionRegistry.armory(caster).size();
        if (blades < MIN_BLADES) {
            caster.sendOverlayMessage(Component.translatable("message.fatemagecraft.ubw_too_few", blades, MIN_BLADES).withStyle(ChatFormatting.GRAY));
            return null;
        }
        return RealityMarbleEntity.start(caster, false);
    }

    /** The open marble this player stands in as its owner, or null. */
    public static @Nullable RealityMarbleEntity insideOwn(ServerPlayer p) {
        RealityMarbleEntity m = RealityMarbleEntity.of(p);
        return m != null && m.isOpen() && m.contains(p.position()) ? m : null;
    }

    public static boolean inside(ServerPlayer p) {
        return insideOwn(p) != null;
    }

    /** Swords rise from the wasteland behind the owner and fly at what they are looking at. */
    public static boolean launch(ServerPlayer p) {
        RealityMarbleEntity m = insideOwn(p);
        if (m == null) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.ubw_launch_outside").withStyle(ChatFormatting.GRAY));
            return false;
        }
        ServerLevel sl = p.level();
        long now = sl.getGameTime();
        Long last = LAST_VOLLEY.get(p.getUUID());
        if (last != null && now - last < VOLLEY_COOLDOWN) return false;
        LAST_VOLLEY.put(p.getUUID(), now);
        List<ItemStack> blades = ProjectionRegistry.armory(p).blades();
        if (blades.isEmpty()) return false;
        Vec3 target = Aim.trace(p, 64).location();
        Vec3 back = p.getViewVector(1f).multiply(1, 0, 1).normalize().scale(-1.2);
        Vec3 side = new Vec3(-back.z, 0, back.x).normalize();
        for (int i = 0; i < VOLLEY; i++) {
            ItemStack blade = blades.get(p.getRandom().nextInt(blades.size()));
            double spread = (i - (VOLLEY - 1) / 2.0) * 1.1;
            Vec3 at = p.position().add(back).add(side.scale(spread)).add(0, 2.4 + 0.4 * Math.abs(spread), 0);
            LaunchedBlade b = new LaunchedBlade(sl, p, blade, at, target, 6 + 2 * i);
            sl.addFreshEntity(b);
            MagicFx.motes(sl, at, 6, 0.2, 0.02, 0xFFB060);
        }
        sl.playSound(null, p, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.9f, 1.4f);
        return true;
    }
}
