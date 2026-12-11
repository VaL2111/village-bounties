package ua.gamedev.villagebounties.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;
import ua.gamedev.villagebounties.bounty.ActiveBounty;
import ua.gamedev.villagebounties.bounty.BountyCompassHelper;
import ua.gamedev.villagebounties.bounty.BountyCondition;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.bounty.BountyType;
import ua.gamedev.villagebounties.bounty.GuildRecallHelper;
import ua.gamedev.villagebounties.bounty.GuildRecallHelper.RecallResult;
import ua.gamedev.villagebounties.bounty.GuildUtilityHelper;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.event.BountyEventHandler;
import ua.gamedev.villagebounties.item.TrackersCompassItem;
import ua.gamedev.villagebounties.menu.SatchelMenu;
import ua.gamedev.villagebounties.network.ModPayloads;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModDataComponents;
import ua.gamedev.villagebounties.registry.ModDataComponents.CompassMode;
import ua.gamedev.villagebounties.registry.ModDataComponents.CompassTarget;
import ua.gamedev.villagebounties.registry.ModItems;
import ua.gamedev.villagebounties.registry.ModUtilityItems;

public final class VillageBountiesGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, VillageBounties.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TC01_WORLDGEN =
            TEST_FUNCTIONS.register("tc01_worldgen_guild_post", () -> VillageBountiesGameTests::tc01WorldgenGuildPost);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TC02_NIGHT_HUNT =
            TEST_FUNCTIONS.register("tc02_conditional_night_hunt", () -> VillageBountiesGameTests::tc02ConditionalNightHunt);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TC03_DELIVERY =
            TEST_FUNCTIONS.register("tc03_delivery_contract", () -> VillageBountiesGameTests::tc03DeliveryContract);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TC04_SHOP_GATING =
            TEST_FUNCTIONS.register("tc04_shop_rank_gating", () -> VillageBountiesGameTests::tc04ShopRankGating);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TC05_PERSISTENCE_DEATH =
            TEST_FUNCTIONS.register("tc05_persistence_and_death", () -> VillageBountiesGameTests::tc05PersistenceAndDeath);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TC06_UTILITY_ARTIFACTS =
            TEST_FUNCTIONS.register("tc06_utility_artifacts", () -> VillageBountiesGameTests::tc06UtilityArtifacts);

    private static final long NOON_TICKS = 6000L;
    private static final long MIDNIGHT_TICKS = 18000L;

    private VillageBountiesGameTests() {
    }

    public static void register(IEventBus modEventBus) {
        TEST_FUNCTIONS.register(modEventBus);
    }

    /**
     * TC-01 (Worldgen): Verifies that all 5 vanilla village house Jigsaw pools include the biome-matched
     * Guild Post structure, all 5 structure NBT templates load cleanly, and placing the Guild Post spawns
     * both a functional Bounty Board (with procedural contracts) and a Quartermaster's Shop.
     */
    public static void tc01WorldgenGuildPost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Registry<StructureTemplatePool> poolRegistry =
                level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);

        List<Pair<String, String>> biomePoolsAndTemplates = List.of(
                Pair.of("plains", "village_guild_post"),
                Pair.of("desert", "village_guild_post_desert"),
                Pair.of("savanna", "village_guild_post_savanna"),
                Pair.of("snowy", "village_guild_post_snowy"),
                Pair.of("taiga", "village_guild_post_taiga")
        );

        for (Pair<String, String> entry : biomePoolsAndTemplates) {
            String biome = entry.getFirst();
            Identifier poolId = Identifier.withDefaultNamespace("village/" + biome + "/houses");
            StructureTemplatePool pool = poolRegistry.getValue(poolId);
            helper.assertTrue(pool != null, "Missing vanilla village template pool: " + poolId);

            boolean containsGuildPost = pool.getTemplates().stream()
                    .map(Pair::getFirst)
                    .map(StructurePoolElement::toString)
                    .anyMatch(desc -> desc.contains(VillageBounties.MODID + ":village_guild_post"));
            helper.assertTrue(containsGuildPost, "Jigsaw pool " + poolId + " does not include village_guild_post");

            Identifier templateId = Identifier.fromNamespaceAndPath(VillageBounties.MODID, entry.getSecond());
            Optional<StructureTemplate> templateOpt = level.getStructureTemplateManager().get(templateId);
            helper.assertTrue(templateOpt.isPresent(), "Missing structure NBT template: " + templateId);
        }

        // Place the Plains Guild Post inside the test arena and verify both blocks + contract initialization
        Identifier postTemplateId = Identifier.fromNamespaceAndPath(VillageBounties.MODID, "village_guild_post");
        StructureTemplate postTemplate = level.getStructureTemplateManager().get(postTemplateId).orElseThrow();
        BlockPos placeOrigin = helper.absolutePos(new BlockPos(1, 1, 1));
        boolean placed = postTemplate.placeInWorld(
                level,
                placeOrigin,
                placeOrigin,
                new StructurePlaceSettings(),
                level.getRandom(),
                Block.UPDATE_ALL
        );
        helper.assertTrue(placed, "Failed to place village_guild_post structure in world");

        Vec3i size = postTemplate.getSize();
        BlockPos foundBoardPos = null;
        BlockPos foundShopPos = null;
        for (int dx = 0; dx < size.getX(); dx++) {
            for (int dy = 0; dy < size.getY(); dy++) {
                for (int dz = 0; dz < size.getZ(); dz++) {
                    BlockPos cursor = placeOrigin.offset(dx, dy, dz);
                    if (level.getBlockState(cursor).is(ModBlocks.BOUNTY_BOARD.get())) {
                        foundBoardPos = cursor;
                    } else if (level.getBlockState(cursor).is(ModBlocks.GUILD_SHOP.get())) {
                        foundShopPos = cursor;
                    }
                }
            }
        }

        helper.assertTrue(foundBoardPos != null, "Placed village_guild_post did not contain BountyBoardBlock");
        helper.assertTrue(foundShopPos != null, "Placed village_guild_post did not contain GuildShopBlock");
        helper.assertTrue(
                level.getBlockEntity(foundBoardPos) instanceof BountyBoardBlockEntity,
                "Placed BountyBoardBlock is missing BountyBoardBlockEntity"
        );

        BountyBoardBlockEntity boardEntity = (BountyBoardBlockEntity) level.getBlockEntity(foundBoardPos);
        boardEntity.ensureInitialized(level);
        helper.assertValueEqual(
                boardEntity.contracts().size(),
                Config.boardPoolSize(),
                "Initialized BountyBoard contract pool size"
        );

        helper.succeed();
    }

    /**
     * TC-02 (Conditional Combat Contract): Accepts "Eliminate 10 Skeletons at Night", verifies that killing
     * a skeleton during daytime does NOT increment progress (stays 0/10), and killing 10 skeletons at night
     * increments progress cleanly to 10/10 and allows claiming rewards.
     */
    public static void tc02ConditionalNightHunt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Optional<Holder<WorldClock>> clockOpt = level.dimensionType().defaultClock();
        helper.assertTrue(clockOpt.isPresent(), "Overworld default clock must be present");
        Holder<WorldClock> clock = clockOpt.get();
        MinecraftServer server = level.getServer();
        long savedClockTicks = server.clockManager().getInstance(clock).totalTicks();

        ServerPlayer player = createTestServerPlayer(helper, new BlockPos(3, 1, 3), GameType.SURVIVAL);
        try {
            BlockPos relBoardPos = new BlockPos(4, 1, 3);
            helper.setBlock(relBoardPos, ModBlocks.BOUNTY_BOARD.get().defaultBlockState());
            BlockPos absBoardPos = helper.absolutePos(relBoardPos);
            BountyBoardBlockEntity board = (BountyBoardBlockEntity) level.getBlockEntity(absBoardPos);
            helper.assertTrue(board != null, "BountyBoardBlockEntity must exist");

            BountyContract nightSkeletonContract = new BountyContract(
                    UUID.randomUUID(),
                    GuildRank.D,
                    BountyType.HUNT,
                    Identifier.withDefaultNamespace("skeleton"),
                    10,
                    BountyCondition.NIGHT_ONLY,
                    40,
                    4
            );
            board.setContracts(List.of(nightSkeletonContract), level.getGameTime() + 48000L);

            boolean accepted = ModPayloads.handleAcceptBounty(player, absBoardPos, nightSkeletonContract.contractId());
            helper.assertTrue(accepted, "Player should accept Rank D night skeleton contract");

            // 1. Daytime kill must NOT count
            server.clockManager().setTotalTicks(clock, NOON_TICKS);
            helper.assertFalse(BountyEventHandler.isNightTime(level), "6000 ticks must be daytime");

            Skeleton daySkeleton = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(5, 1, 3));
            daySkeleton.hurtServer(level, level.damageSources().playerAttack(player), 200.0F);

            ActiveBounty afterDayKill = player.getData(ModAttachments.PLAYER_GUILD_DATA)
                    .findActive(nightSkeletonContract.contractId())
                    .orElseThrow();
            helper.assertValueEqual(afterDayKill.progress(), 0, "Daytime skeleton kill must not increment night bounty");

            // 2. Nighttime kills must increment from 0/10 up to 10/10
            server.clockManager().setTotalTicks(clock, MIDNIGHT_TICKS);
            helper.assertTrue(BountyEventHandler.isNightTime(level), "18000 ticks must be nighttime");

            for (int expected = 1; expected <= 10; expected++) {
                Skeleton nightSkeleton = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(5, 1, 4));
                nightSkeleton.hurtServer(level, level.damageSources().playerAttack(player), 200.0F);

                ActiveBounty active = player.getData(ModAttachments.PLAYER_GUILD_DATA)
                        .findActive(nightSkeletonContract.contractId())
                        .orElseThrow();
                helper.assertValueEqual(active.progress(), expected, "Night skeleton kill progress");
            }

            ActiveBounty completed = player.getData(ModAttachments.PLAYER_GUILD_DATA)
                    .findActive(nightSkeletonContract.contractId())
                    .orElseThrow();
            helper.assertTrue(completed.isCompleted(player), "10/10 night hunt contract must be marked completed");

            boolean claimed = ModPayloads.handleClaimBounty(player, absBoardPos, nightSkeletonContract.contractId());
            helper.assertTrue(claimed, "Completed 10/10 night contract should claim successfully");
            helper.assertValueEqual(
                    player.getData(ModAttachments.PLAYER_GUILD_DATA).reputation(),
                    40,
                    "Reputation after claiming night contract"
            );
            helper.assertValueEqual(
                    player.getInventory().countItem(ModItems.GUILD_SEAL.get()),
                    4,
                    "Guild Seals awarded after claiming night contract"
            );

            helper.succeed();
        } finally {
            server.clockManager().setTotalTicks(clock, savedClockTicks);
            player.discard();
        }
    }

    /**
     * TC-03 (Delivery Contract): Attempts to claim a 5-emerald delivery contract while holding only 3 emeralds
     * (expects rejection and untouched inventory), then adds 2 emeralds (5 total) and verifies item deduction,
     * Guild Seal payout, and reputation reward.
     */
    public static void tc03DeliveryContract(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = createTestServerPlayer(helper, new BlockPos(3, 1, 3), GameType.SURVIVAL);
        try {
            BlockPos relBoardPos = new BlockPos(4, 1, 3);
            helper.setBlock(relBoardPos, ModBlocks.BOUNTY_BOARD.get().defaultBlockState());
            BlockPos absBoardPos = helper.absolutePos(relBoardPos);
            BountyBoardBlockEntity board = (BountyBoardBlockEntity) level.getBlockEntity(absBoardPos);
            helper.assertTrue(board != null, "BountyBoardBlockEntity must exist");

            BountyContract emeraldContract = new BountyContract(
                    UUID.randomUUID(),
                    GuildRank.D,
                    BountyType.DELIVERY,
                    Identifier.withDefaultNamespace("emerald"),
                    5,
                    BountyCondition.NONE,
                    35,
                    5
            );
            board.setContracts(List.of(emeraldContract), level.getGameTime() + 48000L);

            boolean accepted = ModPayloads.handleAcceptBounty(player, absBoardPos, emeraldContract.contractId());
            helper.assertTrue(accepted, "Delivery contract should be accepted");

            // Give only 3 emeralds -> claim must fail
            player.getInventory().add(new ItemStack(Items.EMERALD, 3));
            boolean prematureClaim = ModPayloads.handleClaimBounty(player, absBoardPos, emeraldContract.contractId());
            helper.assertFalse(prematureClaim, "Claiming 5-emerald contract with 3 emeralds must be rejected");
            helper.assertValueEqual(player.getInventory().countItem(Items.EMERALD), 3, "Emeralds untouched on failed claim");
            helper.assertValueEqual(player.getInventory().countItem(ModItems.GUILD_SEAL.get()), 0, "No seals on failed claim");
            helper.assertValueEqual(player.getData(ModAttachments.PLAYER_GUILD_DATA).reputation(), 0, "No rep on failed claim");

            // Add 2 more emeralds (5 total) -> claim must succeed and consume 5 emeralds
            player.getInventory().add(new ItemStack(Items.EMERALD, 2));
            boolean validClaim = ModPayloads.handleClaimBounty(player, absBoardPos, emeraldContract.contractId());
            helper.assertTrue(validClaim, "Claiming 5-emerald contract with 5 emeralds must succeed");
            helper.assertValueEqual(player.getInventory().countItem(Items.EMERALD), 0, "5 emeralds consumed on valid claim");
            helper.assertValueEqual(
                    player.getInventory().countItem(ModItems.GUILD_SEAL.get()),
                    5,
                    "5 Guild Seals granted on valid claim"
            );
            helper.assertValueEqual(
                    player.getData(ModAttachments.PLAYER_GUILD_DATA).reputation(),
                    35,
                    "Reputation granted on valid claim"
            );
            helper.assertFalse(
                    player.getData(ModAttachments.PLAYER_GUILD_DATA).hasActiveContract(emeraldContract.contractId()),
                    "Claimed contract removed from active list"
            );

            helper.succeed();
        } finally {
            player.discard();
        }
    }

    /**
     * TC-04 (Progression & Shop Rank Gating): Attempts to buy a Rank B artifact (Tracker's Compass, 28 Seals)
     * while at Rank D with 40 Guild Seals (expects block), then promotes player to Rank B (300 reputation)
     * and verifies successful purchase and exact currency deduction.
     */
    public static void tc04ShopRankGating(GameTestHelper helper) {
        ServerPlayer player = createTestServerPlayer(helper, new BlockPos(3, 1, 3), GameType.SURVIVAL);
        try {
            BlockPos relShopPos = new BlockPos(4, 1, 3);
            helper.setBlock(relShopPos, ModBlocks.GUILD_SHOP.get().defaultBlockState());
            BlockPos absShopPos = helper.absolutePos(relShopPos);

            Identifier compassOfferId = Identifier.fromNamespaceAndPath(VillageBounties.MODID, "trackers_compass");
            player.getInventory().add(new ItemStack(ModItems.GUILD_SEAL.get(), 40));

            // Rank D (0 reputation) -> purchase of Rank B item must be blocked despite having 40 seals
            helper.assertValueEqual(
                    player.getData(ModAttachments.PLAYER_GUILD_DATA).rank(),
                    GuildRank.D,
                    "Initial player guild rank"
            );
            boolean blockedBuy = ModPayloads.handleBuyShopItem(player, absShopPos, compassOfferId);
            helper.assertFalse(blockedBuy, "Rank D player must not be able to purchase Rank B offer");
            helper.assertValueEqual(
                    player.getInventory().countItem(ModItems.GUILD_SEAL.get()),
                    40,
                    "Seals untouched when rank-gated purchase fails"
            );
            helper.assertValueEqual(
                    player.getInventory().countItem(ModUtilityItems.TRACKERS_COMPASS.get()),
                    0,
                    "No Tracker's Compass granted when rank-gated"
            );

            // Reach Rank B (300 reputation) -> purchase must succeed and deduct 28 seals
            player.setData(
                    ModAttachments.PLAYER_GUILD_DATA,
                    player.getData(ModAttachments.PLAYER_GUILD_DATA).withAddedReputation(GuildRank.B.minReputation())
            );
            helper.assertValueEqual(
                    player.getData(ModAttachments.PLAYER_GUILD_DATA).rank(),
                    GuildRank.B,
                    "Promoted player guild rank"
            );

            boolean unlockedBuy = ModPayloads.handleBuyShopItem(player, absShopPos, compassOfferId);
            helper.assertTrue(unlockedBuy, "Rank B player with 40 seals must purchase Tracker's Compass");
            helper.assertValueEqual(
                    player.getInventory().countItem(ModItems.GUILD_SEAL.get()),
                    12,
                    "Remaining Guild Seals after 28-seal purchase (40 - 28)"
            );
            helper.assertValueEqual(
                    player.getInventory().countItem(ModUtilityItems.TRACKERS_COMPASS.get()),
                    1,
                    "Tracker's Compass added to inventory"
            );

            helper.succeed();
        } finally {
            player.discard();
        }
    }

    /**
     * TC-05 (State Persistence & Player Death): Verifies that accumulated reputation, calculated GuildRank,
     * and active contract progress survive both NBT Codec save/load serialization (server reconnect)
     * and player death/respawn cloning via NeoForge Data Attachments copyOnDeath.
     */
    public static void tc05PersistenceAndDeath(GameTestHelper helper) {
        ServerPlayer originalPlayer = createTestServerPlayer(helper, new BlockPos(3, 1, 3), GameType.SURVIVAL);
        ServerPlayer respawnedPlayer = createTestServerPlayer(helper, new BlockPos(4, 1, 3), GameType.SURVIVAL);
        try {
            BountyContract savedContract = new BountyContract(
                    UUID.randomUUID(),
                    GuildRank.B,
                    BountyType.HUNT,
                    Identifier.withDefaultNamespace("blaze"),
                    8,
                    BountyCondition.NETHER_ONLY,
                    75,
                    9
            );
            ActiveBounty inProgress = new ActiveBounty(savedContract, 5);
            PlayerGuildData initialData = new PlayerGuildData(345, List.of(inProgress));
            originalPlayer.setData(ModAttachments.PLAYER_GUILD_DATA, initialData);

            // 1. Verify NBT Codec round-trip (reconnect / world save persistence)
            Tag encodedNbt = PlayerGuildData.CODEC.encodeStart(NbtOps.INSTANCE, initialData)
                    .getOrThrow(err -> new IllegalStateException("Failed to encode PlayerGuildData: " + err));
            PlayerGuildData decodedData = PlayerGuildData.CODEC.parse(NbtOps.INSTANCE, encodedNbt)
                    .getOrThrow(err -> new IllegalStateException("Failed to decode PlayerGuildData: " + err));

            helper.assertValueEqual(decodedData.reputation(), 345, "Decoded reputation after NBT round-trip");
            helper.assertValueEqual(decodedData.rank(), GuildRank.B, "Decoded rank after NBT round-trip");
            ActiveBounty decodedActive = decodedData.findActive(savedContract.contractId()).orElseThrow();
            helper.assertValueEqual(decodedActive.progress(), 5, "Decoded active contract progress after NBT round-trip");

            // 2. Verify death -> respawn cloning (keepEverything = false triggers copyOnDeath attachment copy)
            respawnedPlayer.restoreFrom(originalPlayer, false);
            PlayerGuildData afterDeath = respawnedPlayer.getData(ModAttachments.PLAYER_GUILD_DATA);

            helper.assertValueEqual(afterDeath.reputation(), 345, "Reputation preserved after player death");
            helper.assertValueEqual(afterDeath.rank(), GuildRank.B, "Rank preserved after player death");
            ActiveBounty afterDeathActive = afterDeath.findActive(savedContract.contractId()).orElseThrow();
            helper.assertValueEqual(
                    afterDeathActive.progress(),
                    5,
                    "Active contract progress preserved after player death"
            );

            helper.succeed();
        } finally {
            originalPlayer.discard();
            respawnedPlayer.discard();
        }
    }

    /**
     * TC-06 (Utility Artifacts Integration): Verifies server-side mechanics of all 4 shop artifacts:
     * Warden's Horn hostile Glowing, Quartermaster's Satchel 18-slot persistence & nesting protection,
     * Tracker's Compass board/target tracking, and Guild Recall Medallion binding, damage interruption, and teleport.
     */
    public static void tc06UtilityArtifacts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = createTestServerPlayer(helper, new BlockPos(2, 1, 2), GameType.SURVIVAL);
        try {
            // Promote to Rank A so all 4 artifacts are unlocked in Survival
            player.setData(
                    ModAttachments.PLAYER_GUILD_DATA,
                    new PlayerGuildData(GuildRank.A.minReputation(), List.of())
            );

            // 1. Warden's Hunting Horn highlights nearby hostile Zombie with Glowing
            Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(5, 1, 2));
            int highlighted = GuildUtilityHelper.highlightNearbyHostiles(player);
            helper.assertTrue(highlighted >= 1, "Warden's Horn should highlight nearby hostile zombie");
            helper.assertTrue(zombie.hasEffect(MobEffects.GLOWING), "Zombie must receive Glowing effect");

            // 2. Quartermaster's Satchel stores items in DataComponents.CONTAINER and blocks satchel-in-satchel
            ItemStack satchelStack = new ItemStack(ModUtilityItems.QUARTERMASTERS_SATCHEL.get());
            helper.assertFalse(
                    SatchelMenu.mayStoreInSatchel(new ItemStack(ModUtilityItems.QUARTERMASTERS_SATCHEL.get())),
                    "Satchel must reject storing another satchel inside"
            );
            player.setItemInHand(InteractionHand.MAIN_HAND, satchelStack);
            SatchelMenu menuWrite = new SatchelMenu(1, player.getInventory(), InteractionHand.MAIN_HAND, 0);
            menuWrite.satchelContainer().setItem(0, new ItemStack(ModItems.GUILD_SEAL.get(), 12));
            menuWrite.saveToStack();
            helper.assertTrue(satchelStack.has(DataComponents.CONTAINER), "Satchel stack must store CONTAINER component");

            SatchelMenu menuRead = new SatchelMenu(2, player.getInventory(), InteractionHand.MAIN_HAND, 0);
            helper.assertValueEqual(
                    menuRead.satchelContainer().getItem(0).getCount(),
                    12,
                    "Reloaded satchel slot item count"
            );

            // 3. Place Bounty Board for Tracker's Compass and Recall Medallion
            BlockPos relBoardPos = new BlockPos(6, 1, 6);
            helper.setBlock(relBoardPos, ModBlocks.BOUNTY_BOARD.get().defaultBlockState());
            BlockPos absBoardPos = helper.absolutePos(relBoardPos);

            ItemStack compassStack = new ItemStack(ModUtilityItems.TRACKERS_COMPASS.get());
            CompassTarget villageLock = BountyCompassHelper.refreshTargetInPlace(player, compassStack);
            TrackersCompassItem.syncNeedleTracker(compassStack, villageLock);
            helper.assertValueEqual(villageLock.mode(), CompassMode.VILLAGE, "Default compass mode");
            helper.assertTrue(villageLock.targetPos().isPresent(), "Compass must detect placed Bounty Board");
            helper.assertTrue(compassStack.has(DataComponents.LODESTONE_TRACKER), "Compass needle tracker synced");

            CompassTarget huntMode = BountyCompassHelper.cycleModeAndUpdate(player, compassStack);
            helper.assertValueEqual(huntMode.mode(), CompassMode.BOUNTY_TARGET, "Cycled compass mode");

            // 4. Guild Recall Medallion: bind -> interrupt channeling on damage -> teleport from afar
            ItemStack medallionStack = new ItemStack(ModUtilityItems.GUILD_RECALL_MEDALLION.get());
            Optional<GlobalPos> bound = GuildRecallHelper.bindMedallionToBoard(level, absBoardPos, medallionStack);
            helper.assertTrue(bound.isPresent(), "Medallion should bind to placed Bounty Board");

            player.setItemInHand(InteractionHand.MAIN_HAND, medallionStack);
            medallionStack.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(GuildRecallHelper.isChannelingRecallMedallion(player), "Player should be channeling recall");

            // Inflict damage -> BountyEventHandler must interrupt channeling
            player.hurtServer(level, level.damageSources().generic(), 2.0F);
            helper.assertFalse(
                    GuildRecallHelper.isChannelingRecallMedallion(player),
                    "Taking damage must interrupt Recall Medallion channeling"
            );

            // Move player away and execute completed recall teleport
            BlockPos farPos = helper.absolutePos(new BlockPos(1, 1, 1));
            player.teleportTo(farPos.getX() + 0.5D, farPos.getY(), farPos.getZ() + 0.5D);
            RecallResult recallResult = GuildRecallHelper.executeRecall(player, medallionStack);
            helper.assertValueEqual(recallResult, RecallResult.SUCCESS, "Recall teleport execution result");
            helper.assertTrue(
                    player.blockPosition().distManhattan(absBoardPos) <= 3,
                    "Player must arrive safely adjacent to the bound Bounty Board"
            );

            helper.succeed();
        } finally {
            player.discard();
        }
    }

    private static ServerPlayer createTestServerPlayer(
            GameTestHelper helper,
            BlockPos relativePos,
            GameType gameType
    ) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        GameProfile profile = new GameProfile(
                UUID.randomUUID(),
                "vb_test_" + UUID.randomUUID().toString().substring(0, 6)
        );
        ClientInformation clientInfo = ClientInformation.createDefault();
        ServerPlayer player = new ServerPlayer(server, level, profile, clientInfo);

        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        CommonListenerCookie cookie = new CommonListenerCookie(profile, 0, clientInfo, false);
        ServerGamePacketListenerImpl listener =
                new ServerGamePacketListenerImpl(server, connection, player, cookie);
        listener.markClientLoaded();

        player.setGameMode(gameType);
        BlockPos absPos = helper.absolutePos(relativePos);
        player.setPos(absPos.getX() + 0.5D, absPos.getY(), absPos.getZ() + 0.5D);
        level.addNewPlayer(player);
        return player;
    }
}
