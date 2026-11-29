package com.fatemagecraft.client.screen;

import com.fatemagecraft.lineage.LineageService;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.TableActionPayload;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The Magecraft Table's lineage screen: the family crest (lineage, tier, refinement, engraved
 * formulae) and every craft the magus can cast, with the table's actions as buttons. All state is
 * read from the synced {@link MagusData}; the screen rebuilds itself whenever a sync changes it.
 */
public class MagecraftTableScreen extends Screen {
    private static final int W = 300, H = 230;
    private static final int GOLD = 0xFFE7C15C, INK = 0xFFE9E2D0, DIM = 0xFF9A927E, JADE = 0xFF3BE8A0;
    private static final int MAX_ROWS = 7;

    private int left, top;
    private int lastHash;

    public MagecraftTableScreen() {
        super(Component.translatable("screen.fatemagecraft.table"));
    }

    private MagusData data() {
        return ModAttachments.get(Objects.requireNonNull(minecraft.player));
    }

    private int stateHash() {
        MagusData d = data();
        return Objects.hash(d.crest().orElse(null), d.castableCrafts(), d.bloodline(), d.origin(), minecraft.player.experienceLevel);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        lastHash = stateHash();
        MagusData d = data();
        MagicCrest crest = d.crest().orElse(null);
        int lv = minecraft.player.experienceLevel;
        boolean creative = minecraft.player.hasInfiniteMaterials();

        int by = top + 66;
        Button found = add(Component.translatable("screen.fatemagecraft.table.found"), left + 8, by, 56,
                () -> send(LineageService.Action.FOUND, null),
                Component.translatable("screen.fatemagecraft.table.found.tip", LineageService.FOUND_LEVELS));
        found.active = crest == null && (creative || lv >= LineageService.FOUND_LEVELS);
        Button refine = add(Component.translatable("screen.fatemagecraft.table.refine"), left + 66, by, 56,
                () -> send(LineageService.Action.REFINE, null),
                Component.translatable("screen.fatemagecraft.table.refine.tip", LineageService.REFINE_LEVELS_PER_CLICK,
                        LineageService.REFINE_PER_LEVEL));
        refine.active = crest != null && !crest.isMaxTier() && (creative || lv > 0);
        Button split = add(Component.translatable("screen.fatemagecraft.table.split"), left + 124, by, 56,
                () -> send(LineageService.Action.SPLIT, null),
                Component.translatable("screen.fatemagecraft.table.split.tip", LineageService.SPLIT_MIN_TIER));
        split.active = crest != null && crest.tier() >= LineageService.SPLIT_MIN_TIER;
        Button awaken = add(Component.translatable("screen.fatemagecraft.table.awaken"), left + 182, by, 56,
                () -> send(LineageService.Action.AWAKEN_ORIGIN, null),
                Component.translatable("screen.fatemagecraft.table.awaken.tip", LineageService.AWAKEN_LEVELS));
        awaken.active = !d.origin().isAwakened() && (creative || lv >= LineageService.AWAKEN_LEVELS);
        Button cut = add(Component.translatable("screen.fatemagecraft.table.cut_eye"), left + 240, by, 56,
                () -> send(LineageService.Action.CUT_EYE, null),
                Component.translatable("screen.fatemagecraft.table.cut_eye.tip", LineageService.CUT_EYE_LEVELS));
        cut.active = LineageService.lehrmanCut(minecraft.player.getMainHandItem()) != null && (creative || lv >= LineageService.CUT_EYE_LEVELS);

        List<Identifier> crafts = d.castableCrafts();
        for (int i = 0; i < Math.min(MAX_ROWS, crafts.size()); i++) {
            Identifier id = crafts.get(i);
            Magecraft m = ModMagecraft.get(id);
            if (m == null) continue;
            int y = top + 104 + i * 16;
            Button engrave = add(Component.translatable("screen.fatemagecraft.table.engrave"), left + 176, y, 56,
                    () -> send(LineageService.Action.ENGRAVE, id),
                    crest == null ? Component.translatable("screen.fatemagecraft.table.engrave.no_crest")
                            : Component.translatable("screen.fatemagecraft.table.engrave.tip", LineageService.engraveLevels(crest),
                            Math.round(m.inscriptionCost() * 3)));
            engrave.active = crest != null && d.knows(id) && !crest.stores(id) && crest.storedCrafts().size() < crest.capacity()
                    && (creative || lv >= LineageService.engraveLevels(crest));
            Button write = add(Component.translatable("screen.fatemagecraft.table.write"), left + 236, y, 56,
                    () -> send(LineageService.Action.WRITE, id),
                    Component.translatable("screen.fatemagecraft.table.write.tip", Math.round(m.inscriptionCost() * 2)));
            write.active = creative || lv >= 1;
        }
    }

    private Button add(Component label, int x, int y, int w, Runnable onPress, Component tip) {
        return addRenderableWidget(Button.builder(label, b -> onPress.run()).bounds(x, y, w, 14).tooltip(Tooltip.create(tip)).build());
    }

    private static void send(LineageService.Action action, @Nullable Identifier craft) {
        ClientPacketDistributor.sendToServer(new TableActionPayload(action, Optional.ofNullable(craft)));
    }

    @Override
    public void tick() {
        if (minecraft.player == null) return;
        if (stateHash() != lastHash) rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        MagusData d = data();
        MagicCrest crest = d.crest().orElse(null);
        // walnut frame, dark vellum panel, brass rule
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF2A1A10);
        g.fill(left, top, left + W, top + H, 0xF01C1410);
        g.outline(left + 3, top + 3, W - 6, H - 6, 0xFF6B4E2A);
        g.centeredText(font, title, left + W / 2, top + 8, GOLD);

        if (crest == null) {
            g.text(font, Component.translatable("screen.fatemagecraft.table.no_crest"), left + 10, top + 24, INK);
            g.text(font, Component.translatable("screen.fatemagecraft.table.no_crest.hint"), left + 10, top + 36, DIM);
        } else {
            g.text(font, Component.translatable("screen.fatemagecraft.table.lineage", crest.lineage()), left + 10, top + 22, INK);
            Component tier = Component.translatable("screen.fatemagecraft.table.tier", crest.tier(), MagicCrest.MAX_TIER);
            g.text(font, tier, left + W - 10 - font.width(tier), top + 22, GOLD);
            int bx = left + 10, bw = W - 20, barY = top + 34;
            g.fill(bx, barY, bx + bw, barY + 5, 0xFF0E0A08);
            float f = crest.isMaxTier() ? 1f : crest.refinement() / (float) crest.refinementNeeded();
            g.fill(bx, barY, bx + Math.round(bw * f), barY + 5, JADE);
            Component slots = Component.translatable("screen.fatemagecraft.table.slots", crest.storedCrafts().size(), crest.capacity());
            g.text(font, slots, left + 10, top + 44, DIM);
            StringBuilder sb = new StringBuilder();
            for (Identifier id : crest.storedCrafts()) {
                Magecraft m = ModMagecraft.get(id);
                if (m == null) continue;
                if (!sb.isEmpty()) sb.append(", ");
                sb.append(m.displayName().getString());
            }
            int sx = left + 14 + font.width(slots);
            g.text(font, font.plainSubstrByWidth(sb.toString(), left + W - 10 - sx), sx, top + 44, INK);
        }
        if (!d.bloodline().isEmpty())
            g.text(font, Component.translatable("screen.fatemagecraft.table.bloodline", d.bloodline()), left + 10, top + 54, DIM);
        Component origin = Component.translatable("screen.fatemagecraft.table.origin", Component.translatable(d.origin().translationKey()));
        g.text(font, origin, left + W - 10 - font.width(origin), top + 54, d.origin().isAwakened() ? 0xFFF4F4FF : DIM);

        g.text(font, Component.translatable("screen.fatemagecraft.table.crafts"), left + 10, top + 90, GOLD);
        List<Identifier> crafts = d.castableCrafts();
        for (int i = 0; i < Math.min(MAX_ROWS, crafts.size()); i++) {
            Magecraft m = ModMagecraft.get(crafts.get(i));
            if (m == null) continue;
            int y = top + 107 + i * 16;
            int color = m.element() != null ? 0xFF000000 | m.element().color() : INK;
            g.text(font, m.displayName(), left + 12, y, color);
            if (crest != null && crest.stores(m.id())) g.text(font, "✦", left + 162, y, JADE);
            else if (!d.knows(m.id())) g.text(font, "?", left + 162, y, DIM);
        }
        if (crafts.size() > MAX_ROWS)
            g.text(font, Component.translatable("screen.fatemagecraft.table.more", crafts.size() - MAX_ROWS),
                    left + 12, top + 107 + MAX_ROWS * 16, DIM);
        g.text(font, Component.translatable("screen.fatemagecraft.table.levels", minecraft.player.experienceLevel),
                left + 10, top + H - 12, DIM);
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
