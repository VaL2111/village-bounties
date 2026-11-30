package ua.gamedev.villagebounties.bounty;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import ua.gamedev.villagebounties.VillageBounties;

public enum BountyType implements StringRepresentable {
    HUNT("hunt"),
    DELIVERY("delivery");

    public static final Codec<BountyType> CODEC = StringRepresentable.fromEnum(BountyType::values);

    private static final IntFunction<BountyType> BY_ID =
            ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

    public static final StreamCodec<ByteBuf, BountyType> STREAM_CODEC =
            ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);

    private final String id;

    BountyType(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public String translationKey() {
        return "bounty_type." + VillageBounties.MODID + "." + this.id;
    }

    public Component displayName() {
        return Component.translatable(translationKey());
    }
}
