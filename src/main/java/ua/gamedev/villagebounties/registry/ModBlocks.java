package ua.gamedev.villagebounties.registry;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.block.BountyBoardBlock;
import ua.gamedev.villagebounties.block.GuildShopBlock;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(VillageBounties.MODID);

    public static final DeferredBlock<BountyBoardBlock> BOUNTY_BOARD = BLOCKS.registerBlock(
            "bounty_board",
            BountyBoardBlock::new,
            props -> props.mapColor(MapColor.WOOD)
                    .strength(2.5F, 6.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
    );

    public static final DeferredBlock<GuildShopBlock> GUILD_SHOP = BLOCKS.registerBlock(
            "guild_shop",
            GuildShopBlock::new,
            props -> props.mapColor(MapColor.WOOD)
                    .strength(2.5F, 6.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
    );

    private ModBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
