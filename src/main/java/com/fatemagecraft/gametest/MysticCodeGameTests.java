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
}
