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

        public ItemStack createPreviewStack() {
            return BuiltInRegistries.ITEM.getOptional(this.itemId)
                    .map(item -> new ItemStack(item, this.count))
                    .orElseGet(() -> new ItemStack(Items.BARRIER, this.count));
        }

        public boolean isGuildArtifact() {
            return VillageBounties.MODID.equals(this.itemId.getNamespace());
        }
    }

    private static final List<ShopOfferView> DEFAULT_OFFERS = List.of(
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "ration_bread"),
                    Identifier.withDefaultNamespace("bread"),
                    8,
                    GuildRank.D,
                    2
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "torch_bundle"),
                    Identifier.withDefaultNamespace("torch"),
                    16,
                    GuildRank.D,
                    2
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "hunter_arrows"),
                    Identifier.withDefaultNamespace("arrow"),
                    16,
                    GuildRank.D,
                    3
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "expedition_steak"),
                    Identifier.withDefaultNamespace("cooked_beef"),
                    6,
                    GuildRank.D,
                    4
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "golden_apple_provision"),
                    Identifier.withDefaultNamespace("golden_apple"),
                    1,
                    GuildRank.D,
                    8
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "wardens_horn"),
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "wardens_horn"),
                    1,
                    GuildRank.C,
                    12
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "quartermasters_satchel"),
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "quartermasters_satchel"),
                    1,
                    GuildRank.C,
                    18
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "trackers_compass"),
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "trackers_compass"),
                    1,
                    GuildRank.B,
                    28
            ),
            new ShopOfferView(
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "guild_recall_medallion"),
                    Identifier.fromNamespaceAndPath(VillageBounties.MODID, "guild_recall_medallion"),
                    1,
                    GuildRank.A,
                    45
            )
    );

    private final Player player;
    private final ContainerLevelAccess access;
    private final BlockPos shopPos;
    private final List<ShopOfferView> offers;

    public GuildShopMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, ContainerLevelAccess.NULL, BlockPos.ZERO, DEFAULT_OFFERS);
    }

    public GuildShopMenu(int containerId, Inventory playerInventory, BlockPos shopPos) {
        this(
                containerId,
                playerInventory,
                playerInventory.player.level().isClientSide()
                        ? ContainerLevelAccess.NULL
                        : ContainerLevelAccess.create(playerInventory.player.level(), shopPos),
                shopPos,
                DEFAULT_OFFERS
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
        return new GuildShopMenu(containerId, playerInventory, ContainerLevelAccess.NULL, pos, DEFAULT_OFFERS);
    }

    public static void writeMenuData(RegistryFriendlyByteBuf buf, BlockPos shopPos) {
        BlockPos.STREAM_CODEC.encode(buf, shopPos);
    }

    public static List<ShopOfferView> defaultOffers() {
        return DEFAULT_OFFERS;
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
