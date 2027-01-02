package com.mytime.client;

import com.mytime.block.PipeBlockEntity;
import com.mytime.item.DistributionCardItem;
import com.mytime.block.PipeTier;
import com.mytime.menu.PipeMenu;
import com.mytime.util.DistributionMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.Locale;

public class PipeScreen extends AbstractContainerScreen<PipeMenu> {
    private static final int PANEL_WIDTH = 280;
    private static final int PANEL_HEIGHT = 208;

    public PipeScreen(PipeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
    }

    private static String fmt(long value) {
        if (value >= 1_000_000_000_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fE", value / 1.0E18D);
        }
        if (value >= 1_000_000_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fP", value / 1.0E15D);
        }
        if (value >= 1_000_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fT", value / 1.0E12D);
        }
        if (value >= 1_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fG", value / 1.0E9D);
        }
        if (value >= 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fM", value / 1.0E6D);
        }
        if (value >= 1_000L) {
            return String.format(Locale.ROOT, "%.1fK", value / 1.0E3D);
        }
        return Long.toString(value);
    }

    private static long scaled(long base, int speedCount) {
        if (base == Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }
        return (long) Math.min(Long.MAX_VALUE, (double) base * Math.pow(2.0D, Math.min(speedCount, PipeBlockEntity.MAX_SPEED_EXPONENT)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            Slot hovered = hoveredSlot(mouseX, mouseY);
            if (hovered != null && this.menu.slots.indexOf(hovered) == PipeBlockEntity.DISTRIBUTION_SLOT
                    && hovered.hasItem()
                    && hovered.getItem().getItem() instanceof DistributionCardItem) {
                if (this.minecraft != null && this.minecraft.gameMode != null) {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId,
                            PipeMenu.BUTTON_OPEN_DISTRIBUTION_CARD);
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private Slot hoveredSlot(double mouseX, double mouseY) {
        for (Slot slot : this.menu.slots) {
            int sx = this.leftPos + slot.x;
            int sy = this.topPos + slot.y;
            if (mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
                return slot;
            }
        }
        return null;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2, 0xFF05070B);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xFF1A2332);
        graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + 13, 0xFF141B27);
        graphics.fill(x + 1, y + 14, x + PANEL_WIDTH - 1, y + 16, 0xFF56B4F5);
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            boolean machineSlot = i < PipeBlockEntity.SLOT_COUNT;
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, machineSlot ? 0xFF56B4F5 : 0xFF39475F);
            graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, machineSlot ? 0xFF101B2C : 0xFF1D2738);
        }
        PipeTier tier = PipeTier.byTier(Math.max(1, Math.min(5, this.menu.getTier())));
        int speed = this.menu.getSpeedUpgrades();
        int textColor = 0xFFD6E2F2;
        int dimColor = 0xFF8FA3BF;
        graphics.drawString(this.font, Component.translatable("block.mytime.pipe_tier" + tier.tier()), x + 8, y + 4, 0xFFFFFFFF, false);
        graphics.drawString(this.font, Component.translatable("gui.mytime.pipe.channels"), x + 8, y + 20, textColor, false);
        String line1 = Component.translatable("gui.mytime.pipe.rates",
                fmt(scaled(tier.energyPerTick(), speed)), fmt(scaled(tier.itemsPerTick(), speed)),
                fmt(scaled(tier.fluidPerTick(), speed)), fmt(scaled(tier.chemicalPerTick(), speed))).getString();
        graphics.drawString(this.font, line1, x + 8, y + 31, 0xFF7FE3F2, false);
        graphics.drawString(this.font, Component.translatable("gui.mytime.pipe.speed", speed, Integer.toString(Math.min(speed, PipeBlockEntity.MAX_SPEED_EXPONENT))),
                x + 142, y + 44, 0xFFFFD479, false);
        if (this.menu.isFilterActive()) {
            graphics.drawString(this.font, Component.translatable("gui.mytime.pipe.filter_on"), x + 142, y + 56, 0xFF7FE3F2, false);
        }
        int distributionMode = this.menu.getDistributionMode();
        if (distributionMode >= 0) {
            graphics.drawString(this.font, Component.translatable("gui.mytime.pipe.distribution",
                    DistributionMode.byId(distributionMode).displayName()), x + 142, y + 68, 0xFFB9F6CA, false);
        } else {
            graphics.drawString(this.font, Component.translatable("gui.mytime.pipe.distribution_none"),
                    x + 142, y + 68, 0xFF8FA3BF, false);
        }
        graphModeLine(graphics, x, y, Direction.NORTH, Direction.SOUTH, Direction.WEST, 82);
        graphModeLine(graphics, x, y, Direction.EAST, Direction.UP, Direction.DOWN, 93);
        graphics.drawString(this.font, Component.translatable("gui.mytime.pipe.usage1"), x + 8, y + 106, dimColor, false);
        graphics.drawString(this.font, Component.translatable("gui.mytime.pipe.usage2"), x + 8, y + 117, dimColor, false);
    }

    private void graphModeLine(GuiGraphics graphics, int x, int y, Direction a, Direction b, Direction c, int dy) {
        String text = Component.translatable("gui.mytime.pipe.modes",
                Component.translatable("gui.mytime.dir." + a.getName()).getString(), modeName(a),
                Component.translatable("gui.mytime.dir." + b.getName()).getString(), modeName(b),
                Component.translatable("gui.mytime.dir." + c.getName()).getString(), modeName(c)).getString();
        int color = 0xFFA8B8CE;
        if (a == Direction.NORTH) {
            graphics.drawString(this.font, text, x + 8, y + dy, color, false);
        } else {
            graphics.drawString(this.font, text, x + 8, y + dy, color, false);
        }
    }

    private String modeName(Direction dir) {
        int mode = this.menu.getSideMode(dir);
        return Component.translatable("message.mytime.pipe_mode." + (mode == PipeBlockEntity.MODE_OUTPUT ? "output" : mode == PipeBlockEntity.MODE_NONE ? "none" : "input")).getString();
    }

}
