package ua.gamedev.villagebounties.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;
import ua.gamedev.villagebounties.menu.BountyBoardMenu;
import ua.gamedev.villagebounties.registry.ModBlockEntities;
import ua.gamedev.villagebounties.registry.ModUtilityItems;

public class BountyBoardBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape SHAPE_NORTH_SOUTH = Block.box(0.0D, 0.0D, 3.0D, 16.0D, 16.0D, 13.0D);
    private static final VoxelShape SHAPE_EAST_WEST = Block.box(3.0D, 0.0D, 0.0D, 13.0D, 16.0D, 16.0D);

    public BountyBoardBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context
    ) {
        Direction facing = state.getValue(FACING);
        return (facing.getAxis() == Direction.Axis.X) ? SHAPE_EAST_WEST : SHAPE_NORTH_SOUTH;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BountyBoardBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> type
    ) {
        if (level.isClientSide() || type != ModBlockEntities.BOUNTY_BOARD.get()) {
            return null;
        }
        return (lvl, pos, st, blockEntity) ->
                BountyBoardBlockEntity.serverTick(lvl, pos, st, (BountyBoardBlockEntity) blockEntity);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (player.isSecondaryUseActive() && isHoldingRecallMedallion(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            openBoardMenu(serverPlayer, level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    public static boolean openBoardMenu(ServerPlayer serverPlayer, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BountyBoardBlockEntity board)) {
            return false;
        }
        board.ensureInitialized(level);

        ContainerData liveRotationData = new ContainerData() {
            @Override
            public int get(int index) {
                if (index == BountyBoardMenu.DATA_SECONDS_UNTIL_ROTATION) {
                    return Math.clamp(board.secondsUntilNextRotation(level.getGameTime()), 0, Short.MAX_VALUE);
                }
                return 0;
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return BountyBoardMenu.DATA_COUNT;
            }
        };

        int ticksUntilRotation = (int) Math.min(
                Integer.MAX_VALUE,
                board.ticksUntilNextRotation(level.getGameTime())
        );

        serverPlayer.openMenu(
                new SimpleMenuProvider(
                        (containerId, inv, p) -> new BountyBoardMenu(
                                containerId,
                                inv,
                                ContainerLevelAccess.create(level, pos),
                                pos,
                                board.contracts(),
                                liveRotationData
                        ),
                        Component.translatable("block.village_bounties.bounty_board")
                ),
                buf -> BountyBoardMenu.writeMenuData(buf, pos, board.contracts(), ticksUntilRotation)
        );
        return true;
    }

    private static boolean isHoldingRecallMedallion(Player player) {
        return player.getMainHandItem().is(ModUtilityItems.GUILD_RECALL_MEDALLION.get())
                || player.getOffhandItem().is(ModUtilityItems.GUILD_RECALL_MEDALLION.get());
    }
}
