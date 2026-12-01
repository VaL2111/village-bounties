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

public record ClaimBountyPayload(BlockPos boardPos, UUID contractId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ClaimBountyPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(VillageBounties.MODID, "claim_bounty"));

    public static final StreamCodec<ByteBuf, ClaimBountyPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            ClaimBountyPayload::boardPos,
            UUIDUtil.STREAM_CODEC,
            ClaimBountyPayload::contractId,
            ClaimBountyPayload::new
    );

    public ClaimBountyPayload {
        Objects.requireNonNull(boardPos, "boardPos");
        Objects.requireNonNull(contractId, "contractId");
    }

    @Override
    public CustomPacketPayload.Type<ClaimBountyPayload> type() {
        return TYPE;
    }
}
