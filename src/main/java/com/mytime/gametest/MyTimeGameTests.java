package com.mytime.gametest;

import com.mytime.Config;
import com.mytime.ModCapabilities;
import com.mytime.MyTimeMod;
import com.mytime.energy.ILongEnergyStorage;
import com.mytime.ModBlockEntities;
import com.mytime.ModBlocks;
import com.mytime.ModItems;
import com.mytime.block.EnergyStorageBlockEntity;
import com.mytime.block.GeneratorBlockEntity;
import com.mytime.block.PipeBlock;
import com.mytime.block.PipeBlockEntity;
import com.mytime.block.PipeTier;
import com.mytime.block.SolarPanelBlock;
import com.mytime.block.SolarPanelBlockEntity;
import com.mytime.block.WindTurbineBlockEntity;
import com.mytime.item.UpgradeType;
import com.mytime.menu.DistributionCardMenu;
import com.mytime.menu.EnergyStorageMenu;
import com.mytime.menu.GeneratorMenu;
import com.mytime.menu.SolarPanelMenu;
import com.mytime.menu.PipeMenu;
import com.mytime.menu.WindTurbineMenu;
import com.mytime.util.SideConfig;
import com.mytime.util.SafeMath;
import com.mytime.util.DistributionCardData;
import com.mytime.util.DistributionMode;
import com.mytime.util.FilterCardData;
import com.mytime.util.WrenchDismantle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(MyTimeMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MyTimeGameTests {
    private MyTimeGameTests() {
    }

    private static void setStack(GeneratorBlockEntity generator, int upgradeSlot, Item upgrade, int count) {
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.UPGRADE_START + upgradeSlot, new ItemStack(upgrade, count));
    }

    private static void setStack(EnergyStorageBlockEntity storage, int upgradeSlot, Item upgrade, int count) {
        storage.getInventory().setStackInSlot(EnergyStorageBlockEntity.UPGRADE_START + upgradeSlot, new ItemStack(upgrade, count));
    }

    private static void setStack(WindTurbineBlockEntity turbine, int upgradeSlot, Item upgrade, int count) {
        turbine.getInventory().setStackInSlot(upgradeSlot, new ItemStack(upgrade, count));
    }

    private static void setStack(SolarPanelBlockEntity panel, int upgradeSlot, Item upgrade, int count) {
        panel.getInventory().setStackInSlot(upgradeSlot, new ItemStack(upgrade, count));
    }

    /** Simulates a real GUI pickup-click that drops a whole stack onto a machine slot. */
    private static void clickStackIntoSlot(Player player, GeneratorMenu menu, int menuSlot, ItemStack carried) {
        menu.setCarried(carried.copy());
        menu.clicked(menuSlot, 0, ClickType.PICKUP, player);
    }

    // ---------------------------------------------------------------------
    // Generators
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void generatorTierTable(GameTestHelper helper) {
        Block[] blocks = {
                ModBlocks.GENERATOR_T1.get(), ModBlocks.GENERATOR_T2.get(), ModBlocks.GENERATOR_T3.get(),
                ModBlocks.GENERATOR_T4.get(), ModBlocks.GENERATOR_T5.get()
        };
        long[] rates = {50_000, 100_000, 200_000, 400_000, 800_000};
        long[] capacities = {5_000_000, 10_000_000, 20_000_000, 40_000_000, 80_000_000};

        for (int i = 0; i < 5; i++) {
            BlockPos pos = new BlockPos(1 + i, 1, 1);
            helper.setBlock(pos, blocks[i]);
            GeneratorBlockEntity generator = helper.getBlockEntity(pos);
            helper.assertTrue(generator.getTier() == i + 1, "Tier mismatch at index " + i);
            helper.assertTrue(generator.getGenerationRate() == rates[i],
                    "Tier " + (i + 1) + " rate expected " + rates[i] + " FE/t, got " + generator.getGenerationRate());
            helper.assertTrue(generator.getCapacity() == capacities[i],
                    "Tier " + (i + 1) + " capacity expected " + capacities[i] + ", got " + generator.getCapacity());
            helper.assertTrue(generator.getSpeedMultiplier() == 1.0D, "Base speed multiplier must be 1.0");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void upgradeStackingAndSpeed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);

        // One slot holds a stack of 3 capacity upgrades.
        ItemStack leftover = generator.getInventory().insertItem(GeneratorBlockEntity.UPGRADE_START,
                new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 3), false);
        helper.assertTrue(leftover.isEmpty(), "Three capacity upgrades should fit in one slot");
        helper.assertTrue(generator.getInventory().getStackInSlot(GeneratorBlockEntity.UPGRADE_START).getCount() == 3,
                "Upgrade slot should hold a stack of 3");
        helper.assertTrue(generator.getCapacity() == 8_750_000L,
                "3 capacity upgrades should give 5M + 3x1.25M = 8.75M, got " + generator.getCapacity());
        helper.assertTrue(generator.totalUpgrades() == 3, "Three upgrades installed");
        helper.assertTrue(generator.getSpeedMultiplier() == 8.0D, "3 upgrades -> speed x8");

        // Real GUI click inserts the rest and takes effect immediately.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        GeneratorMenu menu = new GeneratorMenu(0, player.getInventory(), generator);
        clickStackIntoSlot(player, menu, GeneratorBlockEntity.UPGRADE_START + 1,
                new ItemStack(ModItems.SPEED_UPGRADE.get(), 29));
        helper.assertTrue(generator.totalUpgrades() == 32, "3 + 29 upgrades = 32, got " + generator.totalUpgrades());
        helper.assertTrue(generator.upgradeCount(UpgradeType.SPEED) == 29, "Speed upgrades should be 29");
        helper.assertTrue(generator.getSpeedMultiplier() == Math.pow(2.0D, 32), "32 upgrades -> speed x2^32");
        helper.assertTrue(menu.getTotalUpgrades() == 32, "Menu must expose the new upgrade count immediately");
        helper.assertTrue(menu.getSpeedUpgrades() == 29, "Menu must expose the new speed upgrade count");

        // There is no machine-wide cap any more: the limit is 32 items per slot across 32 slots.
        ItemStack accepted = generator.getInventory().insertItem(GeneratorBlockEntity.UPGRADE_START + 2,
                new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 5), false);
        helper.assertTrue(accepted.isEmpty(), "Upgrades must keep fitting in empty slots past 32 total");
        helper.assertTrue(generator.getInventory().getStackInSlot(GeneratorBlockEntity.UPGRADE_START + 2).getCount() == 5,
                "Another slot should accept a full stack of 5");
        helper.assertTrue(generator.totalUpgrades() == 37, "Total upgrades should now be 37, got " + generator.totalUpgrades());
        helper.assertTrue(generator.getSpeedMultiplier() == Math.pow(2.0D, 37), "37 upgrades -> speed x2^37");
        helper.assertTrue(generator.getCapacity() == 15_000_000L,
                "3 + 5 = 8 capacity upgrades -> 5M + 8x1.25M = 15M, got " + generator.getCapacity());

        // Fill all 32 slots with 32 items each: 1024 upgrades in total.
        for (int slot = 0; slot < GeneratorBlockEntity.UPGRADE_SLOTS; slot++) {
            generator.getInventory().setStackInSlot(GeneratorBlockEntity.UPGRADE_START + slot,
                    new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 32));
        }
        helper.assertTrue(generator.getInventory().getStackInSlot(GeneratorBlockEntity.UPGRADE_START).getCount() == 32,
                "Each slot should hold a full stack of 32");
        helper.assertTrue(generator.totalUpgrades() == 1024, "32 slots x 32 = 1024 upgrades, got " + generator.totalUpgrades());
        helper.assertTrue(generator.getCapacity() == 1_285_000_000L,
                "1024 capacity upgrades should give 5M + 1024x1.25M = 1.285B, got " + generator.getCapacity());
        helper.assertTrue(generator.getSpeedMultiplier() == Math.pow(2.0D, 60),
                "Speed exponent is capped at 60 for numeric safety, got " + generator.getSpeedMultiplier());

        // A slot refuses a 33rd item.
        ItemStack overflow = generator.getInventory().insertItem(GeneratorBlockEntity.UPGRADE_START,
                new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 1), false);
        helper.assertTrue(overflow.getCount() == 1, "Each upgrade slot stacks at most 32 items");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void upgradeCapEnforcedOnDirectSlotSet(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);

        // Clicking a stack into a slot goes through setStackInSlot; the per-slot 32 stack limit must hold,
        // but the machine no longer has a 32-upgrade total cap.
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.UPGRADE_START, new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 20));
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.UPGRADE_START + 1, new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 32));
        helper.assertTrue(generator.getInventory().getStackInSlot(GeneratorBlockEntity.UPGRADE_START).getCount() == 20,
                "First stack should stay 20");
        helper.assertTrue(generator.getInventory().getStackInSlot(GeneratorBlockEntity.UPGRADE_START + 1).getCount() == 32,
                "Second stack keeps its full 32 (no machine-wide cap)");
        helper.assertTrue(generator.totalUpgrades() == 52, "Two slots should hold 52 upgrades, got " + generator.totalUpgrades());

        generator.getInventory().setStackInSlot(GeneratorBlockEntity.UPGRADE_START + 2, new ItemStack(ModItems.SPEED_UPGRADE.get(), 64));
        helper.assertTrue(generator.getInventory().getStackInSlot(GeneratorBlockEntity.UPGRADE_START + 2).getCount() == 32,
                "A single slot must clamp to 32 items on direct slot set");
        helper.assertTrue(generator.totalUpgrades() == 84, "Total should be 20 + 32 + 32 = 84, got " + generator.totalUpgrades());
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void generatorUpgradeSequence(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);

        setStack(generator, 0, ModItems.CAPACITY_UPGRADE.get(), 2);
        setStack(generator, 1, ModItems.EFFICIENCY_UPGRADE.get(), 4);
        setStack(generator, 2, ModItems.IO_UPGRADE.get(), 3);
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0, new ItemStack(Items.COAL, 2));
        generator.getEnergyStorage().receiveEnergy(1_000_000, false);

        helper.assertTrue(generator.totalUpgrades() == 9, "2 + 4 + 3 upgrades should total 9");
        helper.assertTrue(generator.getSpeedMultiplier() == 512.0D, "9 upgrades -> speed x512");
        helper.assertTrue(generator.getGenerationRate() == 25_600_000, "T1 50,000 x 512 = 25,600,000 FE/t");

        helper.assertFalse(generator.upgradeToTier(3), "Must not be able to skip Tier 2");
        helper.assertTrue(generator.upgradeToTier(2), "Tier 1 -> Tier 2 upgrade failed");

        GeneratorBlockEntity upgraded = helper.getBlockEntity(pos);
        helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.GENERATOR_T2.get()), "Block is not Tier 2 after upgrade");
        helper.assertTrue(upgraded.getGenerationRate() == 51_200_000, "Tier 2 with 9 upgrades should be 51,200,000 FE/t");
        helper.assertTrue(upgraded.getEnergyStored() == 1_000_000, "Stored energy was not preserved across upgrade");
        helper.assertTrue(upgraded.getInventory().getStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0).getCount() == 2,
                "Fuel stack was not preserved across upgrade");
        helper.assertTrue(upgraded.upgradeCount(UpgradeType.CAPACITY) == 2, "Capacity upgrades were not preserved");
        helper.assertTrue(upgraded.upgradeCount(UpgradeType.EFFICIENCY) == 4, "Efficiency upgrades were not preserved");
        helper.assertTrue(upgraded.upgradeCount(UpgradeType.IO) == 3, "I/O upgrades were not preserved");
        helper.assertTrue(upgraded.getCapacity() == 15_000_000,
                "Tier 2 + 2 capacity upgrades should have 15,000,000 FE capacity, got " + upgraded.getCapacity());

        for (int target = 3; target <= 5; target++) {
            GeneratorBlockEntity current = helper.getBlockEntity(pos);
            helper.assertTrue(current.upgradeToTier(target), "Upgrade to Tier " + target + " failed");
            GeneratorBlockEntity next = helper.getBlockEntity(pos);
            helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.generator(target).get()), "Block is not Tier " + target);
            helper.assertTrue(next.getEnergyStored() == 1_000_000, "Energy lost at Tier " + target);
            helper.assertTrue(next.getInventory().getStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0).getCount() == 2,
                    "Fuel lost at Tier " + target);
            helper.assertTrue(next.upgradeCount(UpgradeType.CAPACITY) == 2
                            && next.upgradeCount(UpgradeType.EFFICIENCY) == 4
                            && next.upgradeCount(UpgradeType.IO) == 3,
                    "Upgrades lost at Tier " + target);
        }

        GeneratorBlockEntity tier5 = helper.getBlockEntity(pos);
        helper.assertTrue(tier5.getGenerationRate() == 409_600_000,
                "Tier 5 with 9 upgrades (800,000 x 512) should be 409,600,000 FE/t, got " + tier5.getGenerationRate());
        helper.assertTrue(tier5.getGenerationRateExact() == 409_600_000.0D,
                "Exact Tier 5 rate should be 409,600,000 FE/t, got " + tier5.getGenerationRateExact());
        helper.assertTrue(tier5.getCapacity() == 120_000_000L,
                "Tier 5 + 2 capacity upgrades should have 120,000,000 FE capacity, got " + tier5.getCapacity());
        helper.assertFalse(tier5.upgradeToTier(6), "There must be no Tier 6");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void generatorGenerationWithSpeed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);
        // 4 efficiency upgrades in one slot: efficiency x2.0, and (per upgrade = x2 speed) speed x16.
        setStack(generator, 0, ModItems.EFFICIENCY_UPGRADE.get(), 4);
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0, new ItemStack(Items.COAL, 1));
        helper.assertTrue(Math.abs(generator.getFuelEfficiencyMultiplier() - 2.0) < 1.0E-6, "4 efficiency upgrades should be x2.0");
        helper.assertTrue(generator.getSpeedMultiplier() == 16.0D, "4 upgrades -> speed x16");
        helper.assertTrue(generator.getGenerationRate() == 800_000, "50,000 x 16 = 800,000 FE/t");

        BlockPos capPos = new BlockPos(5, 1, 1);
        helper.setBlock(capPos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity capGenerator = helper.getBlockEntity(capPos);
        setStack(capGenerator, 0, ModItems.CAPACITY_UPGRADE.get(), 32);
        helper.assertTrue(capGenerator.totalUpgrades() == 32, "All 32 upgrade slots should be filled");
        helper.assertTrue(capGenerator.getCapacity() == 45_000_000,
                "Tier 1 with 32 capacity upgrades should store 45,000,000 FE, got " + capGenerator.getCapacity());
        helper.assertTrue(capGenerator.getInventory().getSlots() == GeneratorBlockEntity.SLOT_COUNT, "Expected 35 machine slots");

        helper.runAfterDelay(3, () -> {
            GeneratorBlockEntity gen = helper.getBlockEntity(pos);
            helper.assertTrue(gen.isBurning(), "Generator should be burning coal");
            helper.assertTrue(Math.abs(gen.getBurnTicksTotal() - 200.0) < 1.0E-6,
                    "Coal (1600 raw ticks) x2 efficiency / 16 speed should total 200 burn ticks, got " + gen.getBurnTicksTotal());
            helper.assertTrue(gen.getEnergyStored() >= 1_600_000 && gen.getEnergyStored() <= 3_200_000,
                    "After 3 ticks at 800,000 FE/t expected around 2,400,000 FE, got " + gen.getEnergyStored());
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void liquidFuelGeneration(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);
        // 4 efficiency -> x2 fuel output, and speed x16 (each upgrade doubles speed).
        setStack(generator, 0, ModItems.EFFICIENCY_UPGRADE.get(), 4);

        IFluidHandler tank = generator.getFluidHandler();
        helper.assertTrue(tank.fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE) == 1000,
                "Lava should be accepted as liquid fuel");
        helper.assertTrue(tank.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.SIMULATE) == 0,
                "Water must not be accepted as liquid fuel");
        helper.assertTrue(tank.getFluidInTank(0).getAmount() == 1000, "Tank should hold 1000 mB");

        helper.runAfterDelay(2, () -> {
            GeneratorBlockEntity gen = helper.getBlockEntity(pos);
            IFluidHandler fluidHandler = gen.getFluidHandler();
            helper.assertTrue(fluidHandler.getFluidInTank(0).getAmount() == 999,
                    "1 mB of lava should be consumed once burning starts, tank now " + fluidHandler.getFluidInTank(0).getAmount() + " mB");
            helper.assertTrue(gen.isBurning(), "Generator should burn liquid fuel");
            helper.assertTrue(Math.abs(gen.getBurnTicksTotal() - 2.5) < 1.0E-6,
                    "1 mB lava (20 raw ticks) x2 efficiency / 16 speed should total 2.5 burn ticks, got " + gen.getBurnTicksTotal());
            helper.assertTrue(gen.getEnergyStored() >= 800_000 && gen.getEnergyStored() <= 2_100_000,
                    "After 1-3 ticks at 800,000 FE/t expected 800,000-2,400,000 FE, got " + gen.getEnergyStored());
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void sixSidedCapabilities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos genPos = new BlockPos(1, 1, 1);
        BlockPos cellPos = new BlockPos(5, 1, 1);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(cellPos, ModBlocks.ENERGY_STORAGE.get());

        BlockPos absGen = helper.absolutePos(genPos);
        BlockPos absCell = helper.absolutePos(cellPos);

        for (Direction dir : Direction.values()) {
            helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, absGen, dir) != null,
                    "Generator energy capability missing on " + dir);
            helper.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, absGen, dir) != null,
                    "Generator item capability missing on " + dir);
            helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, absGen, dir) != null,
                    "Generator fluid capability missing on " + dir);
            helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, absCell, dir) != null,
                    "Energy storage energy capability missing on " + dir);
            helper.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, absCell, dir) != null,
                    "Energy storage item capability missing on " + dir);
        }

        // Generators default to output-only energy faces; cycle NORTH OUT -> NONE -> BOTH to allow input.
        GeneratorBlockEntity generatorEntity = helper.getBlockEntity(genPos);
        helper.assertTrue(generatorEntity.getSideMask(SideConfig.CHANNEL_ENERGY) == SideConfig.ALL_OUT_MASK,
                "Generator energy faces should default to output-only");
        int northButton = SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.NORTH);
        generatorEntity.handleSideButton(northButton);
        generatorEntity.handleSideButton(northButton);
        helper.assertTrue(SideConfig.getMode(generatorEntity.getSideMask(SideConfig.CHANNEL_ENERGY), Direction.NORTH) == SideConfig.MODE_BOTH,
                "Two cycles from OUT should reach BOTH");

        IEnergyStorage genNorth = level.getCapability(Capabilities.EnergyStorage.BLOCK, absGen, Direction.NORTH);
        helper.assertTrue(genNorth != null, "Generator north energy capability is null");
        helper.assertTrue(genNorth.receiveEnergy(1_234_567, false) == 1_234_567, "Generator should accept external FE on a BOTH face");
        helper.assertTrue(genNorth.getEnergyStored() == 1_234_567, "Generator should hold 1,234,567 FE");
        IEnergyStorage genSouth = level.getCapability(Capabilities.EnergyStorage.BLOCK, absGen, Direction.SOUTH);
        helper.assertTrue(genSouth != null && genSouth.extractEnergy(5_000_000, false) == 1_234_567,
                "Generator extraction must not be capped below its stored energy");
        helper.assertTrue(genNorth.getEnergyStored() == 0, "Generator should be empty after uncapped extraction");

        IItemHandler genItems = level.getCapability(Capabilities.ItemHandler.BLOCK, absGen, Direction.UP);
        helper.assertTrue(genItems != null && genItems.getSlots() == 3, "Generator automation view should expose 3 slots");
        ItemStack rejected = genItems == null ? ItemStack.EMPTY : genItems.insertItem(0, new ItemStack(Items.DIAMOND), false);
        helper.assertTrue(rejected.getCount() == 1, "Non-fuel item should be rejected by generator automation");

        IFluidHandler genFluid = level.getCapability(Capabilities.FluidHandler.BLOCK, absGen, Direction.EAST);
        helper.assertTrue(genFluid != null && genFluid.fill(new FluidStack(Fluids.LAVA, 500), FluidAction.EXECUTE) == 500,
                "Generator fluid capability should accept lava on side faces");

        IEnergyStorage cellNorth = level.getCapability(Capabilities.EnergyStorage.BLOCK, absCell, Direction.NORTH);
        helper.assertTrue(cellNorth != null, "Energy storage north capability is null");
        helper.assertTrue(cellNorth.getMaxEnergyStored() == 1_000_000_000, "Energy storage capacity should be 1,000,000,000 FE");
        helper.assertTrue(cellNorth.receiveEnergy(300_000_000, false) == 1_000_000,
                "Energy storage should limit each input transfer to 1,000,000 FE/t");
        helper.assertTrue(cellNorth.receiveEnergy(300_000_000, false) == 1_000_000, "Second input transfer failed");
        helper.assertTrue(cellNorth.getEnergyStored() == 2_000_000, "Energy storage should hold 2,000,000 FE");
        helper.assertTrue(cellNorth.extractEnergy(300_000_000, false) == 1_000_000,
                "Energy storage should limit each output transfer to 1,000,000 FE/t");
        helper.assertTrue(cellNorth.getEnergyStored() == 1_000_000, "Energy storage should hold 1,000,000 FE after extraction");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void automaticItemIO(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(2, 2, 2);
        BlockPos chestPos = new BlockPos(3, 2, 2);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(chestPos, Blocks.CHEST);

        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        ChestBlockEntity chest = helper.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Items.COAL, 3));
        chest.setItem(5, new ItemStack(Items.BUCKET, 2));
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_RESIDUE, new ItemStack(Items.BUCKET, 2));

        helper.runAfterDelay(5, () -> {
            GeneratorBlockEntity gen = helper.getBlockEntity(genPos);
            ChestBlockEntity c = helper.getBlockEntity(chestPos);
            helper.assertTrue(gen.isBurning(), "Auto I/O should pull coal from the adjacent chest and start burning");
            helper.assertTrue(c.getItem(0).getCount() == 2, "Chest should have 2 coal left after 1 was pulled, got " + c.getItem(0).getCount());
            helper.assertTrue(gen.getInventory().getStackInSlot(GeneratorBlockEntity.SLOT_RESIDUE).getCount() == 1,
                    "One of the two residue buckets should have been pushed out");
            int buckets = 0;
            for (int slot = 0; slot < c.getContainerSize(); slot++) {
                ItemStack stack = c.getItem(slot);
                if (stack.is(Items.BUCKET)) {
                    buckets += stack.getCount();
                }
            }
            helper.assertTrue(buckets == 3, "Chest should hold 2 original + 1 pushed bucket, got " + buckets);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void generatorPushesEnergyIntoStorage(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(2, 1, 2);
        BlockPos cellPos = new BlockPos(3, 1, 2);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(cellPos, ModBlocks.ENERGY_STORAGE.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0, new ItemStack(Items.COAL, 1));

        helper.runAfterDelay(5, () -> {
            GeneratorBlockEntity gen = helper.getBlockEntity(genPos);
            EnergyStorageBlockEntity cell = helper.getBlockEntity(cellPos);
            helper.assertTrue(gen.isBurning(), "Generator should be burning coal");
            helper.assertTrue(cell.getEnergyStored() >= 200_000 && cell.getEnergyStored() <= 300_000,
                    "Adjacent energy storage should receive about 5 ticks x 50,000 FE = 250,000 FE, got " + cell.getEnergyStored());
            helper.assertTrue(gen.getEnergyStored() <= 50_000,
                    "Generator auto-output should drain into the adjacent storage every tick, left " + gen.getEnergyStored());
            helper.assertTrue(helper.getBlockState(cellPos).getValue(com.mytime.block.EnergyStorageBlock.LIT),
                    "Energy storage should switch to its active (lit) state when holding energy");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------------
    // Wind turbines
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void windTurbineOutput(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.WIND_TURBINE_T2.get());
        WindTurbineBlockEntity turbine = helper.getBlockEntity(pos);

        helper.runAfterDelay(2, () -> {
            WindTurbineBlockEntity wind = helper.getBlockEntity(pos);
            double expectedFactor = WindTurbineBlockEntity.computeWindFactor(helper.getLevel(), helper.absolutePos(pos));
            helper.assertTrue(expectedFactor > 0.0D, "Open-sky test turbine should see the sky");
            helper.assertTrue(wind.isSkyVisible(), "Sky visibility must be tracked");
            helper.assertTrue(Math.abs(wind.getWindFactor() - expectedFactor) < 1.0E-6,
                    "Wind factor should match computeWindFactor, expected " + expectedFactor + " got " + wind.getWindFactor());
            double expectedRate = 50_000.0D * expectedFactor;
            helper.assertTrue(Math.abs(wind.getGenerationRateExact() - expectedRate) < 1.0E-6,
                    "Tier 2 base 50,000 FE/t x wind " + expectedFactor + " should be " + expectedRate + ", got " + wind.getGenerationRateExact());
            helper.assertTrue(wind.getCapacity() == 10_000_000L, "Tier 2 wind capacity should equal Tier 2 generator capacity");
            helper.assertTrue(helper.getBlockState(pos).getValue(com.mytime.block.WindTurbineBlock.LIT),
                    "Wind turbine should light up while generating");
            helper.assertTrue(wind.getEnergyStored() >= 0, "Energy must be non-negative");
        });

        helper.runAfterDelay(12, () -> {
            WindTurbineBlockEntity wind = helper.getBlockEntity(pos);
            double expectedFactor = WindTurbineBlockEntity.computeWindFactor(helper.getLevel(), helper.absolutePos(pos));
            double expectedRate = 50_000.0D * expectedFactor;
            helper.assertTrue(Math.abs(wind.getEnergyStored() - expectedRate * 12.0D) <= expectedRate * 2.0D + 10_000,
                    "After 12 ticks wind turbine should hold about " + (expectedRate * 12) + " FE, got " + wind.getEnergyStored());
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void windTurbineUpgradesAndBlockedSky(GameTestHelper helper) {
        BlockPos openPos = new BlockPos(1, 1, 1);
        BlockPos blockedPos = new BlockPos(6, 1, 6);
        BlockPos roofGapPos = new BlockPos(1, 1, 6);
        helper.setBlock(openPos, ModBlocks.WIND_TURBINE_T1.get());
        helper.setBlock(blockedPos, ModBlocks.WIND_TURBINE_T1.get());
        helper.setBlock(roofGapPos, ModBlocks.WIND_TURBINE_T1.get());
        // A roof two blocks above leaves one free block above the turbine: wind must still work (top occlusion ignored).
        helper.setBlock(roofGapPos.above(2), Blocks.STONE);
        // Cover everything above the second turbine so the sky is blocked.
        for (int dy = 1; dy <= 3; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(blockedPos.offset(dx, dy, dz), Blocks.STONE);
                }
            }
        }

        WindTurbineBlockEntity turbine = helper.getBlockEntity(openPos);
        setStack(turbine, 0, ModItems.EFFICIENCY_UPGRADE.get(), 2);
        setStack(turbine, 1, ModItems.SPEED_UPGRADE.get(), 1);
        helper.assertTrue(turbine.totalUpgrades() == 3, "2 efficiency + 1 speed = 3 upgrades");
        helper.assertTrue(turbine.getSpeedMultiplier() == 8.0D, "3 upgrades -> speed x8");
        helper.assertTrue(Math.abs(turbine.getEfficiencyMultiplier() - 1.5) < 1.0E-6, "2 efficiency -> x1.5");

        helper.runAfterDelay(2, () -> {
            WindTurbineBlockEntity open = helper.getBlockEntity(openPos);
            WindTurbineBlockEntity blocked = helper.getBlockEntity(blockedPos);
            double factor = WindTurbineBlockEntity.computeWindFactor(helper.getLevel(), helper.absolutePos(openPos));
            double expectedRate = 25_000.0D * factor * 1.5D * 8.0D;
            helper.assertTrue(Math.abs(open.getGenerationRateExact() - expectedRate) < 1.0E-6,
                    "Upgraded turbine rate should be " + expectedRate + ", got " + open.getGenerationRateExact());
            WindTurbineBlockEntity roofGap = helper.getBlockEntity(roofGapPos);
            helper.assertTrue(WindTurbineBlockEntity.hasOpenSky(helper.getLevel(), helper.absolutePos(roofGapPos)),
                    "A turbine with one free block directly above must work even if a roof is two blocks above");
            helper.assertTrue(roofGap.isSkyVisible(), "Turbine with one free block above must see open sky");
            helper.assertTrue(roofGap.getGenerationRateExact() > 0.0D,
                    "Turbine with one free block above must generate power despite higher roof blocks");
            helper.assertFalse(blocked.isSkyVisible(), "Roofed turbine should not see the sky");
            helper.assertTrue(blocked.getWindFactor() == 0.0D, "Blocked turbine wind factor must be 0");
            helper.assertTrue(blocked.getGenerationRateExact() == 0.0D, "Blocked turbine must produce nothing");
            helper.assertFalse(helper.getBlockState(blockedPos).getValue(com.mytime.block.WindTurbineBlock.LIT),
                    "Blocked turbine must not be lit");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void windTurbineUpgradeSequence(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, ModBlocks.WIND_TURBINE_T1.get());
        WindTurbineBlockEntity turbine = helper.getBlockEntity(pos);
        setStack(turbine, 0, ModItems.CAPACITY_UPGRADE.get(), 2);
        setStack(turbine, 1, ModItems.EFFICIENCY_UPGRADE.get(), 4);
        turbine.getEnergyStorage().receiveEnergy(1_000_000, false);

        helper.assertFalse(turbine.upgradeToTier(3), "Must not skip tiers");
        helper.assertTrue(turbine.upgradeToTier(2), "Wind T1 -> T2 failed");
        WindTurbineBlockEntity upgraded = helper.getBlockEntity(pos);
        helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.WIND_TURBINE_T2.get()), "Block should be wind Tier 2");
        helper.assertTrue(upgraded.getEnergyStored() == 1_000_000, "Energy must be preserved");
        helper.assertTrue(upgraded.upgradeCount(UpgradeType.CAPACITY) == 2 && upgraded.upgradeCount(UpgradeType.EFFICIENCY) == 4,
                "Upgrades must be preserved");
        helper.assertTrue(upgraded.getCapacity() == 15_000_000L,
                "Wind T2 (10M) + 2 capacity (+25% each) = 15M, got " + upgraded.getCapacity());
        for (int target = 3; target <= 5; target++) {
            WindTurbineBlockEntity current = helper.getBlockEntity(pos);
            helper.assertTrue(current.upgradeToTier(target), "Wind turbine upgrade to Tier " + target + " failed");
            helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.windTurbine(target).get()),
                    "Wind turbine block should be Tier " + target);
        }
        WindTurbineBlockEntity tier5 = helper.getBlockEntity(pos);
        helper.assertTrue(tier5.getTier() == 5 && tier5.upgradeCount(UpgradeType.CAPACITY) == 2
                        && tier5.getEnergyStored() == 1_000_000,
                "Tier 5 wind turbine should keep its energy and upgrades");
        helper.assertFalse(tier5.upgradeToTier(6), "No Tier 6");
        helper.succeed();
    }

    // ---------------------------------------------------------------------
    // Energy storage
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void storageTierTable(GameTestHelper helper) {
        Block[] blocks = {
                ModBlocks.ENERGY_STORAGE.get(), ModBlocks.ENERGY_STORAGE_T2.get(), ModBlocks.ENERGY_STORAGE_T3.get(),
                ModBlocks.ENERGY_STORAGE_T4.get(), ModBlocks.ENERGY_STORAGE_T5.get()
        };
        long[] capacities = {1_000_000_000L, 2_000_000_000L, 4_000_000_000L, 8_000_000_000L, 16_000_000_000L};
        long[] transfers = {1_000_000L, 2_000_000L, 4_000_000L, 8_000_000L, 16_000_000L};
        long[] chargeRates = {100_000L, 200_000L, 400_000L, 800_000L, 1_600_000L};

        for (int i = 0; i < 5; i++) {
            // Keep the five test blocks non-adjacent so they do not auto-link into one network.
            BlockPos pos = new BlockPos(1 + (i % 3) * 3, 1, 1 + (i / 3) * 4);
            helper.setBlock(pos, blocks[i]);
            EnergyStorageBlockEntity cell = helper.getBlockEntity(pos);
            helper.assertTrue(cell.getTier() == i + 1, "Storage tier mismatch at " + i);
            helper.assertTrue(cell.ownCapacity() == capacities[i], "Tier " + (i + 1) + " capacity mismatch: " + cell.ownCapacity());
            helper.assertTrue(cell.getTransferLimit() == transfers[i], "Tier " + (i + 1) + " transfer mismatch: " + cell.getTransferLimit());
            helper.assertTrue(cell.getChargeRatePerSlot() == chargeRates[i], "Tier " + (i + 1) + " charge rate mismatch");
            helper.assertTrue(cell.getInventory().getSlots() == EnergyStorageBlockEntity.SLOT_COUNT,
                    "Storage should expose 6 charge + 32 upgrade slots");
            helper.assertTrue(cell.getLinkedCount() == 1, "Isolated storage has a network of 1");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void storageUpgradesStacking(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.ENERGY_STORAGE.get());
        EnergyStorageBlockEntity cell = helper.getBlockEntity(pos);

        ItemStack leftover = cell.getInventory().insertItem(EnergyStorageBlockEntity.UPGRADE_START,
                new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 4), false);
        helper.assertTrue(leftover.isEmpty(), "4 capacity upgrades should fit in one slot");
        helper.assertTrue(cell.ownCapacity() == 2_000_000_000L, "T1 + 4 capacity = 1B + 4x250M = 2B, got " + cell.ownCapacity());

        // Only capacity and speed upgrades are accepted by the storage.
        ItemStack rejected = cell.getInventory().insertItem(EnergyStorageBlockEntity.UPGRADE_START + 1,
                new ItemStack(ModItems.EFFICIENCY_UPGRADE.get(), 1), false);
        helper.assertTrue(rejected.getCount() == 1, "Storage must reject efficiency upgrades");
        ItemStack ioRejected = cell.getInventory().insertItem(EnergyStorageBlockEntity.UPGRADE_START + 1,
                new ItemStack(ModItems.IO_UPGRADE.get(), 1), false);
        helper.assertTrue(ioRejected.getCount() == 1, "Storage must reject I/O upgrades");

        setStack(cell, 1, ModItems.SPEED_UPGRADE.get(), 2);
        helper.assertTrue(cell.totalUpgrades() == 6, "4 capacity + 2 speed = 6 upgrades");
        helper.assertTrue(cell.getSpeedMultiplier() == 64.0D, "6 upgrades -> speed x64");
        helper.assertTrue(cell.getTransferLimit() == 64_000_000L, "Transfer 1M x 64 = 64M, got " + cell.getTransferLimit());
        helper.assertTrue(cell.getChargeRatePerSlot() == 6_400_000L, "Charge 100K x 64 = 6.4M, got " + cell.getChargeRatePerSlot());

        // T1 -> T2 keeps upgrades and energy, capacity recalculates on the new tier base.
        // Transfer is 1M x 64 = 64M per call, so fill in 64M steps up to exactly 1B.
        for (int i = 0; i < 15; i++) {
            cell.getEnergyStorage().receiveEnergy(64_000_000, false);
        }
        cell.getEnergyStorage().receiveEnergy(40_000_000, false);
        helper.assertTrue(cell.getOwnEnergy() == 1_000_000_000L, "Storage should be filled to 1B, got " + cell.getOwnEnergy());
        helper.assertTrue(cell.upgradeToTier(2), "Storage T1 -> T2 failed");
        EnergyStorageBlockEntity upgraded = helper.getBlockEntity(pos);
        helper.assertTrue(upgraded.getTier() == 2, "Storage should be Tier 2");
        helper.assertTrue(upgraded.getOwnEnergy() == 1_000_000_000L, "Energy must be preserved across storage tier upgrade");
        helper.assertTrue(upgraded.upgradeCount(UpgradeType.CAPACITY) == 4, "Capacity upgrades must survive");
        helper.assertTrue(upgraded.ownCapacity() == 4_000_000_000L,
                "T2 2B + 4x500M = 4B, got " + upgraded.ownCapacity());
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void storageLinkingPoolsCapacity(GameTestHelper helper) {
        BlockPos a = new BlockPos(2, 1, 2);
        BlockPos b = new BlockPos(3, 1, 2);
        BlockPos c = new BlockPos(4, 1, 2);
        helper.setBlock(a, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(b, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(c, ModBlocks.ENERGY_STORAGE_T2.get());
        EnergyStorageBlockEntity cellA = helper.getBlockEntity(a);
        EnergyStorageBlockEntity cellB = helper.getBlockEntity(b);
        EnergyStorageBlockEntity cellC = helper.getBlockEntity(c);

        helper.assertTrue(cellA.getLinkedCount() == 3, "Three adjacent storages should link, got " + cellA.getLinkedCount());
        helper.assertTrue(cellB.getLinkedCount() == 3 && cellC.getLinkedCount() == 3, "All members should report 3 linked");
        helper.assertTrue(cellA.networkCapacity() == 4_000_000_000L,
                "1B + 1B + 2B = 4B pooled capacity, got " + cellA.networkCapacity());

        IEnergyStorage cap = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(a), Direction.UP);
        helper.assertTrue(cap != null, "Storage capability missing");
        helper.assertTrue(cap.getMaxEnergyStored() == Integer.MAX_VALUE,
                "4B pooled capacity is clamped to int max for the int-based capability view, got " + cap.getMaxEnergyStored());
        // Fill network: each call is limited by the per-block transfer limit, total 4B.
        long accepted = 0;
        for (int i = 0; i < 4000; i++) {
            int got = cap.receiveEnergy(1_000_000, false);
            if (got <= 0) {
                break;
            }
            accepted += got;
        }
        helper.assertTrue(accepted == 4_000_000_000L, "Linked network should accept 4B FE in total, accepted " + accepted);
        helper.assertTrue(cellA.networkEnergy() == 4_000_000_000L, "Network energy should be 4B");
        helper.assertTrue(cellA.getEnergyStored() == 4_000_000_000L && cellC.getEnergyStored() == 4_000_000_000L,
                "Every member should see the pooled energy through the menu view");
        long extracted = 0;
        for (int i = 0; i < 4000; i++) {
            int got = cap.extractEnergy(1_000_000, false);
            if (got <= 0) {
                break;
            }
            extracted += got;
        }
        helper.assertTrue(extracted == 4_000_000_000L, "Linked network should release 4B FE, extracted " + extracted);
        helper.assertTrue(cellA.networkEnergy() == 0L, "Network should be empty after draining");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void storageSplitKeepsEnergy(GameTestHelper helper) {
        BlockPos a = new BlockPos(2, 1, 2);
        BlockPos b = new BlockPos(3, 1, 2);
        helper.setBlock(a, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(b, ModBlocks.ENERGY_STORAGE.get());
        EnergyStorageBlockEntity cellA = helper.getBlockEntity(a);
        EnergyStorageBlockEntity cellB = helper.getBlockEntity(b);
        helper.assertTrue(cellA.getLinkedCount() == 2, "Two storages should link");

        // Put 500M FE into the second block specifically.
        IEnergyStorage capB = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(b), Direction.UP);
        for (int i = 0; i < 500; i++) {
            capB.receiveEnergy(1_000_000, false);
        }
        helper.assertTrue(cellB.networkEnergy() == 500_000_000L, "Network energy should be 500M, got " + cellB.networkEnergy());

        // Break block B: its energy must be handed to A instead of vanishing.
        helper.setBlock(b, Blocks.AIR);
        EnergyStorageBlockEntity remaining = helper.getBlockEntity(a);
        helper.assertTrue(remaining.getLinkedCount() == 1, "Remaining storage should now be alone");
        helper.assertTrue(remaining.getOwnEnergy() == 500_000_000L,
                "Energy of the removed block must be redistributed to the remaining block, got " + remaining.getOwnEnergy());
        helper.succeed();
    }

    // ---------------------------------------------------------------------
    // Side configuration (Mekanism-style)
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void sideConfigControlsCapabilities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos genPos = new BlockPos(1, 1, 1);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        helper.assertTrue(generator.getSideMask(SideConfig.CHANNEL_ENERGY) == SideConfig.ALL_OUT_MASK,
                "Generators should default to output-only energy faces");
        helper.assertTrue(generator.getSideMask(SideConfig.CHANNEL_ITEM) == SideConfig.ALL_BOTH_MASK
                        && generator.getSideMask(SideConfig.CHANNEL_FLUID) == SideConfig.ALL_BOTH_MASK,
                "Item and fluid faces should default to BOTH");

        // Energy channel, NORTH: OUT -> NONE -> BOTH -> IN -> OUT ...
        int energyNorthButton = SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.NORTH);
        IEnergyStorage north = generator.getEnergyStorage(Direction.NORTH);
        helper.assertTrue(!north.canReceive() && north.canExtract(), "Default OUT face flags");
        helper.assertTrue(north.receiveEnergy(1_000, true) == 0, "OUT face must not accept energy by default");

        helper.assertTrue(generator.handleSideButton(energyNorthButton), "Energy north button should be handled");
        helper.assertTrue(SideConfig.getMode(generator.getSideMask(SideConfig.CHANNEL_ENERGY), Direction.NORTH) == SideConfig.MODE_NONE,
                "OUT should cycle to NONE");
        helper.assertTrue(north.receiveEnergy(1_000, true) == 0 && north.extractEnergy(1_000, true) == 0,
                "NONE face must block both directions");

        helper.assertTrue(generator.handleSideButton(energyNorthButton), "NONE -> BOTH");
        helper.assertTrue(SideConfig.getMode(generator.getSideMask(SideConfig.CHANNEL_ENERGY), Direction.NORTH) == SideConfig.MODE_BOTH,
                "NONE should cycle to BOTH");
        helper.assertTrue(north.receiveEnergy(1_000, true) == 1_000, "BOTH face accepts energy");
        generator.getEnergyStorage().receiveEnergy(10_000, false);
        helper.assertTrue(north.extractEnergy(1_000, true) == 1_000, "BOTH face outputs energy");

        helper.assertTrue(generator.handleSideButton(energyNorthButton), "BOTH -> IN");
        helper.assertTrue(SideConfig.getMode(generator.getSideMask(SideConfig.CHANNEL_ENERGY), Direction.NORTH) == SideConfig.MODE_IN,
                "BOTH should cycle to IN");
        helper.assertTrue(north.receiveEnergy(1_000, true) == 1_000, "IN face must accept energy");
        helper.assertTrue(north.extractEnergy(1_000, true) == 0, "IN face must not output energy");
        helper.assertTrue(north.canReceive() && !north.canExtract(), "IN face capability flags");

        helper.assertTrue(generator.handleSideButton(energyNorthButton), "IN -> OUT");
        helper.assertTrue(SideConfig.getMode(generator.getSideMask(SideConfig.CHANNEL_ENERGY), Direction.NORTH) == SideConfig.MODE_OUT,
                "IN should cycle to OUT");
        helper.assertTrue(north.receiveEnergy(1_000, true) == 0, "OUT face must not accept energy");
        helper.assertTrue(north.extractEnergy(1_000, false) == 1_000, "OUT face must output energy");

        // Item channel, UP: BOTH -> IN (no residue extraction), then IN -> OUT (no fuel insertion)
        int itemUpButton = SideConfig.buttonId(SideConfig.CHANNEL_ITEM, Direction.UP);
        generator.handleSideButton(itemUpButton);
        IItemHandler upItems = generator.getAutomationItemHandler(Direction.UP);
        helper.assertTrue(upItems.insertItem(0, new ItemStack(Items.COAL), true).isEmpty(), "IN face accepts fuel");
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_RESIDUE, new ItemStack(Items.BUCKET, 1));
        helper.assertTrue(upItems.extractItem(2, 1, true).isEmpty(), "IN face must not extract residue");
        generator.handleSideButton(itemUpButton);
        helper.assertTrue(upItems.insertItem(0, new ItemStack(Items.COAL), true).getCount() == 1, "OUT face must reject fuel");
        helper.assertTrue(upItems.extractItem(2, 1, true).getCount() == 1, "OUT face may extract residue");

        // Fluid channel, EAST: BOTH -> IN (accept, no drain)
        int fluidEastButton = SideConfig.buttonId(SideConfig.CHANNEL_FLUID, Direction.EAST);
        generator.handleSideButton(fluidEastButton);
        IFluidHandler eastFluid = generator.getFluidHandler(Direction.EAST);
        helper.assertTrue(eastFluid.fill(new FluidStack(Fluids.LAVA, 100), FluidAction.EXECUTE) == 100, "IN face accepts fluid");
        helper.assertTrue(eastFluid.drain(100, FluidAction.SIMULATE).isEmpty(), "IN face must not drain fluid");

        // Storage exposes energy + item channels and obeys them as well.
        BlockPos cellPos = new BlockPos(6, 1, 6);
        helper.setBlock(cellPos, ModBlocks.ENERGY_STORAGE.get());
        EnergyStorageBlockEntity cell = helper.getBlockEntity(cellPos);
        helper.assertTrue(cell.handleSideButton(SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.WEST)), "Storage side button");
        helper.assertTrue(SideConfig.getMode(cell.getSideMask(SideConfig.CHANNEL_ENERGY), Direction.WEST) == SideConfig.MODE_IN,
                "Storage energy west should be IN");
        IEnergyStorage west = cell.getEnergyStorage(Direction.WEST);
        helper.assertTrue(west.receiveEnergy(1_000, true) == 1_000 && west.extractEnergy(1_000, true) == 0,
                "Storage IN face must accept but not output");
        helper.assertTrue(cell.handleSideButton(SideConfig.buttonId(SideConfig.CHANNEL_ITEM, Direction.DOWN)), "Storage item button");
        helper.assertTrue(!cell.getItemHandler(Direction.DOWN).isItemValid(0, new ItemStack(Items.DIAMOND)),
                "Storage item channel is still honored for input checks");
        helper.succeed();
    }

    // ---------------------------------------------------------------------
    // Menus (GUI behaviour)
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void menuUpgradeClickTakesEffect(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(1, 1, 1);
        BlockPos cellPos = new BlockPos(5, 1, 1);
        BlockPos windPos = new BlockPos(2, 1, 5);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(cellPos, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(windPos, ModBlocks.WIND_TURBINE_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        EnergyStorageBlockEntity cell = helper.getBlockEntity(cellPos);
        WindTurbineBlockEntity turbine = helper.getBlockEntity(windPos);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        GeneratorMenu generatorMenu = new GeneratorMenu(0, player.getInventory(), generator);
        helper.assertFalse(generatorMenu.slots.get(0).mayPlace(new ItemStack(Items.DIAMOND)), "Fuel slot must reject non-fuel");
        helper.assertTrue(generatorMenu.slots.get(0).mayPlace(new ItemStack(Items.COAL)), "Fuel slot must accept coal");
        helper.assertFalse(generatorMenu.slots.get(2).mayPlace(new ItemStack(Items.COAL)), "Residue slot must reject insertion");
        helper.assertTrue(generatorMenu.slots.get(3).mayPlace(new ItemStack(ModItems.CAPACITY_UPGRADE.get())),
                "Upgrade slot must accept upgrades");
        helper.assertFalse(generatorMenu.slots.get(3).mayPlace(new ItemStack(Items.COAL)), "Upgrade slot must reject coal");
        helper.assertTrue(generatorMenu.slots.get(3).getMaxStackSize() == 32, "Upgrade slot must stack up to 32");
        helper.assertTrue(generatorMenu.clickMenuButton(player, 0), "Auto I/O button action should be handled");
        helper.assertFalse(generator.isAutoIO(), "Auto I/O should toggle off");

        // Regression test: clicking an upgrade stack into the GUI slot must take effect right away.
        clickStackIntoSlot(player, generatorMenu, 3, new ItemStack(ModItems.SPEED_UPGRADE.get(), 1));
        clickStackIntoSlot(player, generatorMenu, 4, new ItemStack(ModItems.EFFICIENCY_UPGRADE.get(), 2));
        helper.assertTrue(generator.totalUpgrades() == 3, "Clicking upgrades in must raise the count to 3, got " + generator.totalUpgrades());
        helper.assertTrue(generator.getSpeedMultiplier() == 8.0D, "Upgrades placed via GUI must double speed per upgrade");
        helper.assertTrue(generator.getCapacity() == 5_000_000L, "No capacity upgrades were placed");

        clickStackIntoSlot(player, generatorMenu, 5, new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 4));
        helper.assertTrue(generator.getCapacity() == 10_000_000L,
                "4 capacity upgrades clicked in should raise capacity to 10M, got " + generator.getCapacity());
        helper.assertTrue(generatorMenu.getCapacity() == 10_000_000L, "Menu view must see the updated capacity immediately");
        helper.assertTrue(generatorMenu.getTotalUpgrades() == 7 && generatorMenu.getSpeedUpgrades() == 1
                        && generatorMenu.getEfficiencyUpgrades() == 2 && generatorMenu.getCapacityUpgrades() == 4,
                "Menu upgrade counters must match the inserted stacks");

        // Menu click on the side-config panel toggles the mask and the menu view follows.
        int button = SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.DOWN);
        helper.assertTrue(generatorMenu.clickMenuButton(player, button), "Side config button should be handled by the menu");
        helper.assertTrue(generatorMenu.getSideMask(SideConfig.CHANNEL_ENERGY) == SideConfig.withMode(SideConfig.ALL_OUT_MASK, Direction.DOWN, SideConfig.MODE_NONE),
                "Menu side mask should reflect the OUT -> NONE click");

        EnergyStorageMenu cellMenu = new EnergyStorageMenu(0, player.getInventory(), cell);
        helper.assertTrue(cellMenu.slots.size() == EnergyStorageBlockEntity.SLOT_COUNT + 36,
                "Storage menu should contain 38 machine slots + 36 player slots, got " + cellMenu.slots.size());
        helper.assertFalse(cellMenu.slots.get(0).mayPlace(new ItemStack(Items.DIAMOND)), "Charging slot must reject non-chargeable items");
        helper.assertFalse(EnergyStorageBlockEntity.isChargeable(new ItemStack(Items.DIAMOND)), "Diamond is not chargeable");
        helper.assertTrue(cellMenu.slots.get(EnergyStorageBlockEntity.UPGRADE_START).mayPlace(new ItemStack(ModItems.CAPACITY_UPGRADE.get())),
                "Storage upgrade slot accepts capacity upgrades");
        helper.assertFalse(cellMenu.slots.get(EnergyStorageBlockEntity.UPGRADE_START).mayPlace(new ItemStack(ModItems.EFFICIENCY_UPGRADE.get())),
                "Storage upgrade slot rejects efficiency upgrades");
        cellMenu.setCarried(new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 3));
        cellMenu.clicked(EnergyStorageBlockEntity.UPGRADE_START, 0, ClickType.PICKUP, player);
        helper.assertTrue(cell.totalUpgrades() == 3, "Storage GUI click should install 3 capacity upgrades, got " + cell.totalUpgrades());
        helper.assertTrue(cell.ownCapacity() == 1_750_000_000L, "T1 + 3x250M = 1.75B, got " + cell.ownCapacity());

        WindTurbineMenu windMenu = new WindTurbineMenu(0, player.getInventory(), turbine);
        helper.assertTrue(windMenu.slots.size() == WindTurbineBlockEntity.SLOT_COUNT + 36,
                "Wind menu should contain 32 machine slots + 36 player slots");
        windMenu.setCarried(new ItemStack(ModItems.SPEED_UPGRADE.get(), 2));
        windMenu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(turbine.totalUpgrades() == 2 && turbine.getSpeedMultiplier() == 4.0D,
                "Wind turbine GUI click should install 2 speed upgrades and give x4 speed");
        helper.assertTrue(windMenu.getTotalUpgrades() == 2, "Wind menu must report the new upgrade count");

        // Solar panel menu behaves like the other machines (slots, upgrade click, side config button).
        BlockPos solarPos = new BlockPos(4, 1, 5);
        helper.setBlock(solarPos, ModBlocks.SOLAR_PANEL_T1.get());
        SolarPanelBlockEntity solar = helper.getBlockEntity(solarPos);
        SolarPanelMenu solarMenu = new SolarPanelMenu(0, player.getInventory(), solar);
        helper.assertTrue(solarMenu.slots.size() == SolarPanelBlockEntity.SLOT_COUNT + 36,
                "Solar menu should contain 32 machine slots + 36 player slots");
        solarMenu.setCarried(new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 2));
        solarMenu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(solar.totalUpgrades() == 2 && solar.getCapacity() == 7_500_000L,
                "Solar GUI click should install 2 capacity upgrades (5M + 2x1.25M = 7.5M), got " + solar.getCapacity());
        solarMenu.setCarried(new ItemStack(ModItems.SPEED_UPGRADE.get(), 1));
        solarMenu.clicked(1, 0, ClickType.PICKUP, player);
        helper.assertTrue(solar.totalUpgrades() == 3 && solar.getSpeedMultiplier() == 8.0D,
                "Solar GUI click should install 1 more speed upgrade -> 3 upgrades x8 speed");
        int solarButton = SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.NORTH);
        helper.assertTrue(solarMenu.clickMenuButton(player, solarButton), "Solar side config button should be handled");
        helper.assertTrue(solarMenu.getSideMask(SideConfig.CHANNEL_ENERGY)
                        == SideConfig.withMode(SideConfig.ALL_OUT_MASK, Direction.NORTH, SideConfig.MODE_NONE),
                "Solar side mask should reflect the OUT -> NONE click");
        helper.succeed();
    }

    // ---------------------------------------------------------------------
    // Solar panels
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100, batch = "solar_day")
    public static void solarPanelTierTableAndOutput(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);

        Block[] blocks = {
                ModBlocks.SOLAR_PANEL_T1.get(), ModBlocks.SOLAR_PANEL_T2.get(), ModBlocks.SOLAR_PANEL_T3.get(),
                ModBlocks.SOLAR_PANEL_T4.get(), ModBlocks.SOLAR_PANEL_T5.get()
        };
        long[] capacities = {5_000_000L, 10_000_000L, 20_000_000L, 40_000_000L, 80_000_000L};
        long[] baseRates = {10_000L, 20_000L, 40_000L, 80_000L, 160_000L};

        for (int i = 0; i < 5; i++) {
            BlockPos pos = new BlockPos(1 + i * 2, 1, 1);
            helper.setBlock(pos, blocks[i]);
            SolarPanelBlockEntity panel = helper.getBlockEntity(pos);
            helper.assertTrue(panel.getTier() == i + 1, "Solar tier mismatch at index " + i);
            helper.assertTrue(panel.getCapacity() == capacities[i],
                    "Solar Tier " + (i + 1) + " capacity expected " + capacities[i] + ", got " + panel.getCapacity());
            helper.assertTrue(panel.getGeneratorTier().solarBasePerTick() == baseRates[i],
                    "Solar Tier " + (i + 1) + " base rate expected " + baseRates[i] + ", got " + panel.getGeneratorTier().solarBasePerTick());
        }

        BlockPos checkPos = new BlockPos(1, 1, 1);
        helper.runAfterDelay(2, () -> {
            SolarPanelBlockEntity panel = helper.getBlockEntity(checkPos);
            double expectedFactor = SolarPanelBlockEntity.computeSunFactor(level, helper.absolutePos(checkPos));
            helper.assertTrue(expectedFactor > 0.9D, "Noon clear-sky sun factor should be near 1.0, got " + expectedFactor);
            helper.assertTrue(panel.isSkyVisible() && panel.isDaytime(), "Noon panel should see the sky and daytime");
            helper.assertTrue(Math.abs(panel.getSunFactor() - expectedFactor) < 0.03D,
                    "Tracked sun factor should match computeSunFactor (" + expectedFactor + "), got " + panel.getSunFactor());
            double expectedRate = 10_000.0D * panel.getSunFactor();
            helper.assertTrue(Math.abs(panel.getGenerationRateExact() - expectedRate) < 1.0D,
                    "Solar T1 rate should be 10,000 x sun factor = " + expectedRate + ", got " + panel.getGenerationRateExact());
            helper.assertTrue(helper.getBlockState(checkPos).getValue(SolarPanelBlock.LIT), "Solar panel should light up while generating");
        });

        helper.runAfterDelay(10, () -> {
            SolarPanelBlockEntity panel = helper.getBlockEntity(checkPos);
            helper.assertTrue(panel.getEnergyStored() > 0L, "Solar panel should have generated some FE by noon");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100, batch = "solar_night")
    public static void solarPanelStopsAtNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(18000);

        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.SOLAR_PANEL_T1.get());
        helper.runAfterDelay(3, () -> {
            SolarPanelBlockEntity panel = helper.getBlockEntity(pos);
            helper.assertFalse(panel.isDaytime(), "Midnight must not count as daytime");
            helper.assertTrue(panel.getSunFactor() == 0.0D, "Night sun factor must be 0, got " + panel.getSunFactor());
            helper.assertTrue(panel.getGenerationRateExact() == 0.0D, "Solar panel must produce nothing at night");
            helper.assertFalse(helper.getBlockState(pos).getValue(SolarPanelBlock.LIT), "Solar panel must be unlit at night");
            helper.assertTrue(panel.getEnergyStored() == 0L, "No FE should be generated at night, got " + panel.getEnergyStored());
            level.setDayTime(6000);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100, batch = "solar_day")
    public static void solarPanelUpgradesAndBlockedSky(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);

        BlockPos openPos = new BlockPos(1, 1, 1);
        BlockPos blockedPos = new BlockPos(6, 1, 6);
        helper.setBlock(openPos, ModBlocks.SOLAR_PANEL_T1.get());
        helper.setBlock(blockedPos, ModBlocks.SOLAR_PANEL_T1.get());
        for (int dy = 1; dy <= 3; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(blockedPos.offset(dx, dy, dz), Blocks.STONE);
                }
            }
        }

        SolarPanelBlockEntity panel = helper.getBlockEntity(openPos);
        setStack(panel, 0, ModItems.EFFICIENCY_UPGRADE.get(), 2);
        setStack(panel, 1, ModItems.SPEED_UPGRADE.get(), 1);
        helper.assertTrue(panel.totalUpgrades() == 3, "2 efficiency + 1 speed = 3 upgrades");
        helper.assertTrue(panel.getSpeedMultiplier() == 8.0D, "3 upgrades -> speed x8");
        helper.assertTrue(Math.abs(panel.getEfficiencyMultiplier() - 1.5D) < 1.0E-6, "2 efficiency -> x1.5");

        helper.runAfterDelay(2, () -> {
            SolarPanelBlockEntity open = helper.getBlockEntity(openPos);
            SolarPanelBlockEntity blocked = helper.getBlockEntity(blockedPos);
            double factor = SolarPanelBlockEntity.computeSunFactor(level, helper.absolutePos(openPos));
            double expectedRate = 10_000.0D * factor * 1.5D * 8.0D;
            helper.assertTrue(Math.abs(open.getGenerationRateExact() - expectedRate) < 2.0D,
                    "Upgraded solar rate should be " + expectedRate + ", got " + open.getGenerationRateExact());
            helper.assertFalse(blocked.isSkyVisible(), "Roofed solar panel should not see the sky");
            helper.assertTrue(blocked.getSunFactor() == 0.0D, "Blocked solar panel sun factor must be 0");
            helper.assertTrue(blocked.getGenerationRateExact() == 0.0D, "Blocked solar panel must produce nothing");
            helper.assertFalse(helper.getBlockState(blockedPos).getValue(SolarPanelBlock.LIT), "Blocked solar panel must not be lit");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100, batch = "solar_day")
    public static void solarPanelUpgradeSequence(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);

        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, ModBlocks.SOLAR_PANEL_T1.get());
        SolarPanelBlockEntity panel = helper.getBlockEntity(pos);
        setStack(panel, 0, ModItems.CAPACITY_UPGRADE.get(), 2);
        setStack(panel, 1, ModItems.EFFICIENCY_UPGRADE.get(), 4);
        panel.getEnergyStorage().receiveEnergy(1_000_000, false);

        helper.assertFalse(panel.upgradeToTier(3), "Must not skip tiers");
        helper.assertTrue(panel.upgradeToTier(2), "Solar T1 -> T2 failed");
        SolarPanelBlockEntity upgraded = helper.getBlockEntity(pos);
        helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.SOLAR_PANEL_T2.get()), "Block should be solar Tier 2");
        helper.assertTrue(upgraded.getEnergyStored() == 1_000_000, "Energy must be preserved");
        helper.assertTrue(upgraded.upgradeCount(UpgradeType.CAPACITY) == 2 && upgraded.upgradeCount(UpgradeType.EFFICIENCY) == 4,
                "Upgrades must be preserved");
        helper.assertTrue(upgraded.getCapacity() == 15_000_000L,
                "Solar T2 (10M) + 2 capacity (+25% each) = 15M, got " + upgraded.getCapacity());
        for (int target = 3; target <= 5; target++) {
            SolarPanelBlockEntity current = helper.getBlockEntity(pos);
            helper.assertTrue(current.upgradeToTier(target), "Solar upgrade to Tier " + target + " failed");
            helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.solarPanel(target).get()), "Solar block should be Tier " + target);
        }
        SolarPanelBlockEntity tier5 = helper.getBlockEntity(pos);
        helper.assertTrue(tier5.getTier() == 5 && tier5.upgradeCount(UpgradeType.CAPACITY) == 2
                        && tier5.getEnergyStored() == 1_000_000,
                "Tier 5 solar panel should keep its energy and upgrades");
        helper.assertFalse(tier5.upgradeToTier(6), "No Tier 6");
        helper.succeed();
    }

    // ---------------------------------------------------------------------
    // Performance / safety edge cases (v1.3.0)
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 140)
    public static void skyTransparencyRules(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        BlockPos above = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.WIND_TURBINE_T1.get());
        helper.runAfterDelay(2, () -> {
            WindTurbineBlockEntity turbine = helper.getBlockEntity(pos);
            helper.assertTrue(turbine.isSkyVisible(), "Open sky above the wind turbine");
            helper.setBlock(above, Blocks.STONE);
        });
        helper.runAfterDelay(4, () -> {
            WindTurbineBlockEntity turbine = helper.getBlockEntity(pos);
            helper.assertFalse(turbine.isSkyVisible(), "Stone roof must block the sky (neighbor change invalidates the cache)");
            helper.setBlock(above, Blocks.GLASS);
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(helper.<WindTurbineBlockEntity>getBlockEntity(pos).isSkyVisible(), "Glass must be sky-transparent");
            helper.setBlock(above, Blocks.WATER);
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(helper.<WindTurbineBlockEntity>getBlockEntity(pos).isSkyVisible(), "Water must be sky-transparent");
            helper.setBlock(above, Blocks.OAK_LEAVES);
        });
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.<WindTurbineBlockEntity>getBlockEntity(pos).isSkyVisible(), "Leaves must be sky-transparent");
            helper.setBlock(above, Blocks.BARRIER);
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(helper.<WindTurbineBlockEntity>getBlockEntity(pos).isSkyVisible(), "Barrier must be sky-transparent");
            BlockPos solarPos = new BlockPos(5, 1, 5);
            helper.setBlock(solarPos, ModBlocks.SOLAR_PANEL_T1.get());
            helper.setBlock(new BlockPos(5, 2, 5), Blocks.GLASS);
            helper.setBlock(new BlockPos(5, 3, 5), Blocks.STONE);
        });
        helper.runAfterDelay(15, () -> {
            SolarPanelBlockEntity solar = helper.getBlockEntity(new BlockPos(5, 1, 5));
            helper.assertFalse(solar.isSkyVisible(), "Solar panel must also treat stone as a blocker");
            // Non-adjacent change: the cached result stays until the periodic re-check (default 40 ticks).
            helper.setBlock(new BlockPos(5, 3, 5), Blocks.GLASS);
        });
        helper.runAfterDelay(18, () -> {
            SolarPanelBlockEntity solar = helper.getBlockEntity(new BlockPos(5, 1, 5));
            helper.assertFalse(solar.isSkyVisible(), "Two blocks away change should be picked up by the periodic refresh, not instantly");
        });
        helper.runAfterDelay(62, () -> {
            SolarPanelBlockEntity solar = helper.getBlockEntity(new BlockPos(5, 1, 5));
            helper.assertTrue(solar.isSkyVisible(), "After the periodic sky refresh the solar panel should see through both glass layers");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void storageLongCapabilityBeyondInt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.ENERGY_STORAGE_T5.get());
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(pos);
        ILongEnergyStorage longCap = level.getCapability(ModCapabilities.LONG_ENERGY, abs, Direction.UP);
        IEnergyStorage feCap = level.getCapability(Capabilities.EnergyStorage.BLOCK, abs, Direction.UP);
        helper.assertTrue(longCap != null && feCap != null, "Both long and standard FE energy capabilities must be present");
        helper.assertTrue(longCap.getMaxEnergyStored() == 16_000_000_000L, "Long capability should expose the full 16B capacity");
        helper.assertTrue(feCap.getMaxEnergyStored() == Integer.MAX_VALUE, "Standard FE view is clamped to int max");

        long accepted = 0;
        for (int i = 0; i < 135; i++) { // 135 x 16M = 2,160,000,000 FE > int max
            long got = longCap.receiveEnergy(16_000_000L, false);
            if (got <= 0) {
                break;
            }
            accepted += got;
        }
        helper.assertTrue(accepted == 2_160_000_000L, "Expected 2.16B accepted through the long capability, got " + accepted);
        helper.assertTrue(longCap.getEnergyStored() == 2_160_000_000L, "Long view must keep the full amount above int max");
        helper.assertTrue(feCap.getEnergyStored() == Integer.MAX_VALUE, "Standard FE view clamps stored energy to int max");

        long drained = 0;
        for (int i = 0; i < 135; i++) {
            long got = longCap.extractEnergy(16_000_000L, false);
            if (got <= 0) {
                break;
            }
            drained += got;
        }
        helper.assertTrue(drained == 2_160_000_000L && longCap.getEnergyStored() == 0L,
                "Long capability should drain the complete >int amount, drained " + drained);
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void autoIoClampsAndFullChestKeepsItems(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(2, 2, 2);
        BlockPos chestPos = new BlockPos(3, 2, 2);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(chestPos, Blocks.CHEST);
        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        setStack(generator, 0, ModItems.IO_UPGRADE.get(), 32);
        setStack(generator, 1, ModItems.IO_UPGRADE.get(), 32);
        setStack(generator, 2, ModItems.IO_UPGRADE.get(), 10); // 74 I/O upgrades: raw 75 items / 75,000 mB
        helper.assertTrue(generator.upgradeCount(UpgradeType.IO) == 74, "74 I/O upgrades installed");
        helper.assertTrue(generator.getAutoItemTransferLimit() == Config.AUTO_IO_MAX_ITEMS_PER_CYCLE.get(),
                "Item I/O must clamp to config limit, got " + generator.getAutoItemTransferLimit());
        helper.assertTrue(generator.getAutoFluidTransferLimit() == Config.AUTO_IO_MAX_FLUID_PER_CYCLE.get(),
                "Fluid I/O must clamp to config limit, got " + generator.getAutoFluidTransferLimit());

        ChestBlockEntity chest = helper.getBlockEntity(chestPos);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_RESIDUE, new ItemStack(Items.BUCKET, 2));
        helper.runAfterDelay(10, () -> {
            GeneratorBlockEntity gen = helper.getBlockEntity(genPos);
            helper.assertTrue(gen.getInventory().getStackInSlot(GeneratorBlockEntity.SLOT_RESIDUE).getCount() == 2,
                    "A full chest must leave the residue items inside the generator (no item loss)");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void speedExponentCapBoundary(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);
        setStack(generator, 0, ModItems.SPEED_UPGRADE.get(), 32);
        setStack(generator, 1, ModItems.SPEED_UPGRADE.get(), 28);
        helper.assertTrue(generator.totalUpgrades() == 60, "32 + 28 = 60 upgrades");
        helper.assertTrue(generator.getSpeedMultiplier() == Math.pow(2.0D, 60), "60 upgrades -> speed 2^60");
        setStack(generator, 1, ModItems.SPEED_UPGRADE.get(), 29);
        helper.assertTrue(generator.totalUpgrades() == 61, "32 + 29 = 61 upgrades");
        helper.assertTrue(generator.getSpeedMultiplier() == Math.pow(2.0D, 60), "61 upgrades stays capped at 2^60");
        helper.assertTrue(Double.isFinite(generator.getGenerationRateExact()), "Generation rate must stay finite at the cap");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void invalidMenuButtonsRejected(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(1, 1, 1);
        BlockPos windPos = new BlockPos(3, 1, 1);
        BlockPos cellPos = new BlockPos(5, 1, 1);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(windPos, ModBlocks.WIND_TURBINE_T1.get());
        helper.setBlock(cellPos, ModBlocks.ENERGY_STORAGE.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        WindTurbineBlockEntity turbine = helper.getBlockEntity(windPos);
        EnergyStorageBlockEntity cell = helper.getBlockEntity(cellPos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        GeneratorMenu genMenu = new GeneratorMenu(0, player.getInventory(), generator);
        WindTurbineMenu windMenu = new WindTurbineMenu(0, player.getInventory(), turbine);
        EnergyStorageMenu cellMenu = new EnergyStorageMenu(0, player.getInventory(), cell);

        helper.assertFalse(genMenu.clickMenuButton(player, -1), "Negative button id must be rejected");
        helper.assertFalse(genMenu.clickMenuButton(player, 999), "Unknown button id must be rejected");
        helper.assertFalse(genMenu.clickMenuButton(player, 1018), "Out-of-range side button id must be rejected");
        helper.assertFalse(windMenu.clickMenuButton(player, SideConfig.buttonId(SideConfig.CHANNEL_ITEM, Direction.UP)),
                "Wind turbine must reject item-channel side packets");
        helper.assertFalse(cellMenu.clickMenuButton(player, SideConfig.buttonId(SideConfig.CHANNEL_FLUID, Direction.UP)),
                "Storage must reject fluid-channel side packets");
        helper.assertFalse(cell.handleSideButton(12345), "Direct out-of-range side button must be rejected");
        helper.assertTrue(windMenu.clickMenuButton(player, SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.UP)),
                "Valid wind energy side button should still work");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void storageSplitClampsToRemainingCapacity(GameTestHelper helper) {
        BlockPos a = new BlockPos(2, 1, 2);
        BlockPos b = new BlockPos(3, 1, 2);
        helper.setBlock(a, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(b, ModBlocks.ENERGY_STORAGE.get());
        IEnergyStorage cap = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(a), Direction.UP);
        long accepted = 0;
        for (int i = 0; i < 2000; i++) {
            int got = cap.receiveEnergy(1_000_000, false);
            if (got <= 0) {
                break;
            }
            accepted += got;
        }
        helper.assertTrue(accepted == 2_000_000_000L, "Pooled 1B+1B network should fill to 2B, got " + accepted);
        helper.setBlock(b, Blocks.AIR);
        EnergyStorageBlockEntity remaining = helper.getBlockEntity(a);
        helper.assertTrue(remaining.getOwnEnergy() == 1_000_000_000L,
                "After a split the remaining block must clamp to its own 1B capacity, got " + remaining.getOwnEnergy());
        helper.assertTrue(remaining.networkEnergy() == 1_000_000_000L, "Network view should be 1B after the split");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100, batch = "storage_cap")
    public static void storageNetworkMaxUnitsBehavior(GameTestHelper helper) {
        int original = Config.STORAGE_NETWORK_MAX_UNITS.get();
        ServerLevel level = helper.getLevel();
        Config.STORAGE_NETWORK_MAX_UNITS.set(3);
        EnergyStorageBlockEntity.invalidateNetwork(level);
        try {
            BlockPos a = new BlockPos(2, 1, 2);
            BlockPos b = new BlockPos(3, 1, 2);
            BlockPos c = new BlockPos(4, 1, 2);
            BlockPos d = new BlockPos(5, 1, 2);
            helper.setBlock(a, ModBlocks.ENERGY_STORAGE.get());
            helper.setBlock(b, ModBlocks.ENERGY_STORAGE.get());
            helper.setBlock(c, ModBlocks.ENERGY_STORAGE.get());
            helper.setBlock(d, ModBlocks.ENERGY_STORAGE.get());
            EnergyStorageBlockEntity cellA = helper.getBlockEntity(a);
            EnergyStorageBlockEntity cellD = helper.getBlockEntity(d);
            helper.assertTrue(cellA.getLinkedCount() == 3,
                    "With max=3 the representative network holds 3 blocks, got " + cellA.getLinkedCount());
            helper.assertTrue(cellD.getLinkedCount() == 1,
                    "The 4th block beyond the limit must stay independent, got " + cellD.getLinkedCount());
            helper.assertTrue(cellA.networkCapacity() == 3_000_000_000L,
                    "Pooled capacity should be 3B, got " + cellA.networkCapacity());
            helper.assertTrue(cellD.networkCapacity() == 1_000_000_000L,
                    "Excluded block capacity should be its own 1B, got " + cellD.networkCapacity());
            cellD.getEnergyStorage().receiveEnergy(1_000_000, false);
            helper.assertTrue(cellD.getEnergyStored() == 1_000_000L, "Excluded block stores its own energy");
            helper.assertTrue(cellA.networkEnergy() == 0L, "Pooled network must not include the excluded block's energy");
        } finally {
            Config.STORAGE_NETWORK_MAX_UNITS.set(original);
            EnergyStorageBlockEntity.invalidateNetwork(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void windTurbineDoesNotOccludeNeighbors(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.WIND_TURBINE_T1.get());
        BlockState windState = helper.getBlockState(pos);
        helper.assertFalse(windState.canOcclude(),
                "Wind turbine model is smaller than a cube: it must not occlude adjacent block faces");
        VoxelShape shape = windState.getShape(helper.getLevel(), helper.absolutePos(pos), CollisionContext.empty());
        helper.assertTrue(shape.max(Direction.Axis.Y) < 1.0D,
                "Wind turbine shape must stay below the block top, got maxY " + shape.max(Direction.Axis.Y));
        helper.assertTrue(shape.min(Direction.Axis.Y) == 0.0D, "Base still rests on the block floor");

        BlockPos genPos = new BlockPos(5, 1, 5);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.assertTrue(helper.getBlockState(genPos).canOcclude(),
                "Full-cube machines should still occlude neighbors normally");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void wrenchDismantleRecoversItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.GENERATOR_T2.get());
        GeneratorBlockEntity original = helper.getBlockEntity(pos);
        setStack(original, 0, ModItems.CAPACITY_UPGRADE.get(), 3);
        setStack(original, 1, ModItems.SPEED_UPGRADE.get(), 2);
        original.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0, new ItemStack(Items.COAL, 5));
        original.getFluidHandler().fill(new FluidStack(Fluids.LAVA, 500), FluidAction.EXECUTE);
        original.getLongEnergyStorage(null).receiveEnergy(1_234_567L, false);
        original.handleSideButton(SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.DOWN));
        original.handleSideButton(SideConfig.buttonId(SideConfig.CHANNEL_ENERGY, Direction.DOWN));
        int changedMask = original.getSideMask(SideConfig.CHANNEL_ENERGY);
        original.setAutoIO(false);

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        helper.assertTrue(wrench.getItem().doesSneakBypassUse(wrench, helper.getLevel(), helper.absolutePos(pos), player),
                "Wrench must bypass sneak-use so SHIFT+right-click reaches block useItemOn");
        helper.assertTrue(WrenchDismantle.isWrench(wrench), "Our own wrench must be recognized");
        helper.assertFalse(WrenchDismantle.isWrench(new ItemStack(Items.IRON_PICKAXE)), "A pickaxe is not a wrench");
        helper.assertFalse(WrenchDismantle.canDismantle(wrench, player), "Wrench dismantle must require SHIFT");
        player.setShiftKeyDown(true);
        helper.assertTrue(WrenchDismantle.canDismantle(wrench, player), "SHIFT + wrench must allow dismantle");

        helper.useBlock(pos, player);
        helper.assertTrue(helper.getBlockState(pos).isAir(), "Wrenching a generator must pick it up (block removed)");

        ItemStack picked = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack candidate = player.getInventory().getItem(i);
            if (candidate.is(ModItems.GENERATOR_T2.get())) {
                picked = candidate;
                break;
            }
        }
        helper.assertFalse(picked.isEmpty(), "Picked-up Tier 2 generator must be in the player inventory");
        helper.assertTrue(picked.getCount() == 1, "Exactly one generator item should be picked up");
        helper.assertFalse(picked.has(DataComponents.BLOCK_ENTITY_DATA), "Picked-up generator must be a plain item without NBT");
        helper.assertTrue(countPlayerItem(player, ModItems.CAPACITY_UPGRADE.get()) == 3, "3 capacity upgrades must be recovered to the inventory");
        helper.assertTrue(countPlayerItem(player, ModItems.SPEED_UPGRADE.get()) == 2, "2 speed upgrades must be recovered to the inventory");
        helper.assertTrue(countPlayerItem(player, Items.COAL) == 5, "Fuel items must be recovered to the inventory");

        BlockPos newPos = new BlockPos(5, 1, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, picked.copy());
        helper.placeAt(player, player.getMainHandItem(), newPos.below(), Direction.UP);
        helper.assertTrue(helper.getBlockState(newPos).is(ModBlocks.GENERATOR_T2.get()), "Placed block should still be Tier 2");
        GeneratorBlockEntity restored = helper.getBlockEntity(newPos);
        helper.assertTrue(restored.getEnergyStored() == 0L, "Energy is not preserved by wrench dismantling, got " + restored.getEnergyStored());
        helper.assertTrue(restored.totalUpgrades() == 0, "Upgrades are recovered as items, not kept in the machine");
        helper.assertTrue(restored.getInventory().getStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0).isEmpty(), "Fuel is recovered as items, not kept in the machine");
        helper.assertTrue(restored.getFluidHandler().getFluidInTank(0).isEmpty(), "Fluid is not preserved by wrench dismantling");
        helper.assertTrue(restored.getSideMask(SideConfig.CHANNEL_ENERGY) == SideConfig.ALL_OUT_MASK
                && changedMask != SideConfig.ALL_OUT_MASK, "Side configuration must reset to defaults after wrench dismantling");

        // Solar panel: same plain-item + item-recovery path.
        BlockPos solarPos = new BlockPos(1, 1, 5);
        helper.setBlock(solarPos, ModBlocks.SOLAR_PANEL_T3.get());
        SolarPanelBlockEntity solar = helper.getBlockEntity(solarPos);
        setStack(solar, 0, ModItems.CAPACITY_UPGRADE.get(), 2);
        solar.getLongEnergyStorage(null).receiveEnergy(2_000_000L, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench.copy());
        helper.useBlock(solarPos, player);
        helper.assertTrue(helper.getBlockState(solarPos).isAir(), "Solar panel should be picked up by the wrench");
        ItemStack pickedSolar = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModItems.SOLAR_PANEL_T3.get())) {
                pickedSolar = player.getInventory().getItem(i);
                break;
            }
        }
        helper.assertFalse(pickedSolar.isEmpty(), "Picked-up solar panel must be in the inventory");
        helper.assertFalse(pickedSolar.has(DataComponents.BLOCK_ENTITY_DATA), "Picked-up solar panel must be plain (no NBT)");
        helper.assertTrue(countPlayerItem(player, ModItems.CAPACITY_UPGRADE.get()) == 5,
                "Solar panel capacity upgrades must join the recovered items (3 + 2 = 5), got " + countPlayerItem(player, ModItems.CAPACITY_UPGRADE.get()));
        BlockPos solarNew = new BlockPos(6, 1, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickedSolar.copy());
        helper.placeAt(player, player.getMainHandItem(), solarNew.below(), Direction.UP);
        SolarPanelBlockEntity restoredSolar = helper.getBlockEntity(solarNew);
        helper.assertTrue(restoredSolar != null && restoredSolar.getTier() == 3, "Solar panel should stay Tier 3");
        helper.assertTrue(restoredSolar.upgradeCount(UpgradeType.CAPACITY) == 0 && restoredSolar.getEnergyStored() == 0L,
                "Solar panel is placed fresh: no upgrades and no energy");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void wrenchDismantleStorageRecoversItems(GameTestHelper helper) {
        BlockPos a = new BlockPos(2, 1, 2);
        BlockPos b = new BlockPos(3, 1, 2);
        helper.setBlock(a, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(b, ModBlocks.ENERGY_STORAGE.get());
        EnergyStorageBlockEntity cellA = helper.getBlockEntity(a);
        EnergyStorageBlockEntity cellB = helper.getBlockEntity(b);
        cellB.getInventory().setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));
        cellB.getInventory().setStackInSlot(EnergyStorageBlockEntity.UPGRADE_START, new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 4));
        for (int i = 0; i < 500; i++) { // 1M transfer limit per call at T1
            cellA.getLongEnergyStorage(null).receiveEnergy(1_000_000L, false);
        }
        EnergyStorageBlockEntity.invalidateNetwork(helper.getLevel());
        helper.assertTrue(cellA.networkEnergy() == 500_000_000L, "Sanity: 500M in the pooled network, got " + cellA.networkEnergy());
        long ownA = cellA.getOwnEnergy();
        long ownB = cellB.getOwnEnergy();

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        player.setShiftKeyDown(true);
        helper.useBlock(b, player);
        helper.assertTrue(helper.getBlockState(b).isAir(), "Storage B should be picked up");
        helper.assertTrue(cellA.getLinkedCount() == 1, "Remaining storage should now be alone");
        helper.assertTrue(cellA.getOwnEnergy() == ownA, "Dismantling B must not change A's own energy, expected " + ownA + " got " + cellA.getOwnEnergy());

        ItemStack picked = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModItems.ENERGY_STORAGE.get())) {
                picked = player.getInventory().getItem(i);
                break;
            }
        }
        helper.assertFalse(picked.isEmpty(), "Picked-up storage must be in the inventory");
        helper.assertFalse(picked.has(DataComponents.BLOCK_ENTITY_DATA), "Picked-up storage must be plain (no NBT)");
        helper.assertTrue(countPlayerItem(player, Items.DIAMOND) == 2, "Charge-slot items must be recovered to the inventory");
        helper.assertTrue(countPlayerItem(player, ModItems.CAPACITY_UPGRADE.get()) == 4, "Storage upgrades must be recovered to the inventory");

        BlockPos newPos = new BlockPos(5, 1, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, picked.copy());
        helper.placeAt(player, player.getMainHandItem(), newPos.below(), Direction.UP);
        EnergyStorageBlockEntity restored = helper.getBlockEntity(newPos);
        helper.assertTrue(restored != null && restored.getTier() == 1, "Restored storage should be Tier 1");
        helper.assertTrue(restored.getOwnEnergy() == 0L && restored.upgradeCount(UpgradeType.CAPACITY) == 0
                && restored.getInventory().getStackInSlot(0).isEmpty(),
                "Restored storage starts empty: no energy/upgrades/items are stored in the item");
        helper.assertTrue(ownB >= 0 && ownA <= 500_000_000L, "Sanity: B's energy was carried by the old pool before removal");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void hugeSpeedDoesNotOverflow(GameTestHelper helper) {
        helper.assertTrue(SafeMath.saturatingFloor(9.2E23) == Long.MAX_VALUE, "Huge double must saturate to Long.MAX_VALUE");
        helper.assertTrue(SafeMath.saturatingFloor(Double.POSITIVE_INFINITY) == Long.MAX_VALUE, "Infinity must saturate to Long.MAX_VALUE");
        helper.assertTrue(SafeMath.saturatingFloor(Double.NaN) == 0L, "NaN must map to 0");
        helper.assertTrue(SafeMath.saturatingAdd(Long.MAX_VALUE, 5L) == Long.MAX_VALUE, "Saturating add must not wrap");

        BlockPos genPos = new BlockPos(2, 1, 2);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T5.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        setStack(generator, 0, ModItems.SPEED_UPGRADE.get(), 32);
        setStack(generator, 1, ModItems.SPEED_UPGRADE.get(), 28); // 60 upgrades -> 2^60 speed
        generator.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0, new ItemStack(Items.COAL, 1));
        helper.assertTrue(generator.getSpeedMultiplier() == Math.pow(2.0D, 60), "60 upgrades -> 2^60");
        helper.assertTrue(Double.isFinite(generator.getGenerationRateExact()), "Exact rate stays a finite double at 2^60");
        helper.assertTrue(generator.getGenerationRate() == Integer.MAX_VALUE,
                "Displayed FE/t clamps to int max, got " + generator.getGenerationRate());

        BlockPos cellPos = new BlockPos(6, 1, 2);
        helper.setBlock(cellPos, ModBlocks.ENERGY_STORAGE_T5.get());
        EnergyStorageBlockEntity cell = helper.getBlockEntity(cellPos);
        setStack(cell, 0, ModItems.SPEED_UPGRADE.get(), 32);
        setStack(cell, 1, ModItems.SPEED_UPGRADE.get(), 28);
        long limit = cell.getTransferLimit();
        helper.assertTrue(limit > 0L && limit <= Long.MAX_VALUE / 4L,
                "Transfer limit must clamp to a safe long, got " + limit);
        ILongEnergyStorage longCap = helper.getLevel().getCapability(ModCapabilities.LONG_ENERGY, helper.absolutePos(cellPos), Direction.UP);
        helper.assertTrue(longCap != null, "Long energy capability missing on T5 storage");
        long received = longCap.receiveEnergy(Long.MAX_VALUE, false);
        helper.assertTrue(received == 16_000_000_000L, "T5 capacity should accept exactly 16B without long wrap, got " + received);
        helper.assertTrue(longCap.getEnergyStored() == 16_000_000_000L, "Stored energy must stay positive after huge receive");
        long drained = longCap.extractEnergy(Long.MAX_VALUE, false);
        helper.assertTrue(drained == 16_000_000_000L, "Huge extract must be bounded by stored energy (no wrap), got " + drained);
        helper.assertTrue(longCap.getEnergyStored() == 0L, "Storage must be empty after the extract");

        helper.runAfterDelay(3, () -> {
            GeneratorBlockEntity g = helper.getBlockEntity(genPos);
            helper.assertTrue(g.getEnergyStored() >= 0L && g.getEnergyStored() <= g.getCapacity(),
                    "Energy must stay inside [0, capacity] at 2^60 speed, got " + g.getEnergyStored());
            helper.assertTrue(g.getEnergyStored() > 0L, "T5 generator should still produce energy at huge speed");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void generatorOutputMultiplierAndCapAffectOutput(GameTestHelper helper) {
        double oldMultiplier = Config.GENERATOR_OUTPUT_MULTIPLIER.get();
        long oldCap = Config.MAX_GENERATED_FE_PER_TICK.get();
        try {
            Config.GENERATOR_OUTPUT_MULTIPLIER.set(2.0D);
            Config.MAX_GENERATED_FE_PER_TICK.set(Long.MAX_VALUE);
            BlockPos genPos = new BlockPos(2, 1, 6);
            helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
            GeneratorBlockEntity gen = helper.getBlockEntity(genPos);
            gen.getInventory().setStackInSlot(GeneratorBlockEntity.SLOT_FUEL_0, new ItemStack(Items.COAL, 1));
            helper.assertTrue(gen.getGenerationRateExact() == 100_000.0D,
                    "T1 rate with 2x multiplier should be 100k FE/t, got " + gen.getGenerationRateExact());
            long before = gen.getEnergyStored();
            GeneratorBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(genPos), gen.getBlockState(), gen);
            long gained = gen.getEnergyStored() - before;
            helper.assertTrue(gained == 100_000L,
                    "2x multiplier must affect real output: expected 100k FE in one tick, got " + gained);

            Config.MAX_GENERATED_FE_PER_TICK.set(30_000L);
            helper.assertTrue(gen.getGenerationRateExact() == 30_000.0D,
                    "maxGeneratedFePerTick should cap the rate, got " + gen.getGenerationRateExact());
            long before2 = gen.getEnergyStored();
            GeneratorBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(genPos), gen.getBlockState(), gen);
            long gained2 = gen.getEnergyStored() - before2;
            helper.assertTrue(gained2 == 30_000L,
                    "maxGeneratedFePerTick must cap real output: expected 30k FE in one tick, got " + gained2);
        } finally {
            Config.GENERATOR_OUTPUT_MULTIPLIER.set(oldMultiplier);
            Config.MAX_GENERATED_FE_PER_TICK.set(oldCap);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void blockEntityUpdatePacketsAreProvided(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(2, 1, 2);
        BlockPos windPos = new BlockPos(4, 1, 2);
        BlockPos solarPos = new BlockPos(6, 1, 2);
        BlockPos cellPos = new BlockPos(8, 1, 2);
        helper.setBlock(genPos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(windPos, ModBlocks.WIND_TURBINE_T1.get());
        helper.setBlock(solarPos, ModBlocks.SOLAR_PANEL_T1.get());
        helper.setBlock(cellPos, ModBlocks.ENERGY_STORAGE.get());
        net.minecraft.world.level.block.entity.BlockEntity[] entities = {
                helper.getBlockEntity(genPos),
                helper.getBlockEntity(windPos),
                helper.getBlockEntity(solarPos),
                helper.getBlockEntity(cellPos)
        };
        for (net.minecraft.world.level.block.entity.BlockEntity be : entities) {
            helper.assertTrue(be != null, "Expected a block entity");
            helper.assertTrue(be.getUpdatePacket() != null, be.getClass().getSimpleName() + " must provide an update packet");
            CompoundTag tag = be.getUpdateTag(helper.getLevel().registryAccess());
            helper.assertTrue(tag != null && tag.contains("Energy"), be.getClass().getSimpleName() + " update tag must contain persistent data");
        }
        BlockPos pipePos = new BlockPos(2, 1, 4);
        helper.setBlock(pipePos, ModBlocks.PIPE_T1.get());
        PipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        helper.assertTrue(pipe != null && pipe.getUpdatePacket() != null, "Pipe must provide an update packet");
        CompoundTag pipeTag = pipe.getUpdateTag(helper.getLevel().registryAccess());
        helper.assertTrue(pipeTag != null && pipeTag.contains("SideModes"), "Pipe update tag must contain side modes");
        pipe.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        helper.assertTrue(pipe.getUpdatePacket().getTag() != null
                        && pipe.getUpdatePacket().getTag().contains("SideModes", Tag.TAG_INT_ARRAY),
                "Pipe update packet must serialize its side modes");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeTransfersEnergyItemsFluid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Energy row: storage -> pipe -> storage
        BlockPos srcE = new BlockPos(2, 1, 2);
        BlockPos pipeE = new BlockPos(3, 1, 2);
        BlockPos dstE = new BlockPos(4, 1, 2);
        helper.setBlock(srcE, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(pipeE, ModBlocks.PIPE_T1.get());
        helper.setBlock(dstE, ModBlocks.ENERGY_STORAGE.get());
        EnergyStorageBlockEntity srcStorage = helper.getBlockEntity(srcE);
        EnergyStorageBlockEntity dstStorage = helper.getBlockEntity(dstE);
        srcStorage.getLongEnergyStorage(null).receiveEnergy(500_000L, false);
        PipeBlockEntity pipeEnergy = helper.getBlockEntity(pipeE);
        helper.assertTrue(pipeEnergy.getSpeedUpgradeCount() == 0 && pipeEnergy.getSpeedMultiplier() == 1.0D,
                "Ducts must work without any speed upgrades (base multiplier 1x)");
        pipeEnergy.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        pipeEnergy.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        PipeBlockEntity.invalidateNetwork(level);
        for (int i = 0; i < 3; i++) {
            PipeBlockEntity.serverTick(level, helper.absolutePos(pipeE), helper.getBlockState(pipeE), pipeEnergy);
        }
        helper.assertTrue(dstStorage.getOwnEnergy() > 0L, "Target storage should receive energy through the duct");
        helper.assertTrue(srcStorage.getOwnEnergy() < 500_000L, "Source storage should have supplied energy");

        // Item row: chest -> pipe -> chest
        BlockPos srcI = new BlockPos(2, 1, 4);
        BlockPos pipeI = new BlockPos(3, 1, 4);
        BlockPos dstI = new BlockPos(4, 1, 4);
        helper.setBlock(srcI, Blocks.CHEST);
        helper.setBlock(pipeI, ModBlocks.PIPE_T1.get());
        helper.setBlock(dstI, Blocks.CHEST);
        ChestBlockEntity srcChest = helper.getBlockEntity(srcI);
        srcChest.setItem(0, new ItemStack(Items.STONE, 10));
        PipeBlockEntity pipeItems = helper.getBlockEntity(pipeI);
        pipeItems.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        pipeItems.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        PipeBlockEntity.invalidateNetwork(level);
        for (int i = 0; i < 2; i++) {
            PipeBlockEntity.serverTick(level, helper.absolutePos(pipeI), helper.getBlockState(pipeI), pipeItems);
        }
        IItemHandler dstItems = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(dstI), Direction.WEST);
        helper.assertTrue(dstItems != null, "Target chest must expose an item handler");
        helper.assertTrue(countItem(dstItems, Items.STONE) > 0, "Target chest should receive stone through the duct");

        // Fluid row: generator tank -> pipe -> generator tank
        BlockPos srcF = new BlockPos(2, 1, 6);
        BlockPos pipeF = new BlockPos(3, 1, 6);
        BlockPos dstF = new BlockPos(4, 1, 6);
        helper.setBlock(srcF, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(pipeF, ModBlocks.PIPE_T1.get());
        helper.setBlock(dstF, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity srcGen = helper.getBlockEntity(srcF);
        GeneratorBlockEntity dstGen = helper.getBlockEntity(dstF);
        srcGen.getFluidTank().setFluid(new FluidStack(Fluids.LAVA, 1000));
        PipeBlockEntity pipeFluid = helper.getBlockEntity(pipeF);
        pipeFluid.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        pipeFluid.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        PipeBlockEntity.invalidateNetwork(level);
        for (int i = 0; i < 2; i++) {
            PipeBlockEntity.serverTick(level, helper.absolutePos(pipeF), helper.getBlockState(pipeF), pipeFluid);
        }
        helper.assertTrue(dstGen.getFluidTank().getFluidAmount() > 0, "Target tank should receive lava through the duct");
        helper.assertTrue(dstGen.getFluidTank().getFluid().getFluid() == Fluids.LAVA, "Transferred fluid must be lava");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeFilterCardItemAndTagMarks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Item mark: only stone passes, diamond is blocked.
        BlockPos src = new BlockPos(2, 1, 2);
        BlockPos pipePos = new BlockPos(3, 1, 2);
        BlockPos dst = new BlockPos(4, 1, 2);
        helper.setBlock(src, Blocks.CHEST);
        helper.setBlock(pipePos, ModBlocks.PIPE_T1.get());
        helper.setBlock(dst, Blocks.CHEST);
        ChestBlockEntity srcChest = helper.getBlockEntity(src);
        srcChest.setItem(0, new ItemStack(Items.DIAMOND, 4));
        srcChest.setItem(1, new ItemStack(Items.STONE, 4));
        PipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        ItemStack card = new ItemStack(ModItems.FILTER_CARD.get());
        List<String> marks = new ArrayList<>();
        for (int i = 0; i < FilterCardData.SLOT_COUNT; i++) {
            marks.add("");
        }
        marks.set(0, "minecraft:stone");
        FilterCardData.setItemSlots(card, marks);
        pipe.getInventory().setStackInSlot(PipeBlockEntity.FILTER_SLOT, card);
        pipe.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        pipe.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        PipeBlockEntity.invalidateNetwork(level);
        for (int i = 0; i < 2; i++) {
            PipeBlockEntity.serverTick(level, helper.absolutePos(pipePos), helper.getBlockState(pipePos), pipe);
        }
        IItemHandler dst1 = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(dst), Direction.WEST);
        helper.assertTrue(dst1 != null && countItem(dst1, Items.STONE) > 0, "Stone marked on the filter card should pass");
        helper.assertTrue(dst1 != null && countItem(dst1, Items.DIAMOND) == 0, "Unmarked diamond must be blocked by the filter card");

        // Tag mark: #minecraft:planks lets oak planks pass while blocking cobblestone.
        BlockPos src2 = new BlockPos(2, 1, 4);
        BlockPos pipe2Pos = new BlockPos(3, 1, 4);
        BlockPos dst2 = new BlockPos(4, 1, 4);
        helper.setBlock(src2, Blocks.CHEST);
        helper.setBlock(pipe2Pos, ModBlocks.PIPE_T1.get());
        helper.setBlock(dst2, Blocks.CHEST);
        ChestBlockEntity srcChest2 = helper.getBlockEntity(src2);
        srcChest2.setItem(0, new ItemStack(Items.OAK_PLANKS, 4));
        srcChest2.setItem(1, new ItemStack(Items.COBBLESTONE, 4));
        PipeBlockEntity pipe2 = helper.getBlockEntity(pipe2Pos);
        ItemStack tagCard = new ItemStack(ModItems.FILTER_CARD.get());
        FilterCardData.setTags(tagCard, List.of("minecraft:planks"));
        helper.assertTrue(FilterCardData.hasFilter(tagCard) && FilterCardData.markCount(tagCard) == 1,
                "Tag mark must count as a filter mark");
        pipe2.getInventory().setStackInSlot(PipeBlockEntity.FILTER_SLOT, tagCard);
        pipe2.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        pipe2.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        PipeBlockEntity.invalidateNetwork(level);
        for (int i = 0; i < 2; i++) {
            PipeBlockEntity.serverTick(level, helper.absolutePos(pipe2Pos), helper.getBlockState(pipe2Pos), pipe2);
        }
        IItemHandler dst2Inv = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(dst2), Direction.WEST);
        helper.assertTrue(dst2Inv != null && countItem(dst2Inv, Items.OAK_PLANKS) > 0, "Items matching the tag mark should pass");
        helper.assertTrue(dst2Inv != null && countItem(dst2Inv, Items.COBBLESTONE) == 0, "Items not matching the tag mark must be blocked");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeConnectsToMachinesAndSinglePipeDismantles(GameTestHelper helper) {
        BlockPos machinePos = new BlockPos(4, 1, 2);
        BlockPos pipePos = new BlockPos(3, 1, 2);
        helper.setBlock(machinePos, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(pipePos, ModBlocks.PIPE_T1.get());
        BlockState pipeState = helper.getBlockState(pipePos);
        helper.assertTrue(pipeState.is(ModBlocks.PIPE_T1.get()), "Duct should be placed");
        helper.assertTrue(pipeState.getValue(PipeBlock.stateProperty(Direction.EAST)) == PipeBlock.KIND_OUTPUT,
                "A lone duct next to a machine must render the OUTPUT (red-orange) connecting arm");
        helper.assertTrue(pipeState.getValue(PipeBlock.stateProperty(Direction.UP)) == PipeBlock.KIND_NONE,
                "Sides without a compatible neighbour must have no visual arm");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        BlockPos absPipe = helper.absolutePos(pipePos);
        PipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        helper.assertTrue(pipe.getSideMode(Direction.EAST) == PipeBlockEntity.MODE_OUTPUT, "Arm side starts as OUTPUT");

        // Clicking the arm cycles THAT side: OUTPUT -> INPUT -> NONE -> OUTPUT.
        BlockHitResult eastArmHit = new BlockHitResult(
                new Vec3(absPipe.getX() + 0.9D, absPipe.getY() + 0.5D, absPipe.getZ() + 0.5D),
                Direction.EAST, absPipe, false);
        pipeState.useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, eastArmHit);
        helper.assertTrue(helper.getBlockState(pipePos).is(ModBlocks.PIPE_T1.get()), "Arm click must not dismantle the duct");
        helper.assertTrue(pipe.getSideMode(Direction.EAST) == PipeBlockEntity.MODE_INPUT,
                "Arm click must cycle that arm's side from OUTPUT to INPUT");
        helper.assertTrue(helper.getBlockState(pipePos).getValue(PipeBlock.stateProperty(Direction.EAST)) == PipeBlock.KIND_INPUT,
                "INPUT mode must use the distinct blue arm visual");
        // Clicking the top face of the east arm must still target the EAST arm, not UP.
        BlockHitResult eastArmTopHit = new BlockHitResult(
                new Vec3(absPipe.getX() + 0.9D, absPipe.getY() + 0.6875D, absPipe.getZ() + 0.5D),
                Direction.UP, absPipe, false);
        helper.getBlockState(pipePos).useItemOn(player.getMainHandItem(), helper.getLevel(), player,
                InteractionHand.MAIN_HAND, eastArmTopHit);
        helper.assertTrue(pipe.getSideMode(Direction.EAST) == PipeBlockEntity.MODE_NONE
                && pipe.getSideMode(Direction.UP) == PipeBlockEntity.MODE_OUTPUT,
                "Clicking an arm's side face must cycle the arm's own side, not the hit face normal");
        BlockState hiddenState = helper.getBlockState(pipePos);
        helper.assertTrue(hiddenState.getValue(PipeBlock.stateProperty(Direction.EAST)) == PipeBlock.KIND_NONE,
                "NONE mode must hide the connection arm visual (disconnected gap)");
        double hiddenCollisionMaxX = hiddenState.getCollisionShape(helper.getLevel(), absPipe, CollisionContext.empty())
                .max(Direction.Axis.X);
        double hiddenHitMaxX = hiddenState.getShape(helper.getLevel(), absPipe, CollisionContext.empty())
                .max(Direction.Axis.X);
        helper.assertTrue(hiddenCollisionMaxX <= 0.7D, "NONE side must leave a real collision gap toward the machine");
        helper.assertTrue(hiddenHitMaxX > 0.99D, "NONE side keeps a clickable gap hitbox so wrench can reconnect it");
        helper.getBlockState(pipePos).useItemOn(player.getMainHandItem(), helper.getLevel(), player,
                InteractionHand.MAIN_HAND, eastArmHit);
        helper.assertTrue(pipe.getSideMode(Direction.EAST) == PipeBlockEntity.MODE_OUTPUT,
                "Arm click on the hidden gap cycles NONE back to OUTPUT");
        helper.assertTrue(helper.getBlockState(pipePos).getValue(PipeBlock.stateProperty(Direction.EAST)) == PipeBlock.KIND_OUTPUT,
                "Reconnected OUTPUT side shows its output arm visual again");

        // Core click with SHIFT+wrench dismantles, even when it is the only duct left next to a machine.
        BlockHitResult coreHit = new BlockHitResult(
                new Vec3(absPipe.getX() + 0.5D, absPipe.getY() + 0.6875D, absPipe.getZ() + 0.5D),
                Direction.UP, absPipe, false);
        pipeState.useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, coreHit);
        helper.assertTrue(helper.getBlockState(pipePos).isAir(),
                "SHIFT+wrench on the core of a lone duct must dismantle it");
        helper.assertTrue(helper.getBlockState(machinePos).is(ModBlocks.GENERATOR_T1.get()),
                "Dismantling the duct must not remove the adjacent machine");
        helper.assertTrue(countPlayerItem(player, ModItems.PIPE_T1.get()) == 1,
                "Dismantled duct item must go into the player inventory");

        // Completely unconnected duct (no arms): core click with SHIFT+wrench dismantles directly.
        BlockPos lonePos = new BlockPos(1, 1, 6);
        helper.setBlock(lonePos, ModBlocks.PIPE_T1.get());
        BlockState loneState = helper.getBlockState(lonePos);
        for (Direction dir : Direction.values()) {
            helper.assertFalse(loneState.getValue(PipeBlock.stateProperty(dir)) != PipeBlock.KIND_NONE,
                    "Unconnected duct must not have arms");
        }
        ServerPlayer player2 = helper.makeMockServerPlayerInLevel();
        player2.setShiftKeyDown(true);
        player2.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        BlockPos absLone = helper.absolutePos(lonePos);
        BlockHitResult loneHit = new BlockHitResult(new Vec3(absLone.getX() + 0.5D, absLone.getY() + 0.5D, absLone.getZ() + 0.5D),
                Direction.UP, absLone, false);
        loneState.useItemOn(player2.getMainHandItem(), helper.getLevel(), player2, InteractionHand.MAIN_HAND, loneHit);
        helper.assertTrue(helper.getBlockState(lonePos).isAir(),
                "A duct with no arms must be dismantled by SHIFT+wrench on its core");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeTiersModesSpeedAndWrench(GameTestHelper helper) {
        helper.assertTrue(PipeTier.T1.tier() == 1 && PipeTier.T5.tier() == 5, "Five duct tiers must exist");
        helper.assertTrue(PipeTier.T5.energyPerTick() == Long.MAX_VALUE, "Tier 5 energy throughput reaches the long maximum");
        helper.assertTrue(PipeTier.T5.itemsPerTick() == Integer.MAX_VALUE && PipeTier.T5.fluidPerTick() == Integer.MAX_VALUE
                && PipeTier.T5.chemicalPerTick() == Integer.MAX_VALUE, "Tier 5 item/fluid/chemical throughput reaches the int maximum");
        helper.assertTrue(PipeTier.T1.energyPerTick() < PipeTier.T2.energyPerTick()
                && PipeTier.T2.energyPerTick() < PipeTier.T5.energyPerTick(), "Tier throughput must increase");

        BlockPos pos = new BlockPos(2, 1, 2);
        BlockPos neighbor = new BlockPos(3, 1, 2);
        helper.setBlock(pos, ModBlocks.PIPE_T1.get());
        helper.setBlock(neighbor, ModBlocks.PIPE_T1.get());
        BlockState pipePipeState = helper.getBlockState(pos);
        helper.assertTrue(pipePipeState.getValue(PipeBlock.stateProperty(Direction.EAST)) == PipeBlock.KIND_NEUTRAL,
                "Pipe-to-pipe connections must use the neutral original arm visual");
        PipeBlockEntity pipe = helper.getBlockEntity(pos);
        for (Direction dir : Direction.values()) {
            helper.assertTrue(pipe.getSideMode(dir) == PipeBlockEntity.MODE_OUTPUT, "Default duct face mode must be OUTPUT");
        }
        helper.assertTrue(pipe.cycleSideMode(Direction.EAST) == PipeBlockEntity.MODE_INPUT, "OUTPUT -> INPUT");
        helper.assertTrue(pipe.cycleSideMode(Direction.EAST) == PipeBlockEntity.MODE_NONE, "INPUT -> NONE");
        helper.assertTrue(pipe.cycleSideMode(Direction.EAST) == PipeBlockEntity.MODE_OUTPUT, "NONE -> OUTPUT");

        pipe.getInventory().setStackInSlot(0, new ItemStack(ModItems.SPEED_UPGRADE.get(), 4));
        helper.assertTrue(pipe.getSpeedUpgradeCount() == 4, "4 speed upgrades installed");
        helper.assertTrue(pipe.getSpeedMultiplier() == 16.0D, "4 speed upgrades double throughput 4 times");
        ItemStack rejected = pipe.getInventory().insertItem(1, new ItemStack(ModItems.CAPACITY_UPGRADE.get(), 1), false);
        helper.assertTrue(rejected.getCount() == 1 && pipe.getInventory().getStackInSlot(1).isEmpty(),
                "Duct upgrade slots accept only speed upgrades");
        ItemStack card = new ItemStack(ModItems.FILTER_CARD.get());
        FilterCardData.setTags(card, List.of("minecraft:planks"));
        pipe.getInventory().setStackInSlot(PipeBlockEntity.FILTER_SLOT, card);
        helper.assertTrue(pipe.getContainerData().get(PipeBlockEntity.DATA_FILTER_ACTIVE) == 1, "Installed filter card must sync as active");
        ItemStack distCard = new ItemStack(ModItems.DISTRIBUTION_CARD.get());
        DistributionCardData.setMode(distCard, DistributionMode.NEAREST_FIRST);
        pipe.getInventory().setStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT, distCard);
        helper.assertTrue(pipe.getContainerData().get(PipeBlockEntity.DATA_DISTRIBUTION_MODE) == DistributionMode.NEAREST_FIRST.id(),
                "Installed distribution card mode must sync to the pipe menu");

        // Wrench: SHIFT is required; dismantling the pipe keeps modes, upgrades and filter card.
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        helper.assertFalse(WrenchDismantle.canDismantle(wrench, player), "Duct dismantle must require SHIFT");
        player.setShiftKeyDown(true);
        pipe.cycleSideMode(Direction.WEST); // cycle before dismantling
        helper.assertTrue(WrenchDismantle.tryDismantle(helper.getLevel(), helper.absolutePos(pos), player),
                "SHIFT + wrench must dismantle the duct and keep its data");
        helper.assertTrue(helper.getBlockState(pos).isAir(), "Duct block should be removed");
        ItemStack picked = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModItems.PIPE_T1.get())) {
                picked = player.getInventory().getItem(i);
                break;
            }
        }
        helper.assertFalse(picked.isEmpty(), "Picked-up duct must be in the inventory");
        helper.assertFalse(picked.has(DataComponents.BLOCK_ENTITY_DATA), "Picked-up duct must be a plain item (no NBT)");
        helper.assertTrue(countPlayerItem(player, ModItems.SPEED_UPGRADE.get()) == 4,
                "Duct speed upgrades must be recovered to the inventory");
        helper.assertTrue(countPlayerItem(player, ModItems.FILTER_CARD.get()) == 1,
                "Duct filter card must be recovered to the inventory");
        helper.assertTrue(countPlayerItem(player, ModItems.DISTRIBUTION_CARD.get()) == 1,
                "Duct distribution card must be recovered to the inventory");
        BlockPos restoredPos = new BlockPos(2, 1, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, picked.copy());
        helper.placeAt(player, player.getMainHandItem(), restoredPos.below(), Direction.UP);
        PipeBlockEntity restored = helper.getBlockEntity(restoredPos);
        helper.assertTrue(restored != null, "Duct should be placed back");
        for (Direction dir : Direction.values()) {
            helper.assertTrue(restored.getSideMode(dir) == PipeBlockEntity.MODE_OUTPUT,
                    "Duct face modes reset to default OUTPUT after wrench dismantling");
        }
        helper.assertTrue(restored.getSpeedUpgradeCount() == 0, "No upgrades are kept inside the dismantled duct item");
        helper.assertTrue(restored.getInventory().getStackInSlot(PipeBlockEntity.FILTER_SLOT).isEmpty(),
                "No filter card is kept inside the dismantled duct item");
        helper.assertTrue(restored.getInventory().getStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT).isEmpty(),
                "No distribution card is kept inside the dismantled duct item");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeUpgradeCoreBatchUpToEight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 1; x <= 8; x++) {
            helper.setBlock(new BlockPos(x, 1, 1), ModBlocks.PIPE_T1.get());
        }
        BlockPos ninth = new BlockPos(8, 1, 2);
        helper.setBlock(ninth, ModBlocks.PIPE_T1.get());

        BlockPos startPos = new BlockPos(1, 1, 1);
        PipeBlockEntity first = helper.getBlockEntity(startPos);
        first.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        first.getInventory().setStackInSlot(0, new ItemStack(ModItems.SPEED_UPGRADE.get(), 2));
        ItemStack filterCard = new ItemStack(ModItems.FILTER_CARD.get());
        FilterCardData.setTags(filterCard, List.of("minecraft:planks"));
        first.getInventory().setStackInSlot(PipeBlockEntity.FILTER_SLOT, filterCard);
        ItemStack distributionCard = new ItemStack(ModItems.DISTRIBUTION_CARD.get());
        DistributionCardData.setMode(distributionCard, DistributionMode.FARTHEST_FIRST);
        first.getInventory().setStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT, distributionCard);

        // Sanity: wrong target tier does nothing.
        helper.assertTrue(PipeBlockEntity.upgradeNetwork(level, helper.absolutePos(new BlockPos(1, 1, 1)), 3) == 0,
                "Tier 1 ducts cannot jump straight to tier 3");

        // Right-click the first duct with a tier-2 core: at most 8 connected tier-1 ducts upgrade, one core is consumed.
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TIER_UPGRADE_2.get(), 1));
        helper.useBlock(new BlockPos(1, 1, 1), player);
        int tier2 = 0;
        int tier1 = 0;
        for (int x = 1; x <= 8; x++) {
            if (helper.getBlockState(new BlockPos(x, 1, 1)).is(ModBlocks.PIPE_T2.get())) {
                tier2++;
            } else if (helper.getBlockState(new BlockPos(x, 1, 1)).is(ModBlocks.PIPE_T1.get())) {
                tier1++;
            }
        }
        if (helper.getBlockState(ninth).is(ModBlocks.PIPE_T2.get())) {
            tier2++;
        } else if (helper.getBlockState(ninth).is(ModBlocks.PIPE_T1.get())) {
            tier1++;
        }
        helper.assertTrue(tier2 == 8, "A single core must upgrade at most 8 connected ducts, got " + tier2);
        helper.assertTrue(tier1 == 1, "The 9th connected duct must stay tier 1, got " + tier1);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "One tier-2 core must be consumed");
        PipeBlockEntity upgradedFirst = helper.getBlockEntity(startPos);
        helper.assertTrue(upgradedFirst != null && upgradedFirst.getTier() == 2, "Clicked duct must be tier 2 after upgrade");
        helper.assertTrue(upgradedFirst.getSideMode(Direction.EAST) == PipeBlockEntity.MODE_OUTPUT,
                "Duct face modes must survive tier upgrade");
        helper.assertTrue(upgradedFirst.getSpeedUpgradeCount() == 2, "Duct speed upgrades must survive tier upgrade");
        helper.assertTrue(FilterCardData.hasFilter(upgradedFirst.getInventory().getStackInSlot(PipeBlockEntity.FILTER_SLOT)),
                "Duct filter card must survive tier upgrade");
        helper.assertTrue(upgradedFirst.getLocalDistributionMode() == DistributionMode.FARTHEST_FIRST,
                "Duct distribution card and its mode must survive tier upgrade");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void distributionCardMenuAndPipeSlot(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DISTRIBUTION_CARD.get()));
        DistributionCardMenu menu = new DistributionCardMenu(0, player.getInventory(), InteractionHand.MAIN_HAND);
        helper.assertTrue(menu.getMode() == DistributionMode.ROUND_ROBIN,
                "Distribution card should default to round robin");
        for (DistributionMode mode : DistributionMode.values()) {
            helper.assertTrue(menu.clickMenuButton(player, mode.id()),
                    "Distribution button " + mode.id() + " must be handled");
            helper.assertTrue(DistributionCardData.getMode(player.getMainHandItem()) == mode,
                    "Client/server click must update the card mode to " + mode);
            helper.assertTrue(menu.getMode() == mode, "Menu mode data must update after clicking " + mode);
        }
        int before = menu.getMode().id();
        helper.assertFalse(menu.clickMenuButton(player, -1), "Negative distribution button id must be rejected");
        helper.assertFalse(menu.clickMenuButton(player, 4), "Out-of-range distribution button id must be rejected");
        helper.assertTrue(menu.getMode().id() == before, "Rejected buttons must not change the distribution mode");

        var pass = player.getMainHandItem().getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(pass.getResult() == InteractionResult.PASS,
                "Normal right-click must not open the distribution card GUI; SHIFT is required");

        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, ModBlocks.PIPE_T1.get());
        PipeBlockEntity pipe = helper.getBlockEntity(pos);
        ItemStack slotCard = new ItemStack(ModItems.DISTRIBUTION_CARD.get());
        DistributionCardData.setMode(slotCard, DistributionMode.NEAREST_FIRST);
        pipe.getInventory().setStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT, slotCard);
        helper.assertTrue(pipe.getLocalDistributionMode() == DistributionMode.NEAREST_FIRST,
                "Distribution card in the dedicated duct slot must expose its mode");
        helper.assertTrue(pipe.getContainerData().get(PipeBlockEntity.DATA_DISTRIBUTION_MODE) == DistributionMode.NEAREST_FIRST.id(),
                "Duct container data must sync the installed distribution mode");
        helper.assertTrue(pipe.getInventory().getSlotLimit(PipeBlockEntity.DISTRIBUTION_SLOT) == 1,
                "Distribution card slot must hold exactly one card");
        PipeMenu pipeMenu = new PipeMenu(0, player.getInventory(), pipe);
        helper.assertTrue(pipeMenu.getDistributionMode() == DistributionMode.NEAREST_FIRST.id(),
                "Pipe menu must expose the installed distribution mode");
        helper.assertTrue(pipeMenu.slots.size() == PipeBlockEntity.SLOT_COUNT + 36,
                "Pipe menu must contain the new distribution card slot");

        // Opening the card configuration from the duct slot works on the installed card and syncs back.
        DistributionCardMenu installedMenu = new DistributionCardMenu(0, player.getInventory(), helper.absolutePos(pos));
        helper.assertTrue(installedMenu.getMode() == DistributionMode.NEAREST_FIRST,
                "Distribution menu opened from a duct slot must show the installed card mode");
        helper.assertTrue(installedMenu.clickMenuButton(player, DistributionMode.FARTHEST_FIRST.id()),
                "Distribution menu for an installed card must handle mode buttons");
        helper.assertTrue(pipe.getLocalDistributionMode() == DistributionMode.FARTHEST_FIRST,
                "Changing mode from the duct slot menu must update the duct's distribution card");
        helper.assertTrue(pipe.getContainerData().get(PipeBlockEntity.DATA_DISTRIBUTION_MODE) == DistributionMode.FARTHEST_FIRST.id(),
                "Duct container data must reflect the updated card mode");
        ItemStack rejected = pipe.getInventory().insertItem(PipeBlockEntity.FILTER_SLOT,
                new ItemStack(ModItems.DISTRIBUTION_CARD.get()), false);
        helper.assertTrue(rejected.getCount() == 1 && pipe.getInventory().getStackInSlot(PipeBlockEntity.FILTER_SLOT).isEmpty(),
                "Filter slot must not accept a distribution card");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeGuiOnlyOpensFromInputSide(GameTestHelper helper) {
        BlockPos pipePos = new BlockPos(3, 1, 2);
        helper.setBlock(pipePos, ModBlocks.PIPE_T1.get());
        PipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        pipe.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        pipe.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        BlockPos abs = helper.absolutePos(pipePos);
        BlockHitResult eastArmHit = new BlockHitResult(
                new Vec3(abs.getX() + 0.9D, abs.getY() + 0.5D, abs.getZ() + 0.5D), Direction.EAST, abs, false);
        BlockHitResult westArmHit = new BlockHitResult(
                new Vec3(abs.getX() + 0.1D, abs.getY() + 0.5D, abs.getZ() + 0.5D), Direction.WEST, abs, false);
        BlockHitResult coreEastHit = new BlockHitResult(
                new Vec3(abs.getX() + 0.5D, abs.getY() + 0.5D, abs.getZ() + 0.5D), Direction.EAST, abs, false);
        BlockHitResult coreWestHit = new BlockHitResult(
                new Vec3(abs.getX() + 0.5D, abs.getY() + 0.5D, abs.getZ() + 0.5D), Direction.WEST, abs, false);
        helper.assertFalse(PipeBlock.canOpenPipeGui(helper.getLevel(), abs, eastArmHit),
                "OUTPUT arm must not open the duct GUI");
        helper.assertTrue(PipeBlock.canOpenPipeGui(helper.getLevel(), abs, westArmHit),
                "INPUT arm must open the duct GUI");
        helper.assertFalse(PipeBlock.canOpenPipeGui(helper.getLevel(), abs, coreEastHit),
                "Core clicked from an OUTPUT face must not open the duct GUI");
        helper.assertTrue(PipeBlock.canOpenPipeGui(helper.getLevel(), abs, coreWestHit),
                "Core clicked from an INPUT face must open the duct GUI");
        pipe.setSideMode(Direction.WEST, PipeBlockEntity.MODE_NONE);
        helper.assertFalse(PipeBlock.canOpenPipeGui(helper.getLevel(), abs, westArmHit),
                "NONE side must not open the duct GUI either; only INPUT is allowed");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void oldPipeFiveSlotInventoryMigrates(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        ItemStack pipeItem = new ItemStack(ModItems.PIPE_T1.get());
        CompoundTag inv = new CompoundTag();
        inv.putInt("Size", 5);
        ListTag items = new ListTag();
        items.add(stackTag(4, "mytime:filter_card", 1));
        inv.put("Items", items);
        CompoundTag tag = new CompoundTag();
        tag.put("Inventory", inv);
        BlockItem.setBlockEntityData(pipeItem, ModBlockEntities.PIPE.get(), tag);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, pipeItem);
        helper.placeAt(player, player.getMainHandItem(), pos.below(), Direction.UP);
        PipeBlockEntity pipe = helper.getBlockEntity(pos);
        helper.assertTrue(pipe != null, "Old 5-slot pipe inventory save must still load");
        helper.assertTrue(pipe.getInventory().getSlots() == PipeBlockEntity.SLOT_COUNT,
                "Old inventory must migrate to the current 6 slots, got " + pipe.getInventory().getSlots());
        helper.assertTrue(pipe.getInventory().getStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT).isEmpty(),
                "New distribution slot must start empty after migration");
        helper.assertTrue(pipe.getInventory().getStackInSlot(PipeBlockEntity.FILTER_SLOT).is(ModItems.FILTER_CARD.get()),
                "Old filter card slot must survive migration");
        helper.succeed();
    }

    private static BlockPos[] placeItemDistributionRow(GameTestHelper helper, int z) {
        BlockPos input = new BlockPos(2, 1, z);
        BlockPos pipe0Pos = new BlockPos(3, 1, z);
        BlockPos pipe1Pos = new BlockPos(4, 1, z);
        BlockPos nearPos = new BlockPos(3, 1, z + 1);
        BlockPos farPos = new BlockPos(5, 1, z);
        helper.setBlock(input, Blocks.CHEST);
        helper.setBlock(pipe0Pos, ModBlocks.PIPE_T1.get());
        helper.setBlock(pipe1Pos, ModBlocks.PIPE_T1.get());
        helper.setBlock(nearPos, Blocks.CHEST);
        helper.setBlock(farPos, Blocks.CHEST);
        PipeBlockEntity pipe0 = helper.getBlockEntity(pipe0Pos);
        PipeBlockEntity pipe1 = helper.getBlockEntity(pipe1Pos);
        for (Direction dir : Direction.values()) {
            pipe0.setSideMode(dir, PipeBlockEntity.MODE_NONE);
            pipe1.setSideMode(dir, PipeBlockEntity.MODE_NONE);
        }
        pipe0.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        pipe0.setSideMode(Direction.SOUTH, PipeBlockEntity.MODE_OUTPUT);
        pipe1.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        return new BlockPos[]{input, pipe0Pos, pipe1Pos, nearPos, farPos};
    }

    private static void installDistributionMode(GameTestHelper helper, BlockPos pipePos, DistributionMode mode) {
        PipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        ItemStack card = new ItemStack(ModItems.DISTRIBUTION_CARD.get());
        DistributionCardData.setMode(card, mode);
        pipe.getInventory().setStackInSlot(PipeBlockEntity.DISTRIBUTION_SLOT, card);
        PipeBlockEntity.invalidateNetwork(helper.getLevel());
    }

    private static void tickPipe(GameTestHelper helper, BlockPos pipePos) {
        PipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        PipeBlockEntity.invalidateNetwork(helper.getLevel());
        PipeBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pipePos),
                helper.getBlockState(pipePos), pipe);
    }

    private static int countChestItem(GameTestHelper helper, BlockPos chestPos, Item item) {
        IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(chestPos), Direction.NORTH);
        return handler == null ? -1 : countItem(handler, item);
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeDistributionNearestFarthestAndRandom(GameTestHelper helper) {
        BlockPos[] nearRow = placeItemDistributionRow(helper, 2);
        ChestBlockEntity nearInput = helper.getBlockEntity(nearRow[0]);
        nearInput.setItem(0, new ItemStack(Items.STONE, 8));
        installDistributionMode(helper, nearRow[1], DistributionMode.NEAREST_FIRST);
        tickPipe(helper, nearRow[1]);
        helper.assertTrue(countChestItem(helper, nearRow[3], Items.STONE) == 8,
                "NEAREST_FIRST must send the whole tick budget to the nearer output");
        helper.assertTrue(countChestItem(helper, nearRow[4], Items.STONE) == 0,
                "NEAREST_FIRST must leave the farther output empty while the nearer one has room");

        BlockPos[] farRow = placeItemDistributionRow(helper, 4);
        ChestBlockEntity farInput = helper.getBlockEntity(farRow[0]);
        farInput.setItem(0, new ItemStack(Items.STONE, 8));
        installDistributionMode(helper, farRow[1], DistributionMode.FARTHEST_FIRST);
        tickPipe(helper, farRow[1]);
        helper.assertTrue(countChestItem(helper, farRow[4], Items.STONE) == 8,
                "FARTHEST_FIRST must send the whole tick budget to the farther output");
        helper.assertTrue(countChestItem(helper, farRow[3], Items.STONE) == 0,
                "FARTHEST_FIRST must leave the nearer output empty while the farther one has room");

        BlockPos[] randomRow = placeItemDistributionRow(helper, 6);
        ChestBlockEntity randomInput = helper.getBlockEntity(randomRow[0]);
        installDistributionMode(helper, randomRow[1], DistributionMode.RANDOM);
        for (int i = 0; i < 24; i++) {
            randomInput.setItem(0, new ItemStack(Items.STONE, 8));
            tickPipe(helper, randomRow[1]);
        }
        int nearRandom = countChestItem(helper, randomRow[3], Items.STONE);
        int farRandom = countChestItem(helper, randomRow[4], Items.STONE);
        helper.assertTrue(nearRandom > 0 && farRandom > 0,
                "RANDOM must eventually send items to both outputs, got near=" + nearRandom + " far=" + farRandom);
        helper.assertTrue(nearRandom + farRandom == 24 * 8,
                "RANDOM must preserve every item across outputs");
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeDistributionRoundRobin(GameTestHelper helper) {
        BlockPos[] row = placeItemDistributionRow(helper, 2);
        ChestBlockEntity input = helper.getBlockEntity(row[0]);
        installDistributionMode(helper, row[1], DistributionMode.ROUND_ROBIN);
        input.setItem(0, new ItemStack(Items.STONE, 5));
        tickPipe(helper, row[1]);
        int near1 = countChestItem(helper, row[3], Items.STONE);
        int far1 = countChestItem(helper, row[4], Items.STONE);
        helper.assertTrue(near1 == 3 && far1 == 2,
                "ROUND_ROBIN must alternate items starting at the nearer output, got near=" + near1 + " far=" + far1);
        input.setItem(0, new ItemStack(Items.STONE, 5));
        tickPipe(helper, row[1]);
        int near2 = countChestItem(helper, row[3], Items.STONE);
        int far2 = countChestItem(helper, row[4], Items.STONE);
        helper.assertTrue(near2 == 5 && far2 == 5,
                "ROUND_ROBIN must continue from the stored cursor on the next tick, got near=" + near2 + " far=" + far2);
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeDistributionEnergyRoundRobin(GameTestHelper helper) {
        BlockPos src = new BlockPos(2, 1, 2);
        BlockPos pipePos = new BlockPos(3, 1, 2);
        BlockPos outA = new BlockPos(4, 1, 2);
        BlockPos outB = new BlockPos(3, 1, 3);
        helper.setBlock(src, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(pipePos, ModBlocks.PIPE_T1.get());
        helper.setBlock(outA, ModBlocks.ENERGY_STORAGE.get());
        helper.setBlock(outB, ModBlocks.ENERGY_STORAGE.get());
        EnergyStorageBlockEntity srcStorage = helper.getBlockEntity(src);
        EnergyStorageBlockEntity outStorageA = helper.getBlockEntity(outA);
        EnergyStorageBlockEntity outStorageB = helper.getBlockEntity(outB);
        srcStorage.getLongEnergyStorage(null).receiveEnergy(1000L, false);
        PipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        for (Direction dir : Direction.values()) {
            pipe.setSideMode(dir, PipeBlockEntity.MODE_NONE);
        }
        pipe.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        pipe.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        pipe.setSideMode(Direction.SOUTH, PipeBlockEntity.MODE_OUTPUT);
        installDistributionMode(helper, pipePos, DistributionMode.ROUND_ROBIN);
        tickPipe(helper, pipePos);
        helper.assertTrue(outStorageA.getOwnEnergy() == 500L && outStorageB.getOwnEnergy() == 500L,
                "Energy ROUND_ROBIN must split 1000 FE as 500/500, got " + outStorageA.getOwnEnergy()
                        + "/" + outStorageB.getOwnEnergy());
        helper.succeed();
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void pipeDistributionFluidRoundRobin(GameTestHelper helper) {
        BlockPos fluidSrc = new BlockPos(2, 1, 2);
        BlockPos fluidPipePos = new BlockPos(3, 1, 2);
        BlockPos fluidOutA = new BlockPos(4, 1, 2);
        BlockPos fluidOutB = new BlockPos(3, 1, 3);
        helper.setBlock(fluidSrc, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(fluidPipePos, ModBlocks.PIPE_T1.get());
        helper.setBlock(fluidOutA, ModBlocks.GENERATOR_T1.get());
        helper.setBlock(fluidOutB, ModBlocks.GENERATOR_T1.get());
        GeneratorBlockEntity fluidSource = helper.getBlockEntity(fluidSrc);
        GeneratorBlockEntity fluidA = helper.getBlockEntity(fluidOutA);
        GeneratorBlockEntity fluidB = helper.getBlockEntity(fluidOutB);
        fluidSource.getFluidTank().setFluid(new FluidStack(Fluids.LAVA, 1000));
        PipeBlockEntity fluidPipe = helper.getBlockEntity(fluidPipePos);
        for (Direction dir : Direction.values()) {
            fluidPipe.setSideMode(dir, PipeBlockEntity.MODE_NONE);
        }
        fluidPipe.setSideMode(Direction.WEST, PipeBlockEntity.MODE_INPUT);
        fluidPipe.setSideMode(Direction.EAST, PipeBlockEntity.MODE_OUTPUT);
        fluidPipe.setSideMode(Direction.SOUTH, PipeBlockEntity.MODE_OUTPUT);
        installDistributionMode(helper, fluidPipePos, DistributionMode.ROUND_ROBIN);
        tickPipe(helper, fluidPipePos);
        helper.assertTrue(fluidA.getFluidTank().getFluidAmount() == 500 && fluidB.getFluidTank().getFluidAmount() == 500,
                "Fluid ROUND_ROBIN must split 1000 mB as 500/500, got " + fluidA.getFluidTank().getFluidAmount()
                        + "/" + fluidB.getFluidTank().getFluidAmount());
        helper.succeed();
    }

    private static int countPlayerItem(Player player, Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int countItem(IItemHandler handler, Item item) {
        int count = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static CompoundTag stackTag(int slot, String id, int count) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Slot", slot);
        tag.putString("id", id);
        tag.putInt("count", count);
        return tag;
    }

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void forgedBlockEntityDataIsSanitized(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();

        CompoundTag inv = new CompoundTag();
        ListTag items = new ListTag();
        items.add(stackTag(0, "minecraft:diamond", 1));              // invalid fuel
        items.add(stackTag(2, "minecraft:stone", 99));               // residue: allowed item, count > 64
        items.add(stackTag(3, "mytime:capacity_upgrade", 99));       // upgrade: count > 32
        items.add(stackTag(4, "minecraft:stone", 5));                // invalid upgrade item
        inv.put("Items", items);
        inv.putInt("Size", GeneratorBlockEntity.SLOT_COUNT);
        CompoundTag tag = new CompoundTag();
        tag.putLong("Energy", Long.MAX_VALUE);
        tag.put("Inventory", inv);
        FluidTank waterTank = new FluidTank(10_000);
        waterTank.setFluid(new FluidStack(Fluids.WATER, 5_000));
        tag.put("FluidTank", waterTank.writeToNBT(level.registryAccess(), new CompoundTag()));
        ItemStack forged = new ItemStack(ModItems.GENERATOR_T1.get());
        BlockItem.setBlockEntityData(forged, ModBlockEntities.GENERATOR.get(), tag);

        BlockPos genPos = new BlockPos(2, 1, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, forged);
        helper.placeAt(player, player.getMainHandItem(), genPos.below(), Direction.UP);
        GeneratorBlockEntity generator = helper.getBlockEntity(genPos);
        helper.assertTrue(generator != null, "Forged generator item should place");
        helper.assertTrue(generator.getEnergyStored() == generator.getCapacity(),
                "Energy must clamp to capacity, got " + generator.getEnergyStored());
        helper.assertTrue(generator.getInventory().getStackInSlot(0).isEmpty(), "Invalid fuel must be cleared");
        helper.assertTrue(generator.getInventory().getStackInSlot(2).getCount() == 64,
                "Residue count must clamp to 64, got " + generator.getInventory().getStackInSlot(2).getCount());
        helper.assertTrue(generator.getInventory().getStackInSlot(3).getCount() == 32,
                "Upgrade count must clamp to 32, got " + generator.getInventory().getStackInSlot(3).getCount());
        helper.assertTrue(generator.getInventory().getStackInSlot(4).isEmpty(), "Non-upgrade item in an upgrade slot must be cleared");
        helper.assertTrue(generator.getFluidHandler().getFluidInTank(0).isEmpty(), "Invalid liquid (water) must be cleared from the fuel tank");

        CompoundTag sInv = new CompoundTag();
        ListTag sItems = new ListTag();
        sItems.add(stackTag(0, "minecraft:diamond", 1));              // invalid charge item
        sItems.add(stackTag(6, "mytime:efficiency_upgrade", 5));      // unsupported upgrade type
        sItems.add(stackTag(7, "mytime:capacity_upgrade", 99));       // count > 32
        sInv.put("Items", sItems);
        sInv.putInt("Size", EnergyStorageBlockEntity.SLOT_COUNT);
        CompoundTag sTag = new CompoundTag();
        sTag.putLong("Energy", Long.MAX_VALUE);
        sTag.put("Inventory", sInv);
        ItemStack forgedCell = new ItemStack(ModItems.ENERGY_STORAGE.get());
        BlockItem.setBlockEntityData(forgedCell, ModBlockEntities.ENERGY_STORAGE.get(), sTag);
        BlockPos cellPos = new BlockPos(5, 1, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, forgedCell);
        helper.placeAt(player, player.getMainHandItem(), cellPos.below(), Direction.UP);
        EnergyStorageBlockEntity cell = helper.getBlockEntity(cellPos);
        helper.assertTrue(cell != null, "Forged storage item should place");
        helper.assertTrue(cell.getOwnEnergy() == cell.ownCapacity(),
                "Storage energy must clamp to its capacity, got " + cell.getOwnEnergy());
        helper.assertTrue(cell.getInventory().getStackInSlot(0).isEmpty(), "Non-chargeable item in charge slot must be cleared");
        helper.assertTrue(cell.getInventory().getStackInSlot(6).isEmpty(), "Unsupported upgrade type must be cleared");
        helper.assertTrue(cell.getInventory().getStackInSlot(7).getCount() == 32,
                "Storage upgrade count must clamp to 32, got " + cell.getInventory().getStackInSlot(7).getCount());
        helper.succeed();
    }

    // ---------------------------------------------------------------------
    // Recipes
    // ---------------------------------------------------------------------

    @GameTest(templateNamespace = "mytime", template = "empty", timeoutTicks = 100)
    public static void recipesLoaded(GameTestHelper helper) {
        var recipeManager = helper.getLevel().getServer().getRecipeManager();
        String[] expected = {
                "generator_tier1", "wind_turbine_tier1", "solar_panel_tier1", "energy_storage",
                "tier_upgrade_2", "tier_upgrade_3", "tier_upgrade_4", "tier_upgrade_5",
                "capacity_upgrade", "efficiency_upgrade", "io_upgrade", "speed_upgrade", "wrench",
                "upgrade_generator_tier2", "upgrade_generator_tier3", "upgrade_generator_tier4", "upgrade_generator_tier5",
                "upgrade_wind_turbine_tier2", "upgrade_wind_turbine_tier3", "upgrade_wind_turbine_tier4", "upgrade_wind_turbine_tier5",
                "upgrade_solar_panel_tier2", "upgrade_solar_panel_tier3", "upgrade_solar_panel_tier4", "upgrade_solar_panel_tier5",
                "upgrade_energy_storage_tier2", "upgrade_energy_storage_tier3", "upgrade_energy_storage_tier4", "upgrade_energy_storage_tier5",
                "pipe_tier1", "filter_card", "distribution_card",
                "upgrade_pipe_tier2", "upgrade_pipe_tier3", "upgrade_pipe_tier4", "upgrade_pipe_tier5"
        };
        for (String name : expected) {
            helper.assertTrue(recipeManager.byKey(ResourceLocation.fromNamespaceAndPath(MyTimeMod.MOD_ID, name)).isPresent(),
                    "Missing recipe mytime:" + name);
        }

        // Crafting upgrade: wind_turbine_tier1 + tier_upgrade_2 -> wind_turbine_tier2 (shapeless)
        var recipe = recipeManager.byKey(ResourceLocation.fromNamespaceAndPath(MyTimeMod.MOD_ID, "upgrade_wind_turbine_tier2"));
        helper.assertTrue(recipe.isPresent(), "Missing wind turbine crafting upgrade recipe");
        CraftingRecipe crafting = (CraftingRecipe) recipe.get().value();
        helper.assertTrue(crafting.getResultItem(helper.getLevel().registryAccess()).is(ModItems.WIND_TURBINE_T2.get()),
                "Wind turbine crafting upgrade must produce wind_turbine_tier2");
        helper.assertTrue(crafting.getIngredients().size() == 2, "Crafting upgrade should take machine + core");

        var solarRecipe = recipeManager.byKey(ResourceLocation.fromNamespaceAndPath(MyTimeMod.MOD_ID, "upgrade_solar_panel_tier2"));
        helper.assertTrue(solarRecipe.isPresent(), "Missing solar panel crafting upgrade recipe");
        CraftingRecipe solarCrafting = (CraftingRecipe) solarRecipe.get().value();
        helper.assertTrue(solarCrafting.getResultItem(helper.getLevel().registryAccess()).is(ModItems.SOLAR_PANEL_T2.get()),
                "Solar crafting upgrade must produce solar_panel_tier2");

        var pipeRecipeOpt = recipeManager.byKey(ResourceLocation.fromNamespaceAndPath(MyTimeMod.MOD_ID, "upgrade_pipe_tier2"));
        helper.assertTrue(pipeRecipeOpt.isPresent(), "Missing duct upgrade recipe");
        CraftingRecipe pipeCrafting = (CraftingRecipe) pipeRecipeOpt.get().value();
        helper.assertTrue(pipeCrafting instanceof ShapedRecipe, "Duct upgrade recipe must be a shaped recipe");
        ShapedRecipe pipeShaped = (ShapedRecipe) pipeCrafting;
        ItemStack pipeResult = pipeShaped.getResultItem(helper.getLevel().registryAccess());
        helper.assertTrue(pipeResult.is(ModItems.PIPE_T2.get()) && pipeResult.getCount() == 8,
                "Duct upgrade recipe must yield 8 tier-2 ducts, got " + pipeResult);
        helper.assertTrue(pipeShaped.getWidth() == 3 && pipeShaped.getHeight() == 3, "Duct recipe must be a 3x3 ring");
        helper.assertTrue(pipeShaped.getIngredients().get(4).test(new ItemStack(ModItems.TIER_UPGRADE_2.get())),
                "Center ingredient must be tier_upgrade_2");
        int ring = 0;
        for (int i = 0; i < 9; i++) {
            if (i != 4 && pipeShaped.getIngredients().get(i).test(new ItemStack(ModItems.PIPE_T1.get()))) {
                ring++;
            }
        }
        helper.assertTrue(ring == 8, "All 8 surrounding ingredients must be tier-1 ducts, got " + ring);
        helper.succeed();
    }
}