package ua.gamedev.villagebounties;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import ua.gamedev.villagebounties.client.hud.ActiveBountyHudOverlay;
import ua.gamedev.villagebounties.client.key.ModKeyMappings;
import ua.gamedev.villagebounties.client.screen.BountyBoardScreen;
import ua.gamedev.villagebounties.client.screen.GuildShopScreen;
import ua.gamedev.villagebounties.client.screen.SatchelScreen;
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
        event.register(ModMenus.QUARTERMASTERS_SATCHEL.get(), SatchelScreen::new);
    }

    @SubscribeEvent
    static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(ModKeyMappings.CATEGORY);
        event.register(ModKeyMappings.TOGGLE_HUD);
    }

    @SubscribeEvent
    static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ActiveBountyHudOverlay.LAYER_ID, ActiveBountyHudOverlay::render);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        while (ModKeyMappings.TOGGLE_HUD.consumeClick()) {
            boolean shown = ActiveBountyHudOverlay.toggleVisible();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.sendOverlayMessage(Component.translatable(
                        shown ? "message.village_bounties.hud.shown" : "message.village_bounties.hud.hidden"
                ));
            }
        }
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        VillageBounties.LOGGER.info("Village Bounties client initialized for {}", Minecraft.getInstance().getUser().getName());
    }
}
