package com.advera.avera.client;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine.UpgradeQuote;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderMenu;
import com.advera.avera.network.AveraNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Interactive scrollable-list GUI screen for {@code avera:mana_enchantment_upgrader} (176x192) on
 * Forge 1.20.1, matching {@code gui_coordinates.json}.
 */
public final class ManaEnchantmentUpgraderScreen
        extends AveraMachineScreen<ManaEnchantmentUpgraderMenu> {

    private static final int LIST_X = 68;
    private static final int LIST_Y = 20;
    private static final int LIST_W = 88;
    private static final int ROW_H = 15;
    private static final int VISIBLE_ROWS = 4;

    private static final int SCROLL_UP_X = 158;
    private static final int SCROLL_UP_Y = 20;
    private static final int SCROLL_DOWN_X = 158;
    private static final int SCROLL_DOWN_Y = 66;
    private static final int SCROLL_W = 12;
    private static final int SCROLL_H = 14;

    private static final int CONFIRM_X = 112;
    private static final int CONFIRM_Y = 84;
    private static final int CONFIRM_W = 58;
    private static final int CONFIRM_H = 16;

    private int scrollOffset = 0;
    private String localSelectedId = "";

    public ManaEnchantmentUpgraderScreen(
            ManaEnchantmentUpgraderMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH, 176, 192);
        this.inventoryLabelY = 99;
    }

    private List<UpgradeQuote> currentQuotes() {
        ItemStack target = menu.getSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET).getItem();
        return ManaEnchantmentUpgraderBlockEntity.buildQuotesForStack(target);
    }

    private String effectiveSelectedId(List<UpgradeQuote> quotes) {
        if (quotes.isEmpty()) {
            localSelectedId = "";
            return "";
        }
        String beSelected = menu.blockEntity().selectedEnchantId();
        if (localSelectedId.isEmpty() && beSelected != null && !beSelected.isEmpty()) {
            localSelectedId = beSelected;
        }
        for (UpgradeQuote q : quotes) {
            if (q.enchantId().equals(localSelectedId)) {
                return localSelectedId;
            }
        }
        localSelectedId = quotes.get(0).enchantId();
        return localSelectedId;
    }

    private UpgradeQuote findSelectedQuote(List<UpgradeQuote> quotes, String selectedId) {
        for (UpgradeQuote q : quotes) {
            if (q.enchantId().equals(selectedId)) {
                return q;
            }
        }
        return null;
    }

    @Override
    protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
        drawBasePanel(gg);
        drawVerticalBar(gg, 10, 22, 8, 50, 178, 16, menu.storedEu(), menu.maxEu());
        drawFluidTank(
                gg,
                24,
                22,
                14,
                50,
                190,
                16,
                AveraConstants.UNSTABLE_MANA_PROPS,
                menu.unstableMb(),
                AveraConstants.UPGRADER_TANK_CAPACITY);
        drawHorizontalBar(gg, 68, 86, 40, 12, 178, 0, menu.progress(), menu.maxProgress());

        List<UpgradeQuote> quotes = currentQuotes();
        int maxScroll = Math.max(0, quotes.size() - VISIBLE_ROWS);
        if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        }
        String selectedId = effectiveSelectedId(quotes);
        UpgradeQuote selected = findSelectedQuote(quotes, selectedId);

        gg.blit(texture, leftPos + SCROLL_UP_X, topPos + SCROLL_UP_Y, 178, 158, SCROLL_W, SCROLL_H);
        gg.blit(
                texture,
                leftPos + SCROLL_DOWN_X,
                topPos + SCROLL_DOWN_Y,
                192,
                158,
                SCROLL_W,
                SCROLL_H);

        boolean canStart = selected != null && selected.allowed();
        int confirmV = menu.isArmed() ? 122 : (canStart ? 104 : 140);
        gg.blit(
                texture,
                leftPos + CONFIRM_X,
                topPos + CONFIRM_Y,
                178,
                confirmV,
                CONFIRM_W,
                CONFIRM_H);

        Component confirmText = Component.translatable("gui.avera.upgrader.confirm");
        int ctw = font.width(confirmText);
        gg.drawString(
                font,
                confirmText,
                leftPos + CONFIRM_X + (CONFIRM_W - ctw) / 2,
                topPos + CONFIRM_Y + 4,
                canStart ? 0xFFFFFF : 0x888888,
                false);

        if (quotes.isEmpty()) {
            gg.drawString(
                    font,
                    Component.translatable("gui.avera.upgrader.no_enchants"),
                    leftPos + LIST_X + 2,
                    topPos + LIST_Y + 24,
                    0x9090A0,
                    false);
            return;
        }

        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scrollOffset + row;
            if (idx >= quotes.size()) {
                break;
            }
            UpgradeQuote q = quotes.get(idx);
            int rx = leftPos + LIST_X;
            int ry = topPos + LIST_Y + row * ROW_H;
            boolean isSelected = q.enchantId().equals(selectedId);
            if (!q.allowed()) {
                gg.blit(texture, rx, ry, 178, 87, 76, ROW_H);
            } else if (isSelected) {
                gg.blit(texture, rx, ry, 178, 70, 76, ROW_H);
            }
            String label = shortEnchantLabel(q);
            int color = !q.allowed() ? 0x888888 : (isSelected ? 0xFFFFFF : 0xD8E8FF);
            gg.drawString(
                    font, font.plainSubstrByWidth(label, LIST_W - 6), rx + 3, ry + 4, color, false);
        }
    }

    private String shortEnchantLabel(UpgradeQuote q) {
        Enchantment ench = AveraBridgePlatform.findEnchantment(q.enchantId());
        String name =
                ench != null
                        ? Component.translatable(ench.getDescriptionId()).getString()
                        : q.enchantId();
        if (q.allowed()) {
            return name + " " + q.currentLevel() + "->" + q.targetLevel();
        }
        return name + " " + q.currentLevel();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int mx = (int) mouseX;
            int my = (int) mouseY;
            List<UpgradeQuote> quotes = currentQuotes();
            int maxScroll = Math.max(0, quotes.size() - VISIBLE_ROWS);

            if (isHoveringBox(SCROLL_UP_X, SCROLL_UP_Y, SCROLL_W, SCROLL_H, mx, my)) {
                scrollOffset = Math.max(0, scrollOffset - 1);
                return true;
            }
            if (isHoveringBox(SCROLL_DOWN_X, SCROLL_DOWN_Y, SCROLL_W, SCROLL_H, mx, my)) {
                scrollOffset = Math.min(maxScroll, scrollOffset + 1);
                return true;
            }
            for (int row = 0; row < VISIBLE_ROWS; row++) {
                int idx = scrollOffset + row;
                if (idx >= quotes.size()) {
                    break;
                }
                if (isHoveringBox(LIST_X, LIST_Y + row * ROW_H, LIST_W, ROW_H, mx, my)) {
                    localSelectedId = quotes.get(idx).enchantId();
                    AveraNetwork.sendToServer(
                            new AveraNetwork.UpgraderActionPacket(
                                    menu.blockEntity().getBlockPos(),
                                    AveraNetwork.UpgraderActionPacket.ACTION_SELECT,
                                    localSelectedId));
                    return true;
                }
            }
            if (isHoveringBox(CONFIRM_X, CONFIRM_Y, CONFIRM_W, CONFIRM_H, mx, my)) {
                String sel = effectiveSelectedId(quotes);
                UpgradeQuote q = findSelectedQuote(quotes, sel);
                if (q != null && q.allowed()) {
                    AveraNetwork.sendToServer(
                            new AveraNetwork.UpgraderActionPacket(
                                    menu.blockEntity().getBlockPos(),
                                    AveraNetwork.UpgraderActionPacket.ACTION_START,
                                    sel));
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        List<UpgradeQuote> quotes = currentQuotes();
        int maxScroll = Math.max(0, quotes.size() - VISIBLE_ROWS);
        if (maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (delta > 0 ? 1 : -1)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
        renderEnergyTooltip(gg, mouseX, mouseY, 8, 20, 12, 54, menu.storedEu(), menu.maxEu());
        renderTankTooltip(
                gg,
                mouseX,
                mouseY,
                22,
                20,
                18,
                54,
                AveraConstants.UNSTABLE_MANA_PROPS,
                menu.unstableMb(),
                AveraConstants.UPGRADER_TANK_CAPACITY);

        List<UpgradeQuote> quotes = currentQuotes();
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scrollOffset + row;
            if (idx >= quotes.size()) {
                break;
            }
            if (isHoveringBox(LIST_X, LIST_Y + row * ROW_H, LIST_W, ROW_H, mouseX, mouseY)) {
                UpgradeQuote q = quotes.get(idx);
                List<Component> lines = new ArrayList<>();
                lines.add(Component.literal(shortEnchantLabel(q)).withStyle(ChatFormatting.AQUA));
                if (q.allowed()) {
                    lines.add(
                            Component.translatable(
                                            "gui.avera.upgrader.cost",
                                            q.unstableManaMb(),
                                            q.lapisDust(),
                                            q.totalEu())
                                    .withStyle(ChatFormatting.GRAY));
                } else {
                    String denyKey =
                            switch (q.denyReason()) {
                                case EnchantmentUpgraderEngine.DENY_FORBIDDEN ->
                                        "gui.avera.upgrader.deny.forbidden";
                                case EnchantmentUpgraderEngine.DENY_SINGLE_LEVEL ->
                                        "gui.avera.upgrader.deny.single_level";
                                case EnchantmentUpgraderEngine.DENY_AT_CAP ->
                                        "gui.avera.upgrader.deny.cap_reached";
                                default -> "gui.avera.upgrader.deny.insufficient";
                            };
                    lines.add(Component.translatable(denyKey).withStyle(ChatFormatting.RED));
                }
                gg.renderComponentTooltip(font, lines, mouseX, mouseY);
                break;
            }
        }
    }
}
