package ua.gamedev.villagebounties;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;
import ua.gamedev.villagebounties.gametest.VillageBountiesGameTests;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.registry.ModBlockEntities;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModCreativeTabs;
import ua.gamedev.villagebounties.registry.ModDataComponents;
import ua.gamedev.villagebounties.registry.ModItems;
import ua.gamedev.villagebounties.registry.ModMenus;
import ua.gamedev.villagebounties.registry.ModUtilityItems;

@Mod(VillageBounties.MODID)
public class VillageBounties {
    public static final String MODID = "village_bounties";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VillageBounties(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);

        // --- Core & Backend Registries (Bakhmatskyi) ---
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModAttachments.register(modEventBus);
        ModBlockEntities.register(modEventBus);

        // --- Content & UI Registries (Osadchuk) ---
        ModDataComponents.register(modEventBus);
        ModUtilityItems.register(modEventBus);
        ModMenus.register(modEventBus);
        VillageBountiesGameTests.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.LOCAL, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info(
                "Village Bounties initialized (poolSize={}, rotationTicks={}, maxActive={})",
                Config.boardPoolSize(),
                Config.boardRotationTicks(),
                Config.maxActiveBounties()
        );
    }
}
