package ua.gamedev.villagebounties.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntFunction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.gamedev.villagebounties.VillageBounties;

public final class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENT_TYPES =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, VillageBounties.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompassTarget>> COMPASS_TARGET =
            DATA_COMPONENT_TYPES.register("compass_target", () -> DataComponentType.<CompassTarget>builder()
                    .persistent(CompassTarget.CODEC)
                    .networkSynchronized(CompassTarget.STREAM_CODEC)
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> BOUND_BOARD_POS =
            DATA_COMPONENT_TYPES.register("bound_board_pos", () -> DataComponentType.<GlobalPos>builder()
                    .persistent(GlobalPos.CODEC)
                    .networkSynchronized(GlobalPos.STREAM_CODEC)
                    .build());

    private ModDataComponents() {
    }

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENT_TYPES.register(modEventBus);
    }

    public enum CompassMode implements StringRepresentable {
        VILLAGE("village"),
        BOUNTY_TARGET("bounty_target");

        public static final Codec<CompassMode> CODEC = StringRepresentable.fromEnum(CompassMode::values);

        private static final IntFunction<CompassMode> BY_ID =
                ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

        public static final StreamCodec<ByteBuf, CompassMode> STREAM_CODEC =
                ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);

        private final String id;

        CompassMode(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }

        public CompassMode next() {
            return this == VILLAGE ? BOUNTY_TARGET : VILLAGE;
        }

        public String translationKey() {
            return "tooltip." + VillageBounties.MODID + ".trackers_compass.mode." + this.id;
        }

        public Component displayName() {
            return Component.translatable(translationKey());
        }
    }

    public record CompassTarget(CompassMode mode, Optional<GlobalPos> targetPos) {
        public static final CompassTarget DEFAULT = new CompassTarget(CompassMode.VILLAGE, Optional.empty());

        public static final Codec<CompassTarget> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        CompassMode.CODEC.optionalFieldOf("mode", CompassMode.VILLAGE).forGetter(CompassTarget::mode),
                        GlobalPos.CODEC.optionalFieldOf("target_pos").forGetter(CompassTarget::targetPos)
                ).apply(instance, CompassTarget::new)
        );

        public static final StreamCodec<ByteBuf, CompassTarget> STREAM_CODEC = StreamCodec.composite(
                CompassMode.STREAM_CODEC,
                CompassTarget::mode,
                ByteBufCodecs.optional(GlobalPos.STREAM_CODEC),
                CompassTarget::targetPos,
                CompassTarget::new
        );

        public CompassTarget {
            Objects.requireNonNull(mode, "mode");
            Objects.requireNonNull(targetPos, "targetPos");
        }
    }
}
