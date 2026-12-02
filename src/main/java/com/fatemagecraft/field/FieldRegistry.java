package com.fatemagecraft.field;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loaded Workshops and Bounded Fields per dimension (server side). Block entities add themselves
 * on load and remove themselves when unloaded or broken, so lookups never touch unloaded chunks.
 */
public final class FieldRegistry {
    private FieldRegistry() {}

    private static final Map<ResourceKey<Level>, Set<WorkshopBlockEntity>> WORKSHOPS = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Set<BoundedFieldBlockEntity>> FIELDS = new ConcurrentHashMap<>();

    static void add(WorkshopBlockEntity be) {
        WORKSHOPS.computeIfAbsent(be.getLevel().dimension(), k -> ConcurrentHashMap.newKeySet()).add(be);
    }

    static void remove(WorkshopBlockEntity be) {
        // Never remove from the immutable Set.of() default: clients never add, and the exception
        // disconnected them whenever a chunk with a core unloaded or a core was broken.
        if (be.getLevel() == null) return;
        Set<WorkshopBlockEntity> s = WORKSHOPS.get(be.getLevel().dimension());
        if (s != null) s.remove(be);
    }

    static void add(BoundedFieldBlockEntity be) {
        FIELDS.computeIfAbsent(be.getLevel().dimension(), k -> ConcurrentHashMap.newKeySet()).add(be);
    }

    static void remove(BoundedFieldBlockEntity be) {
        if (be.getLevel() == null) return;
        Set<BoundedFieldBlockEntity> s = FIELDS.get(be.getLevel().dimension());
        if (s != null) s.remove(be);
    }

    public static Set<BoundedFieldBlockEntity> fields(Level level) {
        return FIELDS.getOrDefault(level.dimension(), Set.of());
    }

    public static Set<WorkshopBlockEntity> workshops(Level level) {
        return WORKSHOPS.getOrDefault(level.dimension(), Set.of());
    }

    /** The active Workshop of {@code owner} that contains {@code pos}, if loaded. */
    public static @Nullable WorkshopBlockEntity workshopOf(Level level, @Nullable UUID owner, BlockPos pos) {
        if (owner == null) return null;
        for (WorkshopBlockEntity w : workshops(level))
            if (!w.isRemoved() && owner.equals(w.owner()) && w.contains(pos)) return w;
        return null;
    }

    public static void clear() {
        WORKSHOPS.clear();
        FIELDS.clear();
    }
}
