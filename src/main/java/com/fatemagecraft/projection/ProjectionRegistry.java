package com.fatemagecraft.projection;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Phase 9's registrations (Projection and Unlimited Blade Works), kept apart from the shared registries. */
public final class ProjectionRegistry {
    private ProjectionRegistry() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, FateMagecraft.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, FateMagecraft.MOD_ID);

    /** The inner armory: saved, kept through death, synced to its owner for the selection display. */
    public static final Supplier<AttachmentType<Armory>> ARMORY = ATTACHMENTS.register("armory",
            () -> AttachmentType.builder(() -> Armory.EMPTY)
                    .serialize(Armory.MAP_CODEC)
                    .copyOnDeath()
                    .sync(Armory.STREAM_CODEC)
                    .build());

    /** A traced blade thrown as a Broken Phantasm: it detonates where it strikes. */
    public static final DeferredHolder<EntityType<?>, EntityType<PhantasmEntity>> PHANTASM = ENTITIES.register("broken_phantasm",
            id -> EntityType.Builder.<PhantasmEntity>of(PhantasmEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(2)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** A blade planted in the ground (the hill of swords). */
    public static final DeferredHolder<EntityType<?>, EntityType<EmbeddedBlade>> EMBEDDED_BLADE = ENTITIES.register("embedded_blade",
            id -> EntityType.Builder.<EmbeddedBlade>of(EmbeddedBlade::new, MobCategory.MISC)
                    .sized(0.4f, 1.1f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static Armory armory(Player p) {
        return p.getData(ARMORY);
    }

    public static void setArmory(Player p, Armory a) {
        p.setData(ARMORY, a);
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        ENTITIES.register(modBus);
    }
}
