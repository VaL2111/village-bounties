package ua.gamedev.villagebounties.bounty;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

public record ActiveBounty(BountyContract contract, int progress) {
    public static final Codec<ActiveBounty> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    BountyContract.CODEC.fieldOf("contract").forGetter(ActiveBounty::contract),
                    Codec.INT.optionalFieldOf("progress", 0).forGetter(ActiveBounty::progress)
            ).apply(instance, ActiveBounty::new)
    );

    public static final StreamCodec<ByteBuf, ActiveBounty> STREAM_CODEC = StreamCodec.composite(
            BountyContract.STREAM_CODEC,
            ActiveBounty::contract,
            ByteBufCodecs.VAR_INT,
            ActiveBounty::progress,
            ActiveBounty::new
    );

    public ActiveBounty {
        Objects.requireNonNull(contract, "contract");
        progress = Math.clamp(progress, 0, contract.targetCount());
    }

    public static ActiveBounty start(BountyContract contract) {
        return new ActiveBounty(contract, 0);
    }

    public ActiveBounty withIncrementedProgress(int delta) {
        if (delta <= 0) {
            return this;
        }
        return new ActiveBounty(this.contract, Math.min(this.contract.targetCount(), this.progress + delta));
    }

    public int currentAmount(Player player) {
        if (this.contract.type() == BountyType.DELIVERY) {
            int inInventory = BuiltInRegistries.ITEM.getOptional(this.contract.targetId())
                    .map(item -> player.getInventory().countItem(item))
                    .orElse(0);
            return Math.min(this.contract.targetCount(), inInventory);
        }
        return this.progress;
    }

    public boolean isCompleted(Player player) {
        return currentAmount(player) >= this.contract.targetCount();
    }
}
