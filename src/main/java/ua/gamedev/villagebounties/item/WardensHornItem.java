package ua.gamedev.villagebounties.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.bounty.GuildUtilityHelper;
import ua.gamedev.villagebounties.data.GuildRank;

public class WardensHornItem extends Item {
    public static final int USE_DURATION_TICKS = 20;

    public WardensHornItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild && !GuildUtilityHelper.canUseGuildArtifact(player, this)) {
            if (!level.isClientSide()) {
                GuildRank required = GuildUtilityHelper.requiredRankForItem(this).orElse(GuildRank.C);
                player.sendOverlayMessage(
                        Component.translatable("message.village_bounties.rank_too_low", required.displayName())
                                .withStyle(ChatFormatting.RED)
                );
            }
            return InteractionResult.FAIL;
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer serverPlayer) {
            int highlighted = GuildUtilityHelper.highlightNearbyHostiles(serverPlayer);
            serverPlayer.getCooldowns().addCooldown(stack, Config.hornCooldownTicks());

            ServerLevel serverLevel = serverPlayer.level();
            serverLevel.playSound(
                    null,
                    serverPlayer.blockPosition(),
                    SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(),
                    SoundSource.PLAYERS,
                    1.4F,
                    0.95F
            );
            serverLevel.sendParticles(
                    ParticleTypes.END_ROD,
                    serverPlayer.getX(),
                    serverPlayer.getY() + 1.1D,
                    serverPlayer.getZ(),
                    18,
                    0.8D,
                    0.4D,
                    0.8D,
                    0.06D
            );

            if (highlighted > 0) {
                serverPlayer.sendOverlayMessage(
                        Component.translatable("message.village_bounties.wardens_horn.activated", highlighted)
                                .withStyle(ChatFormatting.GOLD)
                );
            } else {
                serverPlayer.sendOverlayMessage(
                        Component.translatable(
                                "message.village_bounties.wardens_horn.none_found",
                                Config.hornScanRadius()
                        ).withStyle(ChatFormatting.YELLOW)
                );
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.translatable("tooltip.village_bounties.wardens_horn.desc")
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
    }
}
