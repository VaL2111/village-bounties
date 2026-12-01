package ua.gamedev.villagebounties.network;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import ua.gamedev.villagebounties.VillageBounties;

public record BuyShopItemPayload(BlockPos shopPos, Identifier offerId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BuyShopItemPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(VillageBounties.MODID, "buy_shop_item"));

    public static final StreamCodec<ByteBuf, BuyShopItemPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            BuyShopItemPayload::shopPos,
            Identifier.STREAM_CODEC,
            BuyShopItemPayload::offerId,
            BuyShopItemPayload::new
    );

    public BuyShopItemPayload {
        Objects.requireNonNull(shopPos, "shopPos");
        Objects.requireNonNull(offerId, "offerId");
    }

    @Override
    public CustomPacketPayload.Type<BuyShopItemPayload> type() {
        return TYPE;
    }
}
