package ua.gamedev.villagebounties.event;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.Nullable;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.bounty.ActiveBounty;
import ua.gamedev.villagebounties.bounty.BountyCondition;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.bounty.BountyType;
import ua.gamedev.villagebounties.bounty.GuildRecallHelper;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.registry.ModAttachments;

@EventBusSubscriber(modid = VillageBounties.MODID)
public final class BountyEventHandler {
    private static final long NIGHT_START_TICK = 12542L;
    private static final long NIGHT_END_TICK = 23459L;
    private static final long TICKS_PER_DAY = 24000L;

    private BountyEventHandler() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        Level level = victim.level();
        if (level.isClientSide()) {
            return;
        }

        DamageSource source = event.getSource();
        ServerPlayer killer = resolveKiller(victim, source);
        if (killer == null) {
            return;
        }

        PlayerGuildData data = killer.getData(ModAttachments.PLAYER_GUILD_DATA);
        List<ActiveBounty> currentList = data.activeBounties();
        if (currentList.isEmpty()) {
            return;
        }

        Identifier victimTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
        List<ActiveBounty> updatedList = new ArrayList<>(currentList.size());
        boolean anyChanged = false;

        for (ActiveBounty active : currentList) {
            BountyContract contract = active.contract();
            if (contract.type() == BountyType.HUNT
                    && active.progress() < contract.targetCount()
                    && contract.targetId().equals(victimTypeId)
                    && matchesCondition(contract.condition(), killer, victim, source)) {

                ActiveBounty incremented = active.withIncrementedProgress(1);
                updatedList.add(incremented);
                anyChanged = true;

                notifyKillProgress(killer, contract, incremented.progress());
            } else {
                updatedList.add(active);
            }
        }

        if (anyChanged) {
            killer.setData(ModAttachments.PLAYER_GUILD_DATA, data.withUpdatedBounties(updatedList));
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && !player.level().isClientSide()
                && event.getInflictedDamage() > 0.0F) {
            GuildRecallHelper.interruptActiveRecallOnDamage(player);
        }
    }

    public static boolean matchesCondition(
            BountyCondition condition,
            ServerPlayer killer,
            LivingEntity victim,
            DamageSource source
    ) {
        Level level = victim.level();
        return switch (condition) {
            case NONE -> true;
            case NIGHT_ONLY -> isNightTime(level);
            case RAIN_OR_THUNDER -> level.isRaining() || level.isThundering();
            case NETHER_ONLY -> level.dimension().equals(Level.NETHER);
            case RANGED_WEAPON -> isRangedKill(source);
        };
    }

    public static boolean isEnvironmentConditionMet(BountyCondition condition, Level level) {
        return switch (condition) {
            case NONE, RANGED_WEAPON -> true;
            case NIGHT_ONLY -> isNightTime(level);
            case RAIN_OR_THUNDER -> level.isRaining() || level.isThundering();
            case NETHER_ONLY -> level.dimension().equals(Level.NETHER);
        };
    }

    public static boolean isNightTime(Level level) {
        if (level.dimensionType().hasFixedTime()) {
            return false;
        }
        long timeOfDay = Math.floorMod(level.getDefaultClockTime(), TICKS_PER_DAY);
        return timeOfDay >= NIGHT_START_TICK && timeOfDay <= NIGHT_END_TICK;
    }

    public static boolean isRangedKill(DamageSource source) {
        return source.getDirectEntity() instanceof Projectile || source.is(DamageTypeTags.IS_PROJECTILE);
    }

    private static @Nullable ServerPlayer resolveKiller(LivingEntity victim, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer directKiller) {
            return directKiller;
        }
        if (victim.getKillCredit() instanceof ServerPlayer creditKiller) {
            return creditKiller;
        }
        return null;
    }

    private static void notifyKillProgress(ServerPlayer player, BountyContract contract, int newProgress) {
        int target = contract.targetCount();
        if (newProgress >= target) {
            player.level().playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS,
                    0.8F,
                    1.2F
            );
            player.sendOverlayMessage(
                    Component.translatable(
                            "message.village_bounties.bounty_ready_to_claim",
                            contract.targetDisplayName(),
                            newProgress,
                            target
                    ).withStyle(ChatFormatting.GREEN)
            );
        } else {
            player.sendOverlayMessage(
                    Component.translatable(
                            "message.village_bounties.bounty_progress",
                            contract.targetDisplayName(),
                            newProgress,
                            target
                    ).withStyle(ChatFormatting.YELLOW)
            );
        }
    }
}
