package ua.gamedev.villagebounties.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import ua.gamedev.villagebounties.bounty.ActiveBounty;
import ua.gamedev.villagebounties.bounty.BountyContract;

public record PlayerGuildData(int reputation, List<ActiveBounty> activeBounties) {
    public static final PlayerGuildData EMPTY = new PlayerGuildData(0, List.of());

    public static final MapCodec<PlayerGuildData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.INT.optionalFieldOf("reputation", 0).forGetter(PlayerGuildData::reputation),
                    ActiveBounty.CODEC.listOf().optionalFieldOf("active_bounties", List.of()).forGetter(PlayerGuildData::activeBounties)
            ).apply(instance, PlayerGuildData::new)
    );

    public static final Codec<PlayerGuildData> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerGuildData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            PlayerGuildData::reputation,
            ActiveBounty.STREAM_CODEC.apply(ByteBufCodecs.list()),
            PlayerGuildData::activeBounties,
            PlayerGuildData::new
    );

    public PlayerGuildData {
        reputation = Math.max(0, reputation);
        Objects.requireNonNull(activeBounties, "activeBounties");
        activeBounties = List.copyOf(activeBounties);
    }

    public static PlayerGuildData empty() {
        return EMPTY;
    }

    public GuildRank rank() {
        return GuildRank.fromReputation(this.reputation);
    }

    public boolean canAcceptMore(int maxActive) {
        return this.activeBounties.size() < maxActive;
    }

    public boolean hasActiveContract(UUID contractId) {
        return findActive(contractId).isPresent();
    }

    public Optional<ActiveBounty> findActive(UUID contractId) {
        for (ActiveBounty active : this.activeBounties) {
            if (active.contract().contractId().equals(contractId)) {
                return Optional.of(active);
            }
        }
        return Optional.empty();
    }

    public PlayerGuildData withAddedReputation(int delta) {
        int nextReputation = Math.max(0, this.reputation + delta);
        return new PlayerGuildData(nextReputation, this.activeBounties);
    }

    public PlayerGuildData withAcceptedContract(BountyContract contract) {
        if (hasActiveContract(contract.contractId())) {
            return this;
        }
        List<ActiveBounty> updated = new ArrayList<>(this.activeBounties.size() + 1);
        updated.addAll(this.activeBounties);
        updated.add(ActiveBounty.start(contract));
        return new PlayerGuildData(this.reputation, updated);
    }

    public PlayerGuildData withoutContract(UUID contractId) {
        List<ActiveBounty> updated = this.activeBounties.stream()
                .filter(bounty -> !bounty.contract().contractId().equals(contractId))
                .toList();
        if (updated.size() == this.activeBounties.size()) {
            return this;
        }
        return new PlayerGuildData(this.reputation, updated);
    }

    public PlayerGuildData withUpdatedBounties(List<ActiveBounty> updated) {
        return new PlayerGuildData(this.reputation, updated);
    }
}
