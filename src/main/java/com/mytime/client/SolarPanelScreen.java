package com.mytime.client;

import com.mytime.block.SolarPanelBlockEntity;
import com.mytime.menu.SolarPanelMenu;
import com.mytime.util.SideConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SolarPanelScreen extends AbstractContainerScreen<SolarPanelMenu> implements SideConfigPanel.Host {
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 228;

    private static final int SUN_CARD_X = 20;
    private static final int SUN_CARD_Y = 22;
    private static final int SUN_CARD_W = 124;
    private static final int SUN_CARD_H = 62;
    private static final int SUN_CENTER_X = 82;

    private static final int INFO_CARD_X = 184;
    private static final int INFO_CARD_Y = 19;
    private static final int INFO_CARD_W = 108;
    private static final int INFO_CARD_H = 66;
    private static final int INFO_BAR_X = 194;
    private static final int INFO_BAR_Y = 73;
    private static final int INFO_BAR_W = 88;
    private static final int INFO_BAR_H = 6;
    private static final int INFO_CENTER_X = 238;

    private static final int[] TIER_ACCENTS = {
            0xFF9BA9BC,
            0xFF4ADE80,
            0xFF38BDF8,
            0xFFC084FC,
            0xFFFFC857
    };

    private SideConfigPanel sidePanel;

    public SolarPanelScreen(SolarPanelMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        this.sidePanel = new SideConfigPanel(this.leftPos + INFO_CARD_X - 18, this.topPos + INFO_CARD_Y, this);
        this.sidePanel.init(this.leftPos + PANEL_WIDTH - 54, this.topPos + 1, this::addRenderableWidget);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.sidePanel != null) {
            this.sidePanel.tick();
        }
    }

    @Override
    public int getSideMask(int channel) {
        return this.menu.getSideMask(channel);
    }

    @Override
    public int[] getChannels() {
        return new int[] {SideConfig.CHANNEL_ENERGY};
    }

    @Override
    public void sendSideButton(int channel, Direction side) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, SideConfig.buttonId(channel, side));
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        int accent = accentForTier(this.menu.getTier());

        graphics.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2, 0xFF05070B);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xFF18202D);
        graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + PANEL_HEIGHT - 1, 0xFF222C3D);

        graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + 14, 0xFF141B27);
        graphics.fill(x + 1, y + 15, x + PANEL_WIDTH - 1, y + 17, accent);

        graphics.fill(x + 8, y + 88, x + PANEL_WIDTH - 8, y + 90, 0xFF39475F);
        graphics.fill(x + 3, y + 100, x + PANEL_WIDTH - 3, y + 138, 0xFF1A2332);
        graphics.fill(x + 8, y + 140, x + PANEL_WIDTH - 8, y + 142, 0xFF39475F);

        // Upgrade slot frames
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            boolean upgradeSlot = i < SolarPanelBlockEntity.SLOT_COUNT;
            drawSlotFrame(graphics, x + slot.x, y + slot.y, upgradeSlot);
        }

        // Sun condition card (left)
        int wx = x + SUN_CARD_X;
        int wy = y + SUN_CARD_Y;
        graphics.fill(wx, wy, wx + SUN_CARD_W, wy + SUN_CARD_H, 0xFF070A0F);
        graphics.fill(wx + 1, wy + 1, wx + SUN_CARD_W - 1, wy + SUN_CARD_H - 1, 0xFF12222B);
        graphics.fill(wx + 1, wy + 1, wx + SUN_CARD_W - 1, wy + 3, 0xFF67E8F9);

        // Right info card: stored energy
        int cardX = x + INFO_CARD_X;
        int cardY = y + INFO_CARD_Y;
        graphics.fill(cardX, cardY, cardX + INFO_CARD_W, cardY + INFO_CARD_H, 0xFF070A0F);
        graphics.fill(cardX + 1, cardY + 1, cardX + INFO_CARD_W - 1, cardY + INFO_CARD_H - 1, 0xFF121A27);
        graphics.fill(cardX + 1, cardY + 1, cardX + INFO_CARD_W - 1, cardY + 3, accent);

        double energyFraction = this.menu.getCapacity() <= 0 ? 0.0 : (double) this.menu.getEnergy() / this.menu.getCapacity();
        graphics.fill(x + INFO_BAR_X - 1, y + INFO_BAR_Y - 1, x + INFO_BAR_X + INFO_BAR_W + 1, y + INFO_BAR_Y + INFO_BAR_H + 1, 0xFF070A0F);
        graphics.fill(x + INFO_BAR_X, y + INFO_BAR_Y, x + INFO_BAR_X + INFO_BAR_W, y + INFO_BAR_Y + INFO_BAR_H, 0xFF0E1622);
        int fillWidth = (int) Math.round((INFO_BAR_W - 2) * Math.max(0.0, Math.min(1.0, energyFraction)));
        if (fillWidth > 0) {
            graphics.fill(x + INFO_BAR_X + 1, y + INFO_BAR_Y + 1, x + INFO_BAR_X + 1 + fillWidth, y + INFO_BAR_Y + INFO_BAR_H - 1, accent);
        }

        if (this.sidePanel != null) {
            this.sidePanel.renderBackground(graphics);
        }
    }

    private static void drawSlotFrame(GuiGraphics graphics, int sx, int sy, boolean upgradeSlot) {
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF070A0F);
        graphics.fill(sx, sy, sx + 16, sy + 16, upgradeSlot ? 0xFF252F42 : 0xFF303B4E);
        graphics.fill(sx, sy, sx + 16, sy + 1, 0xFF121925);
        graphics.fill(sx, sy, sx + 1, sy + 16, 0xFF121925);
        graphics.fill(sx, sy + 15, sx + 16, sy + 16, 0xFF3D4C66);
        graphics.fill(sx + 15, sy, sx + 16, sy + 16, 0xFF3D4C66);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int centerX = this.imageWidth / 2;
        int accentText = accentTextForTier(this.menu.getTier());

        graphics.drawCenteredString(this.font, this.title, centerX, 3, 0xFFF2F6FC);

        graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.solar_generation"), SUN_CENTER_X, SUN_CARD_Y + 4, 0xFF8FA3BF);
        graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.rate_value", GeneratorScreen.compactNumber(this.menu.getGenerationRate())),
                SUN_CENTER_X, SUN_CARD_Y + 15, accentText);
        String sunLine = Component.translatable("gui.mytime.sun_factor_value",
                GeneratorScreen.trimDecimal(this.menu.getSunPercent() / 100.0D)).getString()
                + " (" + this.menu.getSunPercent() + "%)";
        graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.sun_factor", sunLine),
                SUN_CENTER_X, SUN_CARD_Y + 29, 0xFFFFE08A);
        String statusKey = !this.menu.isDaytime() ? "gui.mytime.sun_night"
                : (this.menu.isSkyOpen() ? "gui.mytime.sky_open" : "gui.mytime.sky_blocked");
        ChatFormatting statusColor = !this.menu.isDaytime() ? ChatFormatting.YELLOW
                : (this.menu.isSkyOpen() ? ChatFormatting.GREEN : ChatFormatting.RED);
        graphics.drawCenteredString(this.font, Component.translatable(statusKey).withStyle(statusColor),
                SUN_CENTER_X, SUN_CARD_Y + 43, 0xFF98A9C2);

        if (this.sidePanel == null || !this.sidePanel.isOpen()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.internal_storage"), INFO_CENTER_X, 22, 0xFF8FA3BF);
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.stored_value", GeneratorScreen.compactNumber(this.menu.getEnergy())),
                    INFO_CENTER_X, 38, 0xFFF2F6FC);
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.capacity_value", GeneratorScreen.compactNumber(this.menu.getCapacity())),
                    INFO_CENTER_X, 52, 0xFF98A9C2);
        } else {
            this.sidePanel.renderLabels(graphics, this.font, this.leftPos, this.topPos);
        }

        graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.upgrades_header", this.menu.getTotalUpgrades()),
                centerX, 91, accentText);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int relativeX = mouseX - this.leftPos;
        int relativeY = mouseY - this.topPos;

        if (this.sidePanel != null && this.sidePanel.contains(mouseX, mouseY)) {
            super.renderTooltip(graphics, mouseX, mouseY);
            return;
        }

        if (relativeX >= SUN_CARD_X && relativeX <= SUN_CARD_X + SUN_CARD_W
                && relativeY >= SUN_CARD_Y && relativeY <= SUN_CARD_Y + SUN_CARD_H) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.mytime.solar_tooltip_title").withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("gui.mytime.solar_tooltip_time").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.solar_tooltip_weather").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.speed_tooltip", this.menu.getTotalUpgrades(),
                            GeneratorScreen.speedMultiplierText(this.menu.getTotalUpgrades()))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.burn_tooltip_eff", this.menu.getEfficiencyUpgrades(),
                            GeneratorScreen.trimDecimal(1.0 + 0.25 * this.menu.getEfficiencyUpgrades()))
                    .withStyle(ChatFormatting.GRAY));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        if (relativeX >= INFO_CARD_X && relativeX <= INFO_CARD_X + INFO_CARD_W
                && relativeY >= INFO_CARD_Y && relativeY <= INFO_CARD_Y + INFO_CARD_H) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.mytime.energy_tooltip",
                    GeneratorScreen.formatFullPublic(this.menu.getEnergy()), GeneratorScreen.formatFullPublic(this.menu.getCapacity()))
                    .withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("gui.mytime.energy_tooltip_rate",
                    GeneratorScreen.formatFullPublic(this.menu.getGenerationRate()), GeneratorScreen.formatFullPublic((long) this.menu.getGenerationRate() * 20L))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.energy_tooltip_ports").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.solar_tooltip_upgrades",
                            this.menu.getCapacityUpgrades(), this.menu.getEfficiencyUpgrades(), this.menu.getSpeedUpgrades())
                    .withStyle(ChatFormatting.DARK_GRAY));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        super.renderTooltip(graphics, mouseX, mouseY);
    }

    private static int accentForTier(int tier) {
        return TIER_ACCENTS[Math.max(1, Math.min(5, tier)) - 1];
    }

    private static int accentTextForTier(int tier) {
        return switch (Math.max(1, Math.min(5, tier))) {
            case 1 -> 0xFFC7D2E2;
            case 2 -> 0xFF86EFAC;
            case 3 -> 0xFF7DD3FC;
            case 4 -> 0xFFD8B4FE;
            default -> 0xFFFFE08A;
        };
    }
}