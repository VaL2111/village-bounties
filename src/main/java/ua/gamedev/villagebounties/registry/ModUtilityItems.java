package ua.gamedev.villagebounties.registry;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.item.GuildRecallMedallionItem;
import ua.gamedev.villagebounties.item.QuartermastersSatchelItem;
import ua.gamedev.villagebounties.item.TrackersCompassItem;
import ua.gamedev.villagebounties.item.WardensHornItem;

public final class ModUtilityItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VillageBounties.MODID);

    public static final DeferredItem<WardensHornItem> WARDENS_HORN = ITEMS.registerItem(
            "wardens_horn",
            WardensHornItem::new,
            props -> props.stacksTo(1).rarity(Rarity.UNCOMMON)
    );

    public static final DeferredItem<QuartermastersSatchelItem> QUARTERMASTERS_SATCHEL = ITEMS.registerItem(
            "quartermasters_satchel",
            QuartermastersSatchelItem::new,
            props -> props.stacksTo(1)
                    .rarity(Rarity.UNCOMMON)
                    .component(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
    );

    public static final DeferredItem<TrackersCompassItem> TRACKERS_COMPASS = ITEMS.registerItem(
            "trackers_compass",
            TrackersCompassItem::new,
            props -> props.stacksTo(1).rarity(Rarity.RARE)
    );

    public static final DeferredItem<GuildRecallMedallionItem> GUILD_RECALL_MEDALLION = ITEMS.registerItem(
            "guild_recall_medallion",
            GuildRecallMedallionItem::new,
            props -> props.stacksTo(1).rarity(Rarity.EPIC)
    );

    private ModUtilityItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener(ModUtilityItems::addCreativeTabContents);
    }

    private static void addCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (ModCreativeTabs.VILLAGE_BOUNTIES_TAB.unwrapKey().map(event.getTabKey()::equals).orElse(false)) {
            event.accept(WARDENS_HORN);
            event.accept(QUARTERMASTERS_SATCHEL);
            event.accept(TRACKERS_COMPASS);
            event.accept(GUILD_RECALL_MEDALLION);
        }
    }
}
