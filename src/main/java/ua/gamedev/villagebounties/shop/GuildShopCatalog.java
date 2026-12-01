package ua.gamedev.villagebounties.shop;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.resources.Identifier;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.data.GuildRank;

public final class GuildShopCatalog {
    private static final List<GuildShopOffer> ALL_OFFERS = List.of(
            // Rank D — Novice adventurer supplies
            vanillaOffer("bread_ration", "bread", 8, GuildRank.D, 2),
            vanillaOffer("torch_bundle", "torch", 16, GuildRank.D, 2),
            vanillaOffer("arrow_quiver", "arrow", 16, GuildRank.D, 3),
            vanillaOffer("cooked_beef_pack", "cooked_beef", 4, GuildRank.D, 3),

            // Rank C — Tracker utility items & field rations
            modOffer("wardens_horn", "wardens_horn", 1, GuildRank.C, 12),
            modOffer("quartermasters_satchel", "quartermasters_satchel", 1, GuildRank.C, 18),
            vanillaOffer("golden_apple_supply", "golden_apple", 1, GuildRank.C, 6),

            // Rank B — Veteran utility gear & expedition supplies
            modOffer("trackers_compass", "trackers_compass", 1, GuildRank.B, 28),
            vanillaOffer("ender_pearl_pack", "ender_pearl", 4, GuildRank.B, 8),

            // Rank A — Guild Master artifact & elite reward
            modOffer("guild_recall_medallion", "guild_recall_medallion", 1, GuildRank.A, 45),
            vanillaOffer("experience_bottle_crate", "experience_bottle", 8, GuildRank.A, 10)
    );

    private static final Map<Identifier, GuildShopOffer> OFFERS_BY_ID = ALL_OFFERS.stream()
            .collect(Collectors.toUnmodifiableMap(GuildShopOffer::offerId, Function.identity()));

    private static final Map<Identifier, GuildShopOffer> LEGACY_ALIASES = Map.of(
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "ration_bread"),
            vanillaOffer("ration_bread", "bread", 8, GuildRank.D, 2),
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "hunter_arrows"),
            vanillaOffer("hunter_arrows", "arrow", 16, GuildRank.D, 3),
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "expedition_steak"),
            vanillaOffer("expedition_steak", "cooked_beef", 6, GuildRank.D, 4),
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "golden_apple_provision"),
            vanillaOffer("golden_apple_provision", "golden_apple", 1, GuildRank.D, 8)
    );

    private GuildShopCatalog() {
    }

    public static List<GuildShopOffer> allOffers() {
        return ALL_OFFERS;
    }

    public static Optional<GuildShopOffer> findOffer(Identifier offerId) {
        GuildShopOffer primary = OFFERS_BY_ID.get(offerId);
        if (primary != null) {
            return Optional.of(primary);
        }
        return Optional.ofNullable(LEGACY_ALIASES.get(offerId));
    }

    public static List<GuildShopOffer> offersForRank(GuildRank rank) {
        return ALL_OFFERS.stream()
                .filter(offer -> offer.requiredRank() == rank)
                .toList();
    }

    private static GuildShopOffer modOffer(
            String offerPath,
            String itemPath,
            int count,
            GuildRank requiredRank,
            int sealCost
    ) {
        return new GuildShopOffer(
                Identifier.fromNamespaceAndPath(VillageBounties.MODID, offerPath),
                Identifier.fromNamespaceAndPath(VillageBounties.MODID, itemPath),
                count,
                requiredRank,
                sealCost
        );
    }

    private static GuildShopOffer vanillaOffer(
            String offerPath,
            String vanillaItemPath,
            int count,
            GuildRank requiredRank,
            int sealCost
    ) {
        return new GuildShopOffer(
                Identifier.fromNamespaceAndPath(VillageBounties.MODID, offerPath),
                Identifier.withDefaultNamespace(vanillaItemPath),
                count,
                requiredRank,
                sealCost
        );
    }
}
