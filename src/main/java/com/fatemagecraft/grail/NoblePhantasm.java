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
 *   <li><b>Bellerophon: Bridle of Chivalry</b> (Medusa): A+, Anti-Army, range 2~50, up to 300 targets. The
 *       golden bridle on Pegasus, called from her own blood: its limits gone, the beast's charge is "a white
 *       comet" that cuts down all in its path.</li>
 *   <li><b>Breaker Gorgon: Self-Seal, Dark Temple</b> (Medusa): C-, Anti-Unit, the blindfold that seals her
 *       Mystic Eyes. Taken off, Cybele (Mystic Eyes of Petrification, A+) sees: those of Mana C or lower are
 *       petrified unconditionally, those of B by a saving throw, those of A not, but they suffer a rank down
 *       and a "heavy pressure". It sees all in her field of vision.</li>
 *   <li><b>Blood Fort Andromeda: Other-Seal, Blood Temple</b> (Medusa): B, Anti-Army, range 10~40, up to 500
 *       targets. A crimson dome of a bounded field that dissolves those inside without Magic Resistance into
 *       blood and gives their magical energy to her or her Master; magi and Servants resist it a while.</li>
 *   <li><b>Rule Breaker: All Spells Must Be Broken</b> (Medea): C, Anti-Thaumaturgy, range 1, one person. An
 *       iridescent, jagged ritual dagger, no better than a plain one as a weapon, that returns all magecraft it
 *       touches to its state "before [it was] made": enchantments, contracts, and life made and kept by magical
 *       energy. Stabbed into a Servant it severs its contract, and in Caster's hand the Servant and its
 *       Master's Command Spells become hers. Noble Phantasms are beyond it.</li>
 *   <li><b>Hiken: Tsubame Gaeshi</b> (Sasaki Kojirou): Anti-Unit Mystic Sword, ranked "Skill" (Fate/stay
 *       night), range 3, one person. No Noble Phantasm, no magical phenomenon: a swordsman's technique that
 *       treads into the Second Magic, one flash from this world and two "absolutely simultaneous" flashes
 *       beside it (Zelretch's Multi-Dimensional Refraction Phenomenon), three arcs from three directions at
 *       once, "allowing no chance for defense or evasion"; "if one of the slashes is blocked, the other two will
 *       hit". Without level footing only the first two come. It needs no magical energy beyond his own.</li>
 *   <li><b>God Hand: The Twelve Labours</b> (Heracles): B, Anti-Unit (Self). The immortality he won by the
 *       Twelve Labours: his body "turns into a tough suit of armour and nullifies all attacks Ranked B or lower,
 *       regardless of the type or power of the attack", and he resurrects after death eleven times, so he
 *       "cannot perish unless killed 12 times"; "Regardless of how powerful the Noble Phantasm that defeated
 *       Heracles is, it would be completely nullified after he resurrects". Powerful attacks "can take multiple
 *       of his lives with a single strike". Always at work: there is nothing to release (his Nine Lives "cannot
 *       be used in the Berserker class ... due to a lack of motor skills"). Worked in {@link ServantEntity}.</li>
 *   <li><b>Excalibur Morgan</b> (Saber Alter): when Saber was blackened "Excalibur blackened with her"; "the fact
 *       that it is the strongest holy sword does not change". Excalibur's beam, black with a red heart.</li>
 *   <li><b>Verg Avesta: Falsely Transcribed Creation</b> (Angra Mainyu): C-, Anti-Unit. "A primitive curse that
 *       directly returns the wounds one has received to the opponent", which works only if he lives through them.
 *       Always at work on the Servant ({@link ServantEntity}): each wound he survives goes back to who dealt it.
 *       Released, the wounds he bears are returned at once to the foe before him.</li>
 *   <li><b>Avalon: The Everdistant Utopia</b> (Artoria): EX, Barrier, range 0, one person. Excalibur's sheath
 *       scattered into countless pieces round her: "a perfect defence", no physical interference reaches her,
 *       not even the five True Magics ({@link com.fatemagecraft.emiya.Avalon#raise}). She has it only when its
 *       holder gives it back, so here her Master must have it sealed inside them (step 16).</li>
 * </ul>
 * Gap-fills (step 14): Excalibur Morgan's numbers as Excalibur's; Verg Avesta returning every wound he lives
 * through (canon: it "won't be activated unless he ... receive[s] a wound that barely doesn't kill him") as harm
 * past armour, its release (the wounds he bears, {@value #VERG_AVESTA_REACH} blocks, one foe) and its cost.
 * <p>Gap-fills: every number; Excalibur breaking no blocks; a Servant's Unlimited Blade Works loosing its swords
 * without drawing the marble round the field (a magus's own Reality Marble is {@code projection}'s); the
 * thrust's luck (a Servant's Luck rank, anyone else's luck attribute, a tenth each), its spear damage, its
 * wound lasting {@value #GAE_BOLG_CURSE_TICKS} ticks (canon: until Cú Chulainn dies or the spear is gone) and
 * shown as Severed, Protection enchantments still blunting it; the Soaring Spear landing at once, its blast
 * radius and damage, breaking no blocks; Bellerophon as a straight charge of light along its line that carries
 * the user to its end, Pegasus unseen (the steed's model is left for the asset audit), its corridor width and
 * damage; Cybele petrifying all but Servants outright (canon ranks only Servants' Mana), a Mana B Servant's
 * saving throw at even odds, the heavy pressure as Slowness and Weakness, the gaze's reach and cone; Blood
 * Fort raised at once (canon: ten days of blood circles before it can be), its radius, the drain's
 * damage and the share of it that heals the user; Rule Breaker's reach ({@value #RULE_BREAKER_REACH} blocks,
 * canon range 1), its stab's damage, Caster stepping to her foe by spatial transfer when it is out of reach, every
 * status effect but a Noble Phantasm's curse (Gáe Bolg's wound) counting as magecraft to undo, familiars
 * as the life it unmakes, the stolen Command Spells capped at three (the rest go back to the Grail), a magus's
 * borrowed one severing a contract without taking the Servant (Caster's own severs and takes); Tsubame
 * Gaeshi's reach ({@value #TSUBAME_GAESHI_REACH} blocks for the Monohoshi Zao, canon range 3) and each cut's
 * damage, the three landing as one blow past the target's moment of invulnerability (the cuts are
 * simultaneous), a raised shield taking one cut and lowered by it, "level footing" as standing on the ground;
 * God Hand's "Ranked B or lower" as a blow under {@value #GOD_HAND_RANK_A} damage (a plain mob's, a magus's
 * sword, a Servant's ordinary blow: canon ranks attacks, Minecraft only weighs them), what passes it whatever
 * its rank (falling out of the world, a command's kill), "the attack that killed him" as its damage type and
 * who dealt it (a Servant by its kind, a player by the item in hand, anything else by its kind of creature),
 * each further {@code max health} of a killing blow's overflow taking another life, his lives and what he is
 * proof against kept through spirit form (canon: Illya's supply even restores lives over time; left out).
 */
public enum NoblePhantasm {
    EXCALIBUR(ServantKind.ARTORIA, 120f, 0xFFC428),
    INVISIBLE_AIR(ServantKind.ARTORIA, 15f, 0xD8F0FF),
    UNLIMITED_BLADE_WORKS(ServantKind.EMIYA, 100f, 0xFF8A3A),
    CALADBOLG_II(ServantKind.EMIYA, 20f, 0xC8E0FF),
    GAE_BOLG(ServantKind.CU_CHULAINN, 15f, 0xC8102E),
    GAE_BOLG_SOARING(ServantKind.CU_CHULAINN, 150f, 0xE0203A),
    BELLEROPHON(ServantKind.MEDUSA, 160f, 0xF4F8FF),
    BREAKER_GORGON(ServantKind.MEDUSA, 10f, 0xC8B8F0),
    BLOOD_FORT_ANDROMEDA(ServantKind.MEDUSA, 120f, 0xB0102A),
    RULE_BREAKER(ServantKind.MEDEA, 40f, 0xC89CFF),
    TSUBAME_GAESHI(ServantKind.SASAKI_KOJIROU, 0f, 0xA8C8FF),   // pure technique: the Master pays nothing
    GOD_HAND(ServantKind.HERACLES, 0f, 0xD8A84A),   // always at work: nothing to release
    EXCALIBUR_MORGAN(ServantKind.ARTORIA_ALTER, 120f, 0x1A0A10),   // the blackened sword: a black torrent, red at its heart
    VERG_AVESTA(ServantKind.ANGRA_MAINYU, 20f, 0x8A1010),
    AVALON(ServantKind.ARTORIA, 80f, 0xF2D675);   // gap-fill: its cost

    public static final double EXCALIBUR_RANGE = 64;
    public static final float EXCALIBUR_DAMAGE = 60f;
    public static final float STRIKE_AIR_DAMAGE = 10f;
    public static final double UBW_RANGE = 30;
    /** Swords loosed at each foe, and in all. */
    public static final int UBW_PER_FOE = 4, UBW_MAX = 40;
    public static final double GAE_BOLG_RANGE = 4, SOARING_RANGE = 40, SOARING_RADIUS = 6;
    public static final float GAE_BOLG_DAMAGE = 12f, SOARING_DAMAGE = 40f;
    public static final int SOARING_MAX = 50, GAE_BOLG_CURSE_TICKS = 6000;
    public static final double BELLEROPHON_RANGE = 50, BELLEROPHON_WIDTH = 3, GAZE_RANGE = 16, BLOOD_FORT_RADIUS = 20;
    public static final float BELLEROPHON_DAMAGE = 50f, BLOOD_FORT_DAMAGE = 30f, BLOOD_FORT_RESISTED = 4f;
    public static final int BELLEROPHON_MAX = 300, BLOOD_FORT_MAX = 500, HEAVY_PRESSURE_TICKS = 200;
    public static final double RULE_BREAKER_REACH = 3, SPATIAL_TRANSFER = 24;
    public static final float RULE_BREAKER_DAMAGE = 4f;
    public static final double TSUBAME_GAESHI_REACH = 4.5;
    public static final float TSUBAME_GAESHI_CUT = 10f;
    public static final int GOD_HAND_LIVES = 12;
    public static final float GOD_HAND_RANK_A = 24f;
    public static final double VERG_AVESTA_REACH = 8;
    /** Excalibur Morgan's light at the beam's heart. */
    public static final int MORGAN_RED = 0xC81E2E;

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
            case MEDUSA -> BELLEROPHON;
            case MEDEA -> RULE_BREAKER;
            case SASAKI_KOJIROU -> TSUBAME_GAESHI;
            case ARTORIA_ALTER -> EXCALIBUR_MORGAN;
            case ANGRA_MAINYU -> VERG_AVESTA;
            default -> null;
        };
    }

    /**
     * The second Noble Phantasm a Servant releases at its Master's order (the orders screen's second button), or
     * null if it has none here.
     */
    public static NoblePhantasm secondary(ServantKind kind) {
        return kind == ServantKind.ARTORIA ? AVALON : null;
    }

    /** Whether a borrowed one is spent by its release (the great ones are; a sword's own trick is not). */
    public boolean spentOnRelease() { return this != INVISIBLE_AIR && this != TSUBAME_GAESHI && this != GOD_HAND; }

    /** Who drinks what Cybele and Blood Fort take: the user if a magus, else a Servant's Master. */
    private static net.minecraft.server.level.ServerPlayer drinker(LivingEntity user) {
        return user instanceof net.minecraft.server.level.ServerPlayer p ? p : user instanceof ServantEntity s ? s.masterPlayer() : null;
    }

    /** "Heavy pressure": every ability a rank down. */
    private static void heavyPressure(LivingEntity t) {
        t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, HEAVY_PRESSURE_TICKS, 1));
        t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, HEAVY_PRESSURE_TICKS, 0));
    }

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
            case EXCALIBUR, EXCALIBUR_MORGAN -> {   // Morgan: "the fact that it is the strongest holy sword does not change"
                int glow = this == EXCALIBUR ? color : MORGAN_RED;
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
                for (int k = 1; k <= 24; k++) MagicFx.motes(level, eye.add(look.scale(EXCALIBUR_RANGE * k / 24)), 16, 1.6, 0.1, glow);
                if (this == EXCALIBUR_MORGAN) MagicFx.curse(level, user.position().add(0, 1, 0), 30, 0.8, 0.05);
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
            case BELLEROPHON -> {   // the bridled Pegasus charges: a white comet down the line, the rider carried with it
                Vec3 eye = user.getEyePosition();
                var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(BELLEROPHON_RANGE)),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, user));
                double reach = hit.getLocation().distanceTo(eye);
                List<LivingEntity> path = level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, hit.getLocation()).inflate(BELLEROPHON_WIDTH),
                        e -> e != user && e.isAlive() && !spare.test(e));
                int struck = 0;
                for (LivingEntity t : path) {
                    Vec3 c = t.getBoundingBox().getCenter();
                    double along = c.subtract(eye).dot(look);
                    if (along < 0 || along > reach + 1 || eye.add(look.scale(along)).distanceTo(c) > BELLEROPHON_WIDTH) continue;
                    t.hurtServer(level, level.damageSources().indirectMagic(user, user), BELLEROPHON_DAMAGE);
                    com.fatemagecraft.magecraft.craft.SignatureCraft.shove(t, eye, 1.8, 0.7);
                    if (++struck >= BELLEROPHON_MAX) break;
                }
                Vec3 end = eye.add(look.scale(Math.max(0, reach - 1.5)));
                MagicFx.shockwave(level, user.position().add(0, 0.2, 0), 4f, color);
                for (int k = 1; k <= 10; k++) MagicFx.sparks(level, eye.add(look.scale(reach * k / 10)), 12, 0.8, 0.8, 0.8, color);
                user.teleportTo(end.x, end.y - user.getEyeHeight(), end.z);
                user.resetFallDistance();
                MagicFx.holyBeam(user, eye, 30, color, 8f);   // the comet's trail, from where the rider landed back to where she set out
                MagicFx.shockwave(level, user.position().add(0, 0.2, 0), 6f, color);
                level.playSound(null, user, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 2f, 1.2f);
                level.playSound(null, user, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2f, 1.6f);
            }
            case BREAKER_GORGON -> {   // the blindfold off: Cybele sees
                var drinker = drinker(user);
                Vec3 eye = user.getEyePosition();
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(GAZE_RANGE),
                        e -> e != user && e.isAlive() && !spare.test(e))) {
                    Vec3 to = t.getEyePosition().subtract(eye);
                    if (to.length() > GAZE_RANGE || to.normalize().dot(look) < 0.5 || !user.hasLineOfSight(t)) continue;
                    float mana = t instanceof ServantEntity s ? s.kind().mana.value() : 0;
                    boolean stone = mana <= 3 || mana < 5 && t.getRandom().nextBoolean();   // B: the saving throw
                    if (mana >= 4) heavyPressure(t);
                    if (stone && drinker != null) {
                        int stages = mana <= 3 ? com.fatemagecraft.eye.EyeService.PETRIFY_STAGES : 1;   // a Servant of B stiffens by degrees
                        for (int i = 0; i < stages && t.isAlive(); i++) com.fatemagecraft.eye.EyeService.petrify(drinker, level, t);
                    }
                    MagicFx.stream(level, MagicFx.mote(color), eye, t.getEyePosition(), 2);
                }
                MagicFx.sparks(level, eye.add(look.scale(0.4)), 10, 0.15, 0.08, 0.15, color);   // the square pupils' light
                level.playSound(null, user, SoundEvents.BASALT_PLACE, SoundSource.HOSTILE, 1.5f, 0.6f);
            }
            case BLOOD_FORT_ANDROMEDA -> {   // the crimson dome: those inside dissolve, their energy hers
                var drinker = drinker(user);
                Vec3 at = user.position();
                List<LivingEntity> inside = level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(BLOOD_FORT_RADIUS),
                        e -> e != user && e.isAlive() && !spare.test(e) && e.position().distanceTo(at) <= BLOOD_FORT_RADIUS);
                float drunk = 0;
                for (int i = 0; i < Math.min(inside.size(), BLOOD_FORT_MAX); i++) {
                    LivingEntity t = inside.get(i);
                    // a magus or a Servant resists for a while; the rest are drained at once
                    boolean resists = t instanceof net.minecraft.world.entity.player.Player || t instanceof ServantEntity;
                    float before = t.getHealth();
                    t.hurtServer(level, level.damageSources().indirectMagic(user, user), resists ? BLOOD_FORT_RESISTED : BLOOD_FORT_DAMAGE);
                    drunk += Math.max(0, before - t.getHealth());
                    MagicFx.stream(level, MagicFx.mote(color), t.getBoundingBox().getCenter(), user.getEyePosition(), 1.5);
                }
                user.heal(drunk * 0.25f);
                if (drinker != null) {
                    var d = com.fatemagecraft.registry.ModAttachments.get(drinker);
                    d.setOd(Math.min(d.odMax(), d.od() + drunk * 0.25f));
                }
                MagicFx.shockwave(level, at.add(0, 0.2, 0), (float) BLOOD_FORT_RADIUS, color);
                MagicFx.curse(level, at.add(0, 2, 0), 80, BLOOD_FORT_RADIUS / 3, 0.05);
                MagicFx.motes(level, at.add(0, BLOOD_FORT_RADIUS / 2, 0), 120, BLOOD_FORT_RADIUS / 2, 0.02, color);
                level.playSound(null, user, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3f, 0.5f);
                level.playSound(null, user, SoundEvents.HONEY_DRINK.value(), SoundSource.HOSTILE, 1.5f, 0.5f);
            }
            case RULE_BREAKER -> {   // the dagger of betrayal: what magecraft made, unmade
                if (user instanceof ServantEntity s && s.getTarget() != null && s.getTarget().isAlive()
                        && s.distanceTo(s.getTarget()) > RULE_BREAKER_REACH && s.distanceTo(s.getTarget()) <= SPATIAL_TRANSFER) {
                    LivingEntity foe = s.getTarget();   // out of reach: she steps beside it by spatial transfer
                    MagicFx.motes(level, user.position().add(0, 1, 0), 30, 0.4, 0.06, color);
                    Vec3 by = foe.position().add(user.position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(1.2));
                    user.teleportTo(by.x, foe.getY(), by.z);
                    look = foe.getBoundingBox().getCenter().subtract(user.getEyePosition()).normalize();
                }
                Vec3 eye = user.getEyePosition();
                LivingEntity t = null;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(RULE_BREAKER_REACH + 1),
                        e -> e != user && e.isAlive() && !spare.test(e) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() > RULE_BREAKER_REACH + e.getBbWidth() || to.normalize().dot(look) < 0.4) continue;
                    if (t == null || e.distanceToSqr(user) < t.distanceToSqr(user)) t = e;
                }
                level.playSound(null, user, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5f, 0.6f);
                if (t == null) return;
                Vec3 at = t.getBoundingBox().getCenter();
                MagicFx.shards(level, at, 24, 0.3, color);   // the iridescent blade
                MagicFx.glyphs(level, at, 20, 0.6, color);   // the formulae coming apart
                level.playSound(null, t, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5f, 1.4f);
                if (t instanceof com.fatemagecraft.familiar.FamiliarEntity) {   // life made of magical energy ceases
                    MagicFx.motes(level, at, 30, 0.4, 0.05, color);
                    t.discard();
                    return;
                }
                for (var fx : List.copyOf(t.getActiveEffects()))
                    if (!fx.is(com.fatemagecraft.registry.ModEffects.SEVERED)) t.removeEffect(fx.getEffect());
                t.hurtServer(level, user instanceof net.minecraft.world.entity.player.Player p ? level.damageSources().playerAttack(p)
                        : level.damageSources().mobAttack(user), RULE_BREAKER_DAMAGE);
                if (t instanceof ServantEntity servant)
                    Servants.severContract(servant, user instanceof ServantEntity s && s.kind() == ServantKind.MEDEA ? s.masterPlayer() : null);
            }
            case TSUBAME_GAESHI -> {   // one flash from this world, two beside it, all three at once
                Vec3 eye = user.getEyePosition();
                LivingEntity t = null;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(TSUBAME_GAESHI_REACH + 1),
                        e -> e != user && e.isAlive() && !spare.test(e) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() > TSUBAME_GAESHI_REACH + e.getBbWidth() || to.normalize().dot(look) < 0.4) continue;
                    if (t == null || e.distanceToSqr(user) < t.distanceToSqr(user)) t = e;
                }
                Vec3 at = t != null ? t.getBoundingBox().getCenter() : eye.add(look.scale(TSUBAME_GAESHI_REACH * 0.7));
                int cuts = user.onGround() ? 3 : 2;   // without level footing only the first two come
                Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
                Vec3 up = side.cross(look).normalize();
                slash(level, at, side, look, color);                                  // the horizontal circle round the foe
                slash(level, at, up, look, color);                                    // the vertical, closing off above
                if (cuts == 3) slash(level, at, side.add(up).normalize(), look, 0xE8F0FF);   // and the third, closing off the side
                level.playSound(null, user, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5f, 1.6f);
                level.playSound(null, user, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 1f, 2f);
                if (t == null) return;
                if (t.isBlocking()) { cuts--; t.stopUsingItem(); }   // a cut blocked; the others land
                t.damageCooldownTime = 0;
                t.hurtServer(level, user instanceof net.minecraft.world.entity.player.Player p ? level.damageSources().playerAttack(p)
                        : level.damageSources().mobAttack(user), TSUBAME_GAESHI_CUT * cuts);
                MagicFx.sparks(level, at, 16, 0.3, 0.3, 0.3, 0xFFFFFF);
            }
            case AVALON -> com.fatemagecraft.emiya.Avalon.raise(user, com.fatemagecraft.emiya.Avalon.BARRIER_TICKS);
            case VERG_AVESTA -> {   // "a primitive curse that directly returns the wounds one has received to the opponent"
                Vec3 eye = user.getEyePosition();
                LivingEntity t = user instanceof net.minecraft.world.entity.Mob m && m.getTarget() != null && m.getTarget().isAlive()
                        && m.distanceTo(m.getTarget()) <= VERG_AVESTA_REACH ? m.getTarget() : null;
                for (LivingEntity e : t != null ? List.<LivingEntity>of() : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(VERG_AVESTA_REACH),
                        e -> e != user && e.isAlive() && !spare.test(e) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() > VERG_AVESTA_REACH || to.normalize().dot(look) < 0.5) continue;
                    if (t == null || e.distanceToSqr(user) < t.distanceToSqr(user)) t = e;
                }
                MagicFx.glyphs(level, user.getBoundingBox().getCenter(), 30, 0.8, color);   // the false scripture's words over his skin
                level.playSound(null, user, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.5f, 0.6f);
                float wounds = user.getMaxHealth() - user.getHealth();
                if (t == null || wounds <= 0) return;
                returnWounds(level, user, t, wounds);
            }
        }
    }

    /** Verg Avesta: {@code wounds} returned from {@code bearer} to {@code to}, as harm past armour that is the bearer's doing. */
    static void returnWounds(ServerLevel level, LivingEntity bearer, LivingEntity to, float wounds) {
        var src = new net.minecraft.world.damagesource.DamageSource(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getOrThrow(net.minecraft.world.damagesource.DamageTypes.GENERIC), bearer);
        to.damageCooldownTime = 0;
        to.hurtServer(level, src, wounds);
        MagicFx.stream(level, MagicFx.mote(VERG_AVESTA.color), bearer.getBoundingBox().getCenter(), to.getBoundingBox().getCenter(), 2);
        MagicFx.curse(level, to.getBoundingBox().getCenter(), 12, 0.3, 0.03);
    }

    /** One arc of a sword's flash round {@code at}, in the plane of {@code a} and {@code b}. */
    private static void slash(ServerLevel level, Vec3 at, Vec3 a, Vec3 b, int rgb) {
        for (int i = 0; i <= 32; i++) {
            double th = Math.PI * (i / 32.0 - 0.5) * 1.2;
            Vec3 p = at.add(a.scale(1.8 * Math.sin(th))).add(b.scale(-1.8 * Math.cos(th) + 0.6));
            MagicFx.sparks(level, p, 4, 0.03, 0.03, 0.03, rgb);
        }
    }
}
