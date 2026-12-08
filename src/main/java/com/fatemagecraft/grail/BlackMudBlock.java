package com.fatemagecraft.grail;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The black mud: the tainted Grail's contents, All the World's Evils (TYPE-MOON wiki "Angra Mainyu (Holy Grail)":
 * at the Fourth War's end the vessel was destroyed "and not the contents - the 'black mud' - which spilled out ...
 * and caused a fire that eventually destroyed a large part of Shinto"; it soaked Kirei, and "Gilgamesh was covered
 * and absorbed into the black mud"). It curses and burns the living it touches, and a Servant swallowed by it
 * is blackened ("Artoria Alter": "consumed and blackened by the mud"; here Saber only, the rest left for later).
 * <p>Gap-fills: the mud as a thin layer that spreads a few blocks ({@link #SPREAD}) and dries away after
 * {@value #AGES} stages of {@value #STAGE_MIN}-{@value #STAGE_MAX} ticks; its damage, burning and curse
 * ({@link AllTheWorldsEvilsEffect}); the Great Fire as the mud itself burning whatever stands in it (no fire
 * blocks, so it cannot spread past the mud); the pour's radius ({@value #POUR_RADIUS}).
 */
public class BlackMudBlock extends Block {
    /** Stages of drying, 0 fresh; at the last it is gone. */
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 7);
    /** Blocks it may still run on from here. */
    public static final IntegerProperty SPREAD = IntegerProperty.create("spread", 0, 4);
    public static final int AGES = 8, STAGE_MIN = 100, STAGE_MAX = 200, POUR_RADIUS = 10, POUR_SPREAD = 2;
    public static final float DAMAGE = 3f;
    public static final int CURSE_TICKS = 200, BURN_SECONDS = 4;
    public static final int MUD = 0x140A0E, EVIL_RED = 0xB0141E, EMBER = 0xFF7A2A;
    public static final ResourceKey<DamageType> BLACK_MUD = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "black_mud"));
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 2, 16);

    public BlackMudBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(SPREAD, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AGE, SPREAD); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return Shapes.empty(); }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, STAGE_MIN + level.getRandom().nextInt(STAGE_MAX - STAGE_MIN));
    }

    public static DamageSource source(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BLACK_MUD));
    }

    /** The mud runs on a little while fresh, dries a stage, and at the last is gone. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
        int age = state.getValue(AGE), spread = state.getValue(SPREAD);
        if (spread > 0 && age < 2)
            for (int i = 0; i < 2; i++) flowTo(level, pos.relative(Direction.Plane.HORIZONTAL.getRandomDirection(r)), spread - 1);
        if (age + 1 >= AGES) { level.removeBlock(pos, false); return; }
        level.setBlock(pos, state.setValue(AGE, age + 1).setValue(SPREAD, 0), Block.UPDATE_CLIENTS);
        level.scheduleTick(pos, this, STAGE_MIN + r.nextInt(STAGE_MAX - STAGE_MIN));
        Vec3 c = Vec3.atBottomCenterOf(pos).add(0, 0.2, 0);
        MagicFx.curse(level, c, 3, 0.3, 0.02);
        MagicFx.sparks(level, c.add(0, 0.3, 0), 3, 0.3, 0.4, 0.3, EMBER);   // the Great Fire's flames off the mud
    }

    /** Fresh mud at {@code at} (or one below, running down a step) if the ground holds it. */
    static boolean flowTo(ServerLevel level, BlockPos at, int spread) {
        for (BlockPos p : new BlockPos[]{at, at.below()}) {
            BlockState here = level.getBlockState(p);
            if (!here.canBeReplaced() || !here.getFluidState().isEmpty() || here.is(ModBlocks.BLACK_MUD.get())) continue;
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            level.setBlock(p, ModBlocks.BLACK_MUD.get().defaultBlockState().setValue(SPREAD, Math.clamp(spread, 0, 4)), Block.UPDATE_ALL);
            return true;
        }
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier fx, boolean precise) {
        if (!(level instanceof ServerLevel sl) || !(entity instanceof LivingEntity living) || living.tickCount % 10 != 0) return;
        swallow(sl, living);
    }

    /** All the World's Evils on one of the living: cursed, burnt; a Servant blackened. Public for tests. */
    public static void swallow(ServerLevel level, LivingEntity living) {
        if (living instanceof ServantEntity s && s.kind() == ServantKind.ARTORIA) s.blacken();
        living.addEffect(new MobEffectInstance(ModEffects.ALL_THE_WORLDS_EVILS, CURSE_TICKS));
        living.igniteForSeconds(BURN_SECONDS);
        living.hurtServer(level, source(level), DAMAGE);
        MagicFx.curse(level, living.position().add(0, 0.6, 0), 6, 0.3, 0.03);
    }

    /**
     * The tainted Grail manifests: its contents pour out round {@code at}, a disc of burning mud
     * {@value #POUR_RADIUS} blocks across that runs a little further and dies down. Returns the blocks poured.
     */
    public static int pour(ServerLevel level, BlockPos at) {
        int n = 0;
        for (int dx = -POUR_RADIUS; dx <= POUR_RADIUS; dx++)
            for (int dz = -POUR_RADIUS; dz <= POUR_RADIUS; dz++) {
                if (dx * dx + dz * dz > POUR_RADIUS * POUR_RADIUS) continue;
                int x = at.getX() + dx, z = at.getZ() + dz;
                if (flowTo(level, new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z), POUR_SPREAD)) n++;
            }
        Vec3 c = Vec3.atBottomCenterOf(at).add(0, 0.3, 0);
        MagicFx.shockwave(level, c, POUR_RADIUS + 4f, EVIL_RED);
        MagicFx.curse(level, c.add(0, 2, 0), 200, POUR_RADIUS / 2.0, 0.06);
        MagicFx.stream(level, MagicFx.mote(MUD), c.add(0, 24, 0), c, 4);   // the contents falling from the Grail
        MagicFx.sparks(level, c.add(0, 1, 0), 120, POUR_RADIUS / 2.0, 1.5, POUR_RADIUS / 2.0, EMBER);
        level.playSound(null, at, SoundEvents.WARDEN_EMERGE, SoundSource.AMBIENT, 4f, 0.5f);
        level.playSound(null, at, SoundEvents.FIRECHARGE_USE, SoundSource.AMBIENT, 3f, 0.6f);
        return n;
    }
}
