package ua.gamedev.villagebounties.menu;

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
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModMenus;

public class BountyBoardMenu extends AbstractContainerMenu {
    public static final int DATA_SECONDS_UNTIL_ROTATION = 0;
    public static final int DATA_COUNT = 1;

    private static final StreamCodec<io.netty.buffer.ByteBuf, List<BountyContract>> CONTRACT_LIST_STREAM_CODEC =
            BountyContract.STREAM_CODEC.apply(ByteBufCodecs.list());

    private final Player player;
    private final ContainerLevelAccess access;
    private final BlockPos boardPos;
    private final List<BountyContract> availableContracts;
    private final ContainerData boardData;

    public BountyBoardMenu(int containerId, Inventory playerInventory) {
        this(
                containerId,
                playerInventory,
                ContainerLevelAccess.NULL,
                BlockPos.ZERO,
                List.of(),
                createStaticRotationData(Config.BOARD_ROTATION_TICKS.getAsInt())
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
            List<BountyContract> availableContracts,
            ContainerData boardData
    ) {
        super(ModMenus.BOUNTY_BOARD.get(), containerId);
        Objects.requireNonNull(boardPos, "boardPos");
        Objects.requireNonNull(availableContracts, "availableContracts");
        checkContainerDataCount(boardData, DATA_COUNT);

        this.player = playerInventory.player;
        this.access = access;
        this.boardPos = boardPos.immutable();
        this.availableContracts = List.copyOf(availableContracts);
        this.boardData = boardData;

        this.addDataSlots(this.boardData);
    }

    public static BountyBoardMenu fromNetwork(
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf buf
    ) {
        BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
        List<BountyContract> contracts = CONTRACT_LIST_STREAM_CODEC.decode(buf);
        int ticksUntilRotation = ByteBufCodecs.VAR_INT.decode(buf);
        return new BountyBoardMenu(
                containerId,
                playerInventory,
                ContainerLevelAccess.NULL,
                pos,
                contracts,
                createStaticRotationData(ticksUntilRotation)
        );
    }

    public static void writeMenuData(
            RegistryFriendlyByteBuf buf,
            BlockPos boardPos,
            List<BountyContract> availableContracts,
            int ticksUntilRotation
    ) {
        BlockPos.STREAM_CODEC.encode(buf, boardPos);
        CONTRACT_LIST_STREAM_CODEC.encode(buf, availableContracts);
        ByteBufCodecs.VAR_INT.encode(buf, Math.max(0, ticksUntilRotation));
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
        return this.availableContracts;
    }

    public int secondsUntilRotation() {
        return Math.max(0, this.boardData.get(DATA_SECONDS_UNTIL_ROTATION));
    }

    public PlayerGuildData playerGuildData() {
        return this.player.getData(ModAttachments.PLAYER_GUILD_DATA);
    }

    public int maxActiveBounties() {
        return Config.MAX_ACTIVE_BOUNTIES.getAsInt();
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
