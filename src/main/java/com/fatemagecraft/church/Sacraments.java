package com.fatemagecraft.church;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The Holy Church's Sacraments (秘蹟) that are sung (TYPE-MOON wiki, "Sacraments"). Numbers are a gap-fill. */
public final class Sacraments {
    private Sacraments() {}

    public static final int HOLY = 0xCFE8FF;
    /** Wraiths and the like: bodies of spirit, which the Baptism Rite sends back. Which mobs count is a gap-fill. */
    public static final TagKey<EntityType<?>> SPIRITUAL_BODIES = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "spiritual_bodies"));

    /**
     * Baptism Rite (洗礼詠唱): "the sole Mystery that is freely taught to all members of the Church".
     * It "does not require the use of one's own power" (no prana), has "weak capacities of physical
     * interference, but its power is overwhelming against Spiritual Bodies", is "ineffective against
     * Spirits on the level of Servants", and cannot reach a Dead Apostle, whose soul "is no longer
     * capable of understanding the meaning of those words".
     */
    public static final class BaptismRite extends SignatureCraft {
        public static final double RADIUS = 8;
        public static final float SPIRIT_DAMAGE = 40f, BODY_DAMAGE = 6f;

        public BaptismRite() {
            super(null, null, 0f, 10f, Target.SELF);
        }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            for (LivingEntity e : around(caster, caster.position(), RADIUS)) {
                if (e.is(ModTags.SERVANTS) || e.is(ModTags.VAMPIRIC)) continue;
                float damage = e.is(SPIRITUAL_BODIES) ? SPIRIT_DAMAGE : e.is(EntityTypeTags.UNDEAD) ? BODY_DAMAGE : 0;
                if (damage == 0) continue;
                e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), damage * mystery);
                MagicFx.glyphs(level, e.position().add(0, e.getBbHeight() * 0.5, 0), 10, 0.3, HOLY);
            }
            // Phase 12: it burns the Crest Worms out of every carrier in reach, the singer too
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, caster.getBoundingBox().inflate(RADIUS),
                    p -> p.distanceToSqr(caster) <= RADIUS * RADIUS)) com.fatemagecraft.matou.Matou.burnOut(p);
            level.playSound(null, caster, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8f, 1.4f);
            MagicFx.shockwave(level, caster.position().add(0, 0.1, 0), (float) RADIUS, HOLY);
        }
    }

    /**
     * Temple (聖堂): a Bounded Field whose "boundaries ... are demarcated by Black Keys", raised
     * with a short incantation. See {@link TempleEntity}.
     */
    public static final class Temple extends SignatureCraft {
        public static final int KEYS = 4;

        public Temple() {
            super(null, null, 20f, 25f, Target.SELF);
        }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int have = 0;
            for (ItemStack s : caster.getInventory()) if (s.is(ModItems.BLACK_KEY.get())) have += s.getCount();
            if (have < KEYS && !caster.getAbilities().instabuild) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.temple_keys", KEYS).withStyle(ChatFormatting.GRAY), true);
                return;
            }
            int left = caster.getAbilities().instabuild ? 0 : KEYS;
            for (ItemStack s : caster.getInventory()) {
                if (left == 0) break;
                if (!s.is(ModItems.BLACK_KEY.get())) continue;
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
            TempleEntity temple = new TempleEntity(ModEntities.TEMPLE.get(), level);
            temple.snapTo(caster.getX(), caster.getY(), caster.getZ(), 0, 0);
            level.addFreshEntity(temple);
            level.playSound(null, caster, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.6f);
        }
    }
}
