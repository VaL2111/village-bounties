package ua.gamedev.villagebounties.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VillageBounties.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BountyBoardBlockEntity>> BOUNTY_BOARD =
            BLOCK_ENTITY_TYPES.register(
                    "bounty_board",
                    () -> new BlockEntityType<>(BountyBoardBlockEntity::new, ModBlocks.BOUNTY_BOARD.get())
            );

    private ModBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
