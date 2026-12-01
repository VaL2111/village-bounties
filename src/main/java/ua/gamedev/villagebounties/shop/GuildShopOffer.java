package ua.gamedev.villagebounties.shop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import ua.gamedev.villagebounties.data.GuildRank;

public record GuildShopOffer(
        Identifier offerId,
        Identifier itemId,
        int count,
        GuildRank requiredRank,
        int sealCost
) {
    public static final Codec<GuildShopOffer> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Identifier.CODEC.fieldOf("offer_id").forGetter(GuildShopOffer::offerId),
                    Identifier.CODEC.fieldOf("item_id").forGetter(GuildShopOffer::itemId),
                    Codec.INT.fieldOf("count").forGetter(GuildShopOffer::count),
                    GuildRank.CODEC.fieldOf("required_rank").forGetter(GuildShopOffer::requiredRank),
                    Codec.INT.fieldOf("seal_cost").forGetter(GuildShopOffer::sealCost)
            ).apply(instance, GuildShopOffer::new)
    );

    public static final StreamCodec<ByteBuf, GuildShopOffer> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC,
            GuildShopOffer::offerId,
            Identifier.STREAM_CODEC,
            GuildShopOffer::itemId,
            ByteBufCodecs.VAR_INT,
            GuildShopOffer::count,
            GuildRank.STREAM_CODEC,
            GuildShopOffer::requiredRank,
            ByteBufCodecs.VAR_INT,
            GuildShopOffer::sealCost,
            GuildShopOffer::new
    );

    public GuildShopOffer {
        Objects.requireNonNull(offerId, "offerId");
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(requiredRank, "requiredRank");
        count = Math.max(1, count);
        sealCost = Math.max(1, sealCost);
    }

    public Optional<Item> resolveItem() {
        return BuiltInRegistries.ITEM.getOptional(this.itemId);
    }

    public ItemStack createStack() {
        return resolveItem()
                .map(item -> new ItemStack(item, Math.min(this.count, item.getDefaultMaxStackSize())))
                .orElse(ItemStack.EMPTY);
    }

    public Component displayName() {
        ItemStack stack = createStack();
        if (!stack.isEmpty()) {
            return stack.getHoverName();
        }
        return Component.literal(this.itemId.toString());
    }

    public boolean isUnlockedFor(GuildRank playerRank) {
        return playerRank.isAtLeast(this.requiredRank);
    }
}
