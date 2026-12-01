package ua.gamedev.villagebounties.block;

import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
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
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jspecify.annotations.Nullable;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;
import ua.gamedev.villagebounties.registry.ModBlockEntities;

public class BountyBoardBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final Identifier BOUNTY_BOARD_MENU_ID =
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "bounty_board");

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
            }

            Optional<MenuType<?>> menuTypeOpt = BuiltInRegistries.MENU.getOptional(BOUNTY_BOARD_MENU_ID);
            if (menuTypeOpt.isPresent()) {
                MenuType<?> menuType = menuTypeOpt.get();
                serverPlayer.openMenu(
                        new SimpleMenuProvider(
                                (containerId, inv, p) -> createMenuWithBlockPos(menuType, containerId, inv, level, pos),
                                Component.translatable("block.village_bounties.bounty_board")
                        ),
                        pos
                );
            } else {
                serverPlayer.sendOverlayMessage(
                        Component.translatable("message.village_bounties.bounty_board.placeholder")
                );
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static AbstractContainerMenu createMenuWithBlockPos(
            MenuType<?> menuType,
            int containerId,
            Inventory inventory,
            Level level,
            BlockPos pos
    ) {
        RegistryFriendlyByteBuf buf =
                new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        try {
            buf.writeBlockPos(pos);
            return menuType.create(containerId, inventory, buf);
        } finally {
            buf.release();
        }
    }
}
