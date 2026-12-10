package ua.gamedev.villagebounties.block.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.bounty.BountyGenerator;
import ua.gamedev.villagebounties.registry.ModBlockEntities;

public class BountyBoardBlockEntity extends BlockEntity {
    private static final String TAG_CONTRACTS = "contracts";
    private static final String TAG_NEXT_ROTATION = "next_rotation_game_time";
    private static final String TAG_INITIALIZED = "initialized";

    private final List<BountyContract> contracts = new ArrayList<>();
    private long nextRotationGameTime = -1L;
    private boolean initialized = false;
    private boolean customSchedulePinned = false;

    public BountyBoardBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BOUNTY_BOARD.get(), pos, blockState);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BountyBoardBlockEntity board) {
        if (level.isClientSide()) {
            return;
        }
        long gameTime = level.getGameTime();
        if (board.needsRotation(gameTime)) {
            board.rotateContracts(level, gameTime);
        }
    }

    public void ensureInitialized(Level level) {
        if (level.isClientSide()) {
            return;
        }
        long gameTime = level.getGameTime();
        if (needsRotation(gameTime)) {
            rotateContracts(level, gameTime);
        }
    }

    private boolean needsRotation(long currentGameTime) {
        if (!this.initialized || this.nextRotationGameTime < 0L || currentGameTime >= this.nextRotationGameTime) {
            return true;
        }
        // Guard against stale timestamps saved inside Jigsaw structure NBT templates
        if (!this.customSchedulePinned) {
            long maxExpectedWindow = currentGameTime + Config.boardRotationTicks();
            return this.nextRotationGameTime > maxExpectedWindow;
        }
        return false;
    }

    public void rotateContracts(Level level, long currentGameTime) {
        int poolSize = Config.boardPoolSize();
        int rotationInterval = Config.boardRotationTicks();

        List<BountyContract> generated = BountyGenerator.generatePool(level.getRandom(), poolSize);
        this.contracts.clear();
        this.contracts.addAll(generated);
        this.initialized = true;
        this.customSchedulePinned = false;
        this.nextRotationGameTime = currentGameTime + rotationInterval;
        markUpdated();
    }

    public void forceRotate(Level level) {
        if (!level.isClientSide()) {
            rotateContracts(level, level.getGameTime());
        }
    }

    public boolean isInitialized() {
        return this.initialized;
    }

    public List<BountyContract> contracts() {
        return Collections.unmodifiableList(this.contracts);
    }

    public Optional<BountyContract> findContract(UUID contractId) {
        for (BountyContract contract : this.contracts) {
            if (contract.contractId().equals(contractId)) {
                return Optional.of(contract);
            }
        }
        return Optional.empty();
    }

    public boolean removeContract(UUID contractId) {
        boolean removed = this.contracts.removeIf(contract -> contract.contractId().equals(contractId));
        if (removed) {
            markUpdated();
        }
        return removed;
    }

    public void setContracts(List<BountyContract> customContracts, long nextRotationGameTime) {
        Objects.requireNonNull(customContracts, "customContracts");
        this.contracts.clear();
        this.contracts.addAll(customContracts);
        this.initialized = true;
        this.customSchedulePinned = true;
        this.nextRotationGameTime = nextRotationGameTime;
        markUpdated();
    }

    public long nextRotationGameTime() {
        return this.nextRotationGameTime;
    }

    public long ticksUntilNextRotation(long currentGameTime) {
        if (this.nextRotationGameTime < 0L) {
            return 0L;
        }
        return Math.max(0L, this.nextRotationGameTime - currentGameTime);
    }

    public int secondsUntilNextRotation(long currentGameTime) {
        return (int) (ticksUntilNextRotation(currentGameTime) / 20L);
    }

    private void markUpdated() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(TAG_CONTRACTS, BountyContract.CODEC.listOf(), List.copyOf(this.contracts));
        output.putLong(TAG_NEXT_ROTATION, this.nextRotationGameTime);
        output.putBoolean(TAG_INITIALIZED, this.initialized);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.contracts.clear();
        input.read(TAG_CONTRACTS, BountyContract.CODEC.listOf()).ifPresent(this.contracts::addAll);
        this.nextRotationGameTime = input.getLongOr(TAG_NEXT_ROTATION, -1L);
        this.initialized = input.getBooleanOr(TAG_INITIALIZED, !this.contracts.isEmpty());
        this.customSchedulePinned = false;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }
}
