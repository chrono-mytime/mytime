package com.mytime.client;

import com.mytime.menu.FilterCardMenu;
import com.mytime.network.FilterTagPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

public class FilterCardScreen extends AbstractContainerScreen<FilterCardMenu> {
    private static final int PANEL_WIDTH = 220;
    private static final int PANEL_HEIGHT = 232;
    private EditBox tagInput;

    public FilterCardScreen(FilterCardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        this.tagInput = new EditBox(this.font, this.leftPos + 34, this.topPos + 20, 112, 14,
                Component.translatable("gui.mytime.filter_tag_hint"));
        this.tagInput.setMaxLength(128);
        this.tagInput.setHint(Component.translatable("gui.mytime.filter_tag_hint"));
        this.addRenderableWidget(this.tagInput);
        Button addButton = Button.builder(Component.translatable("gui.mytime.filter_add_tag"), b -> submitTag())
                .bounds(this.leftPos + 150, this.topPos + 19, 56, 16).build();
        this.addRenderableWidget(addButton);
    }

    private void submitTag() {
        String text = this.tagInput.getValue().trim();
        if (!text.isEmpty()) {
            PacketDistributor.sendToServer(new FilterTagPayload(text));
            this.tagInput.setValue("");
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.tagInput != null && this.tagInput.isFocused() && keyCode == 257) {
            submitTag();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2, 0xFF05070B);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xFF1A2332);
        graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + 12, 0xFF141B27);
        graphics.fill(x + 1, y + 13, x + PANEL_WIDTH - 1, y + 15, 0xFF56B4F5);
        graphics.fill(x + 20, y + 16, x + 146, y + 36, 0xFF101722);
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            boolean grid = i < FilterCardMenu.GRID_END;
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, grid ? 0xFF56B4F5 : 0xFF39475F);
            graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, grid ? 0xFF101B2C : 0xFF1D2738);
        }
        String count = String.format("%d/%d", this.menu.getClientMarkCount(),
                com.mytime.util.FilterCardData.CAPACITY);
        graphics.drawString(this.font, count, x + PANEL_WIDTH - 8 - this.font.width(count), y + 5, 0xFFFFD479, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
