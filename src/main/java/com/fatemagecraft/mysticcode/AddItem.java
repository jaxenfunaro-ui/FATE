package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Add, Gray's Mystic Code (TYPE-MOON wiki, "Add"): a cube in a bird cage with a rude, honest
 * pseudo-personality, made by Morgan to seal Rhongomyniad; only the holder of the Blackmore Magic
 * Crest can use it. With its restraint released it takes weapon forms: the scythe (best at absorbing
 * magical energy), the great shield (absorbs magical energy and lets it out as a burst of flame), the
 * hammer (strongest, jet-driven by flame), the halberd (fastest and sharpest), the bow (arrows of
 * magical energy), the boomerang (thrown, then back) and the grappling hook. It consumes spiritual
 * bodies and magical energy to strengthen Gray.
 *
 * <ul>
 *   <li>Sneak-use cycles the cage and the forms. Use: the bow fires an arrow of prana, the boomerang
 *       cuts through everything on a line and returns, the hook pulls you to where it bites, the shield
 *       lets out its flame, the hammer smashes the ground round you.</li>
 *   <li>A spiritual body slain by the scythe is consumed: Strength and Speed for 30 s and 20 Od.</li>
 *   <li>Add bonds with the first magus to wield it and refuses anyone else (standing in for the
 *       Blackmore crest) [gap-fill]. It is found, very rarely, in Albion's bubbles [gap-fill].</li>
 * </ul>
 * Left out: the Rhongomyniad stages and the Round Table's restraints (a Noble Phantasm), the
 * imitation Excalibur, the spirit of Kay. [gap-fill: every number]
 */
public class AddItem extends Item {
    public enum Form { CAGE, SCYTHE, SHIELD, HAMMER, HALBERD, BOW, BOOMERANG, HOOK }

    public static final TagKey<EntityType<?>> SPIRITUAL = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("fatemagecraft", "spiritual_bodies"));
    public static final float ARROW = 7f, BOOMERANG = 7f, FLAME = 6f, SMASH = 8f;

    public AddItem(Properties p) {
        super(p.component(ModDataComponents.MYSTIC_CODE.get(), MysticCodeState.EMPTY));
    }

    public static Form form(ItemStack s) { return Form.values()[Math.floorMod(MysticCodeItem.state(s).mode(), Form.values().length)]; }

    /** Changes form, with that form's blade weight. Public for tests. */
    public static void setForm(ItemStack s, Form f) {
        MysticCodeItem.setState(s, MysticCodeItem.state(s).withMode(f.ordinal()));
        float[] dmgSpeed = switch (f) {
            case CAGE -> new float[]{0, -2.4f};
            case SCYTHE -> new float[]{7, -2.8f};
            case SHIELD -> new float[]{3, -3f};
            case HAMMER -> new float[]{11, -3.4f};
            case HALBERD -> new float[]{8, -2.2f};
            default -> new float[]{2, -2.4f};
        };
        var b = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, dmgSpeed[0], AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, dmgSpeed[1], AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        if (f == Form.HALBERD) b.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(
                Identifier.fromNamespaceAndPath("fatemagecraft", "add_halberd_reach"), 1.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        s.set(DataComponents.ATTRIBUTE_MODIFIERS, b.build());
    }

    /** Bonds Add to its first wielder; false for anyone else. Public for tests. */
    public static boolean accepts(ServerPlayer p, ItemStack s) {
        String bond = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("bond", "");
        if (bond.isEmpty()) {
            CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString("bond", p.getUUID().toString()));
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.add_bonds").withStyle(ChatFormatting.AQUA), true);
            return true;
        }
        if (bond.equals(p.getUUID().toString())) return true;
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.add_refuses").withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack s = player.getItemInHand(hand);
        if (!accepts(sp, s)) return InteractionResult.FAIL;
        if (sp.isShiftKeyDown()) {
            Form next = Form.values()[(form(s).ordinal() + 1) % Form.values().length];
            setForm(s, next);
            sp.level().playSound(null, sp, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1f, 1.3f);
            sp.sendOverlayMessage(Component.translatable("form.fatemagecraft.add." + next.name().toLowerCase()).withStyle(ChatFormatting.AQUA));
            return InteractionResult.SUCCESS_SERVER;
        }
        boolean done = act(sp, s);
        if (done) player.getCooldowns().addCooldown(s, 20);
        return done ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** The form's use. Public for tests. */
    public static boolean act(ServerPlayer p, ItemStack s) {
        ServerLevel level = p.level();
        MagusData d = ModAttachments.get(p);
        switch (form(s)) {
            case BOW -> {
                if (!PranaService.channel(p, d, 8f, null).success()) return false;
                LivingEntity t = SignatureCraft.aimed(p, 32);
                MagicFx.beam(p, t != null ? t.getBoundingBox().getCenter() : SignatureCraft.aimEnd(p, 32), 4, 0x9CE8FF, 0.1f);
                if (t != null) hit(p, t, ARROW);
            }
            case BOOMERANG -> {
                Vec3 from = p.getEyePosition(), end = SignatureCraft.aimEnd(p, 16);
                MagicFx.stream(level, MagicFx.mote(0xC8D0E0), from, end, 3);
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), e -> e != p))
                    if (t.getBoundingBox().inflate(0.8).clip(from, end).isPresent()) hit(p, t, BOOMERANG);
            }
            case HOOK -> {
                Vec3 end = SignatureCraft.aimEnd(p, 24);
                if (end.distanceTo(p.getEyePosition()) > 23.5) return false;   // it bit nothing
                Vec3 pull = end.subtract(p.position()).normalize().scale(1.6);
                p.setDeltaMovement(pull.x, Math.max(0.5, pull.y), pull.z);
                p.needsSync = true;
                p.syncVelocity = true;
                p.fallDistance = 0;
                MagicFx.stream(level, MagicFx.mote(0xC8D0E0), p.getEyePosition(), end, 2);
            }
            case SHIELD -> {
                if (!PranaService.channel(p, d, 15f, null).success()) return false;
                Vec3 look = p.getLookAngle();
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(5), e -> e != p)) {
                    Vec3 to = t.position().subtract(p.position()).normalize();
                    if (to.dot(look) > 0.5) { hit(p, t, FLAME); t.igniteForSeconds(4); }
                }
                MagicFx.puff(level, com.fatemagecraft.registry.ModParticles.FLAME_WISP.get(), p.getEyePosition().add(look.scale(2)), 24, 0.8, 0.05);
            }
            case HAMMER -> {
                if (!PranaService.channel(p, d, 10f, null).success()) return false;
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3), e -> e != p)) {
                    hit(p, t, SMASH);
                    Vec3 push = t.position().subtract(p.position()).normalize().scale(1.2);
                    t.push(push.x, 0.4, push.z);
                }
                MagicFx.shockwave(level, p.position(), 3f, 0xFF9A3A);
            }
            default -> { return false; }
        }
        level.playSound(null, p, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1f, 1.1f);
        MagusSync.sendNow(p);
        return true;
    }

    private static void hit(ServerPlayer p, LivingEntity t, float dmg) {
        t.damageCooldownTime = 0;
        t.hurtServer(p.level(), p.level().damageSources().playerAttack(p), dmg);
    }

    /** The scythe consumes a spiritual body it slays. */
    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof ServerPlayer p && form(stack) == Form.SCYTHE && !target.isAlive() && target.is(SPIRITUAL)) consume(p, target);
    }

    /** Public for tests. */
    public static void consume(ServerPlayer p, LivingEntity spirit) {
        p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 0));
        p.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 0));
        MagusData d = ModAttachments.get(p);
        d.setOd(d.od() + 20f);
        MagusSync.sendNow(p);
        MagicFx.stream(p.level(), MagicFx.mote(0xF0F4FF), spirit.getBoundingBox().getCenter(), p.getBoundingBox().getCenter(), 4);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.mode", Component.translatable("form.fatemagecraft.add." + form(stack).name().toLowerCase()))
                .withStyle(ChatFormatting.GRAY));
    }
}
