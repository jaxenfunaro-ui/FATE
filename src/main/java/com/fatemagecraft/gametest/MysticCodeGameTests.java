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
}
