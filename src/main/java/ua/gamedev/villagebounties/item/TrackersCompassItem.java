package ua.gamedev.villagebounties.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import ua.gamedev.villagebounties.registry.ModDataComponents;
import ua.gamedev.villagebounties.registry.ModDataComponents.CompassTarget;

public class TrackersCompassItem extends Item {
    public TrackersCompassItem(Properties properties) {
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
        tooltipAdder.accept(Component.translatable("tooltip.village_bounties.trackers_compass.desc")
                .withStyle(ChatFormatting.GRAY));
        CompassTarget target = stack.getOrDefault(ModDataComponents.COMPASS_TARGET.get(), CompassTarget.DEFAULT);
        tooltipAdder.accept(Component.translatable(
                "tooltip.village_bounties.trackers_compass.mode",
                target.mode().displayName().copy().withStyle(ChatFormatting.GOLD)
        ).withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
    }
}
