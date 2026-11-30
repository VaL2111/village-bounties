package ua.gamedev.villagebounties.data;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import ua.gamedev.villagebounties.VillageBounties;

public enum GuildRank implements StringRepresentable {
    D("d", 0),
    C("c", 100),
    B("b", 300),
    A("a", 700);

    public static final Codec<GuildRank> CODEC = StringRepresentable.fromEnum(GuildRank::values);

    private static final IntFunction<GuildRank> BY_ID =
            ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

    public static final StreamCodec<ByteBuf, GuildRank> STREAM_CODEC =
            ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);

    private final String id;
    private final int minReputation;

    GuildRank(String id, int minReputation) {
        this.id = id;
        this.minReputation = minReputation;
    }

    public String id() {
        return this.id;
    }

    public int minReputation() {
        return this.minReputation;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public String translationKey() {
        return "guild_rank." + VillageBounties.MODID + "." + this.id;
    }

    public Component displayName() {
        return Component.translatable(translationKey());
    }

    public boolean isAtLeast(GuildRank required) {
        return this.ordinal() >= required.ordinal();
    }

    public Optional<GuildRank> nextRank() {
        GuildRank[] ranks = values();
        int nextIndex = this.ordinal() + 1;
        return nextIndex < ranks.length ? Optional.of(ranks[nextIndex]) : Optional.empty();
    }

    public static GuildRank fromReputation(int reputation) {
        GuildRank[] ranks = values();
        for (int i = ranks.length - 1; i >= 0; i--) {
            if (reputation >= ranks[i].minReputation) {
                return ranks[i];
            }
        }
        return D;
    }
}
