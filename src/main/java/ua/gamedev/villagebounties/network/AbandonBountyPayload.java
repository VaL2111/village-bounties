package ua.gamedev.villagebounties.network;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import ua.gamedev.villagebounties.VillageBounties;

public record AbandonBountyPayload(UUID contractId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<AbandonBountyPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(VillageBounties.MODID, "abandon_bounty"));

    public static final StreamCodec<ByteBuf, AbandonBountyPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            AbandonBountyPayload::contractId,
            AbandonBountyPayload::new
    );

    public AbandonBountyPayload {
        Objects.requireNonNull(contractId, "contractId");
    }

    @Override
    public CustomPacketPayload.Type<AbandonBountyPayload> type() {
        return TYPE;
    }
}
