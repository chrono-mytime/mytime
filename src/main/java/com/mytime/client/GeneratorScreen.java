package com.mytime.client;

import com.mytime.Config;
import com.mytime.block.GeneratorBlockEntity;
import com.mytime.menu.GeneratorMenu;
import com.mytime.util.SideConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GeneratorScreen extends AbstractContainerScreen<GeneratorMenu> implements SideConfigPanel.Host {
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 228;

    private static final int TANK_X = 32;
    private static final int TANK_Y = 29;
    private static final int TANK_W = 16;
    private static final int TANK_H = 32;

    private static final int BURN_BAR_X = 66;
    private static final int BURN_BAR_Y = 50;
    private static final int BURN_BAR_W = 70;
    private static final int BURN_BAR_H = 7;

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

    private Button autoIoButton;
    private SideConfigPanel sidePanel;

    public GeneratorScreen(GeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        this.autoIoButton = Button.builder(Component.empty(), button -> {
                    if (this.minecraft != null && this.minecraft.gameMode != null) {
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
                    }
                })
                .bounds(this.leftPos + 46, this.topPos + 64, 90, 16)
                .tooltip(Tooltip.create(Component.translatable("gui.mytime.auto_io.tooltip")))
                .build();
        this.addRenderableWidget(this.autoIoButton);

        this.sidePanel = new SideConfigPanel(this.leftPos + INFO_CARD_X - 18, this.topPos + INFO_CARD_Y, this);
        this.sidePanel.init(this.leftPos + PANEL_WIDTH - 54, this.topPos + 1, this::addRenderableWidget);
        this.updateAutoIoButton();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateAutoIoButton();
        if (this.sidePanel != null) {
            this.sidePanel.tick();
        }
    }

    private void updateAutoIoButton() {
        if (this.autoIoButton != null) {
            boolean enabled = this.menu.isAutoIO();
            this.autoIoButton.setMessage(Component.translatable(enabled ? "gui.mytime.auto_io.on" : "gui.mytime.auto_io.off")
                    .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
    }

    // ---------------------------------------------------------------------
    // SideConfigPanel.Host
    // ---------------------------------------------------------------------

    @Override
    public int getSideMask(int channel) {
        return this.menu.getSideMask(channel);
    }

    @Override
    public int[] getChannels() {
        return new int[] {SideConfig.CHANNEL_ENERGY, SideConfig.CHANNEL_ITEM, SideConfig.CHANNEL_FLUID};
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

        // Outer frame and panel body
        graphics.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2, 0xFF05070B);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xFF18202D);
        graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + PANEL_HEIGHT - 1, 0xFF222C3D);

        // Header strip and tier accent line
        graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + 14, 0xFF141B27);
        graphics.fill(x + 1, y + 15, x + PANEL_WIDTH - 1, y + 17, accent);

        // Dividers and upgrade grid backing (drawn before slot frames so the 32 upgrade slots stay visible)
        graphics.fill(x + 8, y + 88, x + PANEL_WIDTH - 8, y + 90, 0xFF39475F);
        graphics.fill(x + 3, y + 100, x + PANEL_WIDTH - 3, y + 138, 0xFF1A2332);
        graphics.fill(x + 8, y + 140, x + PANEL_WIDTH - 8, y + 142, 0xFF39475F);

        // Slot frames
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            boolean upgradeSlot = i >= GeneratorBlockEntity.UPGRADE_START && i < GeneratorBlockEntity.SLOT_COUNT;
            drawSlotFrame(graphics, x + slot.x, y + slot.y, upgradeSlot);
        }

        // Liquid fuel tank
        double fluidFraction = this.menu.getFluidCapacity() <= 0 ? 0.0 : (double) this.menu.getFluidAmount() / this.menu.getFluidCapacity();
        drawTank(graphics, x + TANK_X, y + TANK_Y, TANK_W, TANK_H, fluidFraction, this.menu.getFluidColor());

        // Burn progress bar under the fuel slots
        double burnFraction = this.menu.getBurnTicksTotal() <= 0 ? 0.0 : (double) this.menu.getBurnTicksRemaining() / this.menu.getBurnTicksTotal();
        drawHorizontalBar(graphics, x + BURN_BAR_X, y + BURN_BAR_Y, BURN_BAR_W, BURN_BAR_H, burnFraction, 0xFFFFB454, 0xFFC9651D, 10);

        // Right info card: current generation and stored energy
        int cardX = x + INFO_CARD_X;
        int cardY = y + INFO_CARD_Y;
        graphics.fill(cardX, cardY, cardX + INFO_CARD_W, cardY + INFO_CARD_H, 0xFF070A0F);
        graphics.fill(cardX + 1, cardY + 1, cardX + INFO_CARD_W - 1, cardY + INFO_CARD_H - 1, 0xFF121A27);
        graphics.fill(cardX + 1, cardY + 1, cardX + INFO_CARD_W - 1, cardY + 3, accent);

        double energyFraction = this.menu.getCapacity() <= 0 ? 0.0 : (double) this.menu.getEnergy() / this.menu.getCapacity();
        drawHorizontalBar(graphics, x + INFO_BAR_X, y + INFO_BAR_Y, INFO_BAR_W, INFO_BAR_H, energyFraction,
                accentForTier(this.menu.getTier()), 0xFF2A5E68, 0);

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

    private static void drawTank(GuiGraphics graphics, int bx, int by, int bw, int bh, double fraction, int fluidColor) {
        graphics.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF070A0F);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0E1622);

        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        int innerHeight = bh - 2;
        int fillHeight = (int) Math.round(innerHeight * clamped);
        if (fillHeight > 0) {
            int fx0 = bx + 1;
            int fx1 = bx + bw - 1;
            int fy0 = by + bh - 1 - fillHeight;
            int fy1 = by + bh - 1;
            int rgb = fluidColor & 0x00FFFFFF;
            int dark = 0xFF000000 | darken(rgb, 0.68D);
            int bright = 0xFF000000 | lighten(rgb, 0.28D);
            graphics.fill(fx0, fy0, fx1, fy1, dark);
            int brightHeight = Math.max(1, fillHeight - 1);
            graphics.fill(fx0, fy0, fx0 + 3, fy0 + brightHeight, bright);
            if (fillHeight >= 6) {
                graphics.fill(fx0 + 5, fy0 + 2, fx0 + 7, fy0 + 3, bright);
            }
        }
        for (int ty = by + 8; ty < by + bh - 1; ty += 8) {
            graphics.fill(bx, ty, bx + 2, ty + 1, 0xAA070A0F);
            graphics.fill(bx + bw - 2, ty, bx + bw, ty + 1, 0xAA070A0F);
        }
    }

    private static void drawHorizontalBar(GuiGraphics graphics, int bx, int by, int bw, int bh, double fraction, int fillColor, int fillColorDark, int tickStep) {
        graphics.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF070A0F);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0E1622);

        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        int innerWidth = bw - 2;
        int fillWidth = (int) Math.round(innerWidth * clamped);
        if (fillWidth > 0) {
            int fx0 = bx + 1;
            int fx1 = fx0 + fillWidth;
            int fy0 = by + 1;
            int fy1 = by + bh - 1;
            graphics.fill(fx0, fy0, fx1, fy1, fillColorDark);
            int brightHeight = Math.max(1, (fy1 - fy0) - 1);
            graphics.fill(fx0, fy0, fx1, fy0 + brightHeight, fillColor);
        }
        if (tickStep > 0) {
            for (int tx = bx + tickStep; tx < bx + bw - 1; tx += tickStep) {
                graphics.fill(tx, by + 1, tx + 1, by + bh - 1, 0x66070A0F);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int centerX = this.imageWidth / 2;
        int accentText = accentTextForTier(this.menu.getTier());

        graphics.drawCenteredString(this.font, this.title, centerX, 3, 0xFFF2F6FC);

        graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.liquid_fuel"), 40, 19, 0xFF8FA3BF);
        graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.solid_fuel"), 87, 19, 0xFF8FA3BF);
        graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.residue"), 136, 19, 0xFF8FA3BF);

        if (this.sidePanel == null || !this.sidePanel.isOpen()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.current_generation"), INFO_CENTER_X, 22, 0xFF8FA3BF);
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.rate_value", compactNumber(this.menu.getGenerationRate())), INFO_CENTER_X, 33, accentText);
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.internal_storage"), INFO_CENTER_X, 44, 0xFF8FA3BF);
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.stored_value", compactNumber(this.menu.getEnergy())), INFO_CENTER_X, 54, 0xFFF2F6FC);
            graphics.drawCenteredString(this.font, Component.translatable("gui.mytime.capacity_value", compactNumber(this.menu.getCapacity())), INFO_CENTER_X, 63, 0xFF98A9C2);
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

        // Liquid fuel tank
        if (relativeX >= TANK_X - 2 && relativeX <= TANK_X + TANK_W + 2
                && relativeY >= TANK_Y - 2 && relativeY <= TANK_Y + TANK_H + 2) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.mytime.tank_tooltip_title").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("gui.mytime.tank_tooltip_fluid", fluidDisplayName())
                    .withStyle(this.menu.getFluidAmount() > 0 ? ChatFormatting.WHITE : ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.tank_tooltip_amount",
                            formatFull(this.menu.getFluidAmount()), formatFull(this.menu.getFluidCapacity()))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.tank_tooltip_usage").withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable("gui.mytime.tank_tooltip_accepts").withStyle(ChatFormatting.DARK_GRAY));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        // Burn bar
        if (relativeX >= BURN_BAR_X - 2 && relativeX <= BURN_BAR_X + BURN_BAR_W + 2
                && relativeY >= BURN_BAR_Y - 2 && relativeY <= BURN_BAR_Y + BURN_BAR_H + 2) {
            List<Component> lines = new ArrayList<>();
            if (this.menu.getBurnTicksRemaining() > 0) {
                lines.add(Component.translatable("gui.mytime.burn_tooltip",
                                formatSeconds(this.menu.getBurnTicksRemaining()), formatSeconds(this.menu.getBurnTicksTotal()))
                        .withStyle(ChatFormatting.GOLD));
            } else {
                lines.add(Component.translatable("gui.mytime.burn_tooltip_idle").withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.translatable("gui.mytime.burn_tooltip_eff", this.menu.getEfficiencyUpgrades(),
                            trimDecimal(1.0 + 0.25 * this.menu.getEfficiencyUpgrades()))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.speed_tooltip", this.menu.getTotalUpgrades(),
                            speedMultiplierText(this.menu.getTotalUpgrades()))
                    .withStyle(ChatFormatting.GRAY));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        // Right info card
        if (relativeX >= INFO_CARD_X && relativeX <= INFO_CARD_X + INFO_CARD_W
                && relativeY >= INFO_CARD_Y && relativeY <= INFO_CARD_Y + INFO_CARD_H) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.mytime.energy_tooltip", formatFull(this.menu.getEnergy()), formatFull(this.menu.getCapacity()))
                    .withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("gui.mytime.energy_tooltip_rate", formatFull(this.menu.getGenerationRate()), formatFull(this.menu.getEnergyPerSecond()))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.energy_tooltip_ports").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mytime.energy_tooltip_upgrades",
                            this.menu.getCapacityUpgrades(), this.menu.getEfficiencyUpgrades(),
                            this.menu.getIoUpgrades(), this.menu.getSpeedUpgrades())
                    .withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable("gui.mytime.speed_tooltip", this.menu.getTotalUpgrades(),
                            speedMultiplierText(this.menu.getTotalUpgrades()))
                    .withStyle(ChatFormatting.DARK_GRAY));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        super.renderTooltip(graphics, mouseX, mouseY);
    }

    private Component fluidDisplayName() {
        int fluidId = this.menu.getFluidId();
        if (fluidId > 0) {
            Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
            if (fluid != null && fluid != Fluids.EMPTY) {
                return new FluidStack(fluid, 1).getHoverName();
            }
        }
        return Component.translatable("gui.mytime.no_liquid_fuel");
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

    private static int darken(int rgb, double factor) {
        int r = (int) (((rgb >> 16) & 0xFF) * factor);
        int g = (int) (((rgb >> 8) & 0xFF) * factor);
        int b = (int) ((rgb & 0xFF) * factor);
        return (r << 16) | (g << 8) | b;
    }

    private static int lighten(int rgb, double amount) {
        int r = (int) (((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) * amount);
        int g = (int) (((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) * amount);
        int b = (int) ((rgb & 0xFF) + (255 - (rgb & 0xFF)) * amount);
        return (r << 16) | (g << 8) | b;
    }

    private static String formatFull(long value) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(value);
    }

    static String formatFullPublic(long value) {
        return formatFull(value);
    }

    private static String formatSeconds(int ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0);
    }

    static String compactNumber(long v) {
        if (v >= 1_000_000_000_000_000_000L) {
            return trimDecimal(v / 1_000_000_000_000_000_000.0) + "E";
        }
        if (v >= 1_000_000_000_000_000L) {
            return trimDecimal(v / 1_000_000_000_000_000.0) + "P";
        }
        if (v >= 1_000_000_000_000L) {
            return trimDecimal(v / 1_000_000_000_000.0) + "T";
        }
        if (v >= 1_000_000_000L) {
            return trimDecimal(v / 1_000_000_000.0) + "B";
        }
        if (v >= 1_000_000L) {
            return trimDecimal(v / 1_000_000.0) + "M";
        }
        if (v >= 1_000L) {
            return trimDecimal(v / 1_000.0) + "K";
        }
        return Long.toString(v);
    }

    static String trimDecimal(double value) {
        String s = String.format(Locale.ROOT, "%.2f", value);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    /** Formatted current speed multiplier for tooltips, with a localized marker when the exponent cap is reached. */
    static String speedMultiplierText(int totalUpgrades) {
        int cap = Config.SPEED_EXPONENT_CAP.get();
        String value = trimDecimal(Math.pow(2.0D, Math.min(cap, totalUpgrades)));
        if (totalUpgrades > cap) {
            value = value + net.minecraft.network.chat.Component.translatable("gui.mytime.speed_capped").getString();
        }
        return value;
    }
}