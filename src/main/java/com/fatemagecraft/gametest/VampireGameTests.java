package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.church.Executor;
import com.fatemagecraft.church.Priest;
import com.fatemagecraft.church.Sacraments;
import com.fatemagecraft.church.TempleEntity;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.mysticcode.BlackKeyEntity;
import com.fatemagecraft.mysticcode.BurialRite;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vampire.BodyDouble;
import com.fatemagecraft.vampire.DeadApostle;
import com.fatemagecraft.vampire.Ghoul;
import com.fatemagecraft.vampire.Vampirism;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import com.fatemagecraft.vampire.TheDead;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for Phase 10 (the Holy Church and Dead Apostles), each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class VampireGameTests {
    private VampireGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("the_dead_and_ghoul", () -> TestArena.arena(VampireGameTests::theDeadAndGhoul));
        TESTS.register("dead_apostle_restoration", () -> TestArena.arena(VampireGameTests::deadApostleRestoration));
        TESTS.register("black_key_rites", () -> TestArena.arena(VampireGameTests::blackKeyRites));
        TESTS.register("sacraments", () -> TestArena.arena(VampireGameTests::sacraments));
        TESTS.register("church_arms", () -> TestArena.arena(VampireGameTests::churchArms));
        TESTS.register("church_structure", () -> TestArena.arena(VampireGameTests::churchStructure));
        TESTS.register("player_vampirism", () -> TestArena.arena(VampireGameTests::playerVampirism));
        TESTS.register("dead_apostle_lair", () -> TestArena.arena(VampireGameTests::deadApostleLair));
        TESTS.register("body_double", () -> TestArena.arena(VampireGameTests::bodyDouble));
        TESTS.register("burial_agency", () -> TestArena.arena(VampireGameTests::burialAgency));
        TESTS.register("seventh_seat", () -> TestArena.arena(VampireGameTests::seventhSeat));
        TESTS.register("michael_roa", () -> TestArena.arena(VampireGameTests::michaelRoa));
        TESTS.register("nrvnqsr_chaos", () -> TestArena.arena(VampireGameTests::nrvnqsrChaos));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void theDeadAndGhoul(GameTestHelper h) {
        Pig sire = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(0, 1, 0));
        TheDead dead = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(2, 1, 0));
        Ghoul ghoul = h.spawnWithNoFreeWill(ModEntities.GHOUL.get(), new BlockPos(0, 1, 2));
        TheDead stray = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(2, 1, 2));
        dead.setSire(sire.getUUID());
        ghoul.setSire(sire.getUUID());

        for (TheDead d : new TheDead[]{dead, ghoul}) {
            h.assertTrue(d.is(ModTags.VAMPIRIC), "vampiric, so Black Keys bite");
            h.assertTrue(d.is(EntityTypeTags.UNDEAD) && d.is(EntityTypeTags.BURN_IN_DAYLIGHT), "undead and burnt by the sun");
            h.assertTrue(!d.canAttack(sire), "never turns on its sire");
            h.assertTrue(!d.isBaby(), "no child corpses");
        }
        h.assertTrue(!dead.canAttack(ghoul), "nor on the sire's other dead");
        h.assertTrue(stray.canAttack(sire), "a stray has no such bond");

        Pig prey = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 1));
        ghoul.setHealth(10);
        ghoul.killedEntity(h.getLevel(), prey, h.getLevel().damageSources().generic());
        h.assertTrue(ghoul.getHealth() == 10 + Ghoul.DEVOUR_HEAL, "a Ghoul mends itself on what it kills");

        sire.kill(h.getLevel());
        h.assertTrue(dead.isDeadOrDying() && ghoul.isDeadOrDying(), "the sire's dead crumble with it");
        h.assertTrue(stray.isAlive(), "a stray does not");
        h.succeed();
    }

    private static void deadApostleRestoration(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(DeadApostle.moonFactor(MoonPhase.FULL_MOON) == 1f && DeadApostle.moonFactor(MoonPhase.NEW_MOON) == 0.25f,
                "the Curse of Restoration waxes and wanes with the moon");

        DeadApostle apostle = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(0, 1, 0));
        apostle.setHealth(40);
        float back = apostle.restore();
        h.assertTrue(back >= 1f && apostle.getHealth() == 40 + back, "its wounds wind back");
        h.assertTrue(apostle.blood() == DeadApostle.MAX_BLOOD - back, "at the cost of blood");
        apostle.setBlood(0);
        h.assertTrue(apostle.restore() == 0, "with no blood there is no restoration");

        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 0));
        apostle.setBlood(50);
        h.assertTrue(apostle.doHurtTarget(level, pig) && apostle.blood() == 50 + DeadApostle.BITE_BLOOD, "a bite on the living refills it");

        Villager villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(2, 1, 2));
        apostle.killedEntity(level, villager, level.damageSources().generic());
        h.assertTrue(level.getEntities(EntityTypeTest.forClass(TheDead.class), d -> apostle.getUUID().equals(d.sire())).size() == 1,
                "a villager it kills rises as its Dead");

        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1, 3.5));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, apostle.getEyePosition());
        float yaw = p.getYRot(), pitch = p.getXRot();
        p.snapTo(at.x, at.y, at.z, yaw + 180, pitch);
        p.setYHeadRot(yaw + 180);   // a player's gaze follows the head, which snapTo leaves alone
        h.assertTrue(!apostle.enchant(p), "no eye contact, no Enchantment");
        p.snapTo(at.x, at.y, at.z, yaw, pitch);
        p.setYHeadRot(yaw);
        h.assertTrue(apostle.enchant(p) && p.hasEffect(MobEffects.SLOWNESS), "meeting its eyes holds the victim");

        BlackKeyEntity key = new BlackKeyEntity(level, p, new ItemStack(ModItems.BLACK_KEY.get()));
        key.shootFromRotation(p, pitch, yaw, 0f, 2.4f, 0f);
        level.addFreshEntity(key);
        h.runAfterDelay(10, () -> {
            h.assertTrue(apostle.hasEffect(ModEffects.PURIFIED), "a Black Key's wound purifies");
            h.assertTrue(apostle.getHealth() < apostle.getMaxHealth() && apostle.restore() == 0, "and the wound will not wind back");
            h.succeed();
        });
    }

    private static void blackKeyRites(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Pig burnt = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 1, 0));
        BurialRite.CREMATION.apply(level, burnt);
        h.assertTrue(burnt.getRemainingFireTicks() > 0, "Cremation: bursts into flame");
        Pig stoned = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 1, 2));
        BurialRite.INTERNMENT.apply(level, stoned);
        h.assertTrue(stoned.hasEffect(ModEffects.PETRIFYING), "Internment: turns to stone");
        Pig dried = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(-2, 1, 2));
        BurialRite.MUMMIFICATION.apply(level, dried);
        h.assertTrue(dried.hasEffect(MobEffects.WITHER), "Mummification: withers dry");
        Pig pecked = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(-2, 1, 0));
        BurialRite.EXCARNATION.apply(level, pecked);
        h.assertTrue(pecked.hasEffect(ModEffects.EXCARNATION), "Excarnation: the crows descend");

        // The real throw: an engraved Key lays its rite, and the Iron Plate Effect lands harder than a plain Key.
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1, 3.5));
        Villager target = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(0, 1, 0));
        float full = target.getHealth();
        p.snapTo(at.x, at.y, at.z, 0, 0);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        ItemStack engraved = new ItemStack(ModItems.BLACK_KEY.get());
        engraved.set(ModDataComponents.BLACK_KEY_RITE.get(), BurialRite.INTERNMENT);
        BlackKeyEntity key = new BlackKeyEntity(level, p, engraved);
        key.ironPlate = true;
        // aimed straight at the target's middle: a mock player's look angles are not reliable here
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(key.position());
        key.shoot(aim.x, aim.y, aim.z, 2.4f, 0f);
        h.assertTrue(level.addFreshEntity(key), "the Key is thrown");
        // poll rather than wait a fixed delay: the Key's flight and the first peck land on uneven ticks
        h.succeedWhen(() -> {
            h.assertTrue(target.hasEffect(ModEffects.PETRIFYING), "the thrown Key lays its rite");
            h.assertTrue(target.getHealth() <= full - BlackKeyEntity.BASE_DAMAGE * BlackKeyEntity.IRON_PLATE_MULTIPLIER + 0.01f, "the Iron Plate Effect hits harder");
            h.assertTrue(pecked.getHealth() < pecked.getMaxHealth(), "and the crows have been at their work");
        });
    }

    private static void sacraments(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        MagusData d = ModAttachments.get(p);

        var vex = h.spawnWithNoFreeWill(EntityTypes.VEX, new BlockPos(2, 1, 0));
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(0, 1, 2));
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(-2, 1, 0));
        DeadApostle apostle = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(0, 1, -5));
        h.assertTrue(ModMagecraft.BAPTISM_RITE.get().castCost(null) == 0, "the Baptism Rite asks for none of the singer's own power");
        ModMagecraft.BAPTISM_RITE.get().perform(p, level, d, 1f);
        h.assertTrue(vex.isDeadOrDying(), "it sends a spirit back");
        h.assertTrue(zombie.getHealth() == zombie.getMaxHealth() - Sacraments.BaptismRite.BODY_DAMAGE, "it barely touches a body");
        h.assertTrue(pig.getHealth() == pig.getMaxHealth(), "the living are untouched");
        h.assertTrue(apostle.getHealth() == apostle.getMaxHealth(), "and its words cannot reach a Dead Apostle");

        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // creative waives the Keys
        ModMagecraft.TEMPLE.get().perform(p, level, d, 1f);
        h.assertTrue(level.getEntities(EntityTypeTest.forClass(TempleEntity.class), t -> true).isEmpty(), "no Temple without Black Keys to stake it");
        p.getInventory().add(new ItemStack(ModItems.BLACK_KEY.get(), 5));
        ModMagecraft.TEMPLE.get().perform(p, level, d, 1f);
        var temples = level.getEntities(EntityTypeTest.forClass(TempleEntity.class), t -> true);
        h.assertTrue(temples.size() == 1 && p.getInventory().countItem(ModItems.BLACK_KEY.get()) == 1, "four Keys stake the Temple");
        Vec3 wall = h.absoluteVec(new Vec3(0.5, 1, 0.5 - TempleEntity.RADIUS));
        apostle.snapTo(wall.x, wall.y, wall.z, 0, 0);
        temples.get(0).wall(level);
        h.assertTrue(apostle.getHealth() < apostle.getMaxHealth() && apostle.getRemainingFireTicks() > 0, "a vampire touching its wall burns");
        h.assertTrue(pig.getRemainingFireTicks() <= 0, "the wall is nothing to the living");
        h.succeed();
    }

    private static void churchArms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        Executor executor = h.spawnWithNoFreeWill(ModEntities.EXECUTOR.get(), new BlockPos(3, 1, 0));
        DeadApostle apostle = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(3, 1, 4));
        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(-2, 1, 0));
        h.assertTrue(Executor.isHeretic(apostle, level) && !Executor.isHeretic(pig, level) && !Executor.isHeretic(p, level),
                "Executors hunt vampires, not beasts or an honest magus");
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.TABOO, 200));
        h.assertTrue(Executor.isHeretic(p, level), "nor do they spare a magus under Taboo");
        p.removeEffect(ModEffects.TABOO);

        executor.performRangedAttack(apostle, 1f);
        h.assertTrue(!level.getEntities(EntityTypeTest.forClass(BlackKeyEntity.class), k -> k.getOwner() == executor).isEmpty(), "an Executor throws Black Keys");
        var shot = level.damageSources().thrown(new BlackKeyEntity(level, p, new ItemStack(ModItems.BLACK_KEY.get())), p);
        executor.hurtServer(level, shot, 10f);
        float lost = executor.getMaxHealth() - executor.getHealth();   // its armour takes a little more off
        h.assertTrue(lost > 0 && lost <= 10f * Executor.VESTMENT_PROJECTILE_FACTOR + 0.01f,
                "its vestments turn projectiles aside");

        Priest priest = h.spawnWithNoFreeWill(ModEntities.PRIEST.get(), new BlockPos(-3, 1, 3));
        priest.teach(p);
        h.assertTrue(ModAttachments.get(p).knows(ModMagecraft.BAPTISM_RITE.get().id()), "the priest teaches the Baptism Rite freely");
        h.assertTrue(priest.getOffers().size() == 4, "and supplies the Church's arms");
        var tome = priest.getOffers().get(3).getResult().get(com.fatemagecraft.registry.ModDataComponents.GRIMOIRE.get());
        h.assertTrue(tome != null && tome.craft().equals(ModMagecraft.TEMPLE.getId()) && tome.author().equals(Priest.CHURCH),
                "and sells the Temple's scripture");

        var arrow = level.damageSources().thrown(new BlackKeyEntity(level, executor, new ItemStack(ModItems.BLACK_KEY.get())), executor);
        // A fresh player is protected for its first seconds, and each hit leaves a short grace: space the blows out.
        h.runAfterDelay(65, () -> {
            p.hurtServer(level, arrow, 6f);
            h.assertTrue(p.getHealth() == p.getMaxHealth() - 6f, "bare, a projectile lands in full, health " + p.getHealth());
            p.setHealth(p.getMaxHealth());
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(ModItems.ASH_LOCK.get()));
        });
        h.runAfterDelay(90, () -> {
            p.hurtServer(level, arrow, 6f);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "an Ash Lock stops a projectile outright");
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.EXECUTOR_VESTMENTS.get()));
        });
        h.runAfterDelay(115, () -> {
            p.hurtServer(level, arrow, 10f);
            h.assertTrue(Math.abs(p.getMaxHealth() - p.getHealth() - 10f * Executor.VESTMENT_PROJECTILE_FACTOR) < 0.01f,
                    "vestments take most of a projectile, health " + p.getHealth());
            h.succeed();
        });
    }

    private static void churchStructure(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        var piece = new com.fatemagecraft.church.ChurchPiece(level.getRandom(), o.getX(), o.getZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                piece.getBoundingBox(), net.minecraft.world.level.ChunkPos.containing(o), o);
        var box = net.minecraft.world.phys.AABB.of(piece.getBoundingBox());
        h.assertTrue(level.getEntitiesOfClass(Priest.class, box).size() == 1, "a priest keeps the altar");
        h.assertTrue(level.getEntitiesOfClass(Executor.class, box).size() == 1, "an Executor is stationed inside");
        int quartz = 0, iron = 0, pews = 0, water = 0, pots = 0;
        for (BlockPos pos : BlockPos.betweenClosed(piece.getBoundingBox().minX(), piece.getBoundingBox().minY(), piece.getBoundingBox().minZ(),
                piece.getBoundingBox().maxX(), piece.getBoundingBox().maxY(), piece.getBoundingBox().maxZ())) {
            var b = level.getBlockState(pos);
            if (b.is(net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ)) quartz++;
            if (b.is(net.minecraft.world.level.block.Blocks.IRON_BLOCK)) iron++;
            if (b.is(net.minecraft.world.level.block.Blocks.DARK_OAK_STAIRS)) pews++;
            if (b.is(net.minecraft.world.level.block.Blocks.WATER)) water++;
            if (b.getBlock() instanceof net.minecraft.world.level.block.FlowerPotBlock) pots++;
        }
        h.assertTrue(water == 8 && pots == 7, "the courtyard's fountain and potted plants: " + water + "/" + pots);
        h.assertTrue(quartz == 3 && iron == 6 && pews > 10, "altar, cross and pews stand: " + quartz + "/" + iron + "/" + pews);
        var vestry = BlockPos.betweenClosedStream(piece.getBoundingBox())
                .map(level::getBlockEntity).filter(e -> e instanceof net.minecraft.world.level.block.entity.ChestBlockEntity).findFirst();
        h.assertTrue(vestry.isPresent(), "a vestry chest stands behind the altar");
        // roll the vestry's table until it gives up a scripture: Keys always, a Sacrament in half the chests
        var table = level.getServer().reloadableRegistries().getLootTable(com.fatemagecraft.church.ChurchPiece.VESTRY);
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(o))
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        boolean scripture = false;
        for (int i = 0; i < 40 && !scripture; i++)
            for (ItemStack s : table.getRandomItems(params)) {
                var c = s.get(com.fatemagecraft.registry.ModDataComponents.GRIMOIRE.get());
                scripture |= c != null && (c.craft().equals(ModMagecraft.BAPTISM_RITE.getId()) || c.craft().equals(ModMagecraft.TEMPLE.getId()));
            }
        h.assertTrue(scripture, "the vestry holds the Sacraments' scripture");
        h.succeed();
    }

    private static ServerPlayer mortal(GameTestHelper h, double x, double z, boolean magus) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(x, 1, z));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        MagusData d = ModAttachments.get(p);
        d.setAwakened(magus);   // a new player may awaken by chance: pin it either way
        if (magus) d.setCircuitQuantity(30);
        return p;
    }

    /** A Dead Apostle's mist: a wounded one slips into one of its Dead; a player one rides a double and comes home. */
    private static void bodyDouble(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        DeadApostle apostle = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(0, 1, 0));
        TheDead far = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(8, 1, 6));
        far.setSire(apostle.getUUID());
        Vec3 refuge = far.position();
        apostle.hurtServer(level, level.damageSources().magic(), apostle.getMaxHealth() * 0.8f);
        h.assertTrue(apostle.isAlive() && apostle.position().distanceTo(refuge) < 0.5, "the wounded Dead Apostle turns to mist and is gone into its Dead");
        h.assertTrue(!far.isAlive() || far.isRemoved(), "which goes to dust");

        ServerPlayer p = mortal(h, -4.5, 0.5, true);
        Vampirism.turn(p, Vampirism.DEAD_APOSTLE, null);
        TheDead own = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(-4, 1, 6));
        own.setSire(p.getUUID());
        TheDead stranger = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(-2, 1, 6));
        Vec3 home = p.position();
        float blood = Vampirism.state(p).blood();
        h.assertTrue(!BodyDouble.enter(p, stranger), "only your own Dead will carry you");
        h.assertTrue(BodyDouble.enter(p, own) && p.getCamera() == own && Vampirism.state(p).blood() == blood - BodyDouble.BLOOD_COST,
                "a player Dead Apostle looks out through one of its Dead, for blood");
        h.assertTrue(!p.hurtServer(level, level.damageSources().magic(), 5f), "the body gone to mist takes no harm");
        BodyDouble.release(p);
        h.assertTrue(own.isRemoved() && p.getCamera() == p && p.position().distanceTo(home) < 0.5,
                "cutting the flow turns the double to dust and the body reforms where it stood");
        h.succeed();
    }

    /** Destroy a lord and Narbareck comes with the reserve seat; more kills raise a member through the unnamed seats. */
    private static void burialAgency(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = mortal(h, 0.5, 0.5, false);
        DeadApostle lord = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(3, 1, 0));
        lord.makeLord();
        lord.hurtServer(level, level.damageSources().playerAttack(p), 1000f);
        h.assertTrue(!lord.isAlive(), "the lord is destroyed");
        var found = level.getEntitiesOfClass(com.fatemagecraft.church.Narbareck.class, p.getBoundingBox().inflate(8));
        h.assertTrue(found.size() == 1 && p.getUUID().equals(found.get(0).invited()), "Narbareck comes to the one who destroyed it");
        found.get(0).mobInteract(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        var agency = com.fatemagecraft.church.BurialAgency.state(p);
        h.assertTrue(agency.seat() == com.fatemagecraft.church.BurialAgency.RESERVE, "and seats them in reserve");
        for (int i = 0; i < 5; i++) {
            DeadApostle prey = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(-3, 1, 2 + i));
            prey.hurtServer(level, level.damageSources().playerAttack(p), 1000f);
        }
        h.assertTrue(com.fatemagecraft.church.BurialAgency.state(p).seat() == 4, "five more Dead Apostles earn the fourth seat, seat "
                + com.fatemagecraft.church.BurialAgency.state(p).seat());

        ServerPlayer vampire = mortal(h, -4.5, -2.5, true);
        Vampirism.turn(vampire, Vampirism.DEAD_APOSTLE, null);
        h.assertTrue(!com.fatemagecraft.church.BurialAgency.eligible(vampire), "the Church does not seat its own quarry");
        h.succeed();
    }

    /** A reserve duels Ciel for the 7th seat and her Scripture; the Scripture ends what it kills for good. */
    private static void seventhSeat(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = mortal(h, 0.5, 0.5, false);
        h.assertTrue(com.fatemagecraft.church.BurialAgency.challenge(p) == null, "only a reserve may challenge for the seat");
        com.fatemagecraft.church.BurialAgency.join(p);
        var ciel = com.fatemagecraft.church.BurialAgency.challenge(p);
        h.assertTrue(ciel != null && ciel.duel() && ciel.isQuarry(p), "the priest's word brings Ciel to duel the reserve");
        ciel.hurtServer(level, level.damageSources().playerAttack(p), 1000f);
        h.assertTrue(ciel.isAlive(), "Ciel cannot die: she yields");
        h.assertTrue(com.fatemagecraft.church.BurialAgency.state(p).seat() == com.fatemagecraft.church.BurialAgency.CIEL
                && p.getInventory().countItem(ModItems.SEVENTH_SCRIPTURE.get()) == 1, "the 7th seat and the Seventh Holy Scripture pass to the victor");

        h.assertTrue(!com.fatemagecraft.church.SeventhScriptureItem.canWield(p), "sixty kilograms will not swing unreinforced");
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 600));
        h.assertTrue(com.fatemagecraft.church.SeventhScriptureItem.canWield(p), "a reinforced body swings it");
        DeadApostle lord = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(2, 1, 0));
        lord.makeLord();
        com.fatemagecraft.church.SeventhScriptureItem.drive(p, lord, lord.position());
        h.assertTrue(lord.hasEffect(ModEffects.PURIFIED) && lord.getHealth() < lord.getMaxHealth() * 0.5f,
                "one drive tears half a Dead Apostle away and stops its Restoration, health " + lord.getHealth());
        h.assertTrue(!lord.entityTags().contains(com.fatemagecraft.church.SeventhScriptureItem.DISPERSED), "a survivor keeps its soul");
        h.runAfterDelay(25, () -> {
            lord.setHealth(5);
            com.fatemagecraft.church.SeventhScriptureItem.drive(p, lord, lord.position());
            h.assertTrue(!lord.isAlive() && lord.entityTags().contains(com.fatemagecraft.church.SeventhScriptureItem.DISPERSED),
                    "what it kills has its soul dispersed");
            ServerPlayer vampire = mortal(h, -4.5, 3.5, true);
            Vampirism.turn(vampire, Vampirism.DEAD_APOSTLE, null);
            var hunter = com.fatemagecraft.church.BurialAgency.send(vampire, false, 5);
            h.assertTrue(hunter != null && hunter.isQuarry(vampire) && !hunter.isQuarry(p), "on the hunt, Ciel goes for vampires only");
            h.succeed();
        });
    }

    /** Roa wakes in a host, breeds the Dead, reincarnates when killed, and is ended only by the Scripture. */
    private static void michaelRoa(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        level.setData(com.fatemagecraft.registry.ModAttachments.ROA, com.fatemagecraft.vampire.RoaCycle.UNBORN);
        var host = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(0, 1, 0));
        var roa = com.fatemagecraft.vampire.RoaCycle.awaken(level, java.util.List.of(host));
        h.assertTrue(roa != null && host.isRemoved() && roa.isLord(), "the Serpent wakes in a villager host");
        var other = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(4, 1, 0));
        h.assertTrue(com.fatemagecraft.vampire.RoaCycle.awaken(level, java.util.List.of(other)) == null, "and there is only ever one of him");

        TheDead worker = h.spawnWithNoFreeWill(ModEntities.THE_DEAD.get(), new BlockPos(2, 1, 3));
        worker.setSire(roa.getUUID());
        roa.setBlood(50);
        worker.killedEntity(level, other, level.damageSources().mobAttack(worker));
        h.assertTrue(level.getEntities(EntityTypeTest.forClass(TheDead.class), d -> roa.getUUID().equals(d.sire())).size() == 2
                && roa.blood() > 50, "what his Dead kill rises as his, and feeds him");

        roa.hurtServer(level, level.damageSources().magic(), 10000f);
        h.assertTrue(!roa.isAlive() && com.fatemagecraft.vampire.RoaCycle.of(level).phase() == com.fatemagecraft.vampire.RoaCycle.Phase.WAITING,
                "killed by anything else, he waits to wake again");
        var next = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(-4, 1, 0));
        var reborn = com.fatemagecraft.vampire.RoaCycle.awaken(level, java.util.List.of(next));
        h.assertTrue(reborn != null, "and does, in a new host");

        ServerPlayer p = mortal(h, 0.5, -3.5, false);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 600));
        reborn.setHealth(5);
        com.fatemagecraft.church.SeventhScriptureItem.drive(p, reborn, reborn.position());
        var last = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(-4, 1, 4));
        h.assertTrue(!reborn.isAlive() && com.fatemagecraft.vampire.RoaCycle.of(level).phase() == com.fatemagecraft.vampire.RoaCycle.Phase.ENDED
                && com.fatemagecraft.vampire.RoaCycle.awaken(level, java.util.List.of(last)) == null,
                "the Seventh Holy Scripture disperses his soul: he never wakes again");
        level.setData(com.fatemagecraft.registry.ModAttachments.ROA, com.fatemagecraft.vampire.RoaCycle.UNBORN);
        h.succeed();
    }

    /** One and 666: lives for blows, beasts that carry lives home as chaos, the Soil, the maw, devouring and the 999th Beast. */
    private static void nrvnqsrChaos(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = mortal(h, -3.5, 0.5, false);
        var n = h.spawnWithNoFreeWill(ModEntities.NRVNQSR_CHAOS.get(), new BlockPos(0, 1, 0));
        var V = com.fatemagecraft.vampire.NrvnqsrChaos.class;
        h.assertTrue(n.lives() == 666, "he holds 666 lives");
        n.hurtServer(level, level.damageSources().playerAttack(p), 50f);
        h.assertTrue(n.lives() == 665 && n.getHealth() == n.getMaxHealth(), "a blow to the chaos costs one life and the body reforms");
        n.setLives(600);
        var hound = n.loose(com.fatemagecraft.vampire.ChaosBeast.Kind.HOUND, null);
        h.assertTrue(hound != null && n.lives() == 599 && n.getUUID().equals(hound.owner()), "a loosed hound carries a life");
        hound.hurtServer(level, level.damageSources().playerAttack(p), 1000f);
        var puddles = level.getEntitiesOfClass(com.fatemagecraft.vampire.ChaosPuddle.class, n.getBoundingBox().inflate(8));
        h.assertTrue(puddles.size() == 1 && puddles.get(0).lives() == 1, "slain, it falls back into chaos");
        var puddle = puddles.get(0);
        h.assertTrue(!puddle.hurtServer(level, level.damageSources().playerAttack(p), 50f), "which a blade only splashes");
        puddle.hurtServer(level, level.damageSources().magic(), 50f);
        h.assertTrue(!puddle.isAlive(), "but a holy rite ends, lives and all");

        var home = h.spawnWithNoFreeWill(ModEntities.CHAOS_PUDDLE.get(), new BlockPos(0, 1, 0));
        home.carry(n, 7);
        var pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(5, 1, 3));
        n.soil(level, pig);
        h.assertTrue(pig.hasEffect(ModEffects.SOIL_OF_GENESIS) && n.lives() == 499, "the Soil of Genesis pins its prey with a hundred lives");
        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(-2, 1, 3));
        float before = villager.getHealth();
        n.maw(level, villager);
        h.assertTrue(villager.getHealth() < before, "a beast's jaws burst from his coat");
        n.killedEntity(level, villager, level.damageSources().mobAttack(n));
        h.assertTrue(n.lives() == 505, "and what he kills he devours");
        h.runAfterDelay(30, () -> {
            h.assertTrue(home.isRemoved() && n.lives() == 512, "chaos that reaches him gives its lives back, lives " + n.lives());
            n.setLives(200);
            n.condense(level, p);
            var beasts = level.getEntitiesOfClass(com.fatemagecraft.vampire.ChaosBeast.class, n.getBoundingBox().inflate(4),
                    b -> b.kind() == com.fatemagecraft.vampire.ChaosBeast.Kind.BEAST_999);
            h.assertTrue(beasts.size() == 1 && n.isInvisible() && n.lives() == 1, "hard pressed, he condenses into the 999th Beast");
            beasts.get(0).hurtServer(level, level.damageSources().playerAttack(p), 10000f);
            h.assertTrue(!n.isInvisible() && n.isAlive() && n.lives() == 1, "it falls, and he reforms with what is left");
            n.hurtServer(level, level.damageSources().playerAttack(p), 1f);
            h.assertTrue(!n.isAlive(), "and when the last life ends, so does he");
            h.succeed();
        });
    }

    private static void playerVampirism(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        DeadApostle sire = h.spawnWithNoFreeWill(ModEntities.DEAD_APOSTLE.get(), new BlockPos(4, 1, 4));
        ServerPlayer p = mortal(h, 0.5, 0.5, true), plain = mortal(h, -3.5, 0.5, false);

        Vampirism.killedBy(plain, sire);
        h.assertTrue(!Vampirism.isVampire(plain), "an ordinary victim does not become a vampire");
        h.assertTrue(level.getEntities(EntityTypeTest.forClass(TheDead.class), d -> sire.getUUID().equals(d.sire())).size() == 1, "their corpse rises as the Dead");
        Vampirism.killedBy(p, sire);
        h.assertTrue(Vampirism.state(p).rank() == Vampirism.UNDEAD && Vampirism.state(p).sire().get().equals(sire.getUUID()),
                "a magus with the potential rises as an Undead bound to the sire");
        h.assertTrue(Vampirism.isVampiric(p) && Executor.isHeretic(p, level), "and is now the Church's quarry");
        h.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                > plain.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), "stronger than a human");

        Pig pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 0));
        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(0, 1, 2));
        float before = Vampirism.state(p).blood();
        h.assertTrue(Vampirism.drink(p, pig) && Vampirism.state(p).blood() == before + Vampirism.ANIMAL_BLOOD, "the blood of animals will do");
        h.assertTrue(!Vampirism.drink(p, zombie), "the undead have none to give");

        p.setHealth(10);
        Vampirism.second(p);
        h.assertTrue(p.getHealth() > 10 && Vampirism.state(p).blood() < before + Vampirism.ANIMAL_BLOOD, "the Curse of Restoration winds wounds back for blood");
        float hurt = p.getHealth();
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.PURIFIED, 100));
        Vampirism.second(p);
        h.assertTrue(p.getHealth() == hurt, "but not a Black Key's wound");

        p.setData(ModAttachments.VAMPIRE, Vampirism.state(p).withDrunk(1000));
        Vampirism.climb(p);
        h.assertTrue(Vampirism.state(p).rank() == Vampirism.NIGHTMARE, "blood alone climbs no higher than Nightmare under a sire, rank " + Vampirism.state(p).rank());
        sire.kill(level);
        h.assertTrue(Vampirism.state(p).rank() == Vampirism.DEAD_APOSTLE && Vampirism.state(p).sire().isEmpty(), "the sire dead, a Dead Apostle");
        h.assertTrue(p.getInventory().hasAnyMatching(s -> s.getItem() instanceof com.fatemagecraft.eye.MysticEyeItem), "with the Mystic Eyes of Enchantment");

        Villager villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(-1, 1, 3));
        villager.setHealth(1);
        h.assertTrue(Vampirism.drink(p, villager) && level.getEntities(EntityTypeTest.forClass(TheDead.class), d -> p.getUUID().equals(d.sire())).size() == 1,
                "a villager it drinks dry rises as its Dead");

        ServerPlayer researcher = mortal(h, 3.5, -3.5, true);
        com.fatemagecraft.magus.OriginRitual.complete(researcher, com.fatemagecraft.magus.OriginRitual.VAMPIRISM, false);
        h.assertTrue(Vampirism.state(researcher).rank() == Vampirism.DEAD_APOSTLE && Vampirism.state(researcher).sire().isEmpty(),
                "the ritual makes a Dead Apostle with no sire");
        h.succeed();
    }

    private static void deadApostleLair(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        var piece = new com.fatemagecraft.vampire.LairPiece(level.getRandom(), o.getX(), o.getZ());
        var fp = piece.getBoundingBox();   // worldgen builds in full-height chunk boxes: the cellar lies below the piece's own
        var column = new net.minecraft.world.level.levelgen.structure.BoundingBox(fp.minX(), level.getMinY(), fp.minZ(), fp.maxX(), level.getMaxY(), fp.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                column, net.minecraft.world.level.ChunkPos.containing(o), o);
        var box = net.minecraft.world.phys.AABB.of(piece.getBoundingBox()).inflate(0, 8, 0);
        var lords = level.getEntitiesOfClass(DeadApostle.class, box);
        h.assertTrue(lords.size() == 1 && lords.get(0).getMaxHealth() == DeadApostle.LORD_HEALTH && lords.get(0).getUUID().equals(piece.lordId()),
                "the lord waits by its coffin");
        h.assertTrue(lords.get(0).getHomeRadius() == com.fatemagecraft.vampire.LairPiece.HOME, "and keeps to its crypt");
        var minions = level.getEntitiesOfClass(TheDead.class, box, d -> piece.lordId().equals(d.sire()));
        h.assertTrue(minions.size() == 6 && minions.stream().filter(d -> d instanceof Ghoul).count() == 2, "four Dead in the hall and two Ghouls below, all its own: " + minions.size());
        lords.get(0).kill(level);
        h.assertTrue(minions.stream().allMatch(d -> d.isDeadOrDying()), "and all of them fall with it");
        h.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box, i -> i.getItem().is(ModItems.BLACK_BLOOD.get())).isEmpty(),
                "leaving its black blood");

        // the hamlet it farms: a cottage with its villager at home
        BlockPos c = h.absolutePos(new BlockPos(-10, 0, 2));
        var cottage = new com.fatemagecraft.vampire.LairCottagePiece(level.getRandom(), c.getX(), c.getZ());
        var cb = cottage.getBoundingBox();
        cottage.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                new net.minecraft.world.level.levelgen.structure.BoundingBox(cb.minX(), level.getMinY(), cb.minZ(), cb.maxX(), level.getMaxY(), cb.maxZ()),
                net.minecraft.world.level.ChunkPos.containing(c), c);
        var home = net.minecraft.world.phys.AABB.of(cottage.getBoundingBox()).inflate(0, 2, 0);
        h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, home).size() == 1, "a villager lives in the cottage");
        h.assertTrue(net.minecraft.core.BlockPos.betweenClosedStream(cottage.getBoundingBox()).anyMatch(p -> level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.BedBlock),
                "and sleeps in its bed");
        h.succeed();
    }
}
