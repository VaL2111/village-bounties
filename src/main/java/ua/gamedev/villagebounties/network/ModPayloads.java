package ua.gamedev.villagebounties.network;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.block.entity.BountyBoardBlockEntity;
import ua.gamedev.villagebounties.bounty.ActiveBounty;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.bounty.BountyType;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModItems;
import ua.gamedev.villagebounties.shop.GuildShopCatalog;
import ua.gamedev.villagebounties.shop.GuildShopOffer;

@EventBusSubscriber(modid = VillageBounties.MODID)
public final class ModPayloads {
    private static final String NETWORK_VERSION = "1";
    private static final double MAX_INTERACT_DISTANCE_SQR = 64.0;

    private ModPayloads() {
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION);

        registrar.playToServer(
                AcceptBountyPayload.TYPE,
                AcceptBountyPayload.STREAM_CODEC,
                ModPayloads::onAcceptBounty
        );
        registrar.playToServer(
                AbandonBountyPayload.TYPE,
                AbandonBountyPayload.STREAM_CODEC,
                ModPayloads::onAbandonBounty
        );
        registrar.playToServer(
                ClaimBountyPayload.TYPE,
                ClaimBountyPayload.STREAM_CODEC,
                ModPayloads::onClaimBounty
        );
        registrar.playToServer(
                BuyShopItemPayload.TYPE,
                BuyShopItemPayload.STREAM_CODEC,
                ModPayloads::onBuyShopItem
        );
    }

    private static void onAcceptBounty(AcceptBountyPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            handleAcceptBounty(serverPlayer, payload.boardPos(), payload.contractId());
        }
    }

    private static void onAbandonBounty(AbandonBountyPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            handleAbandonBounty(serverPlayer, payload.contractId());
        }
    }

    private static void onClaimBounty(ClaimBountyPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            handleClaimBounty(serverPlayer, payload.boardPos(), payload.contractId());
        }
    }

    private static void onBuyShopItem(BuyShopItemPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            handleBuyShopItem(serverPlayer, payload.shopPos(), payload.offerId());
        }
    }

    public static boolean handleAcceptBounty(ServerPlayer player, BlockPos boardPos, UUID contractId) {
        Level level = player.level();
        if (!isWithinReach(player, boardPos)
                || !(level.getBlockEntity(boardPos) instanceof BountyBoardBlockEntity board)) {
            return false;
        }

        board.ensureInitialized(level);
        BountyContract contract = board.findContract(contractId).orElse(null);
        if (contract == null) {
            player.sendOverlayMessage(
                    Component.translatable("message.village_bounties.contract_unavailable")
                            .withStyle(ChatFormatting.RED)
            );
            return false;
        }

        PlayerGuildData data = player.getData(ModAttachments.PLAYER_GUILD_DATA);
        if (data.hasActiveContract(contractId)) {
            return false;
        }

        int maxActive = Config.MAX_ACTIVE_BOUNTIES.getAsInt();
        if (!data.canAcceptMore(maxActive)) {
            player.sendOverlayMessage(
                    Component.translatable("message.village_bounties.bounty_limit_reached")
                            .withStyle(ChatFormatting.RED)
            );
            return false;
        }

        if (!data.rank().isAtLeast(contract.requiredRank())) {
            player.sendOverlayMessage(
                    Component.translatable("message.village_bounties.rank_too_low", contract.requiredRank().displayName())
                            .withStyle(ChatFormatting.RED)
            );
            return false;
        }

        board.removeContract(contractId);
        player.setData(ModAttachments.PLAYER_GUILD_DATA, data.withAcceptedContract(contract));

        level.playSound(null, boardPos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(
                Component.translatable("message.village_bounties.bounty_accepted", contract.targetDisplayName())
                        .withStyle(ChatFormatting.GREEN)
        );
        return true;
    }

    public static boolean handleAbandonBounty(ServerPlayer player, UUID contractId) {
        PlayerGuildData data = player.getData(ModAttachments.PLAYER_GUILD_DATA);
        if (!data.hasActiveContract(contractId)) {
            return false;
        }

        player.setData(ModAttachments.PLAYER_GUILD_DATA, data.withoutContract(contractId));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.PLAYERS, 0.8F, 0.9F);
        player.sendOverlayMessage(
                Component.translatable("message.village_bounties.bounty_abandoned")
                        .withStyle(ChatFormatting.YELLOW)
        );
        return true;
    }

    public static boolean handleClaimBounty(ServerPlayer player, BlockPos boardPos, UUID contractId) {
        Level level = player.level();
        if (!isWithinReach(player, boardPos)
                || !level.getBlockState(boardPos).is(ModBlocks.BOUNTY_BOARD.get())) {
            return false;
        }

        PlayerGuildData data = player.getData(ModAttachments.PLAYER_GUILD_DATA);
        ActiveBounty active = data.findActive(contractId).orElse(null);
        if (active == null) {
            return false;
        }

        BountyContract contract = active.contract();
        if (!active.isCompleted(player)) {
            player.sendOverlayMessage(
                    Component.translatable("message.village_bounties.bounty_incomplete")
                            .withStyle(ChatFormatting.RED)
            );
            return false;
        }

        if (contract.type() == BountyType.DELIVERY) {
            Item targetItem = BuiltInRegistries.ITEM.getOptional(contract.targetId()).orElse(null);
            if (targetItem == null || !consumeItems(player.getInventory(), targetItem, contract.targetCount())) {
                player.sendOverlayMessage(
                        Component.translatable("message.village_bounties.bounty_incomplete")
                                .withStyle(ChatFormatting.RED)
                );
                return false;
            }
        }

        GuildRank previousRank = data.rank();
        PlayerGuildData updated = data
                .withoutContract(contractId)
                .withAddedReputation(contract.reputationReward());
        player.setData(ModAttachments.PLAYER_GUILD_DATA, updated);

        giveItemOrDrop(player, ModItems.GUILD_SEAL.get(), contract.sealReward());
        player.containerMenu.broadcastChanges();

        level.playSound(null, boardPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, 1.1F);
        player.sendOverlayMessage(
                Component.translatable(
                        "message.village_bounties.bounty_claimed",
                        contract.reputationReward(),
                        contract.sealReward()
                ).withStyle(ChatFormatting.GREEN)
        );

        GuildRank newRank = updated.rank();
        if (newRank.ordinal() > previousRank.ordinal()) {
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.sendSystemMessage(
                    Component.translatable("message.village_bounties.rank_up", newRank.displayName())
                            .withStyle(ChatFormatting.GOLD)
            );
        }
        return true;
    }

    public static boolean handleBuyShopItem(ServerPlayer player, BlockPos shopPos, Identifier offerId) {
        Level level = player.level();
        if (!isWithinReach(player, shopPos)
                || !level.getBlockState(shopPos).is(ModBlocks.GUILD_SHOP.get())) {
            return false;
        }

        GuildShopOffer offer = GuildShopCatalog.findOffer(offerId).orElse(null);
        if (offer == null) {
            return false;
        }

        PlayerGuildData data = player.getData(ModAttachments.PLAYER_GUILD_DATA);
        if (!offer.isUnlockedFor(data.rank())) {
            player.sendOverlayMessage(
                    Component.translatable("message.village_bounties.rank_too_low", offer.requiredRank().displayName())
                            .withStyle(ChatFormatting.RED)
            );
            return false;
        }

        Item sealItem = ModItems.GUILD_SEAL.get();
        Item rewardItem = offer.resolveItem().orElse(null);
        if (rewardItem == null) {
            return false;
        }

        if (!consumeItems(player.getInventory(), sealItem, offer.sealCost())) {
            player.sendOverlayMessage(
                    Component.translatable("message.village_bounties.not_enough_seals", offer.sealCost())
                            .withStyle(ChatFormatting.RED)
            );
            return false;
        }

        giveItemOrDrop(player, rewardItem, offer.count());
        player.containerMenu.broadcastChanges();

        level.playSound(null, shopPos, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(
                Component.translatable("message.village_bounties.shop_purchased", offer.displayName(), offer.count())
                        .withStyle(ChatFormatting.GREEN)
        );
        return true;
    }

    private static boolean isWithinReach(ServerPlayer player, BlockPos pos) {
        Level level = player.level();
        if (!level.isLoaded(pos)) {
            return false;
        }
        return pos.distToCenterSqr(player.position()) <= MAX_INTERACT_DISTANCE_SQR;
    }

    private static boolean consumeItems(Inventory inventory, Item targetItem, int requiredCount) {
        if (requiredCount <= 0) {
            return true;
        }
        if (inventory.countItem(targetItem) < requiredCount) {
            return false;
        }

        int remaining = requiredCount;
        int size = inventory.getContainerSize();
        for (int slot = 0; slot < size && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(targetItem)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                if (stack.isEmpty()) {
                    inventory.setItem(slot, ItemStack.EMPTY);
                }
                remaining -= take;
            }
        }
        inventory.setChanged();
        return remaining == 0;
    }

    private static void giveItemOrDrop(ServerPlayer player, Item item, int totalCount) {
        int remaining = totalCount;
        int maxStack = Math.max(1, item.getDefaultMaxStackSize());
        while (remaining > 0) {
            int batch = Math.min(remaining, maxStack);
            ItemStack stack = new ItemStack(item, batch);
            if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                player.drop(stack, false, Prediction.SERVER_ONLY);
            }
            remaining -= batch;
        }
    }
}
