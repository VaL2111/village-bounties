package ua.gamedev.villagebounties.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.menu.BountyBoardMenu;
import ua.gamedev.villagebounties.menu.GuildShopMenu;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, VillageBounties.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<BountyBoardMenu>> BOUNTY_BOARD =
            MENUS.register("bounty_board", () -> IMenuTypeExtension.create(BountyBoardMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<GuildShopMenu>> GUILD_SHOP =
            MENUS.register("guild_shop", () -> IMenuTypeExtension.create(GuildShopMenu::fromNetwork));

    private ModMenus() {
    }

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
