package com.mytime.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent filter-card data stored in the item's {@code CUSTOM_DATA} component.
 *
 * <p>A filter card has a 5 x 8 grid (40 item-mark slots) plus tag entries. The total number
 * of marks (occupied item slots + tag entries) is capped at 40. Item marks are stored as
 * item ids; tag marks are stored as tag ids (matched with ItemStack#is(TagKey)).</p>
 */
public final class FilterCardData {
    public static final int ROWS = 5;
    public static final int COLS = 8;
    public static final int CAPACITY = ROWS * COLS;
    public static final int SLOT_COUNT = CAPACITY;

    private static final String ROOT_KEY = "mytime_filter";
    private static final String ITEM_SLOTS = "ItemSlots";
    private static final String TAG_MARKS = "TagMarks";

    private FilterCardData() {
    }

    private static CompoundTag root(ItemStack card) {
        CompoundTag data = card.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.contains(ROOT_KEY, Tag.TAG_COMPOUND) ? data.getCompound(ROOT_KEY) : new CompoundTag();
    }

    private static void writeRoot(ItemStack card, CompoundTag root) {
        boolean empty = !root.contains(ITEM_SLOTS) && !root.contains(TAG_MARKS);
        if (empty) {
            card.remove(DataComponents.CUSTOM_DATA);
            return;
        }
        CompoundTag outer = card.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        outer.put(ROOT_KEY, root);
        card.set(DataComponents.CUSTOM_DATA, CustomData.of(outer));
    }

    /** Returns 40 fixed item-mark entries ("" means empty). */
    public static List<String> getItemSlots(ItemStack card) {
        CompoundTag root = root(card);
        List<String> slots = new ArrayList<>(SLOT_COUNT);
        ListTag list = root.getList(ITEM_SLOTS, Tag.TAG_STRING);
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots.add(i < list.size() ? list.getString(i) : "");
        }
        return slots;
    }

    public static List<String> getTags(ItemStack card) {
        CompoundTag root = root(card);
        List<String> tags = new ArrayList<>();
        ListTag list = root.getList(TAG_MARKS, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            String s = list.getString(i);
            if (!s.isEmpty()) {
                tags.add(s);
            }
        }
        return tags;
    }

    public static void setItemSlots(ItemStack card, List<String> slots) {
        CompoundTag root = root(card);
        ListTag list = new ListTag();
        for (int i = 0; i < SLOT_COUNT; i++) {
            String s = i < slots.size() && slots.get(i) != null ? slots.get(i) : "";
            list.add(StringTag.valueOf(s));
        }
        root.put(ITEM_SLOTS, list);
        writeRoot(card, root);
    }

    public static void setTags(ItemStack card, List<String> tags) {
        CompoundTag root = root(card);
        ListTag list = new ListTag();
        for (String tag : tags) {
            if (tag != null && !tag.isEmpty()) {
                list.add(StringTag.valueOf(tag));
            }
        }
        if (list.isEmpty()) {
            root.remove(TAG_MARKS);
        } else {
            root.put(TAG_MARKS, list);
        }
        writeRoot(card, root);
    }

    public static int occupiedItemSlots(ItemStack card) {
        int count = 0;
        for (String s : getItemSlots(card)) {
            if (!s.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public static int markCount(ItemStack card) {
        return occupiedItemSlots(card) + getTags(card).size();
    }

    public static boolean hasFilter(ItemStack card) {
        if (card.isEmpty()) {
            return false;
        }
        return markCount(card) > 0;
    }

    /** A representative stack for display in a ghost slot ("" returns EMPTY). */
    public static ItemStack displayStack(String mark) {
        if (mark == null || mark.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ResourceLocation id = ResourceLocation.tryParse(mark);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, 1);
    }

    public static String markForStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** Returns normalized tag path (no leading '#') or null when invalid. */
    public static String normalizeTag(String input) {
        if (input == null) {
            return null;
        }
        String s = input.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.isEmpty() || s.length() > 128) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(s);
        return id == null ? null : id.toString();
    }

    /** True when the card has no marks (no filtering) or the stack matches an item/tag mark. */
    public static boolean matches(ItemStack card, ItemStack stack, HolderLookup.Provider registries) {
        if (card.isEmpty() || stack.isEmpty()) {
            return true;
        }
        if (!hasFilter(card)) {
            return true;
        }
        String targetId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        for (String mark : getItemSlots(card)) {
            if (!mark.isEmpty() && mark.equals(targetId)) {
                return true;
            }
        }
        for (String tag : getTags(card)) {
            ResourceLocation id = ResourceLocation.tryParse(tag);
            if (id != null && stack.is(TagKey.create(Registries.ITEM, id))) {
                return true;
            }
        }
        return false;
    }
}
