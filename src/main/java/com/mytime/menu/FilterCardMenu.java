package com.mytime.menu;

import com.mytime.ModMenus;
import com.mytime.util.FilterCardData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Filter card menu: 5 x 8 ghost marking grid + tag input (handled via FilterTagPayload).
 * Item marks are stored in the card as item ids; tags as tag ids. Total marks capped at 40.
 */
public class FilterCardMenu extends AbstractContainerMenu {
    public static final int GRID_START = 0;
    public static final int GRID_END = FilterCardData.SLOT_COUNT;
    public static final int PLAYER_INV_START = GRID_END;
    public static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    public static final int GRID_X = 38;
    public static final int GRID_Y = 40;

    private final Inventory playerInventory;
    private final InteractionHand hand;
    private final SimpleContainer display = new SimpleContainer(FilterCardData.SLOT_COUNT);

    public FilterCardMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readEnum(InteractionHand.class));
    }

    public FilterCardMenu(int containerId, Inventory playerInventory, InteractionHand hand) {
        super(ModMenus.FILTER_CARD.get(), containerId);
        this.playerInventory = playerInventory;
        this.hand = hand;
        for (int i = 0; i < FilterCardData.SLOT_COUNT; i++) {
            int row = i / FilterCardData.COLS;
            int col = i % FilterCardData.COLS;
            this.addSlot(new GhostSlot(display, i, GRID_X + col * 18, GRID_Y + row * 18));
        }
        int invX = 38;
        int invY = GRID_Y + FilterCardData.ROWS * 18 + 14;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, invX + col * 18, invY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, invX + col * 18, invY + 58));
        }
        updateDisplay();
    }

    public InteractionHand getHand() {
        return hand;
    }

    public ItemStack getCard(Player player) {
        ItemStack stack = player.getItemInHand(hand);
        return stack.getItem() instanceof com.mytime.item.FilterCardItem ? stack : ItemStack.EMPTY;
    }

    public List<String> getClientTags() {
        return FilterCardData.getTags(getCard(playerInventory.player));
    }

    public int getClientMarkCount() {
        return FilterCardData.markCount(getCard(playerInventory.player));
    }

    private void updateDisplay() {
        List<String> slots = FilterCardData.getItemSlots(getCard(playerInventory.player));
        for (int i = 0; i < FilterCardData.SLOT_COUNT; i++) {
            display.setItem(i, FilterCardData.displayStack(i < slots.size() ? slots.get(i) : ""));
        }
    }

    private void refreshCard(Player player) {
        updateDisplay();
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.getInventory().setChanged();
            this.broadcastChanges();
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= GRID_START && slotId < GRID_END) {
            if (!(player instanceof ServerPlayer)) {
                return;
            }
            ItemStack card = getCard(player);
            if (card.isEmpty()) {
                return;
            }
            List<String> slots = FilterCardData.getItemSlots(card);
            ItemStack carried = this.getCarried();
            if (carried.isEmpty()) {
                slots.set(slotId, "");
            } else {
                boolean wasEmpty = slots.get(slotId).isEmpty();
                if (wasEmpty && FilterCardData.markCount(card) >= FilterCardData.CAPACITY) {
                    player.displayClientMessage(Component.translatable("message.mytime.filter_full", FilterCardData.CAPACITY)
                            .withStyle(ChatFormatting.RED), true);
                    return;
                }
                slots.set(slotId, FilterCardData.markForStack(carried));
            }
            FilterCardData.setItemSlots(card, slots);
            refreshCard(player);
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    /** Called by the server network handler when the tag edit box is submitted. */
    public void addTagFromClient(ServerPlayer player, String raw) {
        ItemStack card = getCard(player);
        if (card.isEmpty()) {
            return;
        }
        List<String> tags = new ArrayList<>(FilterCardData.getTags(card));
        String input = raw == null ? "" : raw.trim();
        if (input.equals("!")) {
            tags.clear();
        } else if (input.startsWith("-")) {
            String normalized = FilterCardData.normalizeTag(input.substring(1));
            if (normalized != null) {
                tags.remove(normalized);
            }
        } else {
            String normalized = FilterCardData.normalizeTag(input);
            if (normalized == null) {
                player.displayClientMessage(Component.translatable("message.mytime.filter_invalid_tag").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (tags.contains(normalized)) {
                player.displayClientMessage(Component.translatable("message.mytime.filter_tag_exists").withStyle(ChatFormatting.YELLOW), true);
                return;
            }
            if (FilterCardData.markCount(card) >= FilterCardData.CAPACITY) {
                player.displayClientMessage(Component.translatable("message.mytime.filter_full", FilterCardData.CAPACITY)
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
            tags.add(normalized);
        }
        FilterCardData.setTags(card, tags);
        player.displayClientMessage(Component.translatable("message.mytime.filter_tags_updated", tags.size())
                .withStyle(ChatFormatting.GREEN), true);
        refreshCard(player);
    }

    @Override
    public boolean stillValid(Player player) {
        return getCard(player).getItem() instanceof com.mytime.item.FilterCardItem;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    private static final class GhostSlot extends Slot {
        GhostSlot(SimpleContainer container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
