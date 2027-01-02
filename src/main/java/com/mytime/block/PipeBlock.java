package com.mytime.block;

import com.mojang.serialization.MapCodec;
import com.mytime.ModBlockEntities;
import com.mytime.item.TierUpgradeItem;
import com.mytime.util.ChemicalCompat;
import com.mytime.util.WrenchDismantle;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

public class PipeBlock extends BaseEntityBlock {
    // Compact per-side visual states (0 hidden, 1 input, 2 output, 3 neutral pipe-to-pipe).
    // A single 4-value property per direction keeps the blockstate table at 4^6 = 4096 states.
    public static final int KIND_NONE = 0;
    public static final int KIND_INPUT = 1;
    public static final int KIND_OUTPUT = 2;
    public static final int KIND_NEUTRAL = 3;
    public static final IntegerProperty NORTH_STATE = IntegerProperty.create("north_state", 0, 3);
    public static final IntegerProperty SOUTH_STATE = IntegerProperty.create("south_state", 0, 3);
    public static final IntegerProperty WEST_STATE = IntegerProperty.create("west_state", 0, 3);
    public static final IntegerProperty EAST_STATE = IntegerProperty.create("east_state", 0, 3);
    public static final IntegerProperty UP_STATE = IntegerProperty.create("up_state", 0, 3);
    public static final IntegerProperty DOWN_STATE = IntegerProperty.create("down_state", 0, 3);

    private static final VoxelShape CORE = Block.box(5.0D, 5.0D, 5.0D, 11.0D, 11.0D, 11.0D);
    private static final VoxelShape[] ARMS = new VoxelShape[]{
            Block.box(5.0D, 0.0D, 5.0D, 11.0D, 5.0D, 11.0D),   // DOWN
            Block.box(5.0D, 11.0D, 5.0D, 11.0D, 16.0D, 11.0D), // UP
            Block.box(5.0D, 5.0D, 0.0D, 11.0D, 11.0D, 5.0D),   // NORTH
            Block.box(5.0D, 5.0D, 11.0D, 11.0D, 11.0D, 16.0D), // SOUTH
            Block.box(0.0D, 5.0D, 5.0D, 5.0D, 11.0D, 11.0D),   // WEST
            Block.box(11.0D, 5.0D, 5.0D, 16.0D, 11.0D, 11.0D)  // EAST
    };

    private final int tier;

    public PipeBlock(int tier, Properties properties) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any()
                .setValue(NORTH_STATE, KIND_NONE).setValue(SOUTH_STATE, KIND_NONE).setValue(WEST_STATE, KIND_NONE)
                .setValue(EAST_STATE, KIND_NONE).setValue(UP_STATE, KIND_NONE).setValue(DOWN_STATE, KIND_NONE));
    }

    public int getTier() {
        return tier;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new PipeBlock(this.tier, properties));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH_STATE, SOUTH_STATE, WEST_STATE, EAST_STATE, UP_STATE, DOWN_STATE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    public static IntegerProperty stateProperty(Direction dir) {
        return switch (dir) {
            case NORTH -> NORTH_STATE;
            case SOUTH -> SOUTH_STATE;
            case WEST -> WEST_STATE;
            case EAST -> EAST_STATE;
            case UP -> UP_STATE;
            case DOWN -> DOWN_STATE;
        };
    }

    /**
     * Updates one side's visual state:
     * - no compatible neighbour -> hidden;
     * - another duct -> neutral connection arm (original texture);
     * - a capability-bearing machine -> hidden when mode NONE, blue arm when INPUT, orange-red arm when OUTPUT.
     */
    private static BlockState applyConnection(BlockState state, BlockGetter level, BlockPos pos, Direction dir, BlockState neighborState) {
        boolean canConnect = canConnectTo(level, pos, dir, neighborState);
        int kind = KIND_NONE;
        if (canConnect) {
            if (neighborState.getBlock() instanceof PipeBlock) {
                kind = KIND_NEUTRAL;
            } else {
                int mode = PipeBlockEntity.MODE_OUTPUT;
                if (level instanceof Level actualLevel && actualLevel.getBlockEntity(pos) instanceof PipeBlockEntity pipe) {
                    mode = pipe.getSideMode(dir);
                }
                kind = mode == PipeBlockEntity.MODE_NONE ? KIND_NONE
                        : mode == PipeBlockEntity.MODE_INPUT ? KIND_INPUT : KIND_OUTPUT;
            }
        }
        return state.setValue(stateProperty(dir), kind);
    }

    /** A duct renders an arm toward another duct or toward any block exposing a supported capability. */
    public static boolean canConnectTo(BlockGetter level, BlockPos pos, Direction dir, BlockState neighborState) {
        if (neighborState.getBlock() instanceof PipeBlock) {
            return true;
        }
        if (neighborState.isAir()) {
            return false;
        }
        if (level instanceof Level actualLevel) {
            BlockPos neighborPos = pos.relative(dir);
            Direction side = dir.getOpposite();
            if (actualLevel.getCapability(Capabilities.EnergyStorage.BLOCK, neighborPos, side) != null) {
                return true;
            }
            if (actualLevel.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, side) != null) {
                return true;
            }
            if (actualLevel.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, side) != null) {
                return true;
            }
            return ChemicalCompat.canConnect(actualLevel, neighborPos, side);
        }
        return false;
    }

    private static BlockState updatedConnections(BlockState state, BlockGetter level, BlockPos pos) {
        BlockState result = state;
        for (Direction dir : Direction.values()) {
            result = applyConnection(result, level, pos, dir, level.getBlockState(pos.relative(dir)));
        }
        return result;
    }

    /** Recomputes all arm/visual blockstate properties for the pipe at {@code pos}. */
    public static void refreshVisualState(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PipeBlock)) {
            return;
        }
        BlockState updated = updatedConnections(state, level, pos);
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return updatedConnections(defaultBlockState(), level, pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction facing, BlockState facingState,
                                  LevelAccessor level, BlockPos currentPos, BlockPos facingPos) {
        return applyConnection(state, level, currentPos, facing, facingState);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide) {
            BlockState updated = updatedConnections(state, level, pos);
            if (updated != state) {
                level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
            }
            PipeBlockEntity.invalidateNetwork(level);
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && state.getBlock() == this) {
            BlockState updated = updatedConnections(state, level, pos);
            if (updated != state) {
                level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
            }
            PipeBlockEntity.invalidateNetwork(level);
        }
    }

    /**
     * Selection/hit shape: keeps an invisible hit target on a hidden (NONE) side whose neighbour is
     * still a compatible duct/machine, so SHIFT+wrench on that gap can cycle it back to OUTPUT.
     */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE;
        for (Direction dir : Direction.values()) {
            int kind = state.getValue(stateProperty(dir));
            boolean hiddenReconnectHitbox = kind == KIND_NONE
                    && canConnectTo(level, pos, dir, level.getBlockState(pos.relative(dir)));
            if (kind != KIND_NONE || hiddenReconnectHitbox) {
                shape = Shapes.or(shape, ARMS[dir.ordinal()]);
            }
        }
        return shape;
    }

    /** Physical collision only has arms that are actually rendered (hidden NONE sides leave a real gap). */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE;
        for (Direction dir : Direction.values()) {
            if (state.getValue(stateProperty(dir)) != KIND_NONE) {
                shape = Shapes.or(shape, ARMS[dir.ordinal()]);
            }
        }
        return shape;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PipeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.PIPE.get(), PipeBlockEntity::serverTick);
    }

    /**
     * Returns which connected arm the player clicked, or null when the central core was clicked.
     * Arms extend past the 5..11 core box; the coordinate with the largest overshoot past that
     * box identifies the arm even when clicking the arm's side face (e.g. the top of an east arm).
     */
    @Nullable
    private static Direction hitArmDirection(BlockHitResult hitResult, BlockPos pos) {
        Vec3 hit = hitResult.getLocation();
        double lx = hit.x - pos.getX();
        double ly = hit.y - pos.getY();
        double lz = hit.z - pos.getZ();
        final double lo = 5.0D / 16.0D;
        final double hi = 11.0D / 16.0D;
        final double epsilon = 1.0E-4D;
        double best = epsilon;
        Direction result = null;
        if (lx - hi > best) {
            best = lx - hi;
            result = Direction.EAST;
        }
        if (lo - lx > best) {
            best = lo - lx;
            result = Direction.WEST;
        }
        if (lz - hi > best) {
            best = lz - hi;
            result = Direction.SOUTH;
        }
        if (lo - lz > best) {
            best = lo - lz;
            result = Direction.NORTH;
        }
        if (ly - hi > best) {
            best = ly - hi;
            result = Direction.UP;
        }
        if (lo - ly > best) {
            result = Direction.DOWN;
        }
        return result;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (WrenchDismantle.isWrench(stack) && player.isSecondaryUseActive()) {
            if (level.isClientSide) {
                return ItemInteractionResult.SUCCESS;
            }
            if (level.getBlockEntity(pos) instanceof PipeBlockEntity pipe) {
                // Clicking a connected arm cycles that side's mode; clicking the core dismantles the duct.
                Direction armDir = hitArmDirection(hitResult, pos);
                if (armDir != null) {
                    int mode = pipe.cycleSideMode(armDir);
                    if (player instanceof ServerPlayer serverPlayer) {
                        String dirLabel = Component.translatable("gui.mytime.dir." + armDir.getName()).getString();
                        String modeLabel = Component.translatable("message.mytime.pipe_mode." + modeKey(mode)).getString();
                        serverPlayer.displayClientMessage(Component.translatable("message.mytime.pipe_mode",
                                dirLabel, modeLabel).withStyle(ChatFormatting.AQUA), true);
                    }
                    level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F,
                            mode == PipeBlockEntity.MODE_NONE ? 0.6F : 1.3F);
                    return ItemInteractionResult.CONSUME;
                }
                if (player instanceof ServerPlayer serverPlayer
                        && WrenchDismantle.tryDismantle(level, pos, serverPlayer)) {
                    return ItemInteractionResult.CONSUME;
                }
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player.isSecondaryUseActive()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getItem() instanceof TierUpgradeItem upgrade) {
            return tryUpgrade(stack, level, pos, player, upgrade);
        }
        return openPipeMenu(level, pos, player, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (!canOpenPipeGui(level, pos, hitResult)) {
            notifyInputOnly(level, player);
            return level.isClientSide ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof PipeBlockEntity pipe && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(pipe, buffer -> buffer.writeBlockPos(pos));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    /**
     * The duct GUI (upgrade slots, filter card and distribution card) may only be opened from
     * an INPUT side. Output and NONE sides deliberately ignore normal right-click GUI opening.
     */
    public static boolean canOpenPipeGui(BlockGetter level, BlockPos pos, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof PipeBlockEntity pipe)) {
            return false;
        }
        Direction side = hitArmDirection(hitResult, pos);
        if (side == null) {
            side = hitResult.getDirection();
        }
        return pipe.getSideMode(side) == PipeBlockEntity.MODE_INPUT;
    }

    private static void notifyInputOnly(Level level, Player player) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable("message.mytime.pipe_gui_input_only")
                    .withStyle(ChatFormatting.YELLOW), true);
        }
    }

    private ItemInteractionResult tryUpgrade(ItemStack stack, Level level, BlockPos pos, Player player, TierUpgradeItem upgrade) {
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof PipeBlockEntity pipe)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        int currentTier = pipe.getTier();
        int targetTier = upgrade.getTargetTier();
        if (currentTier >= 5) {
            player.displayClientMessage(Component.translatable("message.mytime.max_tier").withStyle(ChatFormatting.YELLOW), true);
            return ItemInteractionResult.CONSUME;
        }
        if (targetTier != currentTier + 1) {
            player.displayClientMessage(Component.translatable("message.mytime.upgrade_wrong_target", currentTier + 1)
                    .withStyle(ChatFormatting.RED), true);
            return ItemInteractionResult.CONSUME;
        }
        int upgraded = PipeBlockEntity.upgradeNetwork(level, pos, targetTier);
        if (upgraded > 0) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.displayClientMessage(Component.translatable("message.mytime.pipe_upgraded", upgraded, targetTier)
                    .withStyle(ChatFormatting.GREEN), true);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
        }
        return ItemInteractionResult.CONSUME;
    }

    private ItemInteractionResult openPipeMenu(Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!canOpenPipeGui(level, pos, hitResult)) {
            notifyInputOnly(level, player);
            return ItemInteractionResult.CONSUME;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof PipeBlockEntity pipe && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(pipe, buffer -> buffer.writeBlockPos(pos));
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static String modeKey(int mode) {
        return switch (mode) {
            case PipeBlockEntity.MODE_OUTPUT -> "output";
            case PipeBlockEntity.MODE_NONE -> "none";
            default -> "input";
        };
    }

    @Nullable
    @Override
    protected net.minecraft.world.MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof net.minecraft.world.MenuProvider provider ? provider : null;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof PipeBlockEntity pipe && !pipe.isDismantled()) {
                pipe.dropContents(level, pos);
            }
            PipeBlockEntity.invalidateNetwork(level);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
