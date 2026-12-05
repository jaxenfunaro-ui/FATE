package com.fatemagecraft.association;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Choosing a faculty at a clerk's desk. Canon: magi start at General Fundamentals "and then move on
 * to other Faculties"; gap-fill: the move is open from {@link #MIN_RANK} and made in person at a
 * branch chapter (within {@link #CLERK_RANGE} blocks of a clerk).
 */
public final class Enrollment {
    private Enrollment() {}

    public static final MagusRank MIN_RANK = MagusRank.COUNT;
    public static final double CLERK_RANGE = 6;

    public static boolean nearClerk(ServerPlayer p) {
        return !p.level().getEntitiesOfClass(AssociationClerk.class, p.getBoundingBox().inflate(CLERK_RANGE)).isEmpty();
    }

    /** The prospectus: every faculty with its Lord and Faction, each a link that enrolls. */
    public static void prospectus(ServerPlayer p) {
        Department current = Department.of(p);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.prospectus",
                Component.translatable(current.translationKey())).withStyle(ChatFormatting.GOLD));
        for (Department d : Department.values()) {
            Component hover = Component.translatable("department.fatemagecraft." + d.id() + ".perk");
            p.sendSystemMessage(Component.literal(d == current ? " ● " : " ○ ")
                    .append(Component.translatable(d.translationKey()).withStyle(s -> s
                            .withColor(d == current ? ChatFormatting.AQUA : ChatFormatting.WHITE)
                            .withClickEvent(new ClickEvent.RunCommand("/magus enroll " + d.id()))
                            .withHoverEvent(new HoverEvent.ShowText(hover))))
                    .append(Component.translatable("message.fatemagecraft.department_line", d.alias(), d.lord(),
                            Component.translatable(d.faction().translationKey())).withStyle(ChatFormatting.GRAY)));
        }
        // Touko's Futhark: "the rights ... were sold throughout the Clock Tower" (Runes)
        if (!com.fatemagecraft.magecraft.craft.Runes.hasRights(p))
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.futhark_offer", com.fatemagecraft.magecraft.craft.Runes.RIGHTS_PRICE)
                    .withStyle(s -> s.withColor(ChatFormatting.GOLD).withClickEvent(new ClickEvent.RunCommand("/magus futhark"))));
    }

    public static boolean enroll(ServerPlayer p, Department d) {
        AssociationState s = Admission.state(p);
        String fail = !s.member() ? "message.fatemagecraft.enroll_not_member"
                : s.magusRank().ordinal() < MIN_RANK.ordinal() ? "message.fatemagecraft.enroll_too_junior"
                : !nearClerk(p) ? "message.fatemagecraft.enroll_no_clerk"
                : Department.of(p) == d ? "message.fatemagecraft.enroll_already" : null;
        if (fail != null) {
            p.sendSystemMessage(Component.translatable(fail, Component.translatable(MIN_RANK.translationKey()),
                    Component.translatable(d.translationKey())).withStyle(ChatFormatting.RED));
            return false;
        }
        p.setData(com.fatemagecraft.registry.ModAttachments.ASSOCIATION, s.withDepartment(d));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.9f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.enrolled", Component.translatable(d.translationKey()), d.lord(),
                Component.translatable(d.faction().translationKey())).withStyle(ChatFormatting.GOLD));
        return true;
    }
}
