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
import org.jspecify.annotations.Nullable;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;
import ua.gamedev.villagebounties.menu.BountyBoardMenu;
import ua.gamedev.villagebounties.registry.ModBlockEntities;

public class BountyBoardBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public BountyBoardBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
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
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (level.getBlockEntity(pos) instanceof BountyBoardBlockEntity board) {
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
            }
        }
        return InteractionResult.SUCCESS;
    }
}
