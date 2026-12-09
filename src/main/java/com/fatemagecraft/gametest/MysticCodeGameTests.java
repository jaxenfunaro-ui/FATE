package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.jewel.GemItem;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.material.BloodVialItem;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for the Mystic Codes, materials and blocks, each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class MysticCodeGameTests {
    private MysticCodeGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("materials_blood_vial", () -> TestArena.arena(MysticCodeGameTests::bloodVial));
        TESTS.register("blocks_bone_chalk_circle", () -> TestArena.arena(MysticCodeGameTests::boneChalkCircle));
        TESTS.register("blocks_jewel_pendulum", () -> TestArena.arena(MysticCodeGameTests::jewelPendulum));
        TESTS.register("tohsaka_jewel_staff", () -> TestArena.arena(MysticCodeGameTests::jewelStaff));
        TESTS.register("tohsaka_azoth_sword", () -> TestArena.arena(MysticCodeGameTests::azothSword));
        TESTS.register("tohsaka_pendant", () -> TestArena.arena(MysticCodeGameTests::pendant));
        TESTS.register("contender_fires", () -> TestArena.arena(MysticCodeGameTests::contenderFires));
        TESTS.register("contender_rib_ritual", () -> TestArena.arena(MysticCodeGameTests::ribRitual));
        TESTS.register("church_holy_shrouds", () -> TestArena.arena(MysticCodeGameTests::holyShrouds));
        TESTS.register("enforcer_fragarach", () -> TestArena.arena(MysticCodeGameTests::fragarach));
        TESTS.register("lords_energy_reactor", () -> TestArena.arena(MysticCodeGameTests::energyReactor));
        TESTS.register("lords_gemini", () -> TestArena.arena(MysticCodeGameTests::gemini));
        TESTS.register("casefiles_add", () -> TestArena.arena(MysticCodeGameTests::add));
        TESTS.register("casefiles_codes", () -> TestArena.arena(MysticCodeGameTests::caseFilesCodes));
        TESTS.register("apocrypha_bronze_link", () -> TestArena.arena(MysticCodeGameTests::bronzeLink));
        TESTS.register("apocrypha_sisigou", () -> TestArena.arena(MysticCodeGameTests::sisigou));
        TESTS.register("casefiles_istari_dog", () -> TestArena.arena(MysticCodeGameTests::istariDog));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** An awakened survival magus at {@code (x, 1, z)}, circuits open, full of prana. */
    static ServerPlayer magus(GameTestHelper h, double x, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(x, 1, z));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.connection.markClientLoaded();
        MagusData d = ModAttachments.get(p);
        d.setAwakened(true);
        d.setCircuitQuantity(20);
        d.setCircuitQuality(1.0f);
        d.setCrest(null);
        d.setCircuitsActive(true);
        d.setMana(d.manaCapacity());
        d.setOd(d.odMax());
        return p;
    }

    private static void bloodVial(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        float od = d.od(), hp = p.getHealth();
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE, 2);
        h.assertTrue(BloodVialItem.draw(p, bottle), "a magus with open circuits draws blood");
        h.assertTrue(bottle.getCount() == 1 && p.getHealth() <= hp - BloodVialItem.HEALTH + 0.01f, "it costs a bottle and health");
        h.assertTrue(Math.abs(d.od() - (od - BloodVialItem.DRAW)) < 0.01f, "and Od goes into the vial");
        ItemStack vial = ItemStack.EMPTY;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).is(ModItems.BLOOD_VIAL.get())) vial = p.getInventory().getItem(i);
        h.assertTrue(vial.is(ModItems.BLOOD_VIAL.get()) && Math.abs(BloodVialItem.prana(vial) - BloodVialItem.DRAW) < 0.01f, "the vial holds it");

        // Rin's way: blood dripped on a jewel stores its prana in the stone
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, vial.copy());
        ItemStack ruby = new ItemStack(ModItems.RUBY.get());
        p.setItemInHand(InteractionHand.OFF_HAND, ruby);
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(Math.abs(GemItem.charge(p.getOffhandItem()).storedOd() - BloodVialItem.DRAW) < 0.01f, "the ruby takes the blood's prana");
        h.assertTrue(p.getMainHandItem().is(Items.GLASS_BOTTLE), "and the vial is emptied back to a bottle");

        // drunk, a magus's blood replenishes mana
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        d.setMana(0);
        p.setItemInHand(InteractionHand.MAIN_HAND, BloodVialItem.of(15));
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(Math.abs(d.mana() - 15) < 0.01f, "drinking blood gives mana: " + d.mana());

        d.setCircuitsActive(false);
        h.assertTrue(!BloodVialItem.draw(p, new ItemStack(Items.GLASS_BOTTLE)), "closed circuits draw nothing");
        h.succeed();
    }

    private static void boneChalkCircle(GameTestHelper h) {
        ServerPlayer p = magus(h, 0.5, 0.5);
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(0, 1, 0);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.BONE_CHALK_CIRCLE.get().defaultBlockState()
                .setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE, com.fatemagecraft.field.BoundedFieldMode.ALARM));
        var circle = (com.fatemagecraft.field.BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        circle.claim(p);
        circle.setPrana(100);
        for (int i = 0; i < com.fatemagecraft.field.FieldAnchor.CHALK_RITUAL_SECONDS; i++) circle.second(h.getLevel());
        h.assertTrue(circle.consecrated() && circle.isPowered(), "drawn in the maker's blood, three seconds work it into the land");
        h.assertTrue(com.fatemagecraft.eye.EyeRitual.circleUnder(p) != null, "and it serves the rites as a Ritual Circle does");
        h.succeed();
    }

    private static void jewelPendulum(GameTestHelper h) {
        ServerPlayer p = magus(h, 2.5, 2.5);
        var level = h.getLevel();
        net.minecraft.core.BlockPos a = h.absolutePos(new net.minecraft.core.BlockPos(0, 1, 0)), b = h.absolutePos(new net.minecraft.core.BlockPos(6, 1, 0));
        level.setBlockAndUpdate(a, com.fatemagecraft.registry.ModBlocks.JEWEL_PENDULUM.get().defaultBlockState());
        level.setBlockAndUpdate(b, com.fatemagecraft.registry.ModBlocks.JEWEL_PENDULUM.get().defaultBlockState());
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        h.assertTrue(!com.fatemagecraft.material.JewelPendulumBlock.send(level, a, book, p), "an unlinked pendulum sends nothing");
        com.fatemagecraft.material.JewelPendulumBlock.link(level, a, p);
        com.fatemagecraft.material.JewelPendulumBlock.link(level, b, p);
        h.assertTrue(com.fatemagecraft.material.JewelPendulumBlock.send(level, a, book, p), "linked, it sends");
        var far = (com.fatemagecraft.material.JewelPendulumBlockEntity) level.getBlockEntity(b);
        h.assertTrue(far.letter().is(Items.WRITTEN_BOOK) && book.getCount() == 1, "the letter is written out there and the sender keeps theirs");
        h.assertTrue(!com.fatemagecraft.material.JewelPendulumBlock.send(level, a, book, p), "one letter waits at a time");
        com.fatemagecraft.material.JewelPendulumBlock.send(level, b, book, p);
        var near = (com.fatemagecraft.material.JewelPendulumBlockEntity) level.getBlockEntity(a);
        h.assertTrue(near.letter().is(Items.WRITTEN_BOOK), "and it works both ways");
        h.succeed();
    }

    private static void jewelStaff(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var craft = com.fatemagecraft.registry.ModMagecraft.REINFORCEMENT.get();
        d.learn(craft.id());
        ItemStack staff = new ItemStack(ModItems.TOKIOMI_STAFF.get());
        ModItems.TOKIOMI_STAFF.get().setStoredOd(staff, 100);
        p.setItemInHand(InteractionHand.MAIN_HAND, staff);
        h.assertTrue(com.fatemagecraft.magecraft.AriaChant.start(p, craft, com.fatemagecraft.magus.AriaTier.FULL_ARIA), "the chant starts");
        h.assertTrue(d.ariaRequired() == 5, "the staff halves a Full Aria to 5 verses, got " + d.ariaRequired());
        d.clearAria();
        float od = d.od(), mana = d.mana();
        var r = com.fatemagecraft.magus.energy.PranaService.channel(p, d, 30, null);
        h.assertTrue(r.success() && d.od() == od && d.mana() == mana, "its jewel pays the cost, not the circuits");
        h.assertTrue(Math.abs(ModItems.TOKIOMI_STAFF.get().storedOd(p.getMainHandItem()) - 70) < 0.01f, "and the staff is not used up: "
                + ModItems.TOKIOMI_STAFF.get().storedOd(p.getMainHandItem()));
        com.fatemagecraft.magus.energy.PranaService.channel(p, d, 90, null);
        h.assertTrue(Math.abs(ModItems.TOKIOMI_STAFF.get().storedOd(p.getMainHandItem()) - 70) < 0.01f && d.mana() < mana,
                "a cost beyond its jewel falls to the circuits");
        h.succeed();
    }

    private static void azothSword(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 1.5);
        var sword = ModItems.KIREI_AZOTH_SWORD.get();
        ItemStack stack = new ItemStack(sword);
        sword.setStoredOd(stack, 100);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var zombie = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new net.minecraft.core.BlockPos(1, 1, 3));
        float hp = zombie.getHealth();
        sword.release(stack, p, zombie);
        h.assertTrue(hp - zombie.getHealth() >= 100 * com.fatemagecraft.mysticcode.KireiAzothSwordItem.RELEASE_RATE - 0.1f && sword.storedOd(stack) == 0,
                "läßt: the stored prana goes into the wound");
        sword.release(stack, p, zombie);
        h.assertTrue(stack.getCount() == 1, "an empty sword releases nothing");
        sword.setStoredOd(stack, 100);
        net.minecraft.core.BlockPos at = h.absolutePos(new net.minecraft.core.BlockPos(4, 1, 1));
        h.assertTrue(sword.drawCircle(p, stack, at) && h.getLevel().getBlockState(at).is(com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get()),
                "it draws a Ritual Circle");
        h.assertTrue(((com.fatemagecraft.field.BoundedFieldBlockEntity) h.getLevel().getBlockEntity(at)).isOwner(p), "owned by the drawer");
        h.succeed();
    }

    private static void pendant(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 1.5);
        var villager = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.VILLAGER, new net.minecraft.core.BlockPos(1, 1, 3));
        ItemStack pendant = new ItemStack(ModItems.RINS_PENDANT.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, pendant);
        villager.setHealth(2);
        h.assertTrue(!com.fatemagecraft.mysticcode.RinsPendantItem.save(p, InteractionHand.MAIN_HAND, villager), "an empty pendant saves no one");
        ModItems.RINS_PENDANT.get().setStoredOd(pendant, com.fatemagecraft.mysticcode.RinsPendantItem.CAPACITY);
        villager.setHealth(15);
        h.assertTrue(!com.fatemagecraft.mysticcode.RinsPendantItem.save(p, InteractionHand.MAIN_HAND, villager), "nor anyone not dying");
        villager.setHealth(2);
        h.assertTrue(com.fatemagecraft.mysticcode.RinsPendantItem.save(p, InteractionHand.MAIN_HAND, villager), "full, it calls back a dying life");
        h.assertTrue(villager.getHealth() == villager.getMaxHealth() && p.getMainHandItem().is(ModItems.SPENT_PENDANT.get()),
                "made whole, and the pendant is spent");
        h.succeed();
    }

    private static void contenderFires(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 0.5);   // faces +Z
        ItemStack gun = new ItemStack(ModItems.THOMPSON_CONTENDER.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, gun);
        h.assertTrue(!com.fatemagecraft.mysticcode.ThompsonContenderItem.load(p, InteractionHand.MAIN_HAND), "nothing to load");
        p.getInventory().add(new ItemStack(ModItems.CONTENDER_ROUND.get(), 2));
        h.assertTrue(com.fatemagecraft.mysticcode.ThompsonContenderItem.load(p, InteractionHand.MAIN_HAND)
                && com.fatemagecraft.mysticcode.ThompsonContenderItem.chamber(gun) == com.fatemagecraft.mysticcode.ThompsonContenderItem.ROUND, "a round is chambered");
        var zombie = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new net.minecraft.core.BlockPos(1, 1, 6));
        zombie.snapTo(p.getX(), p.getY(), p.getZ() + 5, 0, 0);
        float hp = zombie.getHealth();
        h.assertTrue(com.fatemagecraft.mysticcode.ThompsonContenderItem.fire(p, gun) && zombie.getHealth() < hp, "the shot strikes: " + zombie.getHealth());
        h.assertTrue(com.fatemagecraft.mysticcode.ThompsonContenderItem.chamber(gun) == com.fatemagecraft.mysticcode.ThompsonContenderItem.EMPTY, "single shot: the chamber is empty again");

        // an Origin Bullet in the other hand is loaded first, and cuts a defending magus's circuits
        zombie.discard();
        ServerPlayer victim = magus(h, 1.5, 6.5);
        victim.snapTo(p.getX(), p.getY(), p.getZ() + 5, 0, 0);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.ORIGIN_BULLET_ITEM.get()));
        com.fatemagecraft.mysticcode.ThompsonContenderItem.load(p, InteractionHand.MAIN_HAND);
        h.assertTrue(com.fatemagecraft.mysticcode.ThompsonContenderItem.chamber(gun) == com.fatemagecraft.mysticcode.ThompsonContenderItem.ORIGIN
                && p.getOffhandItem().isEmpty(), "the Origin Bullet is chambered");
        com.fatemagecraft.mysticcode.ThompsonContenderItem.fire(p, gun);
        h.assertTrue(!ModAttachments.get(victim).circuitsActive(), "the magus's circuits are cut and bound back");
        h.succeed();
    }

    private static void ribRitual(GameTestHelper h) {
        ServerPlayer p = magus(h, 0.5, 0.5);
        h.setBlock(new net.minecraft.core.BlockPos(0, 1, 0), com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get());
        p.setShiftKeyDown(true);
        h.assertTrue(com.fatemagecraft.mysticcode.OriginBullets.applies(p), "a sneaking vial in a circle is the rite");
        ItemStack vial = BloodVialItem.of(10);
        ModAttachments.get(p).setOrigin(com.fatemagecraft.magus.Origin.UNAWAKENED);   // login can roll Severing and Binding
        h.assertTrue(!com.fatemagecraft.mysticcode.OriginBullets.ritual(p, vial), "another Origin cannot make them");
        ModAttachments.get(p).setOrigin(com.fatemagecraft.magus.Origin.SEVERING_AND_BINDING);
        float max = p.getMaxHealth();
        h.assertTrue(com.fatemagecraft.mysticcode.OriginBullets.ritual(p, vial), "Severing and Binding seals its ribs into bullets");
        int bullets = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).is(ModItems.ORIGIN_BULLET_ITEM.get())) bullets += p.getInventory().getItem(i).getCount();
        h.assertTrue(bullets == com.fatemagecraft.mysticcode.OriginBullets.BULLETS, "sixty-six of them: " + bullets);
        h.assertTrue(p.getMaxHealth() == max + com.fatemagecraft.mysticcode.OriginBullets.RIB_HEALTH, "the ribs are gone for good");
        h.assertTrue(!com.fatemagecraft.mysticcode.OriginBullets.ritual(p, BloodVialItem.of(10)), "and there are no more to give");
        h.succeed();
    }

    private static void grand(ServerPlayer p) {
        p.setData(ModAttachments.ASSOCIATION, com.fatemagecraft.association.Admission.state(p)
                .withRank(com.fatemagecraft.association.MagusRank.GRAND));
    }

    private static void holyShrouds(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 0.5);
        var zombie = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new net.minecraft.core.BlockPos(1, 1, 4));
        var witch = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.WITCH, new net.minecraft.core.BlockPos(4, 1, 4));
        h.assertTrue(com.fatemagecraft.mysticcode.HolyShroudItem.bind(p, zombie) && zombie.hasEffect(com.fatemagecraft.registry.ModEffects.SHROUD_BOUND),
                "Magdalene binds a man");
        h.assertTrue(!com.fatemagecraft.mysticcode.HolyShroudItem.bind(p, witch) && !witch.hasEffect(com.fatemagecraft.registry.ModEffects.SHROUD_BOUND),
                "and slides off a woman");

        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 1));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.SHROUD_OF_MARTIN.get()));
        com.fatemagecraft.mysticcode.HolyShroudItem.martinTick(p);
        h.assertTrue(!p.hasEffect(net.minecraft.world.effect.MobEffects.POISON) && com.fatemagecraft.mysticcode.HolyShroudItem.hasSealed(p),
                "Martin seals the poison away");
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        com.fatemagecraft.mysticcode.HolyShroudItem.martinTick(p);
        var back = p.getEffect(net.minecraft.world.effect.MobEffects.POISON);
        h.assertTrue(back != null && back.getDuration() == 200 && back.getAmplifier() == 1, "put away, it returns as it was");
        h.succeed();
    }

    private static void fragarach(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 0.5);
        var zombie = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new net.minecraft.core.BlockPos(1, 1, 3));
        p.getInventory().setItem(0, new ItemStack(ModItems.FRAGARACH.get(), 2));
        ItemStack balls = p.getInventory().getItem(0);
        h.assertTrue(!com.fatemagecraft.mysticcode.FragarachItem.answer(p, zombie, 20), "an unprimed ball answers nothing");
        h.assertTrue(com.fatemagecraft.mysticcode.FragarachItem.prime(p, balls), "it rises, primed");
        h.assertTrue(!com.fatemagecraft.mysticcode.FragarachItem.answer(p, zombie, 4), "a slight blow is not their strongest");
        float hp = p.getHealth();
        h.assertTrue(com.fatemagecraft.mysticcode.FragarachItem.answer(p, zombie, 15), "the strongest blow is answered");
        h.assertTrue(!zombie.isAlive() && com.fatemagecraft.mysticcode.FragarachItem.primedIn(p) == null, "through the heart; the ball is spent");
        h.assertTrue(p.getHealth() == hp - com.fatemagecraft.mysticcode.FragarachItem.BURN, "and the hand burns");

        // made at home: an unworked ball laid on a pedestal in its maker's Workshop for a month
        var rel = new net.minecraft.core.BlockPos(4, 1, 4);
        h.setBlock(rel, com.fatemagecraft.registry.ModBlocks.WORKSHOP_CORE.get());
        var ws = (com.fatemagecraft.field.WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        var ped = h.absolutePos(new net.minecraft.core.BlockPos(6, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(p, ws);
            ItemStack ball = new ItemStack(ModItems.UNWORKED_FRAGARACH.get());
            com.fatemagecraft.mysticcode.FragarachItem.laid(p, ball);
            h.assertTrue(com.fatemagecraft.mysticcode.FragarachItem.takenUp(h.getLevel(), ped, ball.copy()).is(ModItems.UNWORKED_FRAGARACH.get()),
                    "taken up at once, it is still unworked");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, ball,
                    t -> t.putLong("laid_at", h.getLevel().getGameTime() - com.fatemagecraft.mysticcode.FragarachItem.RIPEN_TICKS));
            h.assertTrue(com.fatemagecraft.mysticcode.FragarachItem.takenUp(h.getLevel(), ped, ball.copy()).is(ModItems.FRAGARACH.get()),
                    "a month in its maker's Workshop makes it Fragarach");
            h.assertTrue(com.fatemagecraft.mysticcode.FragarachItem.takenUp(h.getLevel(), h.absolutePos(new net.minecraft.core.BlockPos(40, 1, 40)), ball.copy())
                    .is(ModItems.UNWORKED_FRAGARACH.get()), "but not outside it");
            h.succeed();
        });
    }

    private static void energyReactor(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 0.5);
        var level = h.getLevel();
        var wsRel = new net.minecraft.core.BlockPos(4, 1, 4);
        h.setBlock(wsRel, com.fatemagecraft.registry.ModBlocks.WORKSHOP_CORE.get());
        var ws = (com.fatemagecraft.field.WorkshopBlockEntity) level.getBlockEntity(h.absolutePos(wsRel));
        var fRel = new net.minecraft.core.BlockPos(6, 1, 4);
        h.setBlock(fRel, com.fatemagecraft.registry.ModBlocks.BOUNDED_FIELD_STONE.get());
        var field = (com.fatemagecraft.field.BoundedFieldBlockEntity) level.getBlockEntity(h.absolutePos(fRel));
        var rRel = new net.minecraft.core.BlockPos(2, 1, 4);
        h.setBlock(rRel, com.fatemagecraft.registry.ModBlocks.ENERGY_REACTOR.get());
        var reactor = (com.fatemagecraft.association.EnergyReactorBlockEntity) level.getBlockEntity(h.absolutePos(rRel));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(p, ws);
            field.claim(p);
            reactor.claim(p);
            field.setPrana(0);
            reactor.pour(level);
            h.assertTrue(field.prana() == 0 && !reactor.working(level), "below the Grand rank it is still");
            grand(p);
            reactor.pour(level);
            h.assertTrue(field.prana() >= com.fatemagecraft.association.EnergyReactorBlockEntity.POUR - 0.01f && reactor.working(level),
                    "for a Lord in their Workshop it feeds the fields: " + field.prana());
            h.succeed();
        });
    }

    private static void gemini(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 0.5);
        ItemStack gemini = new ItemStack(ModItems.GEMINI.get());
        ItemStack dagger = new ItemStack(ModItems.AZOTH_DAGGER.get());
        h.assertTrue(com.fatemagecraft.association.GeminiItem.analyse(p, gemini, dagger), "it analyses the dagger");
        h.assertTrue(!com.fatemagecraft.association.GeminiItem.copy(p, gemini), "without materials it makes nothing");
        p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.getInventory().add(new ItemStack(ModItems.RUBY.get()));
        p.getInventory().add(new ItemStack(Items.GOLD_INGOT));
        p.getInventory().add(BloodVialItem.of(5));
        p.giveExperienceLevels(5);
        h.assertTrue(com.fatemagecraft.association.GeminiItem.copy(p, gemini), "with the materials, blood and levels, a copy");
        int daggers = 0, iron = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(ModItems.AZOTH_DAGGER.get())) daggers++;
            if (p.getInventory().getItem(i).is(Items.IRON_INGOT)) iron++;
        }
        h.assertTrue(daggers == 1 && iron == 0 && p.experienceLevel == 2, "the materials are spent: " + daggers + " " + iron + " " + p.experienceLevel);
        h.succeed();
    }

    private static <T extends net.minecraft.world.entity.Mob> T ahead(GameTestHelper h, ServerPlayer p, net.minecraft.world.entity.EntityType<T> type, double dist) {
        T mob = h.spawnWithNoFreeWill(type, new net.minecraft.core.BlockPos(1, 1, 3));
        mob.snapTo(p.getX(), p.getY(), p.getZ() + dist, 0, 0);
        return mob;
    }

    private static void add(GameTestHelper h) {
        ServerPlayer gray = magus(h, 1.5, 0.5), other = magus(h, 4.5, 0.5);
        ItemStack add = new ItemStack(ModItems.ADD.get());
        h.assertTrue(com.fatemagecraft.mysticcode.AddItem.accepts(gray, add), "Add bonds with its first wielder");
        h.assertTrue(!com.fatemagecraft.mysticcode.AddItem.accepts(other, add), "and refuses anyone else");
        var zombie = ahead(h, gray, net.minecraft.world.entity.EntityTypes.ZOMBIE, 5);
        com.fatemagecraft.mysticcode.AddItem.setForm(add, com.fatemagecraft.mysticcode.AddItem.Form.BOW);
        float hp = zombie.getHealth();
        h.assertTrue(com.fatemagecraft.mysticcode.AddItem.act(gray, add) && zombie.getHealth() < hp, "the bow looses an arrow of prana");
        com.fatemagecraft.mysticcode.AddItem.setForm(add, com.fatemagecraft.mysticcode.AddItem.Form.HAMMER);
        h.assertTrue(add.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).modifiers().size() >= 2, "each form has its own weight");
        MagusData d = ModAttachments.get(gray);
        d.setOd(0);
        com.fatemagecraft.mysticcode.AddItem.consume(gray, zombie);
        h.assertTrue(d.od() >= 19.9f && gray.hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH), "a consumed spirit strengthens its wielder");
        h.succeed();
    }

    private static void caseFilesCodes(GameTestHelper h) {
        ServerPlayer p = magus(h, 1.5, 0.5);
        MagusData d = ModAttachments.get(p);
        // the Primeval Battery
        var zombie = ahead(h, p, net.minecraft.world.entity.EntityTypes.ZOMBIE, 5);
        ItemStack battery = new ItemStack(ModItems.PRIMEVAL_BATTERY.get());
        h.assertTrue(!ModItems.PRIMEVAL_BATTERY.get().strike(p, battery), "an empty battery gives nothing");
        ModItems.PRIMEVAL_BATTERY.get().setStoredOd(battery, 100);
        float hp = zombie.getHealth();
        h.assertTrue(ModItems.PRIMEVAL_BATTERY.get().strike(p, battery) && zombie.getHealth() < hp, "full, it strikes with lightning");
        // Waver's cigars
        d.setCircuitHeat(50);
        com.fatemagecraft.mysticcode.CigarItem.smoke(p, com.fatemagecraft.mysticcode.CigarItem.Kind.CALM);
        h.assertTrue(d.circuitHeat() == 0, "the calming cigar cools the circuits");
        d.setCircuitsActive(false);
        com.fatemagecraft.mysticcode.CigarItem.smoke(p, com.fatemagecraft.mysticcode.CigarItem.Kind.CIRCUITS);
        h.assertTrue(d.circuitsActive(), "another opens them");
        com.fatemagecraft.mysticcode.CigarItem.smoke(p, com.fatemagecraft.mysticcode.CigarItem.Kind.FIELD);
        p.snapTo(h.absoluteVec(new Vec3(0.5, 1, 0.5)));
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(0, 1, 0);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get().defaultBlockState()
                .setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE, com.fatemagecraft.field.BoundedFieldMode.ALARM));
        var circle = (com.fatemagecraft.field.BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        circle.claim(p);
        circle.setPrana(100);
        for (int i = 0; i < com.fatemagecraft.field.FieldAnchor.RITUAL_SECONDS / 2; i++) circle.second(h.getLevel());
        h.assertTrue(circle.consecrated(), "the Bounded Field cigar halves the work");
        // Melvin's tuning
        ServerPlayer yvette = magus(h, 4.5, 0.5);
        h.assertTrue(!com.fatemagecraft.mysticcode.TuningSetItem.tune(p, yvette), "no crest, nothing to tune");
        ModAttachments.get(yvette).setCrest(new com.fatemagecraft.magus.MagicCrest(3, "Test", java.util.List.of()));
        h.assertTrue(com.fatemagecraft.mysticcode.TuningSetItem.tune(p, yvette)
                && com.fatemagecraft.mysticcode.TuningSetItem.boost(yvette) == com.fatemagecraft.mysticcode.TuningSetItem.BOOST, "a tuned crest gives 20% more");
        h.succeed();
    }

    private static void bronzeLink(GameTestHelper h) {
        ServerPlayer fiore = magus(h, 0.5, 0.5);
        h.setBlock(new net.minecraft.core.BlockPos(0, 1, 0), com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get());
        ItemStack unbound = new ItemStack(ModItems.UNBOUND_BRONZE_LINK.get());
        h.assertTrue(!com.fatemagecraft.mysticcode.BronzeLinkItem.bind(fiore, unbound), "no spirits, no binding");
        for (int i = 0; i < 4; i++) {
            var wolf = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.WOLF, new net.minecraft.core.BlockPos(2 + i, 1, 2));
            wolf.tame(fiore);
        }
        h.assertTrue(com.fatemagecraft.mysticcode.BronzeLinkItem.bind(fiore, unbound), "four dog spirits bound into the arms");
        ItemStack arms = ItemStack.EMPTY;
        for (int i = 0; i < fiore.getInventory().getContainerSize(); i++)
            if (fiore.getInventory().getItem(i).is(ModItems.BRONZE_LINK.get())) arms = fiore.getInventory().getItem(i);
        h.assertTrue(!arms.isEmpty(), "the Manipulators are made");
        fiore.getInventory().clearContent();
        ModItems.BRONZE_LINK.get().setStoredOd(arms, 200);
        fiore.setItemInHand(InteractionHand.MAIN_HAND, arms);
        var snowball = new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(net.minecraft.world.entity.EntityTypes.SNOWBALL, h.getLevel());
        h.assertTrue(com.fatemagecraft.mysticcode.BronzeLinkItem.deflect(fiore, h.getLevel().damageSources().thrown(snowball, null), 4), "Jupiter turns a projectile away");
        h.assertTrue(!com.fatemagecraft.mysticcode.BronzeLinkItem.deflect(fiore, h.getLevel().damageSources().generic(), 4), "but not other harm");
        var zombie = ahead(h, fiore, net.minecraft.world.entity.EntityTypes.ZOMBIE, 5);
        float hp = zombie.getHealth();
        h.assertTrue(ModItems.BRONZE_LINK.get().command(fiore, fiore.getMainHandItem()) && zombie.getHealth() < hp, "Mars fires");
        h.succeed();
    }

    private static void sisigou(GameTestHelper h) {
        ServerPlayer kairi = magus(h, 1.5, 0.5);
        ItemStack gun = new ItemStack(ModItems.SISIGOU_SHOTGUN.get());
        kairi.getInventory().add(new ItemStack(ModItems.FINGER_SHELL.get(), 3));
        h.assertTrue(com.fatemagecraft.mysticcode.SisigouShotgunItem.reload(kairi, gun) && com.fatemagecraft.mysticcode.SisigouShotgunItem.loaded(gun) == 2, "two shells");
        var zombie = ahead(h, kairi, net.minecraft.world.entity.EntityTypes.ZOMBIE, 5);
        zombie.snapTo(zombie.getX() + 1.5, zombie.getY(), zombie.getZ(), 0, 0);   // off the line of aim: it seeks anyway
        float hp = zombie.getHealth();
        com.fatemagecraft.mysticcode.SisigouShotgunItem.fire(kairi, gun);
        h.assertTrue(zombie.getHealth() < hp && zombie.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "the shot finds the body and bursts as a curse");
        h.assertTrue(com.fatemagecraft.mysticcode.SisigouShotgunItem.loaded(gun) == 1, "one shell left");
        var husk = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new net.minecraft.core.BlockPos(6, 1, 6));
        var grenade = new com.fatemagecraft.mysticcode.SisigouGrenade(h.getLevel(), kairi, new ItemStack(ModItems.HEART_GRENADE.get()));
        grenade.snapTo(husk.getX(), husk.getY(), husk.getZ(), 0, 0);
        float hh = husk.getHealth();
        grenade.burst(h.getLevel());
        h.assertTrue(husk.getHealth() < hh && husk.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "the heart bursts, as if by poison");
        h.succeed();
    }

    private static void istariDog(GameTestHelper h) {
        ServerPlayer heine = magus(h, 1.5, 0.5);
        var dog = h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.ISTARI_DOG.get(), new net.minecraft.core.BlockPos(2, 1, 1));
        dog.tame(heine);
        h.assertTrue(dog.sniff(heine) == null, "no magic about, no scent");
        h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.HERETIC_MAGUS.get(), new net.minecraft.core.BlockPos(10, 1, 10));
        h.assertTrue(dog.sniff(heine) != null, "it scents a heretic magus");
        h.succeed();
    }
}
