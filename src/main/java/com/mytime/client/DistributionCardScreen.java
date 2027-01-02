package com.mytime.client;

import com.mytime.menu.DistributionCardMenu;
import com.mytime.util.DistributionMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class DistributionCardScreen extends AbstractContainerScreen<DistributionCardMenu> {
    private static final int PANEL_WIDTH = 200;
    private static final int PANEL_HEIGHT = 154;
    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ROW_GAP = 25;
    private static final int BUTTON_X = (PANEL_WIDTH - BUTTON_WIDTH) / 2;
    private static final int BUTTON_Y = 28;

    public DistributionCardScreen(DistributionCardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        for (DistributionMode mode : DistributionMode.values()) {
            int id = mode.id();
            Button button = Button.builder(mode.displayName(),
                            b -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id))
                    .bounds(this.leftPos + BUTTON_X, this.topPos + BUTTON_Y + id * ROW_GAP, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2, 0xFF05070B);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xFF1A2332);
        graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + 12, 0xFF141B27);
        graphics.fill(x + 1, y + 13, x + PANEL_WIDTH - 1, y + 15, 0xFF56B4F5);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFFFFFFF, false);
        Component current = Component.translatable("gui.mytime.distribution.current", this.menu.getMode().displayName());
        graphics.drawString(this.font, current, 12, PANEL_HEIGHT - 19, 0xFF8FA3BF, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int selected = this.menu.getMode().id();
        int bx = this.leftPos + BUTTON_X;
        int by = this.topPos + BUTTON_Y + selected * ROW_GAP;
        int color = 0xFFFFD479;
        graphics.fill(bx - 2, by - 2, bx + BUTTON_WIDTH + 2, by, color);
        graphics.fill(bx - 2, by + BUTTON_HEIGHT, bx + BUTTON_WIDTH + 2, by + BUTTON_HEIGHT + 2, color);
        graphics.fill(bx - 2, by, bx, by + BUTTON_HEIGHT, color);
        graphics.fill(bx + BUTTON_WIDTH, by, bx + BUTTON_WIDTH + 2, by + BUTTON_HEIGHT, color);
    }
}
