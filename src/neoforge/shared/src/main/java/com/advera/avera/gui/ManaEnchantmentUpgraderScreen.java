package com.advera.avera.gui;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine.UpgradeQuote;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.network.AveraMachineActionPayload;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraClientPlatform;
import com.advera.avera.platform.AveraPlatform;
import com.advera.avera.platform.AveraScreenBase;
import com.advera.avera.platform.EnchantmentEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Interactive 176x192 scrollable screen for {@code avera:mana_enchantment_upgrader}. */
public final class ManaEnchantmentUpgraderScreen
        extends AveraScreenBase<ManaEnchantmentUpgraderMenu> {

    private static final String TEX = "textures/gui/mana_enchantment_upgrader.png";
    private static final int LIST_X = 68;
    private static final int LIST_Y = 20;
    private static final int LIST_W = 88;
    private static final int ROW_H = 15;
    private static final int VISIBLE_ROWS = 4;

    private int scrollOffset;
    private String selectedEnchantId = "";

    public ManaEnchantmentUpgraderScreen(
            ManaEnchantmentUpgraderMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 192);
    }

    private List<EnchantmentEntry> currentEntries() {
        var level = Minecraft.getInstance().level;
        return AveraPlatform.listItemEnchantments(level, menu.targetStack());
    }

    private UpgradeQuote selectedQuote(List<EnchantmentEntry> entries) {
        if (selectedEnchantId == null || selectedEnchantId.isEmpty()) {
            return null;
        }
        for (EnchantmentEntry e : entries) {
            if (e.id().equals(selectedEnchantId)) {
                return ManaEnchantmentUpgraderBlockEntity.quoteEntry(e);
            }
        }
        return null;
    }

    private boolean canAfford(UpgradeQuote quote) {
        return quote != null
                && quote.allowed()
                && menu.unstableMb() >= quote.unstableManaMb()
                && menu.catalystCount(quote.catalystTag()) >= quote.lapisDust()
                && menu.storedEu() >= quote.energyPerTick();
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 192);

        AveraGuiHelper.drawVerticalBar(
                canvas, TEX, menu.storedEu(), menu.euCapacity(), 10, 22, 8, 50, 178, 16);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.UNSTABLE_MANA_ID,
                menu.unstableMb(),
                AveraConstants.UPGRADER_TANK_CAPACITY,
                24,
                22,
                14,
                50,
                190,
                16);

        // Progress bar [68, 86, 40, 12]
        AveraGuiHelper.drawHorizontalBar(
                canvas, TEX, menu.progressTicks(), menu.totalTicks(), 68, 86, 40, 12, 178, 0);

        // Scroll buttons [158, 20, 12, 14] and [158, 66, 12, 14]
        canvas.blit(TEX, 158, 20, 178, 158, 12, 14);
        canvas.blit(TEX, 158, 66, 192, 158, 12, 14);

        List<EnchantmentEntry> entries = currentEntries();
        int maxScroll = Math.max(0, entries.size() - VISIBLE_ROWS);
        if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        }

        if (entries.isEmpty()) {
            selectedEnchantId = "";
            canvas.drawCenteredText(
                    Component.translatable("gui.avera.upgrader.no_enchants"),
                    LIST_X + LIST_W / 2,
                    LIST_Y + 25,
                    0xFF778494);
        } else {
            for (int row = 0; row < VISIBLE_ROWS; row++) {
                int idx = scrollOffset + row;
                if (idx >= entries.size()) {
                    break;
                }
                EnchantmentEntry entry = entries.get(idx);
                UpgradeQuote quote = ManaEnchantmentUpgraderBlockEntity.quoteEntry(entry);
                int rowY = LIST_Y + row * ROW_H;
                boolean selected = entry.id().equals(selectedEnchantId);
                if (!quote.allowed()) {
                    canvas.blit(TEX, LIST_X, rowY, 178, 87, 76, ROW_H);
                } else if (selected) {
                    canvas.blit(TEX, LIST_X, rowY, 178, 70, 76, ROW_H);
                }
                String label =
                        entry.displayName().getString()
                                + " "
                                + entry.level()
                                + (quote.allowed() ? "→" + quote.targetLevel() : "");
                if (canvas.textWidth(label) > LIST_W - 6) {
                    while (label.length() > 3 && canvas.textWidth(label + "…") > LIST_W - 6) {
                        label = label.substring(0, label.length() - 1);
                    }
                    label = label + "…";
                }
                int color = !quote.allowed() ? 0xFF888894 : (selected ? 0xFFFFFFFF : 0xFFE2EBF4);
                canvas.drawText(label, LIST_X + 3, rowY + 4, color, false);
            }
        }

        // Confirm button [112, 84, 58, 16]
        UpgradeQuote selQuote = selectedQuote(entries);
        int confirmV;
        if (menu.isRunning()) {
            confirmV = 122;
        } else if (canAfford(selQuote)) {
            confirmV = 104;
        } else {
            confirmV = 140;
        }
        canvas.blit(TEX, 112, 84, 178, confirmV, 58, 16);
        canvas.drawCenteredText(
                Component.translatable("gui.avera.upgrader.confirm"), 141, 88, 0xFFFFFFFF);
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected boolean handleMouseClick(int relX, int relY, int button) {
        if (button != 0) {
            return false;
        }
        List<EnchantmentEntry> entries = currentEntries();
        int maxScroll = Math.max(0, entries.size() - VISIBLE_ROWS);

        if (AveraGuiHelper.hitBox(relX, relY, 158, 20, 12, 14)) {
            scrollOffset = Math.max(0, scrollOffset - 1);
            return true;
        }
        if (AveraGuiHelper.hitBox(relX, relY, 158, 66, 12, 14)) {
            scrollOffset = Math.min(maxScroll, scrollOffset + 1);
            return true;
        }
        if (AveraGuiHelper.hitBox(relX, relY, LIST_X, LIST_Y, LIST_W, VISIBLE_ROWS * ROW_H)) {
            int row = (relY - LIST_Y) / ROW_H;
            int idx = scrollOffset + row;
            if (idx >= 0 && idx < entries.size()) {
                EnchantmentEntry entry = entries.get(idx);
                selectedEnchantId = entry.id();
                AveraClientPlatform.sendToServer(
                        new AveraMachineActionPayload(
                                menu.machinePos(),
                                AveraMachineActionPayload.ACTION_UPGRADER_SELECT,
                                0,
                                selectedEnchantId));
                return true;
            }
        }
        if (AveraGuiHelper.hitBox(relX, relY, 112, 84, 58, 16)) {
            UpgradeQuote q = selectedQuote(entries);
            if (q != null && q.allowed()) {
                AveraClientPlatform.sendToServer(
                        new AveraMachineActionPayload(
                                menu.machinePos(),
                                AveraMachineActionPayload.ACTION_UPGRADER_START,
                                0,
                                selectedEnchantId));
            }
            return true;
        }
        return false;
    }

    @Override
    protected boolean handleMouseScroll(int relX, int relY, double scrollY) {
        List<EnchantmentEntry> entries = currentEntries();
        int maxScroll = Math.max(0, entries.size() - VISIBLE_ROWS);
        if (maxScroll > 0 && scrollY != 0.0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (scrollY > 0 ? 1 : -1)));
            return true;
        }
        return false;
    }

    @Override
    protected void drawTooltips(
            AveraCanvas canvas, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 8, 20, 12, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.energyTooltip(menu.storedEu(), menu.euCapacity()),
                    screenX,
                    screenY);
            return;
        }
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 22, 20, 18, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.UNSTABLE_MANA_ID,
                            menu.unstableMb(),
                            AveraConstants.UPGRADER_TANK_CAPACITY),
                    screenX,
                    screenY);
            return;
        }

        List<EnchantmentEntry> entries = currentEntries();
        if (AveraGuiHelper.hitBox(
                relMouseX, relMouseY, LIST_X, LIST_Y, LIST_W, VISIBLE_ROWS * ROW_H)) {
            int row = (relMouseY - LIST_Y) / ROW_H;
            int idx = scrollOffset + row;
            if (idx >= 0 && idx < entries.size()) {
                EnchantmentEntry entry = entries.get(idx);
                UpgradeQuote quote = ManaEnchantmentUpgraderBlockEntity.quoteEntry(entry);
                List<Component> lines = new ArrayList<>();
                lines.add(
                        entry.displayName()
                                .copy()
                                .append(" " + entry.level())
                                .withStyle(ChatFormatting.AQUA));
                if (quote.allowed()) {
                    lines.add(
                            Component.translatable(
                                            "gui.avera.upgrader.cost",
                                            AveraGuiHelper.formatInt(quote.unstableManaMb()),
                                            quote.lapisDust(),
                                            AveraGuiHelper.formatInt(quote.totalEu()))
                                    .withStyle(ChatFormatting.GRAY));
                } else {
                    lines.add(denyComponent(quote.denyReason()).withStyle(ChatFormatting.RED));
                }
                canvas.renderTooltip(lines, screenX, screenY);
                return;
            }
        }

        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 112, 84, 58, 16)) {
            UpgradeQuote q = selectedQuote(entries);
            if (q != null) {
                if (!q.allowed()) {
                    canvas.renderTooltip(
                            List.of(denyComponent(q.denyReason()).withStyle(ChatFormatting.RED)),
                            screenX,
                            screenY);
                } else if (!canAfford(q)) {
                    canvas.renderTooltip(
                            List.of(
                                    Component.translatable("gui.avera.upgrader.deny.insufficient")
                                            .withStyle(ChatFormatting.RED),
                                    Component.translatable(
                                            "gui.avera.upgrader.cost",
                                            AveraGuiHelper.formatInt(q.unstableManaMb()),
                                            q.lapisDust(),
                                            AveraGuiHelper.formatInt(q.totalEu()))),
                            screenX,
                            screenY);
                } else {
                    canvas.renderTooltip(
                            List.of(
                                    Component.translatable(
                                            "gui.avera.upgrader.cost",
                                            AveraGuiHelper.formatInt(q.unstableManaMb()),
                                            q.lapisDust(),
                                            AveraGuiHelper.formatInt(q.totalEu()))),
                            screenX,
                            screenY);
                }
            }
        }
    }

    private static net.minecraft.network.chat.MutableComponent denyComponent(String reason) {
        if (EnchantmentUpgraderEngine.DENY_FORBIDDEN.equals(reason)) {
            return Component.translatable("gui.avera.upgrader.deny.forbidden");
        }
        if (EnchantmentUpgraderEngine.DENY_SINGLE_LEVEL.equals(reason)) {
            return Component.translatable("gui.avera.upgrader.deny.single_level");
        }
        return Component.translatable("gui.avera.upgrader.deny.cap_reached");
    }
}
