package ua.gamedev.villagebounties.item;

import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.bounty.GuildRecallHelper;
import ua.gamedev.villagebounties.bounty.GuildRecallHelper.RecallResult;
import ua.gamedev.villagebounties.bounty.GuildUtilityHelper;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.registry.ModDataComponents;

public class GuildRecallMedallionItem extends Item {
    public GuildRecallMedallionItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return Config.medallionChannelTicks();
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();

        if (player == null || !player.isSecondaryUseActive() || !GuildRecallHelper.isBountyBoard(level, clickedPos)) {
            return InteractionResult.PASS;
        }

        if (!player.getAbilities().instabuild && !GuildUtilityHelper.canUseGuildArtifact(player, this)) {
            if (!level.isClientSide()) {
                GuildRank required = GuildUtilityHelper.requiredRankForItem(this).orElse(GuildRank.A);
                player.sendOverlayMessage(
                        Component.translatable("message.village_bounties.rank_too_low", required.displayName())
                                .withStyle(ChatFormatting.RED)
                );
            }
            return InteractionResult.FAIL;
        }

        ItemStack stack = context.getItemInHand();
        if (!level.isClientSide()) {
            Optional<GlobalPos> bound = GuildRecallHelper.bindMedallionToBoard(level, clickedPos, stack);
            if (bound.isPresent()) {
                level.playSound(
                        null,
                        clickedPos,
                        SoundEvents.LODESTONE_COMPASS_LOCK,
                        SoundSource.PLAYERS,
                        1.0F,
                        1.05F
                );
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            ParticleTypes.ENCHANT,
                            clickedPos.getX() + 0.5D,
                            clickedPos.getY() + 1.1D,
                            clickedPos.getZ() + 0.5D,
                            20,
                            0.35D,
                            0.35D,
                            0.35D,
                            0.25D
                    );
                }
                player.sendOverlayMessage(
                        Component.translatable(
                                "message.village_bounties.medallion.bound",
                                clickedPos.getX(),
                                clickedPos.getY(),
                                clickedPos.getZ()
                        ).withStyle(ChatFormatting.AQUA)
                );
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        if (!player.getAbilities().instabuild && !GuildUtilityHelper.canUseGuildArtifact(player, this)) {
            if (!level.isClientSide()) {
                GuildRank required = GuildUtilityHelper.requiredRankForItem(this).orElse(GuildRank.A);
                player.sendOverlayMessage(
                        Component.translatable("message.village_bounties.rank_too_low", required.displayName())
                                .withStyle(ChatFormatting.RED)
                );
            }
            return InteractionResult.FAIL;
        }

        if (GuildRecallHelper.getBoundBoardPos(stack).isEmpty()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(
                        Component.translatable("message.village_bounties.medallion.unbound")
                                .withStyle(ChatFormatting.RED)
                );
            }
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide()) {
            level.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.PORTAL_TRIGGER,
                    SoundSource.PLAYERS,
                    0.3F,
                    1.5F
            );
            player.sendOverlayMessage(
                    Component.translatable("message.village_bounties.medallion.channeling")
                            .withStyle(ChatFormatting.AQUA)
            );
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel && remainingUseDuration % 4 == 0) {
            serverLevel.sendParticles(
                    ParticleTypes.PORTAL,
                    entity.getX(),
                    entity.getY() + 1.0D,
                    entity.getZ(),
                    6,
                    0.35D,
                    0.5D,
                    0.35D,
                    0.15D
            );
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer serverPlayer) {
            RecallResult result = GuildRecallHelper.executeRecall(serverPlayer, stack);
            switch (result) {
                case SUCCESS -> {
                    serverPlayer.getCooldowns().addCooldown(stack, Config.medallionCooldownTicks());
                    serverPlayer.sendOverlayMessage(
                            Component.translatable("message.village_bounties.medallion.success")
                                    .withStyle(ChatFormatting.GREEN)
                    );
                }
                case UNBOUND -> serverPlayer.sendOverlayMessage(
                        Component.translatable("message.village_bounties.medallion.unbound")
                                .withStyle(ChatFormatting.RED)
                );
                case DIMENSION_MISSING, BOARD_MISSING -> serverPlayer.sendOverlayMessage(
                        Component.translatable("message.village_bounties.medallion.board_missing")
                                .withStyle(ChatFormatting.RED)
                );
                case OBSTRUCTED -> serverPlayer.sendOverlayMessage(
                        Component.translatable("message.village_bounties.medallion.obstructed")
                                .withStyle(ChatFormatting.RED)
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
        tooltipAdder.accept(Component.translatable("tooltip.village_bounties.guild_recall_medallion.desc")
                .withStyle(ChatFormatting.GRAY));
        GlobalPos boundPos = stack.get(ModDataComponents.BOUND_BOARD_POS.get());
        if (boundPos != null) {
            BlockPos pos = boundPos.pos();
            tooltipAdder.accept(Component.translatable(
                    "tooltip.village_bounties.guild_recall_medallion.bound",
                    pos.getX(),
                    pos.getY(),
                    pos.getZ()
            ).withStyle(ChatFormatting.AQUA));
        } else {
            tooltipAdder.accept(Component.translatable("tooltip.village_bounties.guild_recall_medallion.unbound")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
    }
}
