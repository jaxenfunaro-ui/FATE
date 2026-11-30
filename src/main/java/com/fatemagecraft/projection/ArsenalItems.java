package com.fatemagecraft.projection;

import com.fatemagecraft.magecraft.craft.Reinforcement;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Archer's arsenal (Phase 9), after the TYPE-MOON wiki's Kanshou and Bakuya, Caladbolg and Hrunting pages. */
public final class ArsenalItems {
    private ArsenalItems() {}

    private static void tip(Consumer<Component> out, String key) {
        out.accept(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }

    /**
     * Kanshou (干将, yang, black, a tortoise-shell pattern) and Bakuya (莫耶, yin, white, a wave
     * pattern): married falchions. Thrown while the other is held, one flies back "like a
     * boomerang"; wielding both raises resistance (canon). Reinforced as a pair they become
     * Overedge longswords while the Reinforcement lasts (canon names the form; its numbers are a
     * gap-fill: +4 damage, +1 reach).
     */
    public static class MarriedBlade extends Item {
        private final Supplier<? extends Item> partner;
        private final String tipKey;

        public MarriedBlade(Properties properties, Supplier<? extends Item> partner, String tipKey) {
            super(properties);
            this.partner = partner;
            this.tipKey = tipKey;
        }

        public Item partner() { return partner.get(); }

        public static boolean heldAsPair(LivingEntity e) {
            return e.getMainHandItem().getItem() instanceof MarriedBlade m && e.getOffhandItem().is(m.partner());
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isShiftKeyDown()) return InteractionResult.PASS;   // sneak-use is Broken Phantasm
            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            boolean returns = other.is(partner());
            if (level instanceof ServerLevel sl) {
                MarriedBladeEntity thrown = new MarriedBladeEntity(sl, player, stack, hand, returns);
                thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.6f, 0.5f);
                sl.addFreshEntity(thrown);
                sl.playSound(null, player, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
            }
            player.setItemInHand(hand, ItemStack.EMPTY);
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            tip(out, tipKey);
            tip(out, "tooltip.fatemagecraft.married_blades");
            if (isOveredge(stack, context.level() != null ? context.level().getGameTime() : 0))
                out.accept(Component.translatable("tooltip.fatemagecraft.overedge").withStyle(ChatFormatting.AQUA));
        }
    }

    public static boolean isOveredge(ItemStack stack, long now) {
        return stack.has(ProjectionRegistry.OVEREDGE.get()) && Reinforcement.activeLevel(stack, now) > 0;
    }

    /** Called after Reinforcement takes hold on a held item: a married pair becomes Overedge together. */
    public static void onReinforced(ServerPlayer player, ItemStack stack) {
        if (!(stack.getItem() instanceof MarriedBlade) || !MarriedBlade.heldAsPair(player)) return;
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        var reinforced = stack.get(com.fatemagecraft.registry.ModDataComponents.REINFORCED.get());
        for (ItemStack s : new ItemStack[]{main, off}) {
            s.set(ProjectionRegistry.OVEREDGE.get(), net.minecraft.util.Unit.INSTANCE);
            if (reinforced != null) s.set(com.fatemagecraft.registry.ModDataComponents.REINFORCED.get(), reinforced);
        }
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.overedge").withStyle(ChatFormatting.AQUA));
        MagicFx.sparks(player.level(), player.position().add(0, 1, 0), 24, 0.5, 0.4, 0.5, 0xE8F0FF);
    }

    /**
     * Archer's bow: an original projection, "a matte black Western-style straight bow" strong
     * enough to loose Noble Phantasms. It fires ordinary arrows, and Caladbolg II and Hrunting as
     * arrows.
     */
    public static class ArchersBow extends BowItem {
        public ArchersBow(Properties properties) {
            super(properties);
        }

        @Override
        public Predicate<ItemStack> getAllSupportedProjectiles() {
            return super.getAllSupportedProjectiles().or(s -> s.getItem() instanceof PhantasmArrow);
        }

        /** Hrunting still charging: the bow will not draw it. */
        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack ammo = player.getProjectile(player.getItemInHand(hand));
            if (ammo.getItem() instanceof PhantasmArrow && player.getCooldowns().isOnCooldown(ammo)) return InteractionResult.FAIL;
            return super.use(level, player, hand);
        }

        @Override
        protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit) {
            if (ammo.getItem() instanceof PhantasmArrow arrow) {
                if (shooter instanceof ServerPlayer sp) arrow.onLoosed(sp);
                return arrow.loose(level, shooter, ammo);
            }
            return super.createProjectile(level, shooter, weapon, ammo, isCrit);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            tip(out, "tooltip.fatemagecraft.archers_bow");
        }
    }

    /** A Noble Phantasm reshaped into an arrow for Archer's bow. */
    public abstract static class PhantasmArrow extends Item {
        protected PhantasmArrow(Properties properties) {
            super(properties);
        }

        public abstract Projectile loose(Level level, LivingEntity shooter, ItemStack ammo);

        public void onLoosed(ServerPlayer shooter) {}
    }

    /**
     * Caladbolg II (偽・螺旋剣): Caladbolg narrowed into a drill-bladed arrow. "The spiral twists
     * space and pierces anything": it passes through every creature in its path, then bursts as a
     * Broken Phantasm where it ends.
     */
    public static class Caladbolg extends PhantasmArrow {
        public Caladbolg(Properties properties) { super(properties); }

        @Override
        public Projectile loose(Level level, LivingEntity shooter, ItemStack ammo) {
            return new CaladbolgArrow(level, shooter, ammo);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            tip(out, "tooltip.fatemagecraft.caladbolg");
        }
    }

    /**
     * Hrunting (赤原猟犬, Hound of the Red Plains): loosed, a red-glowing bolt that "keeps chasing
     * the target... as long as Archer keeps aiming". Each loosing needs a longer charge: 20, 25,
     * then 30 seconds (canon), resetting after a minute's rest.
     */
    public static class Hrunting extends PhantasmArrow {
        private static final Map<UUID, long[]> SHOTS = new ConcurrentHashMap<>();   // {count, last game time}
        public static final int[] CHARGE_SECONDS = {20, 25, 30};

        public Hrunting(Properties properties) { super(properties); }

        @Override
        public Projectile loose(Level level, LivingEntity shooter, ItemStack ammo) {
            return new HruntingBolt(level, shooter, ammo);
        }

        @Override
        public void onLoosed(ServerPlayer shooter) {
            long now = shooter.level().getGameTime();
            long[] s = SHOTS.computeIfAbsent(shooter.getUUID(), k -> new long[]{0, now});
            if (now - s[1] > 1200 + CHARGE_SECONDS[CHARGE_SECONDS.length - 1] * 20L) s[0] = 0;
            int idx = (int) Math.min(s[0], CHARGE_SECONDS.length - 1);
            s[0]++;
            s[1] = now;
            shooter.getCooldowns().addCooldown(new ItemStack(this), CHARGE_SECONDS[idx] * 20);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            tip(out, "tooltip.fatemagecraft.hrunting");
        }
    }
}
