package ua.gamedev.villagebounties;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final int DEFAULT_BOARD_POOL_SIZE = 5;
    public static final int DEFAULT_BOARD_ROTATION_TICKS = 48000;
    public static final int DEFAULT_MAX_ACTIVE_BOUNTIES = 2;

    public static final int DEFAULT_HORN_SCAN_RADIUS = 32;
    public static final int DEFAULT_HORN_GLOW_DURATION_TICKS = 300;
    public static final int DEFAULT_HORN_COOLDOWN_TICKS = 900;

    public static final int DEFAULT_COMPASS_ENTITY_SEARCH_RADIUS = 128;
    public static final int DEFAULT_COMPASS_BOARD_SCAN_CHUNKS = 8;
    public static final int DEFAULT_COMPASS_VILLAGE_SEARCH_CHUNKS = 64;

    public static final int DEFAULT_MEDALLION_CHANNEL_TICKS = 60;
    public static final int DEFAULT_MEDALLION_COOLDOWN_TICKS = 6000;

    public static final ModConfigSpec.IntValue BOARD_POOL_SIZE = BUILDER
            .comment("Number of procedural contracts generated on each Bounty Board (default: 5)")
            .defineInRange("boardPoolSize", DEFAULT_BOARD_POOL_SIZE, 4, 6);

    public static final ModConfigSpec.IntValue BOARD_ROTATION_TICKS = BUILDER
            .comment("Interval in game ticks between Bounty Board contract rotations (48000 = 2 in-game days)")
            .defineInRange("boardRotationTicks", DEFAULT_BOARD_ROTATION_TICKS, 1200, 240000);

    public static final ModConfigSpec.IntValue MAX_ACTIVE_BOUNTIES = BUILDER
            .comment("Maximum number of contracts a single player can hold simultaneously")
            .defineInRange("maxActiveBounties", DEFAULT_MAX_ACTIVE_BOUNTIES, 1, 5);

    public static final ModConfigSpec.DoubleValue REPUTATION_REWARD_MULTIPLIER = BUILDER
            .comment("Global multiplier applied to procedural contract reputation rewards (default: 1.0)")
            .defineInRange("reputationRewardMultiplier", 1.0D, 0.25D, 5.0D);

    public static final ModConfigSpec.DoubleValue SEAL_REWARD_MULTIPLIER = BUILDER
            .comment("Global multiplier applied to procedural contract Guild Seal rewards (default: 1.0)")
            .defineInRange("sealRewardMultiplier", 1.0D, 0.25D, 5.0D);

    public static final ModConfigSpec.IntValue HORN_SCAN_RADIUS = BUILDER
            .comment("Radius in blocks within which Warden's Hunting Horn highlights hostile mobs (default: 32)")
            .defineInRange("hornScanRadius", DEFAULT_HORN_SCAN_RADIUS, 8, 128);

    public static final ModConfigSpec.IntValue HORN_GLOW_DURATION_TICKS = BUILDER
            .comment("Duration in ticks of the Glowing effect applied by Warden's Hunting Horn (300 = 15s)")
            .defineInRange("hornGlowDurationTicks", DEFAULT_HORN_GLOW_DURATION_TICKS, 20, 2400);

    public static final ModConfigSpec.IntValue HORN_COOLDOWN_TICKS = BUILDER
            .comment("Cooldown in ticks of Warden's Hunting Horn after activation (900 = 45s)")
            .defineInRange("hornCooldownTicks", DEFAULT_HORN_COOLDOWN_TICKS, 20, 6000);

    public static final ModConfigSpec.IntValue COMPASS_ENTITY_SEARCH_RADIUS = BUILDER
            .comment("Radius in blocks for Tracker's Compass active hunt target detection (default: 128)")
            .defineInRange("compassEntitySearchRadius", DEFAULT_COMPASS_ENTITY_SEARCH_RADIUS, 16, 256);

    public static final ModConfigSpec.IntValue COMPASS_BOARD_SCAN_CHUNKS = BUILDER
            .comment("Chunk radius around the player scanned for loaded Bounty Boards before falling back to village structures")
            .defineInRange("compassBoardScanChunks", DEFAULT_COMPASS_BOARD_SCAN_CHUNKS, 1, 16);

    public static final ModConfigSpec.IntValue COMPASS_VILLAGE_SEARCH_CHUNKS = BUILDER
            .comment("Search radius in chunks for locating nearest village structures with Tracker's Compass")
            .defineInRange("compassVillageSearchChunks", DEFAULT_COMPASS_VILLAGE_SEARCH_CHUNKS, 8, 200);

    public static final ModConfigSpec.IntValue MEDALLION_CHANNEL_TICKS = BUILDER
            .comment("Channeling duration in ticks before Guild Recall Medallion teleports the player (60 = 3s)")
            .defineInRange("medallionChannelTicks", DEFAULT_MEDALLION_CHANNEL_TICKS, 20, 200);

    public static final ModConfigSpec.IntValue MEDALLION_COOLDOWN_TICKS = BUILDER
            .comment("Cooldown in ticks after teleporting with Guild Recall Medallion (6000 = 5 minutes)")
            .defineInRange("medallionCooldownTicks", DEFAULT_MEDALLION_COOLDOWN_TICKS, 100, 72000);

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }

    public static int boardPoolSize() {
        return SPEC.isLoaded() ? BOARD_POOL_SIZE.getAsInt() : DEFAULT_BOARD_POOL_SIZE;
    }

    public static int boardRotationTicks() {
        return SPEC.isLoaded() ? BOARD_ROTATION_TICKS.getAsInt() : DEFAULT_BOARD_ROTATION_TICKS;
    }

    public static int maxActiveBounties() {
        return SPEC.isLoaded() ? MAX_ACTIVE_BOUNTIES.getAsInt() : DEFAULT_MAX_ACTIVE_BOUNTIES;
    }

    public static int scaleReputationReward(int baseReward) {
        if (baseReward <= 0) {
            return 0;
        }
        double mult = SPEC.isLoaded() ? REPUTATION_REWARD_MULTIPLIER.getAsDouble() : 1.0D;
        return Math.max(1, (int) Math.round(baseReward * mult));
    }

    public static int scaleSealReward(int baseReward) {
        if (baseReward <= 0) {
            return 0;
        }
        double mult = SPEC.isLoaded() ? SEAL_REWARD_MULTIPLIER.getAsDouble() : 1.0D;
        return Math.max(1, (int) Math.round(baseReward * mult));
    }

    public static int hornScanRadius() {
        return SPEC.isLoaded() ? HORN_SCAN_RADIUS.getAsInt() : DEFAULT_HORN_SCAN_RADIUS;
    }

    public static int hornGlowDurationTicks() {
        return SPEC.isLoaded() ? HORN_GLOW_DURATION_TICKS.getAsInt() : DEFAULT_HORN_GLOW_DURATION_TICKS;
    }

    public static int hornCooldownTicks() {
        return SPEC.isLoaded() ? HORN_COOLDOWN_TICKS.getAsInt() : DEFAULT_HORN_COOLDOWN_TICKS;
    }

    public static int compassEntitySearchRadius() {
        return SPEC.isLoaded() ? COMPASS_ENTITY_SEARCH_RADIUS.getAsInt() : DEFAULT_COMPASS_ENTITY_SEARCH_RADIUS;
    }

    public static int compassBoardScanChunks() {
        return SPEC.isLoaded() ? COMPASS_BOARD_SCAN_CHUNKS.getAsInt() : DEFAULT_COMPASS_BOARD_SCAN_CHUNKS;
    }

    public static int compassVillageSearchChunks() {
        return SPEC.isLoaded() ? COMPASS_VILLAGE_SEARCH_CHUNKS.getAsInt() : DEFAULT_COMPASS_VILLAGE_SEARCH_CHUNKS;
    }

    public static int medallionChannelTicks() {
        return SPEC.isLoaded() ? MEDALLION_CHANNEL_TICKS.getAsInt() : DEFAULT_MEDALLION_CHANNEL_TICKS;
    }

    public static int medallionCooldownTicks() {
        return SPEC.isLoaded() ? MEDALLION_COOLDOWN_TICKS.getAsInt() : DEFAULT_MEDALLION_COOLDOWN_TICKS;
    }
}
