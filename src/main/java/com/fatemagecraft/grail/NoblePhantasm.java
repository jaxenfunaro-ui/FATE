package com.fatemagecraft.grail;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.fatemagecraft.projection.CaladbolgArrow;
import com.fatemagecraft.projection.LaunchedBlade;
import com.fatemagecraft.projection.ProjectionRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Predicate;

/**
 * Noble Phantasms, each its owner's (TYPE-MOON wiki pages of the same names). A Servant releases them at its
 * Master's order, the Master paying {@link #cost}; a magus can borrow one by Spiritual Evocation
 * ({@link SpiritualEvocation}).
 * <ul>
 *   <li><b>Excalibur, Sword of Promised Victory</b> (Artoria): Anti-Fortress, A++, range 1~99, up to 1000
 *       targets. A beam of light {@value #EXCALIBUR_RANGE} blocks long that strikes all in its path.</li>
 *   <li><b>Invisible Air, Barrier of the Wind King</b> (Artoria): C, Anti-Unit, range 1~2. A sheath of wind
 *       compressed round the blade; released, the wind strikes as a blast (Strike Air).</li>
 *   <li><b>Unlimited Blade Works</b> (EMIYA): E~A++, Anti-Unit, range 30~60, up to 1000 targets. His Reality
 *       Marble, the hill of countless swords; from it the blades he has seen are loosed at every foe in
 *       range ({@value #UBW_RANGE} blocks).</li>
 *   <li><b>Caladbolg II</b> (EMIYA's traced and altered Caladbolg, a Broken Phantasm): loosed from his bow
 *       as an arrow that detonates.</li>
 *   <li><b>Gáe Bolg: Barbed Spear that Pierces with Death</b> (Cú Chulainn): B, Anti-Unit, range 2~4, one
 *       target. It reverses causality: the heart is pierced before the thrust, the blow dealing the foe's
 *       own health limit plus the spear's; no agility dodges it, only great luck, and the wound it leaves
 *       cannot heal. Cheap: "magical energy in the double digits".</li>
 *   <li><b>Gáe Bolg: Soaring Spear that Strikes with Death</b> (Cú Chulainn; Fate/stay night's "Soul-Snatching
 *       Flying Spear"): B+, Anti-Army, range 5~40, up to 50 targets. Hurled with all his magical energy, it
 *       splits into countless spearheads that pour down and detonate; it cannot be dodged or blocked.</li>
 * </ul>
 * Gap-fills: every number; Excalibur breaking no blocks; a Servant's Unlimited Blade Works loosing its swords
 * without drawing the marble round the field (a magus's own Reality Marble is {@code projection}'s); the
 * thrust's luck (a Servant's Luck rank, anyone else's luck attribute, a tenth each), its spear damage, its
 * wound lasting {@value #GAE_BOLG_CURSE_TICKS} ticks (canon: until Cú Chulainn dies or the spear is gone) and
 * shown as Severed, Protection enchantments still blunting it; the Soaring Spear landing at once, its blast
 * radius and damage, breaking no blocks.
 */
public enum NoblePhantasm {
    EXCALIBUR(ServantKind.ARTORIA, 120f, 0xFFC428),
    INVISIBLE_AIR(ServantKind.ARTORIA, 15f, 0xD8F0FF),
    UNLIMITED_BLADE_WORKS(ServantKind.EMIYA, 100f, 0xFF8A3A),
    CALADBOLG_II(ServantKind.EMIYA, 20f, 0xC8E0FF),
    GAE_BOLG(ServantKind.CU_CHULAINN, 15f, 0xC8102E),
    GAE_BOLG_SOARING(ServantKind.CU_CHULAINN, 150f, 0xE0203A);

    public static final double EXCALIBUR_RANGE = 64;
    public static final float EXCALIBUR_DAMAGE = 60f;
    public static final float STRIKE_AIR_DAMAGE = 10f;
    public static final double UBW_RANGE = 30;
    /** Swords loosed at each foe, and in all. */
    public static final int UBW_PER_FOE = 4, UBW_MAX = 40;
    public static final double GAE_BOLG_RANGE = 4, SOARING_RANGE = 40, SOARING_RADIUS = 6;
    public static final float GAE_BOLG_DAMAGE = 12f, SOARING_DAMAGE = 40f;
    public static final int SOARING_MAX = 50, GAE_BOLG_CURSE_TICKS = 6000;

    public final ServantKind owner;
    /** Magical energy the Master pays for the Servant to release it. */
    public final float cost;
    public final int color;

    NoblePhantasm(ServantKind owner, float cost, int color) {
        this.owner = owner;
        this.cost = cost;
        this.color = color;
    }

    public String key() { return "noble_phantasm.fatemagecraft." + name().toLowerCase(java.util.Locale.ROOT); }

    /** The Noble Phantasm a Servant releases at its Master's order, or null if its own is not here yet. */
    public static NoblePhantasm primary(ServantKind kind) {
        return switch (kind) {
            case ARTORIA -> EXCALIBUR;
            case EMIYA -> UNLIMITED_BLADE_WORKS;
            case CU_CHULAINN -> GAE_BOLG_SOARING;
            default -> null;
        };
    }

    /** Whether a borrowed one is spent by its release (the great ones are; a sword's own trick is not). */
    public boolean spentOnRelease() { return this != INVISIBLE_AIR; }

    /** Whether great luck turns the thrust's fate aside from {@code t}'s heart. */
    static boolean luckSaves(LivingEntity t) {
        double luck = t instanceof ServantEntity s ? s.kind().luck.value()
                : t.getAttributes().hasAttribute(net.minecraft.world.entity.ai.attributes.Attributes.LUCK)
                        ? t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.LUCK) : 0;
        return t.getRandom().nextDouble() < 0.1 * luck;
    }

    /** The blades of EMIYA's hill: the twin falchions, the swords he loosed as arrows, and nameless steel. */
    static List<ItemStack> hill() {
        return List.of(new ItemStack(ProjectionRegistry.KANSHOU.get()), new ItemStack(ProjectionRegistry.BAKUYA.get()),
                new ItemStack(ProjectionRegistry.CALADBOLG.get()), new ItemStack(ProjectionRegistry.HRUNTING.get()),
                new ItemStack(Items.IRON_SWORD), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.NETHERITE_SWORD));
    }

    /** Releases it from {@code user} along {@code dir}; {@code spare} are never struck (the user's own side). */
    public void release(LivingEntity user, Vec3 dir, Predicate<Entity> spare) {
        if (!(user.level() instanceof ServerLevel level)) return;
        Vec3 look = dir.normalize();
        switch (this) {
            case EXCALIBUR -> {
                Vec3 eye = user.getEyePosition();
                Vec3 end = eye.add(look.scale(EXCALIBUR_RANGE));
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(2.5),
                        e -> e != user && e.isAlive() && !spare.test(e))) {
                    Vec3 c = t.getBoundingBox().getCenter();
                    double along = c.subtract(eye).dot(look);
                    if (along < 0 || along > EXCALIBUR_RANGE) continue;
                    if (eye.add(look.scale(along)).distanceTo(c) > 2.5) continue;
                    t.hurtServer(level, level.damageSources().indirectMagic(user, user), EXCALIBUR_DAMAGE);
                }
                MagicFx.holyBeam(user, end, 40, color, 12f);   // a torrent of golden light, far broader than the Jeweled Sword's ribbon
                MagicFx.shockwave(level, user.position().add(0, 0.2, 0), 5f, color);
                for (int k = 1; k <= 8; k++) MagicFx.motes(level, eye.add(look.scale(EXCALIBUR_RANGE * k / 8)), 20, 1.2, 0.08, color);
                level.playSound(null, user, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 3f, 0.6f);
                level.playSound(null, user, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2f, 1.4f);
            }
            case INVISIBLE_AIR -> {   // Strike Air: the sheath of wind let loose in a blast
                Vec3 eye = user.getEyePosition();
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(7),
                        e -> e != user && e.isAlive() && !spare.test(e))) {
                    Vec3 to = t.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() > 7 || to.normalize().dot(look) < 0.6) continue;
                    t.hurtServer(level, level.damageSources().indirectMagic(user, user), STRIKE_AIR_DAMAGE);
                    com.fatemagecraft.magecraft.craft.SignatureCraft.shove(t, eye, 2.2, 0.5);
                }
                for (int k = 1; k <= 6; k++) MagicFx.sparks(level, eye.add(look.scale(k)), 14, 0.4 + k * 0.15, 0.3, 0.4 + k * 0.15, color);
                level.playSound(null, user, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 1.5f, 0.8f);
            }
            case UNLIMITED_BLADE_WORKS -> {   // the hill's swords rise behind the user and fall on every foe
                List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(UBW_RANGE),
                        e -> e != user && e.isAlive() && !spare.test(e) && e.distanceTo(user) <= UBW_RANGE
                                && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand));
                List<ItemStack> blades = hill();
                Vec3 back = look.multiply(1, 0, 1).normalize().scale(-1.5);
                Vec3 side = new Vec3(-back.z, 0, back.x).normalize();
                int n = 0;
                for (LivingEntity t : foes) {
                    for (int i = 0; i < UBW_PER_FOE && n < UBW_MAX; i++, n++) {
                        double spread = ((n % 9) - 4) * 1.2;
                        Vec3 at = user.position().add(back).add(side.scale(spread)).add(0, 3 + 0.5 * (n / 9) + 0.3 * Math.abs(spread), 0);
                        ItemStack blade = blades.get(level.getRandom().nextInt(blades.size()));
                        level.addFreshEntity(new LaunchedBlade(level, user, blade, at, t.getBoundingBox().getCenter(), 8 + n));
                        MagicFx.motes(level, at, 6, 0.2, 0.02, color);
                    }
                }
                MagicFx.shockwave(level, user.position().add(0, 0.1, 0), 8f, color);
                MagicFx.motes(level, user.position().add(0, 0.5, 0), 80, 4, 0.04, color);   // the embers of the burning hill
                level.playSound(null, user, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2f, 0.5f);
                level.playSound(null, user, SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 1.5f, 1.2f);
            }
            case CALADBOLG_II -> {   // the drill-sword nocked and loosed; it detonates where it strikes
                CaladbolgArrow arrow = new CaladbolgArrow(level, user, new ItemStack(ProjectionRegistry.CALADBOLG.get()));
                arrow.setPos(user.getEyePosition().add(look.scale(0.8)));
                arrow.shoot(look.x, look.y, look.z, 3.2f, 0.5f);
                level.addFreshEntity(arrow);
                MagicFx.sparks(level, user.getEyePosition().add(look), 16, 0.3, 0.3, 0.3, color);
                level.playSound(null, user, SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 1.5f, 0.6f);
            }
            case GAE_BOLG -> {   // the heart is pierced first; the thrust only follows
                Vec3 eye = user.getEyePosition();
                LivingEntity t = null;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(GAE_BOLG_RANGE + 1),
                        e -> e != user && e.isAlive() && !spare.test(e) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() > GAE_BOLG_RANGE + e.getBbWidth() || to.normalize().dot(look) < 0.5) continue;
                    if (t == null || e.distanceToSqr(user) < t.distanceToSqr(user)) t = e;
                }
                Vec3 end = t != null ? t.getBoundingBox().getCenter() : eye.add(look.scale(GAE_BOLG_RANGE));
                MagicFx.beam(user, end, 8, color, 1.2f);   // the spear turned to a line of red light
                level.playSound(null, user, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 1.5f, 0.6f);
                if (t == null) return;   // it works on the living only, and there must be one in reach
                boolean saved = luckSaves(t);
                // generic harm bypasses armour; the attacker is the user, so the kill is theirs
                net.minecraft.world.damagesource.DamageSource src = new net.minecraft.world.damagesource.DamageSource(
                        level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                                .getOrThrow(net.minecraft.world.damagesource.DamageTypes.GENERIC), user);
                float amount = saved ? GAE_BOLG_DAMAGE : t.getMaxHealth() + t.getAbsorptionAmount() + GAE_BOLG_DAMAGE;
                t.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.fatemagecraft.registry.ModEffects.SEVERED, GAE_BOLG_CURSE_TICKS));
                t.hurtServer(level, src, amount);
                MagicFx.shards(level, end, 30, 0.35, color);   // the thousand iron thorns
                MagicFx.curse(level, end, 20, 0.3, 0.05);
                level.playSound(null, t, SoundEvents.TRIDENT_HIT, SoundSource.HOSTILE, 2f, 0.5f);
            }
            case GAE_BOLG_SOARING -> {   // hurled from the sky; it splits into spearheads and detonates where it lands
                Vec3 eye = user.getEyePosition();
                var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(SOARING_RANGE)),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, user));
                Vec3 land = hit.getLocation();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, land).inflate(1.5),
                        e -> e != user && e.isAlive() && !spare.test(e))) {
                    Vec3 c = e.getBoundingBox().getCenter();
                    double along = c.subtract(eye).dot(look);
                    if (along > 2 && along < land.distanceTo(eye) && eye.add(look.scale(along)).distanceTo(c) < 1.5) {
                        land = eye.add(look.scale(along));   // it lands on the first foe in its path
                        break;
                    }
                }
                Vec3 at = land;
                List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SOARING_RADIUS),
                        e -> e != user && e.isAlive() && !spare.test(e) && e.getBoundingBox().getCenter().distanceTo(at) <= SOARING_RADIUS);
                for (int i = 0; i < Math.min(foes.size(), SOARING_MAX); i++)
                    foes.get(i).hurtServer(level, level.damageSources().indirectMagic(user, user), SOARING_DAMAGE);
                MagicFx.beam(user, at, 14, color, 2.5f);
                for (int k = 0; k < 12; k++) {   // the countless spearheads pouring down
                    double a = k * Math.PI / 6, r = 1 + (k % 3) * 1.6;
                    Vec3 foot = at.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                    MagicFx.sparks(level, foot.add(0, 2, 0), 8, 0.1, 1.5, 0.1, color);
                }
                MagicFx.shockwave(level, at.add(0, 0.2, 0), (float) SOARING_RADIUS + 2, color);
                MagicFx.shards(level, at.add(0, 0.5, 0), 60, 0.6, color);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3f, 0.7f);
                level.playSound(null, user, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2f, 0.8f);
            }
        }
    }
}
