package ua.gamedev.villagebounties.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import ua.gamedev.villagebounties.registry.ModDataComponents;

public class GuildRecallMedallionItem extends Item {
    public GuildRecallMedallionItem(Properties properties) {
        super(properties);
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
