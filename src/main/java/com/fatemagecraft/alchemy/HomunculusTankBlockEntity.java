package com.fatemagecraft.alchemy;

import com.fatemagecraft.field.FieldRegistry;
import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * An Einzbern cultivation tank. TYPE-MOON wiki ("Homunculus", "Einzbern"): Einzbern homunculi are
 * "created through cultivation tanks"; a homunculus is made "through an alchemical method ... without
 * the use of a womb"; the Einzbern study "the structural manipulation of precious metals", keep a
 * brewery because alcohol is "an ingredient necessary for their magecraft", and design each
 * homunculus's functions before it is made.
 *
 * <p>Its maker chooses the design (use with an empty hand), then fills it with {@value #GOLD} gold
 * ingots, a Blood Vial of their own blood and a bottle of Spirits. The homunculus then grows for
 * {@value #GROW} ticks. Grown in its maker's Workshop it is of Einzbern grade; elsewhere it is of the
 * mass-made Yggdmillennia grade. [gap-fill: the ingredients and amounts, the blood standing for canon's
 * seed (Orlocke made his from his own blood), the growing time]
 */
public class HomunculusTankBlockEntity extends BlockEntity {
    public static final int GOLD = 4;
    /** One in-game day. */
    public static final int GROW = 24000;

    private @Nullable UUID owner;
    private Homunculus.Design design = Homunculus.Design.MAID;
    private int gold;
    private boolean blood, spirits;
    private int growth = -1;

    public HomunculusTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HOMUNCULUS_TANK.get(), pos, state);
    }

    public @Nullable UUID owner() { return owner; }
    public Homunculus.Design design() { return design; }
    public boolean growing() { return growth >= 0; }
    public int growth() { return growth; }
    /** For tests: skip ahead to {@code ticks} of growth. */
    public void setGrowth(int ticks) { growth = ticks; setChanged(); }

    public void claim(ServerPlayer p) { ownedBy(p); }

    private boolean ownedBy(ServerPlayer p) {
        if (owner == null) { owner = p.getUUID(); setChanged(); }
        return owner.equals(p.getUUID());
    }

    /** Empty hand: chooses the design, or tells how the growing goes. */
    public void inspect(ServerPlayer p) {
        if (!ownedBy(p)) { say(p, "message.fatemagecraft.tank_not_yours", ChatFormatting.GRAY); return; }
        if (growing()) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.tank_growing", growth * 100 / GROW).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return;
        }
        design = Homunculus.Design.values()[(design.ordinal() + 1) % Homunculus.Design.values().length];
        setChanged();
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.tank_design",
                Component.translatable("homunculus.fatemagecraft.design." + design.name().toLowerCase())).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** Puts one ingredient in; true if it was taken. */
    public boolean insert(ServerPlayer p, ItemStack stack) {
        if (growing() || !ownedBy(p)) return false;
        if (stack.is(Items.GOLD_INGOT) && gold < GOLD) gold++;
        else if (stack.is(ModItems.BLOOD_VIAL.get()) && !blood) {
            blood = true;
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (!p.getInventory().add(bottle)) p.spawnAtLocation(p.level(), bottle);
        }
        else if (stack.is(ModItems.SPIRITS.get()) && !spirits) spirits = true;
        else return false;
        stack.consume(1, p);
        level.playSound(null, worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1f, 0.8f);
        if (gold >= GOLD && blood && spirits) {
            growth = 0;
            say(p, "message.fatemagecraft.tank_begins", ChatFormatting.LIGHT_PURPLE);
        } else {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.tank_needs", GOLD - gold,
                    blood ? 0 : 1, spirits ? 0 : 1).withStyle(ChatFormatting.GRAY), true);
        }
        setChanged();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HomunculusTankBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || !be.growing()) return;
        if (be.growth < GROW) {
            be.growth++;
            if (be.growth % 100 == 0) {
                MagicFx.motes(sl, Vec3.atCenterOf(pos), 3, 0.25, 0.02, 0xE8E8F0);
                be.setChanged();
            }
            return;
        }
        if (level.getGameTime() % 20 == 0) be.decant(sl);
    }

    /** Lets a grown homunculus out, once its maker is online. Public for tests. */
    public @Nullable Homunculus decant(ServerLevel level) {
        ServerPlayer maker = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (growth < GROW || maker == null) return null;
        Homunculus h = ModEntities.HOMUNCULUS.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (h == null) return null;
        Vec3 at = Vec3.atBottomCenterOf(worldPosition.above());
        h.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360f, 0);
        h.born(maker, design, FieldRegistry.workshopOf(level, owner, worldPosition) != null);
        level.addFreshEntity(h);
        MagicFx.motes(level, at.add(0, 1, 0), 30, 0.4, 0.05, 0xE8E8F0);
        level.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 1f, 1f);
        gold = 0; blood = false; spirits = false; growth = -1;
        setChanged();
        return h;
    }

    private static void say(ServerPlayer p, String key, ChatFormatting style) {
        p.sendSystemMessage(Component.translatable(key).withStyle(style), true);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        design = in.getString("design").map(Homunculus.Design::valueOf).orElse(Homunculus.Design.MAID);
        gold = in.getIntOr("gold", 0);
        blood = in.getBooleanOr("blood", false);
        spirits = in.getBooleanOr("spirits", false);
        growth = in.getIntOr("growth", -1);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.storeNullable("owner", UUIDUtil.CODEC, owner);
        out.putString("design", design.name());
        out.putInt("gold", gold);
        out.putBoolean("blood", blood);
        out.putBoolean("spirits", spirits);
        out.putInt("growth", growth);
    }
}
