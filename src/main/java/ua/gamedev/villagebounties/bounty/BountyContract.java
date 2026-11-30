package ua.gamedev.villagebounties.bounty;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import ua.gamedev.villagebounties.data.GuildRank;

public record BountyContract(
        UUID contractId,
        GuildRank requiredRank,
        BountyType type,
        Identifier targetId,
        int targetCount,
        BountyCondition condition,
        int reputationReward,
        int sealReward
) {
    public static final MapCodec<BountyContract> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    UUIDUtil.CODEC.fieldOf("contract_id").forGetter(BountyContract::contractId),
                    GuildRank.CODEC.fieldOf("required_rank").forGetter(BountyContract::requiredRank),
                    BountyType.CODEC.fieldOf("type").forGetter(BountyContract::type),
                    Identifier.CODEC.fieldOf("target_id").forGetter(BountyContract::targetId),
                    Codec.INT.fieldOf("target_count").forGetter(BountyContract::targetCount),
                    BountyCondition.CODEC.optionalFieldOf("condition", BountyCondition.NONE).forGetter(BountyContract::condition),
                    Codec.INT.fieldOf("reputation_reward").forGetter(BountyContract::reputationReward),
                    Codec.INT.fieldOf("seal_reward").forGetter(BountyContract::sealReward)
            ).apply(instance, BountyContract::new)
    );

    public static final Codec<BountyContract> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<ByteBuf, BountyContract> STREAM_CODEC = StreamCodec.of(
            BountyContract::encode,
            BountyContract::decode
    );

    public BountyContract {
        Objects.requireNonNull(contractId, "contractId");
        Objects.requireNonNull(requiredRank, "requiredRank");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(targetId, "targetId");
        Objects.requireNonNull(condition, "condition");
        targetCount = Math.max(1, targetCount);
        reputationReward = Math.max(0, reputationReward);
        sealReward = Math.max(0, sealReward);
    }

    public Component targetDisplayName() {
        return switch (this.type) {
            case HUNT -> BuiltInRegistries.ENTITY_TYPE.getOptional(this.targetId)
                    .map(EntityType::getDescription)
                    .orElseGet(() -> Component.literal(this.targetId.toString()));
            case DELIVERY -> BuiltInRegistries.ITEM.getOptional(this.targetId)
                    .map(item -> item.getName(item.getDefaultInstance()))
                    .orElseGet(() -> Component.literal(this.targetId.toString()));
        };
    }

    private static void encode(ByteBuf buf, BountyContract value) {
        UUIDUtil.STREAM_CODEC.encode(buf, value.contractId);
        GuildRank.STREAM_CODEC.encode(buf, value.requiredRank);
        BountyType.STREAM_CODEC.encode(buf, value.type);
        Identifier.STREAM_CODEC.encode(buf, value.targetId);
        ByteBufCodecs.VAR_INT.encode(buf, value.targetCount);
        BountyCondition.STREAM_CODEC.encode(buf, value.condition);
        ByteBufCodecs.VAR_INT.encode(buf, value.reputationReward);
        ByteBufCodecs.VAR_INT.encode(buf, value.sealReward);
    }

    private static BountyContract decode(ByteBuf buf) {
        return new BountyContract(
                UUIDUtil.STREAM_CODEC.decode(buf),
                GuildRank.STREAM_CODEC.decode(buf),
                BountyType.STREAM_CODEC.decode(buf),
                Identifier.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                BountyCondition.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf)
        );
    }
}
