package ua.gamedev.villagebounties.menu;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModMenus;

public class BountyBoardMenu extends AbstractContainerMenu {
    public static final int DATA_SECONDS_UNTIL_ROTATION = 0;
    public static final int DATA_COUNT = 1;

    private static final StreamCodec<ByteBuf, List<BountyContract>> CONTRACT_LIST_STREAM_CODEC =
            BountyContract.STREAM_CODEC.apply(ByteBufCodecs.list());

    private final Player player;
    private final ContainerLevelAccess access;
    private final BlockPos boardPos;
    private final List<BountyContract> fallbackContracts;
    private final ContainerData boardData;

    public BountyBoardMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, BlockPos.ZERO);
    }

    public BountyBoardMenu(int containerId, Inventory playerInventory, BlockPos boardPos) {
        this(
                containerId,
                playerInventory,
                playerInventory.player.level().isClientSide()
                        ? ContainerLevelAccess.NULL
                        : ContainerLevelAccess.create(playerInventory.player.level(), boardPos),
                boardPos,
                List.of(),
                createLiveRotationData(playerInventory.player.level(), boardPos)
        );
    }

    public BountyBoardMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos boardPos,
            List<BountyContract> availableContracts,
            int ticksUntilRotation
    ) {
        this(
                containerId,
                playerInventory,
                playerInventory.player.level().isClientSide()
                        ? ContainerLevelAccess.NULL
                        : ContainerLevelAccess.create(playerInventory.player.level(), boardPos),
                boardPos,
                availableContracts,
                createStaticRotationData(ticksUntilRotation)
        );
    }

    public BountyBoardMenu(
            int containerId,
            Inventory playerInventory,
            ContainerLevelAccess access,
            BlockPos boardPos,
            List<BountyContract> fallbackContracts,
            ContainerData boardData
    ) {
        super(ModMenus.BOUNTY_BOARD.get(), containerId);
        Objects.requireNonNull(boardPos, "boardPos");
        Objects.requireNonNull(fallbackContracts, "fallbackContracts");
        checkContainerDataCount(boardData, DATA_COUNT);

        this.player = playerInventory.player;
        this.access = access;
        this.boardPos = boardPos.immutable();
        this.fallbackContracts = List.copyOf(fallbackContracts);
        this.boardData = boardData;

        this.addDataSlots(this.boardData);
    }

    public static BountyBoardMenu fromNetwork(
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf buf
    ) {
        BlockPos pos = buf.readBlockPos();
        if (buf.isReadable()) {
            List<BountyContract> contracts = CONTRACT_LIST_STREAM_CODEC.decode(buf);
            int ticksUntilRotation = ByteBufCodecs.VAR_INT.decode(buf);
            return new BountyBoardMenu(containerId, playerInventory, pos, contracts, ticksUntilRotation);
        }
        return new BountyBoardMenu(containerId, playerInventory, pos);
    }

    public static void writeMenuData(
            RegistryFriendlyByteBuf buf,
            BlockPos boardPos,
            List<BountyContract> availableContracts,
            int ticksUntilRotation
    ) {
        buf.writeBlockPos(boardPos);
        CONTRACT_LIST_STREAM_CODEC.encode(buf, availableContracts);
        ByteBufCodecs.VAR_INT.encode(buf, Math.max(0, ticksUntilRotation));
    }

    private static ContainerData createLiveRotationData(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return new SimpleContainerData(DATA_COUNT);
        }
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index == DATA_SECONDS_UNTIL_ROTATION
                        && level.getBlockEntity(pos) instanceof BountyBoardBlockEntity board) {
                    return Math.clamp(board.secondsUntilNextRotation(level.getGameTime()), 0, Short.MAX_VALUE);
                }
                return 0;
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    private static ContainerData createStaticRotationData(int ticksUntilRotation) {
        SimpleContainerData data = new SimpleContainerData(DATA_COUNT);
        int seconds = Math.clamp((Math.max(0, ticksUntilRotation) + 19) / 20, 0, Short.MAX_VALUE);
        data.set(DATA_SECONDS_UNTIL_ROTATION, seconds);
        return data;
    }

    public Player player() {
        return this.player;
    }

    public BlockPos boardPos() {
        return this.boardPos;
    }

    public List<BountyContract> availableContracts() {
        Level level = this.player.level();
        if (level.getBlockEntity(this.boardPos) instanceof BountyBoardBlockEntity board && board.isInitialized()) {
            return board.contracts();
        }
        return this.fallbackContracts;
    }

    public int secondsUntilRotation() {
        int synced = this.boardData.get(DATA_SECONDS_UNTIL_ROTATION);
        if (synced > 0) {
            return synced;
        }
        Level level = this.player.level();
        if (level.getBlockEntity(this.boardPos) instanceof BountyBoardBlockEntity board) {
            return board.secondsUntilNextRotation(level.getGameTime());
        }
        return 0;
    }

    public PlayerGuildData playerGuildData() {
        return this.player.getData(ModAttachments.PLAYER_GUILD_DATA);
    }

    public int maxActiveBounties() {
        return Config.maxActiveBounties();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ModBlocks.BOUNTY_BOARD.get());
    }
}
