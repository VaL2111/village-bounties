package ua.gamedev.villagebounties.registry;

import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.data.PlayerGuildData;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, VillageBounties.MODID);

    public static final Supplier<AttachmentType<PlayerGuildData>> PLAYER_GUILD_DATA =
            ATTACHMENT_TYPES.register("player_guild_data", () ->
                    AttachmentType.builder(PlayerGuildData::empty)
                            .serialize(PlayerGuildData.MAP_CODEC)
                            .copyOnDeath()
                            .sync((holder, to) -> holder == to, PlayerGuildData.STREAM_CODEC)
                            .build()
            );

    private ModAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
