package ua.gamedev.villagebounties.network;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import ua.gamedev.villagebounties.VillageBounties;

public record AcceptBountyPayload(BlockPos boardPos, UUID contractId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<AcceptBountyPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(VillageBounties.MODID, "accept_bounty"));

    public static final StreamCodec<ByteBuf, AcceptBountyPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            AcceptBountyPayload::boardPos,
            UUIDUtil.STREAM_CODEC,
            AcceptBountyPayload::contractId,
            AcceptBountyPayload::new
    );

    public AcceptBountyPayload {
        Objects.requireNonNull(boardPos, "boardPos");
        Objects.requireNonNull(contractId, "contractId");
    }

    @Override
    public CustomPacketPayload.Type<AcceptBountyPayload> type() {
        return TYPE;
    }
}
