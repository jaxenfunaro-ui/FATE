package com.fatemagecraft.necromancy;

import com.fatemagecraft.eye.EyeRitual;
import com.fatemagecraft.familiar.FamiliarCrafts;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Predicate;

/**
 * Cobbled monsters (TYPE-MOON wiki, "Necromancy"): necromancers are known for "giving birth to cobbled
 * monsters", and "a magus' body continues to have extremely potent magical properties, so the corpses
 * of magi are more useful than regular corpses". Standing on a drawn circle (Sisigou's bone-chalk
 * circle, or a Ritual Circle), the caster sews {@link #MIN_BODIES} or more fresh bodies into one hulking
 * dead thing, with whatever parts they carry: rotten flesh and a magus's heart for its bulk, magus's
 * fingers for its blows, bones for a hide like armour, eyeballs to see further. It serves for good, as
 * the raised dead do, and holds one of their places. Gap-fills: all of it beyond "cobbled monsters" and
 * the worth of magi's bodies: the circle, the parts and what each gives, the numbers.
 */
public final class CobbledMonster {
    private CobbledMonster() {}

    public static final int MIN_BODIES = 2;
    public static final int MAX_BODIES = 6;

    /** What went into a monster, after the caps. */
    public record Parts(int bodies, int humans, int flesh, int hearts, int fingers, int bones, int eyes) {
        public double health(float m) { return (20.0 * bodies + 20.0 * humans + 2.0 * flesh + 30.0 * hearts) * m; }
        public double attack(float m) { return (4.0 + 0.5 * bodies + 2.0 * fingers) * m; }
        public double armor() { return Math.min(20, bones); }
        public double scale() { return Math.min(1.8, 1.0 + 0.15 * bodies); }
        public double sight() { return 35.0 + 12.0 * eyes; }
    }

    /** Takes up to {@code cap} of a part from the caster; returns how many. */
    private static int takeParts(ServerPlayer p, Predicate<ItemStack> part, int cap) {
        int have = 0;
        for (ItemStack s : p.getInventory()) if (part.test(s)) have += s.getCount();
        int n = Math.min(have, cap);
        if (n > 0) FamiliarCrafts.consume(p, part, n);
        return n;
    }

    /** Sews the bodies and parts into a monster at {@code at}, serving {@code master} unless rampant. */
    public static Mob sew(ServerLevel level, Vec3 at, ServerPlayer master, Parts parts, float m, boolean rampant) {
        Mob z = RaisedDead.rise(level, at, master, rampant, parts.health(m), parts.attack(m),
                Component.translatable("entity.fatemagecraft.cobbled_monster"));
        if (z == null) return null;
        z.getAttribute(Attributes.ARMOR).setBaseValue(parts.armor());
        z.getAttribute(Attributes.SCALE).setBaseValue(parts.scale());
        z.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(parts.sight());
        z.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.2);
        z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
        return z;
    }

    public static final class Stitch extends SignatureCraft {
        public Stitch() { super(null, null, 40f, 40f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            BlockPos circle = EyeRitual.circleUnder(caster);
            if (circle == null) { say(caster, "message.fatemagecraft.cobble_circle"); return; }
            if (RaisedDead.raisedBy(caster).size() >= RaisedDead.MAX) { say(caster, "message.fatemagecraft.raise_corpse_full", RaisedDead.MAX); return; }
            List<RaisedDead.Corpse> bodies = RaisedDead.takeAll(level, caster.position(), MAX_BODIES);
            if (bodies.size() < MIN_BODIES) {
                bodies.forEach(c -> RaisedDead.remember(level, c));   // too few: leave them where they lie
                say(caster, "message.fatemagecraft.cobble_bodies", MIN_BODIES);
                return;
            }
            int humans = (int) bodies.stream().filter(RaisedDead.Corpse::human).count();
            Parts parts = new Parts(bodies.size(), humans,
                    takeParts(caster, s -> s.is(Items.ROTTEN_FLESH), 8),
                    takeParts(caster, s -> s.is(ModItems.MAGUS_HEART.get()), 1),
                    takeParts(caster, s -> s.is(ModItems.MAGUS_FINGER.get()), 4),
                    takeParts(caster, s -> s.is(Items.BONE), 10),
                    takeParts(caster, s -> s.is(ModItems.ANIMAL_EYEBALL.get()), 2));
            float m = mystery * DeathGround.mysteryFactor(level, circle);
            boolean rampant = level.getRandom().nextFloat() < RaisedDead.rampageChance(m);
            Vec3 look = caster.getViewVector(1f);   // it rises before its maker, not on top of them
            Vec3 h = new Vec3(look.x, 0, look.z).lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : new Vec3(look.x, 0, look.z).normalize();
            sew(level, caster.position().add(h.scale(2)), caster, parts, m, rampant);
            say(caster, rampant ? "message.fatemagecraft.cobble_rampant" : "message.fatemagecraft.cobble_risen", bodies.size());
        }

        private static void say(ServerPlayer p, String key, Object... args) {
            p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.DARK_GREEN), true);
        }
    }
}
