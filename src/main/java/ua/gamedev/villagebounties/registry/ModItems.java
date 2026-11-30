package ua.gamedev.villagebounties.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.gamedev.villagebounties.VillageBounties;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VillageBounties.MODID);

    // Block items for guild post structures
    public static final DeferredItem<BlockItem> BOUNTY_BOARD = ITEMS.registerSimpleBlockItem(
            "bounty_board",
            ModBlocks.BOUNTY_BOARD
    );

    public static final DeferredItem<BlockItem> GUILD_SHOP = ITEMS.registerSimpleBlockItem(
            "guild_shop",
            ModBlocks.GUILD_SHOP
    );

    // Custom guild currency
    public static final DeferredItem<Item> GUILD_SEAL = ITEMS.registerSimpleItem(
            "guild_seal",
            props -> props.stacksTo(64).rarity(Rarity.UNCOMMON)
    );

    // Utility shop items (to be registered by Osadchuk in Stage 4):
    // - wardens_horn
    // - quartermasters_satchel
    // - trackers_compass
    // - guild_recall_medallion

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
