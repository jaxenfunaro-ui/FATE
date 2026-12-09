package com.fatemagecraft.association;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A "bubble" of the Spiritual Tomb of Albion (TYPE-MOON wiki, "Spiritual Tomb of Albion"): the
 * Tomb's coordinates are not fixed, so "a part of Spirit Tomb Albion that was meant to be tens of
 * kilometers below the earth could exist near the surface at the same time. These 'bubbles' of
 * Albion are unstable and quickly disappear after appearing." Albion is the corpse of a dragon,
 * mined for "many mystical resources that have disappeared aboveground".
 *
 * <p>Gap-fills: a bubble is a cavern walled with the dragon's bone that opens beside a magus deep
 * underground, holds a cache of old Mystery, rumbles {@link #WARNING} ticks before it goes, and on
 * closing fills back in, setting anyone still inside down at its mouth. No Magical Beasts yet: canon
 * does not describe Albion's.
 */
public class AlbionBubble extends Entity {
    public static final int RADIUS = 6, WARNING = 600;
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "chests/albion_bubble"));

    private BlockPos center = BlockPos.ZERO;
    private Vec3 mouth = Vec3.ZERO;
    private long closeAt;
    private boolean warned;

    public AlbionBubble(EntityType<? extends AlbionBubble> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public BlockPos center() { return center; }
    public Vec3 mouth() { return mouth; }
    public long closeAt() { return closeAt; }

    private static boolean inside(BlockPos c, BlockPos p, double grow) {
        double dx = p.getX() - c.getX(), dy = (p.getY() - c.getY()) / 0.6, dz = p.getZ() - c.getZ();
        return dx * dx + dy * dy + dz * dz <= (RADIUS + grow) * (RADIUS + grow);
    }

    private static Iterable<BlockPos> span(BlockPos c) {
        return BlockPos.betweenClosed(c.offset(-RADIUS - 1, -RADIUS - 1, -RADIUS - 1), c.offset(RADIUS + 1, RADIUS + 1, RADIUS + 1));
    }

    /** Whether a bubble can open here: solid ground, no fluids or block entities, nothing unbreakable. */
    public static boolean fits(ServerLevel level, BlockPos c) {
        int solid = 0, total = 0;
        for (BlockPos p : span(c)) {
            if (!inside(c, p, 1)) continue;
            BlockState s = level.getBlockState(p);
            if (!s.getFluidState().isEmpty() || s.hasBlockEntity() || s.getDestroySpeed(level, p) < 0) return false;
            total++;
            if (!s.isAir()) solid++;
        }
        return solid > total * 0.7;
    }

    /** Opens a bubble beside the player, in the first direction that fits. Returns it, or null. */
    public static AlbionBubble open(ServerPlayer p, int duration) {
        ServerLevel level = p.level();
        float yaw = p.getYRot();
        for (int turn = 0; turn < 4; turn++) {
            Vec3 dir = Vec3.directionFromRotation(0, yaw + 90 * turn);
            BlockPos c = BlockPos.containing(p.position().add(dir.scale(RADIUS + 3))).above(2);
            if (!fits(level, c)) continue;
            return open(level, c, p.position(), duration);
        }
        return null;
    }

    public static AlbionBubble open(ServerLevel level, BlockPos c, Vec3 mouth, int duration) {
        var rng = level.getRandom();
        BlockState bone = com.fatemagecraft.registry.ModBlocks.DRAGON_BONE.get().defaultBlockState(), calcite = Blocks.CALCITE.defaultBlockState();
        for (BlockPos p : span(c)) {
            if (inside(c, p, 0)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            else if (inside(c, p, 1.2)) level.setBlock(p, rng.nextFloat() < 0.65f ? bone : calcite, 2);
        }
        // ribs of the dragon's bone arching across the cavern, as in the Tomb proper
        for (BlockPos p : span(c))
            if (inside(c, p, 0) && !inside(c, p, -1.2) && Math.abs(p.getX() - c.getX()) % 4 == 0) level.setBlock(p, bone, 2);
        // a passage from where the magus stands into the cavern
        Vec3 from = mouth, to = Vec3.atCenterOf(c);
        for (double t = 0; t <= 1; t += 0.05) {
            BlockPos q = BlockPos.containing(from.lerp(to, t));
            for (BlockPos r : new BlockPos[]{q, q.above()})
                if (!level.getBlockState(r).hasBlockEntity() && level.getBlockState(r).getDestroySpeed(level, r) >= 0)
                    level.setBlock(r, Blocks.AIR.defaultBlockState(), 2);
        }
        // crystals of old Mystery on the floor, and the cache at the heart
        for (BlockPos p : span(c))
            if (inside(c, p, 0) && !inside(c, p.below(), 0) && rng.nextFloat() < 0.12f)
                level.setBlock(p, Blocks.AMETHYST_CLUSTER.defaultBlockState(), 2);
        BlockPos floor = c;
        while (inside(c, floor.below(), 0)) floor = floor.below();
        level.setBlock(floor, Blocks.BARREL.defaultBlockState(), 2);
        if (level.getBlockEntity(floor) instanceof BarrelBlockEntity barrel) barrel.setLootTable(LOOT, rng.nextLong());
        com.fatemagecraft.emiya.Heartless.maybeIn(level, floor);   // Heartless, digging out what he smuggles

        AlbionBubble b = new AlbionBubble(ModEntities.ALBION_BUBBLE.get(), level);
        b.center = c;
        b.mouth = mouth;
        b.closeAt = level.getGameTime() + duration;
        b.snapTo(Vec3.atCenterOf(c));
        level.addFreshEntity(b);
        level.playSound(null, c, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 2f, 0.5f);
        MagicFx.shockwave(level, Vec3.atCenterOf(c), RADIUS, 0xE8DCC0);
        return b;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!warned && now >= closeAt - WARNING) {
            warned = true;
            level.playSound(null, center, SoundEvents.DEEPSLATE_BREAK, SoundSource.AMBIENT, 2f, 0.4f);
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(center).inflate(RADIUS + 8)))
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.albion_rumbles").withStyle(ChatFormatting.GRAY));
        }
        if (now >= closeAt) collapse();
    }

    /** The bubble slips back into the deep: its cavern fills in and its contents go with it. */
    public void collapse() {
        if (!(level() instanceof ServerLevel level)) return;
        AABB box = new AABB(center).inflate(RADIUS + 1);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box))
            if (inside(center, p.blockPosition(), 1)) p.teleportTo(mouth.x, mouth.y, mouth.z);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) item.discard();
        // Heartless withdraws through the closing bubble, as through the rift to Albion
        for (var h : level.getEntitiesOfClass(com.fatemagecraft.emiya.Heartless.class, box)) h.discard();
        BlockState rock = center.getY() < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
        for (BlockPos p : span(center))
            if (inside(center, p, 1.2)) {
                level.removeBlockEntity(p);
                level.setBlock(p, rock, 2);
            }
        level.playSound(null, center, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 2f, 0.3f);
        discard();
    }

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {}
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override public boolean isPickable() { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("center", BlockPos.CODEC, center);
        output.store("mouth", Vec3.CODEC, mouth);
        output.putLong("close_at", closeAt);
        output.putBoolean("warned", warned);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        center = input.read("center", BlockPos.CODEC).orElse(blockPosition());
        mouth = input.read("mouth", Vec3.CODEC).orElse(position());
        closeAt = input.getLongOr("close_at", 0L);
        warned = input.getBooleanOr("warned", false);
    }
}
