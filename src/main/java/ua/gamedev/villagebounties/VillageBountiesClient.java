package ua.gamedev.villagebounties;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import ua.gamedev.villagebounties.client.screen.BountyBoardScreen;
import ua.gamedev.villagebounties.client.screen.GuildShopScreen;
import ua.gamedev.villagebounties.registry.ModMenus;

@Mod(value = VillageBounties.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = VillageBounties.MODID, value = Dist.CLIENT)
public class VillageBountiesClient {
    public VillageBountiesClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.BOUNTY_BOARD.get(), BountyBoardScreen::new);
        event.register(ModMenus.GUILD_SHOP.get(), GuildShopScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        VillageBounties.LOGGER.info("Village Bounties client initialized for {}", Minecraft.getInstance().getUser().getName());
    }
}
