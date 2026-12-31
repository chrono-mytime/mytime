package com.mytime.util;

import com.mytime.block.Dismantlable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;

import java.util.Set;

/**
 * Wrench dismantling: SHIFT + right-clicking a My Time machine or duct with a wrench puts
 * a plain block item directly into the player's inventory and recovers all contained
 * items (upgrades, fuel, charge-slot items, filter card) into the inventory as well.
 * Face/side configuration, energy and fluids are not preserved.
 */
public final class WrenchDismantle {
    private static final TagKey<Item> COMMON_WRENCH =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
    private static final TagKey<Item> COMMON_WRENCHES =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrenches"));
    private static final TagKey<Item> FORGE_WRENCH =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("forge", "tools/wrench"));

    /** Explicit whitelist for known mod wrenches (Mekanism Configurator is intentionally NOT included). */
    private static final Set<ResourceLocation> KNOWN_WRENCHES = Set.of(
            ResourceLocation.fromNamespaceAndPath("create", "wrench"),
            ResourceLocation.fromNamespaceAndPath("ae2", "certus_quartz_wrench"),
            ResourceLocation.fromNamespaceAndPath("ae2", "netherite_wrench"),
            ResourceLocation.fromNamespaceAndPath("thermal", "yeta_wrench"),
            ResourceLocation.fromNamespaceAndPath("powah", "wrench")
    );

    private WrenchDismantle() {
    }

    /**
     * Recognizes our own wrench, the common wrench tags, a known whitelist (Create / AE2 /
     * Thermal / Powah) and items whose registry path is a wrench id ("wrench", "*_wrench",
     * "wrench_*"). Mekanism's Configurator is deliberately excluded: it is a configuration
     * tool, not a wrench, and must keep its own right-click behaviour.
     */
    public static boolean isWrench(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(COMMON_WRENCH) || stack.is(COMMON_WRENCHES) || stack.is(FORGE_WRENCH)) {
            return true;
        }
        return isWrenchId(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** ID-based wrench recognition shared with tests; excludes configurator-style tools. */
    public static boolean isWrenchId(ResourceLocation id) {
        if (KNOWN_WRENCHES.contains(id)) {
            return true;
        }
        String path = id.getPath();
        return path.equals("wrench") || path.endsWith("_wrench") || path.startsWith("wrench_");
    }

    /** True when this item should dismantle right now: wrench + SHIFT (secondary use). */
    public static boolean canDismantle(ItemStack stack, Player player) {
        return isWrench(stack) && player.isSecondaryUseActive();
    }

    public static boolean tryDismantle(Level level, BlockPos pos, ServerPlayer player) {
        if (level.isClientSide || player.isSpectator()) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block.asItem() == Items.AIR) {
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof Dismantlable dismantlable)) {
            return false;
        }
        ItemStack pickedUp = new ItemStack(block.asItem());
        dismantlable.recoverDismantleContents(player);
        dismantlable.markDismantled();
        if (!level.removeBlock(pos, false)) {
            return false;
        }
        if (!player.getInventory().add(pickedUp)) {
            player.drop(pickedUp, false);
        }
        player.displayClientMessage(Component.translatable("message.mytime.dismantled"), true);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8F, 1.2F);
        return true;
    }
}
