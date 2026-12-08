package ua.gamedev.villagebounties.bounty;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.shop.GuildShopCatalog;
import ua.gamedev.villagebounties.shop.GuildShopOffer;

/**
 * Shared server-side rank integration and utility mechanics helpers for guild artifacts
 * (such as Warden's Hunting Horn hostile highlighting and artifact rank verification).
 */
public final class GuildUtilityHelper {
    private GuildUtilityHelper() {
    }

    public static GuildRank getPlayerRank(Player player) {
        PlayerGuildData data = player.getData(ModAttachments.PLAYER_GUILD_DATA);
        return data.rank();
    }

    public static boolean hasRequiredRank(Player player, GuildRank requiredRank) {
        return getPlayerRank(player).isAtLeast(requiredRank);
    }

    public static Optional<GuildRank> requiredRankForItem(Item item) {
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        return GuildShopCatalog.allOffers().stream()
                .filter(offer -> offer.itemId().equals(itemId))
                .map(GuildShopOffer::requiredRank)
                .findFirst();
    }

    public static boolean canUseGuildArtifact(Player player, Item item) {
        return requiredRankForItem(item)
                .map(required -> hasRequiredRank(player, required))
                .orElse(true);
    }

    public static int highlightNearbyHostiles(ServerPlayer player) {
        return highlightNearbyHostiles(
                player,
                Config.hornScanRadius(),
                Config.hornGlowDurationTicks()
        );
    }

    public static int highlightNearbyHostiles(
            ServerPlayer player,
            double radiusBlocks,
            int glowDurationTicks
    ) {
        ServerLevel level = player.level();
        double clampedRadius = Math.clamp(radiusBlocks, 1.0D, 128.0D);
        int clampedDuration = Math.max(20, glowDurationTicks);
        double maxDistSqr = clampedRadius * clampedRadius;

        AABB box = player.getBoundingBox().inflate(clampedRadius);
        List<LivingEntity> hostiles = level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                entity -> entity != player
                        && entity.isAlive()
                        && !entity.isSpectator()
                        && isHostileEntity(entity)
                        && entity.distanceToSqr(player) <= maxDistSqr
        );

        for (LivingEntity hostile : hostiles) {
            hostile.addEffect(
                    new MobEffectInstance(MobEffects.GLOWING, clampedDuration, 0, false, true, true),
                    player
            );
        }
        return hostiles.size();
    }

    public static boolean isHostileEntity(LivingEntity entity) {
        return entity instanceof Enemy || entity.getType().getCategory() == MobCategory.MONSTER;
    }
}
