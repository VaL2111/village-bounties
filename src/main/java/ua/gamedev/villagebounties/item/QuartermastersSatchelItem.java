package ua.gamedev.villagebounties.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import ua.gamedev.villagebounties.bounty.GuildUtilityHelper;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.menu.SatchelMenu;

public class QuartermastersSatchelItem extends Item {
    public QuartermastersSatchelItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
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

        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            int lockedHotbarSlot = hand == InteractionHand.MAIN_HAND
                    ? serverPlayer.getInventory().getSelectedSlot()
                    : -1;

            level.playSound(
                    null,
                    serverPlayer.blockPosition(),
                    SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                    SoundSource.PLAYERS,
                    0.8F,
                    1.05F
            );

            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inv, p) -> new SatchelMenu(containerId, inv, hand, lockedHotbarSlot),
                            stack.getHoverName()
                    ),
                    buf -> SatchelMenu.writeMenuData(buf, hand, lockedHotbarSlot)
            );
        }
        return InteractionResult.SUCCESS;
    }

    public static int countOccupiedSlots(ItemStack stack) {
        ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        return (int) contents.nonEmptyItemCopyStream().limit(SatchelMenu.SATCHEL_SIZE).count();
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.translatable("tooltip.village_bounties.quartermasters_satchel.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.translatable(
                "tooltip.village_bounties.quartermasters_satchel.slots",
                countOccupiedSlots(stack),
                SatchelMenu.SATCHEL_SIZE
        ).withStyle(ChatFormatting.DARK_AQUA));
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
    }
}
