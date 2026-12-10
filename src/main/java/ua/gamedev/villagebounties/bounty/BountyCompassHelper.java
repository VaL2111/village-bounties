package ua.gamedev.villagebounties.bounty;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.event.BountyEventHandler;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModDataComponents;
import ua.gamedev.villagebounties.registry.ModDataComponents.CompassMode;
import ua.gamedev.villagebounties.registry.ModDataComponents.CompassTarget;

/**
 * Server-side target lookup helpers for Tracker's Compass ({@code village_bounties:trackers_compass}).
 * Supports locating the nearest Bounty Board / Village settlement as well as the nearest loaded mob
 * matching an incomplete active {@link BountyType#HUNT} contract.
 */
public final class BountyCompassHelper {
    private BountyCompassHelper() {
    }

    public static CompassTarget resolveTarget(ServerPlayer player, CompassMode mode) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(mode, "mode");

        Optional<GlobalPos> targetPos = switch (mode) {
            case VILLAGE -> findNearestSettlementOrBoard(player);
            case BOUNTY_TARGET -> findNearestHuntTargetPos(player);
        };
        return new CompassTarget(mode, targetPos);
    }

    public static CompassTarget cycleModeAndUpdate(ServerPlayer player, ItemStack compassStack) {
        CompassTarget current = compassStack.getOrDefault(
                ModDataComponents.COMPASS_TARGET.get(),
                CompassTarget.DEFAULT
        );
        CompassTarget updated = resolveTarget(player, current.mode().next());
        compassStack.set(ModDataComponents.COMPASS_TARGET.get(), updated);
        return updated;
    }

    public static CompassTarget refreshTargetInPlace(ServerPlayer player, ItemStack compassStack) {
        CompassTarget current = compassStack.getOrDefault(
                ModDataComponents.COMPASS_TARGET.get(),
                CompassTarget.DEFAULT
        );
        CompassTarget updated = resolveTarget(player, current.mode());
        if (!current.equals(updated)) {
            compassStack.set(ModDataComponents.COMPASS_TARGET.get(), updated);
        }
        return updated;
    }

    public static Optional<GlobalPos> findNearestSettlementOrBoard(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos origin = player.blockPosition();

        Optional<BlockPos> loadedBoard = findNearestLoadedBoard(
                level,
                origin,
                Config.compassBoardScanChunks()
        );
        if (loadedBoard.isPresent()) {
            return Optional.of(GlobalPos.of(level.dimension(), loadedBoard.get()));
        }

        BlockPos villagePos = level.findNearestMapStructure(
                StructureTags.VILLAGE,
                origin,
                Config.compassVillageSearchChunks(),
                false
        );
        if (villagePos != null) {
            return Optional.of(GlobalPos.of(level.dimension(), villagePos.immutable()));
        }
        return Optional.empty();
    }

    public static Optional<BlockPos> findNearestLoadedBoard(
            ServerLevel level,
            BlockPos origin,
            int chunkRadius
    ) {
        int clampedRadius = Math.clamp(chunkRadius, 1, 16);
        int centerChunkX = SectionPos.blockToSectionCoord(origin.getX());
        int centerChunkZ = SectionPos.blockToSectionCoord(origin.getZ());
        ServerChunkCache chunkSource = level.getChunkSource();

        BlockPos bestPos = null;
        double bestDistSqr = Double.MAX_VALUE;

        for (int dx = -clampedRadius; dx <= clampedRadius; dx++) {
            for (int dz = -clampedRadius; dz <= clampedRadius; dz++) {
                LevelChunk chunk = chunkSource.getChunkNow(centerChunkX + dx, centerChunkZ + dz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof BountyBoardBlockEntity
                            && !blockEntity.isRemoved()
                            && chunk.getBlockState(blockEntity.getBlockPos()).is(ModBlocks.BOUNTY_BOARD.get())) {
                        BlockPos candidate = blockEntity.getBlockPos();
                        double distSqr = candidate.distSqr(origin);
                        if (distSqr < bestDistSqr) {
                            bestDistSqr = distSqr;
                            bestPos = candidate.immutable();
                        }
                    }
                }
            }
        }
        return Optional.ofNullable(bestPos);
    }

    public static Optional<GlobalPos> findNearestHuntTargetPos(ServerPlayer player) {
        return findNearestHuntTargetEntity(player)
                .map(entity -> GlobalPos.of(player.level().dimension(), entity.blockPosition().immutable()));
    }

    public static Optional<LivingEntity> findNearestHuntTargetEntity(ServerPlayer player) {
        double radius = Config.compassEntitySearchRadius();
        return findNearestHuntTargetEntity(player, radius, true)
                .or(() -> findNearestHuntTargetEntity(player, radius, false));
    }

    public static Optional<LivingEntity> findNearestHuntTargetEntity(
            ServerPlayer player,
            double searchRadius,
            boolean requireEnvironmentCondition
    ) {
        ServerLevel level = player.level();
        PlayerGuildData data = player.getData(ModAttachments.PLAYER_GUILD_DATA);
        if (data.activeBounties().isEmpty()) {
            return Optional.empty();
        }

        Set<Identifier> eligibleTargets = collectEligibleHuntTargets(
                data.activeBounties(),
                level,
                requireEnvironmentCondition
        );
        if (eligibleTargets.isEmpty()) {
            return Optional.empty();
        }

        double clampedRadius = Math.clamp(searchRadius, 8.0D, 256.0D);
        AABB searchBox = player.getBoundingBox().inflate(clampedRadius);
        List<LivingEntity> matches = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity != player
                        && entity.isAlive()
                        && !entity.isSpectator()
                        && eligibleTargets.contains(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))
        );

        return matches.stream()
                .min(Comparator.comparingDouble(player::distanceToSqr));
    }

    public static Set<Identifier> collectEligibleHuntTargets(
            List<ActiveBounty> activeBounties,
            ServerLevel level,
            boolean requireEnvironmentCondition
    ) {
        Set<Identifier> targetIds = new HashSet<>();
        for (ActiveBounty active : activeBounties) {
            BountyContract contract = active.contract();
            if (contract.type() != BountyType.HUNT || active.progress() >= contract.targetCount()) {
                continue;
            }
            if (!requireEnvironmentCondition
                    || BountyEventHandler.isEnvironmentConditionMet(contract.condition(), level)) {
                targetIds.add(contract.targetId());
            }
        }
        return Set.copyOf(targetIds);
    }
}
