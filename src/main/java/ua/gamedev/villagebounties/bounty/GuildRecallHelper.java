package ua.gamedev.villagebounties.bounty;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModDataComponents;
import ua.gamedev.villagebounties.registry.ModUtilityItems;

/**
 * Server-side helpers for Guild Recall Medallion ({@code village_bounties:guild_recall_medallion}):
 * board binding, bound board validation across dimensions, safe landing spot resolution,
 * damage-interrupted channeling, and recall teleportation.
 */
public final class GuildRecallHelper {
    private static final int INTERRUPT_RECOVERY_COOLDOWN_TICKS = 20;

    public enum RecallResult {
        SUCCESS,
        UNBOUND,
        DIMENSION_MISSING,
        BOARD_MISSING,
        OBSTRUCTED
    }

    public record RecallDestination(ServerLevel level, Vec3 position, float yRot, float xRot) {
        public RecallDestination {
            Objects.requireNonNull(level, "level");
            Objects.requireNonNull(position, "position");
        }
    }

    private GuildRecallHelper() {
    }

    public static boolean isBountyBoard(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).is(ModBlocks.BOUNTY_BOARD.get());
    }

    public static Optional<GlobalPos> createBoardBinding(Level level, BlockPos pos) {
        if (!isBountyBoard(level, pos)) {
            return Optional.empty();
        }
        return Optional.of(GlobalPos.of(level.dimension(), pos.immutable()));
    }

    public static Optional<GlobalPos> bindMedallionToBoard(Level level, BlockPos pos, ItemStack medallionStack) {
        Optional<GlobalPos> binding = createBoardBinding(level, pos);
        binding.ifPresent(globalPos -> medallionStack.set(ModDataComponents.BOUND_BOARD_POS.get(), globalPos));
        return binding;
    }

    public static Optional<GlobalPos> getBoundBoardPos(ItemStack medallionStack) {
        return Optional.ofNullable(medallionStack.get(ModDataComponents.BOUND_BOARD_POS.get()));
    }

    public static boolean isBoundBoardPresent(MinecraftServer server, GlobalPos boundPos) {
        ServerLevel targetLevel = server.getLevel(boundPos.dimension());
        if (targetLevel == null) {
            return false;
        }
        return targetLevel.getBlockState(boundPos.pos()).is(ModBlocks.BOUNTY_BOARD.get());
    }

    public static RecallResult executeRecall(ServerPlayer player, ItemStack medallionStack) {
        return executeRecall(player, medallionStack.get(ModDataComponents.BOUND_BOARD_POS.get()));
    }

    public static RecallResult executeRecall(ServerPlayer player, @Nullable GlobalPos boundPos) {
        if (boundPos == null) {
            return RecallResult.UNBOUND;
        }

        MinecraftServer server = player.level().getServer();
        ServerLevel targetLevel = server.getLevel(boundPos.dimension());
        if (targetLevel == null) {
            return RecallResult.DIMENSION_MISSING;
        }

        BlockPos boardPos = boundPos.pos();
        if (!targetLevel.getBlockState(boardPos).is(ModBlocks.BOUNTY_BOARD.get())) {
            return RecallResult.BOARD_MISSING;
        }

        RecallDestination destination = findSafeRecallDestination(targetLevel, boardPos).orElse(null);
        if (destination == null) {
            return RecallResult.OBSTRUCTED;
        }

        ServerLevel originLevel = player.level();
        BlockPos departurePos = player.blockPosition();
        originLevel.playSound(
                null,
                departurePos,
                SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS,
                0.9F,
                1.0F
        );

        player.resetFallDistance();
        boolean teleported = player.teleportTo(
                destination.level(),
                destination.position().x,
                destination.position().y,
                destination.position().z,
                Set.of(),
                destination.yRot(),
                destination.xRot(),
                true
        );
        if (!teleported) {
            return RecallResult.OBSTRUCTED;
        }

        destination.level().playSound(
                null,
                BlockPos.containing(destination.position()),
                SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS,
                1.0F,
                1.1F
        );
        return RecallResult.SUCCESS;
    }

    public static Optional<RecallDestination> findSafeRecallDestination(ServerLevel level, BlockPos boardPos) {
        BlockState boardState = level.getBlockState(boardPos);
        Direction front = boardState.hasProperty(HorizontalDirectionalBlock.FACING)
                ? boardState.getValue(HorizontalDirectionalBlock.FACING)
                : Direction.NORTH;

        List<BlockPos> candidates = buildCandidatePositions(boardPos, front);
        for (BlockPos feetPos : candidates) {
            if (isSafeStandingSpot(level, feetPos)) {
                Vec3 standVec = new Vec3(
                        feetPos.getX() + 0.5D,
                        feetPos.getY(),
                        feetPos.getZ() + 0.5D
                );
                float yRot = computeYawTowards(standVec, Vec3.atCenterOf(boardPos));
                return Optional.of(new RecallDestination(level, standVec, yRot, 0.0F));
            }
        }
        return Optional.empty();
    }

    public static boolean isChannelingRecallMedallion(ServerPlayer player) {
        return player.isUsingItem()
                && player.getUseItem().is(ModUtilityItems.GUILD_RECALL_MEDALLION.get());
    }

    public static boolean interruptActiveRecallOnDamage(ServerPlayer player) {
        if (!isChannelingRecallMedallion(player)) {
            return false;
        }
        ItemStack activeStack = player.getUseItem();
        player.stopUsingItem();
        if (!activeStack.isEmpty()) {
            player.getCooldowns().addCooldown(activeStack, INTERRUPT_RECOVERY_COOLDOWN_TICKS);
        }
        player.level().playSound(
                null,
                player.blockPosition(),
                SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                SoundSource.PLAYERS,
                0.8F,
                1.1F
        );
        player.sendOverlayMessage(
                Component.translatable("message.village_bounties.medallion.interrupted")
                        .withStyle(ChatFormatting.RED)
        );
        return true;
    }

    private static List<BlockPos> buildCandidatePositions(BlockPos boardPos, Direction front) {
        List<BlockPos> candidates = new ArrayList<>(24);
        int[] yOffsets = {0, -1, 1};

        // 1. Directly in front of the notice board
        for (int dy : yOffsets) {
            candidates.add(boardPos.relative(front).offset(0, dy, 0));
        }

        // 2. Remaining horizontal cardinal neighbors
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (dir != front) {
                for (int dy : yOffsets) {
                    candidates.add(boardPos.relative(dir).offset(0, dy, 0));
                }
            }
        }

        // 3. Diagonal horizontal neighbors
        int[][] diagonals = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
        for (int[] diag : diagonals) {
            for (int dy : yOffsets) {
                candidates.add(boardPos.offset(diag[0], dy, diag[1]));
            }
        }

        // 4. Fallback right above the board
        candidates.add(boardPos.above());
        return candidates;
    }

    private static boolean isSafeStandingSpot(ServerLevel level, BlockPos feetPos) {
        BlockPos belowPos = feetPos.below();
        BlockPos headPos = feetPos.above();

        BlockState belowState = level.getBlockState(belowPos);
        if (belowState.getCollisionShape(level, belowPos).isEmpty()) {
            return false;
        }

        return isPassableAndSafe(level, feetPos) && isPassableAndSafe(level, headPos);
    }

    private static boolean isPassableAndSafe(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        FluidState fluid = level.getFluidState(pos);
        return fluid.isEmpty();
    }

    private static float computeYawTowards(Vec3 from, Vec3 target) {
        double dx = target.x - from.x;
        double dz = target.z - from.z;
        return Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F);
    }
}
