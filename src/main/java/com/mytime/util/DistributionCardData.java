package com.mytime.util;

import com.mytime.item.DistributionCardItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Persistent distribution mode stored in a distribution card's {@code CUSTOM_DATA} component. */
public final class DistributionCardData {
    private static final String ROOT_KEY = "mytime_distribution";
    private static final String MODE_KEY = "Mode";

    private DistributionCardData() {
    }

    public static DistributionMode getMode(ItemStack card) {
        if (card == null || card.isEmpty() || !(card.getItem() instanceof DistributionCardItem)) {
            return DistributionMode.DEFAULT;
        }
        CompoundTag outer = card.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (outer.contains(ROOT_KEY, Tag.TAG_COMPOUND)) {
            CompoundTag root = outer.getCompound(ROOT_KEY);
            if (root.contains(MODE_KEY, Tag.TAG_STRING)) {
                return DistributionMode.byKey(root.getString(MODE_KEY));
            }
            if (root.contains(MODE_KEY, Tag.TAG_ANY_NUMERIC)) {
                return DistributionMode.byId(root.getInt(MODE_KEY));
            }
        }
        return DistributionMode.DEFAULT;
    }

    public static void setMode(ItemStack card, DistributionMode mode) {
        if (card == null || card.isEmpty() || !(card.getItem() instanceof DistributionCardItem)) {
            return;
        }
        DistributionMode safeMode = mode == null ? DistributionMode.DEFAULT : mode;
        CompoundTag outer = card.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag root = outer.contains(ROOT_KEY, Tag.TAG_COMPOUND)
                ? outer.getCompound(ROOT_KEY).copy()
                : new CompoundTag();
        root.putString(MODE_KEY, safeMode.key());
        outer.put(ROOT_KEY, root);
        card.set(DataComponents.CUSTOM_DATA, CustomData.of(outer));
    }
}
