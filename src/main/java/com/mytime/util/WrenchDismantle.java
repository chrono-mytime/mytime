package com.mytime.util;

import com.mytime.Config;
import com.mytime.block.Dismantlable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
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
 * Wrench dismantling: right-clicking a My Time machine with a wrench picks it up as an
 * item that keeps its block entity data (energy, fuel, fluids, upgrades, charge slots,
 * side config and auto I/O flag). Placement restores the data through vanilla's
 * {@code BLOCK_ENTITY_DATA} component.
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

    /** True when this item should dismantle right now (honours the optional sneak requirement). */
    public static boolean canDismantle(ItemStack stack, Player player) {
        if (!isWrench(stack)) {
            return false;
        }
        return !Config.WRENCH_REQUIRE_SNEAK.get() || player.isSecondaryUseActive();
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
        CompoundTag snapshot = blockEntity.saveWithoutMetadata(level.registryAccess());
        ItemStack pickedUp = new ItemStack(block.asItem());
        BlockItem.setBlockEntityData(pickedUp, blockEntity.getType(), snapshot);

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
