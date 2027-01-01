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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

public class PipeBlock extends BaseEntityBlock {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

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
                .setValue(NORTH, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(EAST, false).setValue(UP, false).setValue(DOWN, false));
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
        builder.add(NORTH, SOUTH, WEST, EAST, UP, DOWN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    public static BooleanProperty connectionProperty(Direction dir) {
        return switch (dir) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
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
            boolean connected = canConnectTo(level, pos, dir, level.getBlockState(pos.relative(dir)));
            result = result.setValue(connectionProperty(dir), connected);
        }
        return result;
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
        return state.setValue(connectionProperty(facing), canConnectTo(level, currentPos, facing, facingState));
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

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE;
        for (Direction dir : Direction.values()) {
            if (state.getValue(connectionProperty(dir))) {
                shape = Shapes.or(shape, ARMS[dir.ordinal()]);
            }
        }
        return shape;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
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
    private static Direction hitArmDirection(BlockState state, BlockHitResult hitResult, BlockPos pos) {
        Vec3 hit = hitResult.getLocation();
        double lx = hit.x - pos.getX();
        double ly = hit.y - pos.getY();
        double lz = hit.z - pos.getZ();
        final double lo = 5.0D / 16.0D;
        final double hi = 11.0D / 16.0D;
        final double epsilon = 1.0E-4D;
        double best = epsilon;
        Direction result = null;
        if (state.getValue(EAST) && lx - hi > best) {
            best = lx - hi;
            result = Direction.EAST;
        }
        if (state.getValue(WEST) && lo - lx > best) {
            best = lo - lx;
            result = Direction.WEST;
        }
        if (state.getValue(SOUTH) && lz - hi > best) {
            best = lz - hi;
            result = Direction.SOUTH;
        }
        if (state.getValue(NORTH) && lo - lz > best) {
            best = lo - lz;
            result = Direction.NORTH;
        }
        if (state.getValue(UP) && ly - hi > best) {
            best = ly - hi;
            result = Direction.UP;
        }
        if (state.getValue(DOWN) && lo - ly > best) {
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
                Direction armDir = hitArmDirection(state, hitResult, pos);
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
        return openPipeMenu(level, pos, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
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

    private ItemInteractionResult openPipeMenu(Level level, BlockPos pos, Player player) {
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
