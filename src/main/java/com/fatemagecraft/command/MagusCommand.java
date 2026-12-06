package com.fatemagecraft.command;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.magus.MagusAwakening;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.magus.energy.ManaDensity;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.magus.energy.OdVessel;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.resources.Identifier;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * {@code /magus} — inspection and debugging for Phase 1.
 * <pre>
 * /magus info [player]
 * /magus goblin &lt;player&gt; &lt;message&gt;   (Goblin Nest: a message and your coordinates)
 * /magus reroll &lt;player&gt;
 * /magus circuits &lt;player&gt; &lt;1-100&gt;
 * /magus quality &lt;player&gt; &lt;0.5-3.0&gt;
 * /magus origin &lt;player&gt; &lt;origin&gt;
 * /magus element &lt;player&gt; add|remove &lt;element&gt;
 * /magus crest &lt;player&gt; grant &lt;tier&gt; &lt;lineage&gt; | remove
 * /magus od &lt;player&gt; fill
 * /magus craft &lt;player&gt; learn|forget &lt;craft&gt;
 * /magus vessel &lt;player&gt; fill        (fills the held gem / Mystic Code)
 * /magus eyes &lt;player&gt; give &lt;eye&gt; | clear   (an attuned Mystic Eye in the eye slot)
 * </pre>
 */
public final class MagusCommand {
    private MagusCommand() {}

    private static final DynamicCommandExceptionType UNKNOWN =
            new DynamicCommandExceptionType(v -> Component.translatable("command.fatemagecraft.unknown_value", v));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("magus")
                .then(Commands.literal("info")
                        .executes(ctx -> info(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> info(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("enroll").then(Commands.argument("department", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                Arrays.stream(com.fatemagecraft.association.Department.values()).map(com.fatemagecraft.association.Department::id), builder))
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "department");
                            var dept = Arrays.stream(com.fatemagecraft.association.Department.values()).filter(d -> d.id().equals(raw)).findFirst()
                                    .orElseThrow(() -> UNKNOWN.create(raw));
                            return com.fatemagecraft.association.Enrollment.enroll(ctx.getSource().getPlayerOrException(), dept) ? 1 : 0;
                        })))
                .then(Commands.literal("patent").then(craftArg().executes(ctx -> com.fatemagecraft.association.Patents.file(
                        ctx.getSource().getPlayerOrException(), craft(ctx)) ? 1 : 0)))
                .then(Commands.literal("futhark").executes(ctx -> com.fatemagecraft.magecraft.craft.Runes.buyRights(
                        ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("deathground").executes(ctx -> {
                    var p = ctx.getSource().getPlayerOrException();
                    var level = p.level();
                    float d = com.fatemagecraft.necromancy.DeathGround.drench(level, p.blockPosition());
                    p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.fatemagecraft.death_ground",
                            String.format("%.1f", d), String.format("%.2f", com.fatemagecraft.necromancy.DeathGround.mysteryFactor(level, p.blockPosition()))));
                    return 1;
                }))
                .then(Commands.literal("revoke").executes(ctx -> com.fatemagecraft.association.SealingDesignation.revoke(
                        ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("goblin").then(player().then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> com.fatemagecraft.witchcraft.GoblinNest.send(ctx.getSource().getPlayerOrException(),
                                EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "message")) ? 1 : 0))))
                .then(Commands.literal("workshop")
                        .then(Commands.literal("invite").then(player().executes(ctx -> com.fatemagecraft.field.WorkshopService.invite(
                                ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player"), true) ? 1 : 0)))
                        .then(Commands.literal("uninvite").then(player().executes(ctx -> com.fatemagecraft.field.WorkshopService.invite(
                                ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player"), false) ? 1 : 0))))
                .then(Commands.literal("albion")
                        .then(Commands.literal("descend").executes(ctx -> com.fatemagecraft.association.AlbionTomb.descend(ctx.getSource().getPlayerOrException()) ? 1 : 0))
                        .then(Commands.literal("ascend").executes(ctx -> com.fatemagecraft.association.AlbionTomb.ascend(ctx.getSource().getPlayerOrException()) ? 1 : 0)))
                .then(Commands.literal("reroll").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player().executes(ctx -> edit(ctx, (p, d) -> MagusAwakening.awaken(d, p.getRandom())))))
                .then(Commands.literal("circuits").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player().then(Commands.argument("count", IntegerArgumentType.integer(MagusBalance.MIN_CIRCUITS, MagusBalance.MAX_CIRCUITS))
                                .executes(ctx -> edit(ctx, (p, d) -> d.setCircuitQuantity(IntegerArgumentType.getInteger(ctx, "count")))))))
                .then(Commands.literal("quality").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player().then(Commands.argument("quality", FloatArgumentType.floatArg(MagusBalance.MIN_QUALITY, MagusBalance.MAX_QUALITY))
                                .executes(ctx -> edit(ctx, (p, d) -> d.setCircuitQuality(FloatArgumentType.getFloat(ctx, "quality")))))))
                .then(Commands.literal("origin").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player().then(enumArg("origin", Origin.values()).executes(ctx -> {
                            Origin o = parse(ctx, "origin", Origin.values());
                            return edit(ctx, (p, d) -> { d.setOrigin(o); com.fatemagecraft.magus.MagusAwakening.grantStarterCrafts(d); });
                        }))))
                .then(Commands.literal("element").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player()
                                .then(Commands.literal("add").then(enumArg("element", Element.values()).executes(ctx -> {
                                    Element e = parse(ctx, "element", Element.values());
                                    return edit(ctx, (p, d) -> { d.addElement(e); com.fatemagecraft.magus.MagusAwakening.grantStarterCrafts(d); });
                                })))
                                .then(Commands.literal("remove").then(enumArg("element", Element.values()).executes(ctx -> {
                                    Element e = parse(ctx, "element", Element.values());
                                    return edit(ctx, (p, d) -> d.removeElement(e));
                                })))))
                .then(Commands.literal("crest").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player()
                                .then(Commands.literal("grant")
                                        .then(Commands.argument("tier", IntegerArgumentType.integer(1, MagicCrest.MAX_TIER))
                                                .then(Commands.argument("lineage", StringArgumentType.greedyString())
                                                        .executes(ctx -> edit(ctx, (p, d) -> d.setCrest(new MagicCrest(
                                                                IntegerArgumentType.getInteger(ctx, "tier"),
                                                                StringArgumentType.getString(ctx, "lineage"),
                                                                List.of())))))))
                                .then(Commands.literal("remove").executes(ctx -> edit(ctx, (p, d) -> d.setCrest(null))))))
                .then(Commands.literal("eyes").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player()
                                .then(Commands.literal("give").then(enumArg("eye", com.fatemagecraft.eye.MysticEyeType.values()).executes(ctx -> {
                                    var type = parse(ctx, "eye", com.fatemagecraft.eye.MysticEyeType.values());
                                    return edit(ctx, (p, d) -> com.fatemagecraft.eye.EyeService.setEye(p,
                                            com.fatemagecraft.eye.EyeService.eyeItem(type, com.fatemagecraft.eye.EyeBond.NONE.attunedTo(p.getUUID()))));
                                })))
                                .then(Commands.literal("clear").executes(ctx -> edit(ctx, (p, d) -> {
                                    com.fatemagecraft.eye.EyeService.close(p, null);
                                    com.fatemagecraft.eye.EyeService.setEye(p, net.minecraft.world.item.ItemStack.EMPTY);
                                })))))
                .then(Commands.literal("craft").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player()
                                .then(Commands.literal("learn").then(craftArg().executes(ctx -> {
                                    Identifier id = craft(ctx);
                                    return edit(ctx, (p, d) -> d.learn(id));
                                })))
                                .then(Commands.literal("forget").then(craftArg().executes(ctx -> {
                                    Identifier id = craft(ctx);
                                    return edit(ctx, (p, d) -> d.forget(id));
                                })))))
                .then(Commands.literal("vessel").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player().then(Commands.literal("fill").executes(ctx -> edit(ctx, (p, d) -> {
                            var stack = p.getMainHandItem();
                            if (stack.getItem() instanceof OdVessel v) v.setStoredOd(stack, v.capacity(stack));
                        })))))
                .then(Commands.literal("od").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(player().then(Commands.literal("fill").executes(ctx -> edit(ctx, (p, d) -> d.setOd(d.odMax())))))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> craftArg() {
        return Commands.argument("craft", IdentifierArgument.id()).suggests((ctx, builder) ->
                SharedSuggestionProvider.suggestResource(ModMagecraft.REGISTRY.keySet(), builder));
    }

    private static Identifier craft(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Identifier id = IdentifierArgument.getId(ctx, "craft");
        if (ModMagecraft.get(id) == null) throw UNKNOWN.create(id.toString());
        return id;
    }

    private static ArgumentBuilder<CommandSourceStack, ?> player() {
        return Commands.argument("player", EntityArgument.player());
    }

    private static <E extends Enum<E> & StringRepresentable> ArgumentBuilder<CommandSourceStack, ?> enumArg(String name, E[] values) {
        return Commands.argument(name, StringArgumentType.word()).suggests((ctx, builder) ->
                SharedSuggestionProvider.suggest(Arrays.stream(values).map(StringRepresentable::getSerializedName), builder));
    }

    private static <E extends Enum<E> & StringRepresentable> E parse(CommandContext<CommandSourceStack> ctx, String name, E[] values)
            throws CommandSyntaxException {
        String raw = StringArgumentType.getString(ctx, name);
        for (E e : values) if (e.getSerializedName().equals(raw)) return e;
        throw UNKNOWN.create(raw);
    }

    private static int edit(CommandContext<CommandSourceStack> ctx, BiConsumer<ServerPlayer, MagusData> action) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        MagusData data = ModAttachments.get(target);
        action.accept(target, data);
        MagusSync.sendNow(target);
        return info(ctx.getSource(), target);
    }

    private static int info(CommandSourceStack source, ServerPlayer target) {
        MagusData d = ModAttachments.get(target);
        float leyline = ManaDensity.leyline(target.level().getSeed(), target.getBlockX(), target.getBlockZ());
        List<String> lines = new ArrayList<>();
        lines.add("§6== %s ==".formatted(target.getName().getString()));
        lines.add("§7Circuits: §f%d §7quality §f%.2f §7(output cap %.0f)".formatted(d.circuitQuantity(), d.circuitQuality(), d.outputCap()));
        lines.add("§7Od: §f%.0f/%.0f  §7Mana held: §f%.0f/%.0f".formatted(d.od(), d.odMax(), d.mana(), d.manaCapacity()));
        lines.add("§7Circuits %s§7, heat §f%.1f".formatted(d.circuitsActive() ? "§aopen" : "§8closed", d.circuitHeat()));
        lines.add("§7Elements: §f%s%s".formatted(d.elements().isEmpty() ? "none"
                : String.join(", ", d.elements().stream().map(Element::getSerializedName).toList()),
                d.isAverageOne() ? " §e(Average One)" : ""));
        lines.add("§7Origin: §f%s%s".formatted(d.origin().getSerializedName(), d.canTrace() ? " §b(can Trace)" : ""));
        var eyes = com.fatemagecraft.eye.EyeService.state(target);
        var eyeType = com.fatemagecraft.eye.EyeService.attuned(target);
        lines.add("§7Mystic Eyes: §f%s".formatted(eyes.eye().isEmpty() ? "none"
                : eyes.eye().getHoverName().getString() + (eyeType == null ? " §8(not attuned)" : eyes.active() ? " §a(open)" : " §8(closed)")));
        lines.add("§7Crest: §f%s".formatted(d.crest().map(c -> "%s, tier %d, %d stored".formatted(c.lineage(), c.tier(), c.storedCrafts().size())).orElse("none")));
        lines.add("§7Known crafts: §f%s".formatted(d.knownCrafts().isEmpty() ? "none"
                : String.join(", ", d.knownCrafts().stream().map(Identifier::getPath).toList())));
        var assoc = com.fatemagecraft.association.Admission.state(target);
        lines.add("§7Association: §f%s".formatted(!assoc.member() ? "outsider" : "%s%s, %s%s".formatted(
                assoc.magusRank().name().toLowerCase(java.util.Locale.ROOT), assoc.fes() ? " + fes" : "",
                com.fatemagecraft.association.Department.of(assoc.department()).id(), assoc.color().isEmpty() ? "" : ", color " + assoc.color())) + (assoc.designated() ? " §4(Sealing Designation)" : ""));
        lines.add("§7Ambient Mana: §f%.0f%% §7(leyline %+.0f%%)".formatted(d.ambientMana() * 100, leyline * 100));
        for (String line : lines) source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
