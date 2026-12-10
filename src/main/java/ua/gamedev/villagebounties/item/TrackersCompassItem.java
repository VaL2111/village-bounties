package ua.gamedev.villagebounties.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import ua.gamedev.villagebounties.bounty.BountyCompassHelper;
import ua.gamedev.villagebounties.bounty.GuildUtilityHelper;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.registry.ModDataComponents;
import ua.gamedev.villagebounties.registry.ModDataComponents.CompassMode;
import ua.gamedev.villagebounties.registry.ModDataComponents.CompassTarget;

public class TrackersCompassItem extends Item {
    private static final int ENTITY_TRACK_REFRESH_TICKS = 20;
    private static final int VILLAGE_TRACK_REFRESH_TICKS = 100;

    public TrackersCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.getAbilities().instabuild && !GuildUtilityHelper.canUseGuildArtifact(player, this)) {
            if (!level.isClientSide()) {
                GuildRank required = GuildUtilityHelper.requiredRankForItem(this).orElse(GuildRank.B);
                player.sendOverlayMessage(
                        Component.translatable("message.village_bounties.rank_too_low", required.displayName())
                                .withStyle(ChatFormatting.RED)
                );
            }
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (player.isSecondaryUseActive()) {
                CompassTarget updated = BountyCompassHelper.cycleModeAndUpdate(serverPlayer, stack);
                syncNeedleTracker(stack, updated);

                level.playSound(
                        null,
                        serverPlayer.blockPosition(),
                        SoundEvents.LODESTONE_COMPASS_LOCK,
                        SoundSource.PLAYERS,
                        0.85F,
                        1.15F
                );
                sendCompassStatus(serverPlayer, updated, true);
            } else {
                CompassTarget updated = BountyCompassHelper.refreshTargetInPlace(serverPlayer, stack);
                syncNeedleTracker(stack, updated);

                level.playSound(
                        null,
                        serverPlayer.blockPosition(),
                        SoundEvents.LODESTONE_COMPASS_LOCK,
                        SoundSource.PLAYERS,
                        0.55F,
                        1.35F
                );
                sendCompassStatus(serverPlayer, updated, false);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel level,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        if (!(entity instanceof ServerPlayer serverPlayer)) {
            return;
        }
        boolean heldInHands = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
        boolean uninitialized = !stack.has(ModDataComponents.COMPASS_TARGET.get());
        if (!heldInHands && !uninitialized) {
            return;
        }

        CompassTarget current = stack.getOrDefault(ModDataComponents.COMPASS_TARGET.get(), CompassTarget.DEFAULT);
        long gameTime = level.getGameTime();
        int interval = current.mode() == CompassMode.BOUNTY_TARGET
                ? ENTITY_TRACK_REFRESH_TICKS
                : VILLAGE_TRACK_REFRESH_TICKS;

        if (uninitialized || gameTime % interval == 0L || (current.targetPos().isEmpty() && gameTime % 40L == 0L)) {
            CompassTarget refreshed = BountyCompassHelper.refreshTargetInPlace(serverPlayer, stack);
            syncNeedleTracker(stack, refreshed);
        }
    }

    public static void syncNeedleTracker(ItemStack stack, CompassTarget target) {
        if (target.targetPos().isPresent()) {
            LodestoneTracker desired = new LodestoneTracker(target.targetPos(), false);
            LodestoneTracker existing = stack.get(DataComponents.LODESTONE_TRACKER);
            if (!desired.equals(existing)) {
                stack.set(DataComponents.LODESTONE_TRACKER, desired);
            }
        } else if (stack.has(DataComponents.LODESTONE_TRACKER)) {
            stack.remove(DataComponents.LODESTONE_TRACKER);
        }
    }

    private static void sendCompassStatus(ServerPlayer player, CompassTarget target, boolean modeSwitched) {
        Component modeName = target.mode().displayName().copy().withStyle(ChatFormatting.GOLD);
        if (target.targetPos().isPresent()
                && target.targetPos().get().dimension().equals(player.level().dimension())) {
            BlockPos pos = target.targetPos().get().pos();
            double dx = (pos.getX() + 0.5D) - player.getX();
            double dz = (pos.getZ() + 0.5D) - player.getZ();
            int distanceBlocks = Mth.floor(Math.sqrt(dx * dx + dz * dz));

            String key = modeSwitched
                    ? "message.village_bounties.trackers_compass.switched_found"
                    : "message.village_bounties.trackers_compass.ping_found";
            player.sendOverlayMessage(
                    Component.translatable(key, modeName, distanceBlocks)
                            .withStyle(ChatFormatting.GREEN)
            );
        } else {
            String key = modeSwitched
                    ? "message.village_bounties.trackers_compass.switched_missing"
                    : "message.village_bounties.trackers_compass.ping_missing";
            player.sendOverlayMessage(
                    Component.translatable(key, modeName)
                            .withStyle(ChatFormatting.YELLOW)
            );
        }
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.translatable("tooltip.village_bounties.trackers_compass.desc")
                .withStyle(ChatFormatting.GRAY));
        CompassTarget target = stack.getOrDefault(ModDataComponents.COMPASS_TARGET.get(), CompassTarget.DEFAULT);
        tooltipAdder.accept(Component.translatable(
                "tooltip.village_bounties.trackers_compass.mode",
                target.mode().displayName().copy().withStyle(ChatFormatting.GOLD)
        ).withStyle(ChatFormatting.DARK_GRAY));

        if (target.targetPos().isPresent()) {
            GlobalPos globalPos = target.targetPos().get();
            BlockPos pos = globalPos.pos();
            tooltipAdder.accept(Component.translatable(
                    "tooltip.village_bounties.trackers_compass.signal",
                    pos.getX(),
                    pos.getZ()
            ).withStyle(ChatFormatting.AQUA));
        } else {
            tooltipAdder.accept(Component.translatable("tooltip.village_bounties.trackers_compass.no_signal")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
    }
}
