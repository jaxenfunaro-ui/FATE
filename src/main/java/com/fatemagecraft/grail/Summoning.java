package com.fatemagecraft.grail;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * The Summoning Ritual (TYPE-MOON wiki "Servant"): it "really only require[s] a summoning circle, even if
 * unskilled". A catalyst, "something with a connection to the hero", draws that hero; "should the summoner
 * lack a catalyst entirely, then the summoner acts as the catalyst themselves", and a hero of good affinity
 * comes. The Fifth War's catalysts: Avalon (Artoria), Rin's Pendant (EMIYA, whose own is the one Rin spent
 * on him), a jewel earring engraved with Cú Chulainn's rune, and the axe-sword, a slab of rock from a
 * temple of Heracles, and a mirror dug up from a temple in Etruria (Medusa, wiki "Medusa (Rider)": summoning
 * catalyst). Medea has no canon catalyst; Sasaki Kojirou is summoned by Medea. The mirror's look is a gap-fill.
 * <p>Gap-fills: an awakened magus with open circuits, {@value #OD_SHARE}% of their Od, the three Command
 * Spells appearing at the summoning outside a War, affinity being fixed per magus.
 */
public final class Summoning {
    private Summoning() {}

    public static final int OD_SHARE = 60;
    /** Heroes a magus may draw with no catalyst (Kojirou is Medea's to summon). */
    static final List<ServantKind> BY_AFFINITY = List.of(ServantKind.ARTORIA, ServantKind.EMIYA, ServantKind.CU_CHULAINN,
            ServantKind.MEDUSA, ServantKind.MEDEA, ServantKind.HERACLES);

    /** The hero this item draws, if it is a catalyst. */
    public static Optional<ServantKind> catalyst(ItemStack s) {
        if (s.is(ModItems.AVALON.get())) return Optional.of(ServantKind.ARTORIA);
        if (s.is(ModItems.RINS_PENDANT.get()) || s.is(ModItems.SPENT_PENDANT.get())) return Optional.of(ServantKind.EMIYA);
        if (s.is(ModItems.CU_EARRING.get())) return Optional.of(ServantKind.CU_CHULAINN);
        if (s.is(ModItems.HERACLES_SLAB.get())) return Optional.of(ServantKind.HERACLES);
        if (s.is(ModItems.ETRURIAN_MIRROR.get())) return Optional.of(ServantKind.MEDUSA);
        return Optional.empty();
    }

    /** The hero of good affinity with this magus, who comes when they are their own catalyst. */
    public static ServantKind affinity(ServerPlayer p) {
        return BY_AFFINITY.get(Math.floorMod(p.getUUID().hashCode(), BY_AFFINITY.size()));
    }

    /** The rite on the circle at {@code circle} with {@code held} as catalyst; the summoned kind, or empty. Public for tests. */
    public static Optional<ServantKind> summon(ServerPlayer p, BlockPos circle, ItemStack held) {
        MagusData d = ModAttachments.get(p);
        if (!d.isAwakened() || !d.circuitsActive()) return fail(p, "summon_circuits");
        if (Servants.bond(p).bound()) return fail(p, "summon_bound");
        float cost = d.odMax() * OD_SHARE / 100f;
        if (d.od() < cost) return fail(p, "summon_od");
        ServantKind kind = catalyst(held).orElseGet(() -> affinity(p));
        d.setOd(d.od() - cost);
        ServerLevel level = p.level();
        Vec3 c = Vec3.atBottomCenterOf(circle);
        MagicFx.shockwave(level, c.add(0, 0.1, 0), 4f, 0xFFFFFF);
        MagicFx.glyphs(level, c.add(0, 0.5, 0), 60, 1.4, kind.color);
        MagicFx.stream(level, MagicFx.mote(0xFFFFFF), c, c.add(0, 6, 0), 3);
        level.playSound(null, circle, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.8f, 1.4f);
        level.playSound(null, circle, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 0.7f);
        Servants.contract(p, kind);
        ServantEntity e = Servants.body(p);
        if (e != null) e.snapTo(c.x, c.y, c.z, p.getYRot() + 180, 0);
        CommandSpells.grant(p);
        return Optional.of(kind);
    }

    private static Optional<ServantKind> fail(ServerPlayer p, String key) {
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft." + key).withStyle(ChatFormatting.GRAY));
        return Optional.empty();
    }
}
