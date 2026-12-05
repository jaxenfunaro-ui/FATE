package com.fatemagecraft.familiar;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/**
 * The familiar-making crafts. Each is chanted like any craft (see {@link SignatureCraft}).
 * <ul>
 *   <li>{@link JewelFamiliar}: Tohsaka Jewel Magecraft. A cut amethyst becomes an owl, a cut jade a
 *       bird (Jewel Magecraft: "Amethyst: Rin Tohsaka creates owl Familiars out of it for
 *       reconnaissance"; "Jade: Used to create bird Familiars by both Tokiomi Tohsaka and Rin").</li>
 *   <li>{@link EngelLied}: Illya's hair-wire familiars, two Storch Ritter and a Zähre. Her hair is
 *       her own, so it costs only prana.</li>
 *   <li>{@link ShapeIstLeben}: Irisviel's "Shape ist Leben!": metal wire transmuted into a wire-mesh
 *       eagle. Einzbern alchemy shapes precious metals, so it takes four gold nuggets.</li>
 *   <li>{@link CrestWorms}: the Matou's worm familiars, released to bite and absorb.</li>
 *   <li>{@link Binding}: the orthodox way: bind a living animal as a familiar.</li>
 * </ul>
 */
public final class FamiliarCrafts {
    private FamiliarCrafts() {}

    public static boolean consume(ServerPlayer p, Predicate<ItemStack> test, int count) {
        if (p.hasInfiniteMaterials()) return true;
        var inv = p.getInventory();
        int have = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (test.test(inv.getItem(i))) have += inv.getItem(i).getCount();
        if (have < count) return false;
        for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!test.test(s)) continue;
            int take = Math.min(count, s.getCount());
            s.shrink(take);
            count -= take;
        }
        return true;
    }

    static void needs(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    static Vec3 beside(ServerPlayer p, double up) {
        Vec3 look = p.getViewVector(1f);
        return p.position().add(look.x * 1.2, up, look.z * 1.2);
    }

    /** A cut amethyst becomes an owl, a cut jade a bird; at most two jewel familiars at once. */
    public static final class JewelFamiliar extends SignatureCraft {
        public static final int MAX = 2;

        public JewelFamiliar() { super(null, null, 15f, 15f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int jewels = FamiliarService.familiars(caster, FamiliarKind.AMETHYST_OWL).size()
                    + FamiliarService.familiars(caster, FamiliarKind.JADE_BIRD).size();
            if (jewels >= MAX) { needs(caster, "message.fatemagecraft.familiar_too_many", MAX); return; }
            FamiliarKind kind;
            if (consume(caster, s -> s.is(ModItems.JADE.get()), 1)) kind = FamiliarKind.JADE_BIRD;
            else if (consume(caster, s -> s.is(ModItems.CUT_AMETHYST.get()), 1)) kind = FamiliarKind.AMETHYST_OWL;
            else { needs(caster, "message.fatemagecraft.familiar_needs_jewel"); return; }
            Vec3 at = beside(caster, 1.6);
            FamiliarEntity.spawn(level, FamiliarTypes.of(kind), caster, at);
            MagicFx.shards(level, at, 10, 0.15, kind.color);
            level.playSound(null, caster, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1f, 1.4f);
        }
    }

    /** Engel Lied: two Storch Ritter and a Zähre spun from the caster's hair; recasting replaces them. */
    public static final class EngelLied extends SignatureCraft {
        public EngelLied() { super(null, null, 45f, 40f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            for (FamiliarKind k : new FamiliarKind[]{FamiliarKind.STORCH_RITTER, FamiliarKind.ZAHRE})
                FamiliarService.familiars(caster, k).forEach(f -> f.discard());
            FamiliarEntity.spawn(level, FamiliarTypes.of(FamiliarKind.STORCH_RITTER), caster, caster.position().add(-1, 2, 0));
            FamiliarEntity.spawn(level, FamiliarTypes.of(FamiliarKind.STORCH_RITTER), caster, caster.position().add(1, 2, 0));
            FamiliarEntity.spawn(level, FamiliarTypes.of(FamiliarKind.ZAHRE), caster, caster.position().add(0, 2.6, -1));
            level.playSound(null, caster, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 1.2f);
            MagicFx.glyphs(level, caster.position().add(0, 1.5, 0), 12, 0.6, 0xE8E8F0);
        }
    }

    /** Shape ist Leben: four gold nuggets of wire become a wire-mesh eagle for 30 seconds. */
    public static final class ShapeIstLeben extends SignatureCraft {
        public static final int GOLD = 4;

        public ShapeIstLeben() { super(null, null, 30f, 30f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!consume(caster, s -> s.is(Items.GOLD_NUGGET), GOLD)) { needs(caster, "message.fatemagecraft.familiar_needs_wire", GOLD); return; }
            FamiliarService.familiars(caster, FamiliarKind.WIRE_EAGLE).forEach(f -> f.discard());
            FamiliarEntity.spawn(level, FamiliarTypes.of(FamiliarKind.WIRE_EAGLE), caster, beside(caster, 2.2));
            level.playSound(null, caster, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1f, 0.7f);
            MagicFx.sparks(level, caster.position().add(0, 2, 0), 24, 0.6, 0.4, 0.6, 0xD8D8E0);
        }
    }

    /** The Matou's worms: {@code 3 + Mystery} crest worms crawl out for 30 seconds. Water, as Zouken. */
    public static final class CrestWorms extends SignatureCraft {
        public CrestWorms() { super(Element.WATER, null, 25f, 25f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int n = 3 + Math.round(mystery);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                FamiliarEntity.spawn(level, FamiliarTypes.of(FamiliarKind.CREST_WORM), caster,
                        caster.position().add(Math.cos(a) * 1.2, 0.1, Math.sin(a) * 1.2));
            }
            level.playSound(null, caster, SoundEvents.SILVERFISH_AMBIENT, SoundSource.PLAYERS, 1f, 0.6f);
            MagicFx.curse(level, caster.position().add(0, 0.2, 0), 16, 0.6, 0.01);
        }
    }

    /** Binds the living animal the caster looks at (within 12 blocks) as a familiar. */
    public static final class Binding extends SignatureCraft {
        public Binding() { super(null, null, 10f, 10f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            LivingEntity target = aimed(caster, 12);
            if (target == null) { needs(caster, "message.fatemagecraft.familiar_cannot_bind"); return; }
            FamiliarService.bind(caster, target);
        }
    }
}
