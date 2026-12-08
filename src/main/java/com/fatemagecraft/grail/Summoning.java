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
 * catalyst), and literature from Colchis with ties to her (Medea, wiki "Medea": summoning catalyst).
 * <p>Sasaki Kojirou is no hero a magus can call: Caster herself summoned him, breaking the War's rules, "us[ing]
 * the mountain gate as a catalyst" of Ryuudou Temple, and he is bound to that gate. Here a Master whose Servant
 * is Medea, she being materialized, works the rite on a summoning circle and she calls him; the circle is his
 * gate, she is his Master, and he cannot go far from it ({@link ServantEntity#GATE_RADIUS}).
 * <p>Gap-fills: the mirror's look and the Colchian text's; the circle standing in for the mountain gate, the
 * Master paying Kojirou's summoning as their own and receiving no Command Spells for him (canon: Nasu leaves
 * whether Caster had any open), one Kojirou per Caster; a stone of that gate (its look, and its turning up in
 * Albion) as the catalyst for Partial Access to Tsubame Gaeshi only, never drawing him to a magus's circle.
 * <p>Angra Mainyu (Grail War step 14), the Third War's Avenger, came by the Einzbern's catalyst, the Avesta (wiki
 * "Angra Mainyu (Avenger)": "Summoning Catalyst: Avesta"). Gap-fills: the Avesta's look; it draws him only while
 * the world's Grail is tainted ({@link HolyGrailWar#tainted}); in a War he takes the seat its summoner held.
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
        if (s.is(ModItems.COLCHIAN_TEXT.get())) return Optional.of(ServantKind.MEDEA);
        if (s.is(ModItems.MOUNTAIN_GATE_STONE.get())) return Optional.of(ServantKind.SASAKI_KOJIROU);   // Partial Access only
        if (s.is(ModItems.AVESTA.get())) return Optional.of(ServantKind.ANGRA_MAINYU);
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
        if (Servants.bond(p).kind().orElse(null) == ServantKind.MEDEA) return summonAtGate(p, circle);
        if (Servants.bond(p).bound()) return fail(p, "summon_bound");
        float cost = d.odMax() * OD_SHARE / 100f;
        if (d.od() < cost) return fail(p, "summon_od");
        if (catalyst(held).orElse(null) == ServantKind.SASAKI_KOJIROU) return fail(p, "summon_gate_only");
        // Angra Mainyu answers only a tainted Grail's summons: he is what fouled it
        if (catalyst(held).orElse(null) == ServantKind.ANGRA_MAINYU && !HolyGrailWar.tainted(p.level())) return fail(p, "summon_untainted");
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
        HolyGrailWar.summoned(p, kind);
        return Optional.of(kind);
    }

    /** Caster calls Sasaki Kojirou to the circle, his gate; the Master pays. */
    private static Optional<ServantKind> summonAtGate(ServerPlayer p, BlockPos circle) {
        ServantEntity caster = Servants.body(p);
        if (caster == null) return fail(p, "summon_caster_absent");
        ServerLevel level = p.level();
        if (!level.getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.isAlive() && k.held()
                && k.kind() == ServantKind.SASAKI_KOJIROU && k.master().map(p.getUUID()::equals).orElse(false)).isEmpty())
            return fail(p, "summon_gate_held");
        MagusData d = ModAttachments.get(p);
        float cost = d.odMax() * OD_SHARE / 100f;
        if (d.od() < cost) return fail(p, "summon_od");
        ServantEntity k = com.fatemagecraft.registry.ModEntities.SERVANT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (k == null) return Optional.empty();
        d.setOd(d.od() - cost);
        Vec3 c = Vec3.atBottomCenterOf(circle);
        k.bind(ServantKind.SASAKI_KOJIROU, p.getUUID());
        k.holdFor(p.getUUID(), circle);
        k.snapTo(c.x, c.y, c.z, p.getYRot() + 180, 0);
        level.addFreshEntity(k);
        caster.play("noble_phantasm");
        MagicFx.stream(level, MagicFx.mote(ServantKind.MEDEA.color), caster.getEyePosition(), c.add(0, 1, 0), 3);
        MagicFx.shockwave(level, c.add(0, 0.1, 0), 4f, ServantKind.SASAKI_KOJIROU.color);
        MagicFx.glyphs(level, c.add(0, 0.5, 0), 60, 1.4, ServantKind.SASAKI_KOJIROU.color);
        level.playSound(null, circle, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 0.7f);
        HolyGrailWar.summoned(p, ServantKind.SASAKI_KOJIROU);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.summon_kojirou").withStyle(st -> st.withColor(ServantKind.SASAKI_KOJIROU.color)));
        return Optional.of(ServantKind.SASAKI_KOJIROU);
    }

    private static Optional<ServantKind> fail(ServerPlayer p, String key) {
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft." + key).withStyle(ChatFormatting.GRAY));
        return Optional.empty();
    }
}
