package ua.gamedev.villagebounties.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import ua.gamedev.villagebounties.menu.GuildShopMenu;
import ua.gamedev.villagebounties.menu.GuildShopMenu.ShopOfferView;

public class GuildShopBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape COUNTER_SHAPE = Shapes.or(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 11.0D, 15.0D),
            Block.box(0.0D, 11.0D, 0.0D, 16.0D, 14.0D, 16.0D)
    );

    public GuildShopBlock(BlockBehaviour.Properties properties) {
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
        return COUNTER_SHAPE;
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
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            openShopMenu(serverPlayer, level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    public static void openShopMenu(ServerPlayer serverPlayer, Level level, BlockPos pos) {
        List<ShopOfferView> catalogViews = GuildShopMenu.defaultOffers();

        serverPlayer.openMenu(
                new SimpleMenuProvider(
                        (containerId, inv, p) -> new GuildShopMenu(
                                containerId,
                                inv,
                                ContainerLevelAccess.create(level, pos),
                                pos,
                                catalogViews
                        ),
                        Component.translatable("block.village_bounties.guild_shop")
                ),
                buf -> GuildShopMenu.writeMenuData(buf, pos)
        );
    }
}
