package ua.gamedev.villagebounties.menu;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.registry.ModAttachments;
import ua.gamedev.villagebounties.registry.ModBlocks;
import ua.gamedev.villagebounties.registry.ModItems;
import ua.gamedev.villagebounties.registry.ModMenus;
import ua.gamedev.villagebounties.shop.GuildShopCatalog;
import ua.gamedev.villagebounties.shop.GuildShopOffer;

public class GuildShopMenu extends AbstractContainerMenu {
    public record ShopOfferView(
            Identifier offerId,
            Identifier itemId,
            int count,
            GuildRank requiredRank,
            int sealCost
    ) {
        public static final StreamCodec<ByteBuf, ShopOfferView> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                ShopOfferView::offerId,
                Identifier.STREAM_CODEC,
                ShopOfferView::itemId,
                ByteBufCodecs.VAR_INT,
                ShopOfferView::count,
                GuildRank.STREAM_CODEC,
                ShopOfferView::requiredRank,
                ByteBufCodecs.VAR_INT,
                ShopOfferView::sealCost,
                ShopOfferView::new
        );

        public ShopOfferView {
            Objects.requireNonNull(offerId, "offerId");
            Objects.requireNonNull(itemId, "itemId");
            Objects.requireNonNull(requiredRank, "requiredRank");
            count = Math.max(1, count);
            sealCost = Math.max(1, sealCost);
        }

        public static ShopOfferView fromCatalogOffer(GuildShopOffer offer) {
            return new ShopOfferView(
                    offer.offerId(),
                    offer.itemId(),
                    offer.count(),
                    offer.requiredRank(),
                    offer.sealCost()
            );
        }

        public ItemStack createPreviewStack() {
            return BuiltInRegistries.ITEM.getOptional(this.itemId)
                    .map(item -> new ItemStack(item, Math.min(this.count, item.getDefaultMaxStackSize())))
                    .orElseGet(() -> new ItemStack(Items.BARRIER, this.count));
        }

        public boolean isGuildArtifact() {
            return VillageBounties.MODID.equals(this.itemId.getNamespace());
        }
    }

    private final Player player;
    private final ContainerLevelAccess access;
    private final BlockPos shopPos;
    private final List<ShopOfferView> offers;

    public GuildShopMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, BlockPos.ZERO);
    }

    public GuildShopMenu(int containerId, Inventory playerInventory, BlockPos shopPos) {
        this(
                containerId,
                playerInventory,
                playerInventory.player.level().isClientSide()
                        ? ContainerLevelAccess.NULL
                        : ContainerLevelAccess.create(playerInventory.player.level(), shopPos),
                shopPos,
                defaultOffers()
        );
    }

    public GuildShopMenu(
            int containerId,
            Inventory playerInventory,
            ContainerLevelAccess access,
            BlockPos shopPos,
            List<ShopOfferView> offers
    ) {
        super(ModMenus.GUILD_SHOP.get(), containerId);
        Objects.requireNonNull(shopPos, "shopPos");
        Objects.requireNonNull(offers, "offers");

        this.player = playerInventory.player;
        this.access = access;
        this.shopPos = shopPos.immutable();
        this.offers = List.copyOf(offers);
    }

    public static GuildShopMenu fromNetwork(
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf buf
    ) {
        BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
        return new GuildShopMenu(containerId, playerInventory, ContainerLevelAccess.NULL, pos, defaultOffers());
    }

    public static void writeMenuData(RegistryFriendlyByteBuf buf, BlockPos shopPos) {
        BlockPos.STREAM_CODEC.encode(buf, shopPos);
    }

    public static List<ShopOfferView> defaultOffers() {
        return GuildShopCatalog.allOffers().stream()
                .map(ShopOfferView::fromCatalogOffer)
                .toList();
    }

    public Player player() {
        return this.player;
    }

    public BlockPos shopPos() {
        return this.shopPos;
    }

    public List<ShopOfferView> offers() {
        return this.offers;
    }

    public PlayerGuildData playerGuildData() {
        return this.player.getData(ModAttachments.PLAYER_GUILD_DATA);
    }

    public int countPlayerSeals() {
        return this.player.getInventory().countItem(ModItems.GUILD_SEAL.get());
    }

    public boolean hasRequiredRank(ShopOfferView offer) {
        return playerGuildData().rank().isAtLeast(offer.requiredRank());
    }

    public boolean canAfford(ShopOfferView offer) {
        return countPlayerSeals() >= offer.sealCost();
    }

    public boolean canPurchase(ShopOfferView offer) {
        return hasRequiredRank(offer) && canAfford(offer);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ModBlocks.GUILD_SHOP.get());
    }
}
