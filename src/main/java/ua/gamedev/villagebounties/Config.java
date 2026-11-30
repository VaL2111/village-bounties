package ua.gamedev.villagebounties;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue BOARD_POOL_SIZE = BUILDER
            .comment("Number of procedural contracts generated on each Bounty Board (default: 5)")
            .defineInRange("boardPoolSize", 5, 4, 6);

    public static final ModConfigSpec.IntValue BOARD_ROTATION_TICKS = BUILDER
            .comment("Interval in game ticks between Bounty Board contract rotations (48000 = 2 in-game days)")
            .defineInRange("boardRotationTicks", 48000, 1200, 240000);

    public static final ModConfigSpec.IntValue MAX_ACTIVE_BOUNTIES = BUILDER
            .comment("Maximum number of contracts a single player can hold simultaneously")
            .defineInRange("maxActiveBounties", 2, 1, 5);

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }
}
