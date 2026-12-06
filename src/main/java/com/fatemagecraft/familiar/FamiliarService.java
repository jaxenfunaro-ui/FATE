package com.fatemagecraft.familiar;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Familiars' upkeep, orders, sense sharing, and binding living animals. */
public final class FamiliarService {
    private FamiliarService() {}

    /** Od per second a bound animal costs its master. */
    public static final float BOND_UPKEEP = 0.1f;
    public static final int MAX_BOUND_ANIMALS = 3;
    public static final double SENSE_RANGE = 96;

    // ---- upkeep ---------------------------------------------------------------------------

    /** Pays one second of upkeep from the master's Od (then Mana). False if they cannot. */
    public static boolean feed(ServerPlayer owner, FamiliarEntity f) {
        return pay(owner, f.kind().upkeep);
    }

    private static boolean pay(ServerPlayer owner, float cost) {
        if (owner.hasInfiniteMaterials()) return true;
        MagusData d = ModAttachments.get(owner);
        if (!d.isAwakened() || d.od() + d.mana() < cost) return false;
        float fromMana = Math.min(d.mana(), cost);
        d.setMana(d.mana() - fromMana);
        d.setOd(d.od() - (cost - fromMana));
        return true;
    }

    public static void lost(ServerPlayer owner, Entity familiar) {
        owner.sendSystemMessage(Component.translatable("message.fatemagecraft.familiar_lost", familiar.getDisplayName())
                .withStyle(ChatFormatting.GRAY), true);
    }

    /** Matou Absorption: a crest worm's bite feeds its master twice the life it took as Od. */
    public static void absorb(ServerPlayer owner, LivingEntity victim, float taken) {
        MagusData d = ModAttachments.get(owner);
        float gain = taken * 2f;
        if (victim instanceof ServerPlayer vp) {
            MagusData vd = ModAttachments.get(vp);
            float drained = Math.min(vd.od(), 5f);
            vd.setOd(vd.od() - drained);
            gain += drained;
        }
        d.setOd(d.od() + gain);
    }

    /** Trimmau's pattern recognition: monsters near her master are tracked (Glowing). */
    public static void track(ServerLevel level, FamiliarEntity trimmau, Player owner) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(owner.blockPosition()).inflate(24),
                e -> e instanceof Enemy && e.isAlive())) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, true, false));
        }
    }

    /** Trimmau is the Volumen Hydrargyrum; when she falls apart the Mystic Code is left behind. */
    public static void dropVolumen(ServerLevel level, FamiliarEntity trimmau) {
        ItemEntity item = new ItemEntity(level, trimmau.getX(), trimmau.getY() + 0.5, trimmau.getZ(),
                new ItemStack(ModItems.VOLUMEN_HYDRARGYRUM.get()));
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        MagicFx.mercury(level, trimmau.position().add(0, 1, 0), 24, 0.4, 0.1);
    }

    // ---- finding a master's familiars ---------------------------------------------------------

    public static List<FamiliarEntity> familiars(ServerPlayer owner) {
        return owner.level().getEntitiesOfClass(FamiliarEntity.class, new AABB(owner.blockPosition()).inflate(FamiliarEntity.LEASH * 2),
                f -> f.isOwnedBy(owner) && f.isAlive());
    }

    public static List<FamiliarEntity> familiars(ServerPlayer owner, FamiliarKind kind) {
        return familiars(owner).stream().filter(f -> f.kind() == kind).toList();
    }

    public static List<Mob> boundAnimals(ServerPlayer owner) {
        return owner.level().getEntitiesOfClass(Mob.class, new AABB(owner.blockPosition()).inflate(FamiliarEntity.LEASH * 2),
                m -> !(m instanceof FamiliarEntity) && bond(m).bound() && bond(m).owner().equals(owner.getUUID()));
    }

    public static FamiliarBond bond(Entity e) {
        return e.getExistingData(ModAttachments.FAMILIAR_BOND).orElse(FamiliarBond.NONE);
    }

    // ---- orders -------------------------------------------------------------------------------

    /** Cycles every familiar and bound animal to the next order. SCOUT sends them where the master looks. */
    public static FamiliarEntity.Order cycleOrders(ServerPlayer owner) {
        List<FamiliarEntity> fs = familiars(owner);
        List<Mob> animals = boundAnimals(owner);
        if (fs.isEmpty() && animals.isEmpty()) {
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.familiar_none").withStyle(ChatFormatting.GRAY), true);
            return FamiliarEntity.Order.FOLLOW;
        }
        // A worn Trimmau steps off before any order is given.
        boolean tookOff = false;
        for (FamiliarEntity f : fs) if (f.isWorn()) { f.takeOff(); tookOff = true; }
        if (tookOff) {
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.trimmau_off").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return FamiliarEntity.Order.FOLLOW;
        }
        FamiliarEntity.Order current = !fs.isEmpty() ? fs.getFirst().order() : bond(animals.getFirst()).orderEnum();
        FamiliarEntity.Order next = FamiliarEntity.Order.values()[(current.ordinal() + 1) % FamiliarEntity.Order.values().length];
        Vec3 post = next == FamiliarEntity.Order.SCOUT ? lookPoint(owner) : owner.position();
        for (FamiliarEntity f : fs) {
            if (f.isWorn()) continue;
            f.setOrder(next == FamiliarEntity.Order.SCOUT && !f.kind().scouts() ? FamiliarEntity.Order.FOLLOW : next, post);
        }
        for (Mob m : animals) m.setData(ModAttachments.FAMILIAR_BOND, new FamiliarBond(owner.getUUID(), next.ordinal(), post));
        owner.sendSystemMessage(Component.translatable("message.fatemagecraft.familiar_order_" + next.name().toLowerCase())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        if (next == FamiliarEntity.Order.SCOUT) MagicFx.glyphs(owner.level(), post.add(0, 0.5, 0), 6, 0.3, 0xC496F2);
        return next;
    }

    private static Vec3 lookPoint(ServerPlayer owner) {
        Vec3 eye = owner.getEyePosition();
        Vec3 far = eye.add(owner.getViewVector(1f).scale(FamiliarEntity.SCOUT_RANGE));
        HitResult hit = owner.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        return hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
    }

    /** Dismisses every familiar (Trimmau becomes the Volumen again) and releases bound animals. */
    public static void dismissAll(ServerPlayer owner) {
        for (FamiliarEntity f : familiars(owner)) {
            MagicFx.motes(owner.level(), f.position().add(0, f.getBbHeight() * 0.5, 0), 10, 0.3, 0.05, f.kind().color);
            if (f.kind() == FamiliarKind.TRIMMAU) {
                owner.getInventory().placeItemBackInInventory(new ItemStack(ModItems.VOLUMEN_HYDRARGYRUM.get()),
                        net.minecraft.util.Prediction.SERVER_ONLY);
            }
            if (f.kind().puppet()) owner.getInventory().placeItemBackInInventory(com.fatemagecraft.alchemy.Puppetry.asItem(f),
                    net.minecraft.util.Prediction.SERVER_ONLY);
            f.discard();
        }
        for (Mob m : boundAnimals(owner)) m.removeData(ModAttachments.FAMILIAR_BOND);
        owner.sendSystemMessage(Component.translatable("message.fatemagecraft.familiar_dismissed").withStyle(ChatFormatting.GRAY), true);
    }

    // ---- sense sharing ------------------------------------------------------------------------

    /** The next familiar (after {@code currentId}) whose senses the master can share, or null to return to their own eyes. */
    public static @Nullable LivingEntity nextSenses(ServerPlayer owner, int currentId) {
        List<LivingEntity> eyes = new ArrayList<>();
        for (FamiliarEntity f : familiars(owner)) if (f.kind().senses && !f.isWorn()) eyes.add(f);
        eyes.addAll(boundAnimals(owner));
        eyes.removeIf(e -> e.distanceToSqr(owner) > SENSE_RANGE * SENSE_RANGE);
        // shortcut: checked when the view is chosen; a familiar that crosses the walls mid-view keeps it until the next switch
        if (eyes.removeIf(e -> com.fatemagecraft.field.WorkshopService.cutOff(owner.level(), owner.blockPosition(), e.blockPosition(), owner.getUUID())))
            com.fatemagecraft.field.WorkshopService.tellCutOff(owner);
        eyes.sort(Comparator.comparingInt(Entity::getId));
        if (eyes.isEmpty()) return null;
        for (int i = 0; i < eyes.size(); i++) {
            if (eyes.get(i).getId() == currentId) return i + 1 < eyes.size() ? eyes.get(i + 1) : null;
        }
        return eyes.getFirst();
    }

    // ---- binding living animals ----------------------------------------------------------------

    /** Binds an animal: it must be a living, non-hostile creature that nobody has bound yet. */
    public static boolean bind(ServerPlayer owner, LivingEntity target) {
        // Animals only (bats, rats, birds, fish): not villagers, golems or the mod's NPCs, and not a
        // pet that belongs to someone else (FOLLOW would teleport it out of its owner's pen).
        boolean animal = target instanceof net.minecraft.world.entity.animal.Animal
                || target instanceof net.minecraft.world.entity.ambient.AmbientCreature
                || target instanceof net.minecraft.world.entity.animal.fish.WaterAnimal;
        boolean othersPet = target instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerReference() != null
                && !owner.getUUID().equals(pet.getOwnerReference().getUUID());
        if (!(target instanceof Mob m) || !animal || othersPet || target instanceof Enemy || target instanceof FamiliarEntity || bond(m).bound()) {
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.familiar_cannot_bind").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (boundAnimals(owner).size() >= MAX_BOUND_ANIMALS) {
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.familiar_too_many", MAX_BOUND_ANIMALS).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        m.setData(ModAttachments.FAMILIAR_BOND, new FamiliarBond(owner.getUUID(), 0, owner.position()));
        m.setPersistenceRequired();
        owner.sendSystemMessage(Component.translatable("message.fatemagecraft.familiar_bound", m.getDisplayName())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        MagicFx.glyphs(owner.level(), m.position().add(0, m.getBbHeight(), 0), 10, 0.3, 0xC496F2);
        return true;
    }

    /** One second in the life of a bound animal: upkeep, then follow, stay or scout. */
    public static void tickBound(ServerLevel level, Mob m, FamiliarBond bond) {
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(bond.owner());
        if (owner == null || owner.level() != level || !pay(owner, BOND_UPKEEP)) {
            if (owner != null) lost(owner, m);
            m.removeData(ModAttachments.FAMILIAR_BOND);
            return;
        }
        Vec3 goal = switch (bond.orderEnum()) {
            case STAY -> bond.post();
            case SCOUT -> bond.post().add(0, m.isNoGravity() || m instanceof net.minecraft.world.entity.ambient.Bat ? 4 : 0, 0);
            default -> owner.position();
        };
        double d2 = m.position().distanceToSqr(goal);
        if (d2 > FamiliarEntity.LEASH * FamiliarEntity.LEASH && bond.orderEnum() == FamiliarEntity.Order.FOLLOW) {
            m.teleportTo(owner.getX(), owner.getY(), owner.getZ());
        } else if (d2 > 9) {
            if (m instanceof PathfinderMob pm && !(m instanceof net.minecraft.world.entity.ambient.Bat)) {
                pm.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.2);
            } else {
                Vec3 v = goal.subtract(m.position()).normalize().scale(0.5);
                m.setDeltaMovement(v);
            }
        }
    }

    public static void syncLater(ServerPlayer p) {
        MagusSync.sendNow(p);
    }
}
