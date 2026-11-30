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

public enum BountyCondition implements StringRepresentable {
    NONE("none"),
    NIGHT_ONLY("night_only"),
    RAIN_OR_THUNDER("rain_or_thunder"),
    NETHER_ONLY("nether_only"),
    RANGED_WEAPON("ranged_weapon");

    public static final Codec<BountyCondition> CODEC = StringRepresentable.fromEnum(BountyCondition::values);

    private static final IntFunction<BountyCondition> BY_ID =
            ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

    public static final StreamCodec<ByteBuf, BountyCondition> STREAM_CODEC =
            ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);

    private final String id;

    BountyCondition(String id) {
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
        return "bounty_condition." + VillageBounties.MODID + "." + this.id;
    }

    public Component displayName() {
        return Component.translatable(translationKey());
    }
}
