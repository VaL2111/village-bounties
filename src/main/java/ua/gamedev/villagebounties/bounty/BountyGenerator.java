package ua.gamedev.villagebounties.bounty;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.data.GuildRank;

public final class BountyGenerator {
    public record BountyTemplate(
            String templateKey,
            GuildRank requiredRank,
            BountyType type,
            Identifier targetId,
            int minCount,
            int maxCount,
            BountyCondition condition,
            int minReputation,
            int maxReputation,
            int minSeals,
            int maxSeals
    ) {
        public BountyTemplate {
            Objects.requireNonNull(templateKey, "templateKey");
            Objects.requireNonNull(requiredRank, "requiredRank");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(targetId, "targetId");
            Objects.requireNonNull(condition, "condition");
            minCount = Math.max(1, minCount);
            maxCount = Math.max(minCount, maxCount);
            minReputation = Math.max(1, minReputation);
            maxReputation = Math.max(minReputation, maxReputation);
            minSeals = Math.max(1, minSeals);
            maxSeals = Math.max(minSeals, maxSeals);
        }

        public BountyContract instantiate(RandomSource random) {
            int rolledCount = Mth.nextInt(random, this.minCount, this.maxCount);
            float factor = this.maxCount == this.minCount
                    ? 0.5F
                    : (float) (rolledCount - this.minCount) / (float) (this.maxCount - this.minCount);

            int repReward = Config.scaleReputationReward(
                    Math.round(Mth.lerp(factor, this.minReputation, this.maxReputation))
            );
            int sealReward = Config.scaleSealReward(
                    Math.round(Mth.lerp(factor, this.minSeals, this.maxSeals))
            );

            UUID contractId = new UUID(random.nextLong(), random.nextLong());
            return new BountyContract(
                    contractId,
                    this.requiredRank,
                    this.type,
                    this.targetId,
                    rolledCount,
                    this.condition,
                    repReward,
                    sealReward
            );
        }
    }

    private static final List<BountyTemplate> ALL_TEMPLATES = List.of(
            // Rank D (Novice: 0-99 rep) -> +15..25 Rep, 1-2 Seals
            hunt("d_zombie_patrol", GuildRank.D, "zombie", 6, 10, BountyCondition.NONE, 15, 22, 1, 2),
            hunt("d_spider_night", GuildRank.D, "spider", 6, 10, BountyCondition.NIGHT_ONLY, 18, 25, 1, 2),
            hunt("d_husk_arid", GuildRank.D, "husk", 5, 8, BountyCondition.NONE, 16, 24, 1, 2),
            delivery("d_wheat_harvest", GuildRank.D, "wheat", 20, 32, 15, 22, 1, 2),
            delivery("d_oak_timber", GuildRank.D, "oak_log", 24, 32, 16, 24, 1, 2),
            delivery("d_coal_fuel", GuildRank.D, "coal", 16, 24, 15, 23, 1, 2),
            delivery("d_carrot_provisions", GuildRank.D, "carrot", 20, 32, 15, 22, 1, 2),

            // Rank C (Tracker: 100-299 rep) -> +30..50 Rep, 3-5 Seals
            hunt("c_skeleton_night", GuildRank.C, "skeleton", 8, 12, BountyCondition.NIGHT_ONLY, 32, 48, 3, 5),
            hunt("c_creeper_storm", GuildRank.C, "creeper", 5, 8, BountyCondition.RAIN_OR_THUNDER, 35, 50, 4, 5),
            hunt("c_drowned_rain", GuildRank.C, "drowned", 6, 10, BountyCondition.RAIN_OR_THUNDER, 32, 46, 3, 5),
            hunt("c_skeleton_archery", GuildRank.C, "skeleton", 6, 10, BountyCondition.RANGED_WEAPON, 34, 48, 3, 5),
            delivery("c_emerald_tribute", GuildRank.C, "emerald", 4, 6, 32, 46, 3, 5),
            delivery("c_iron_ingots", GuildRank.C, "iron_ingot", 12, 20, 30, 45, 3, 5),
            delivery("c_leather_gear", GuildRank.C, "leather", 8, 14, 32, 46, 3, 5),

            // Rank B (Veteran: 300-699 rep) -> +60..90 Rep, 6-10 Seals
            hunt("b_pillager_raiders", GuildRank.B, "pillager", 4, 7, BountyCondition.NONE, 60, 82, 6, 9),
            hunt("b_witch_coven", GuildRank.B, "witch", 3, 5, BountyCondition.NIGHT_ONLY, 68, 90, 7, 10),
            hunt("b_blaze_nether", GuildRank.B, "blaze", 5, 8, BountyCondition.NETHER_ONLY, 65, 88, 7, 10),
            hunt("b_enderman_night", GuildRank.B, "enderman", 4, 6, BountyCondition.NIGHT_ONLY, 64, 86, 6, 9),
            delivery("b_blaze_rods", GuildRank.B, "blaze_rod", 5, 8, 62, 85, 6, 9),
            delivery("b_glowstone_blocks", GuildRank.B, "glowstone", 12, 16, 60, 80, 6, 8),

            // Rank A (Guild Master: 700+ rep) -> +120..160 Rep, 12-20 Seals
            hunt("a_wither_skeleton_nether", GuildRank.A, "wither_skeleton", 3, 5, BountyCondition.NETHER_ONLY, 125, 155, 13, 18),
            hunt("a_ravager_beast", GuildRank.A, "ravager", 1, 2, BountyCondition.NONE, 130, 160, 14, 20),
            hunt("a_ghast_marksman", GuildRank.A, "ghast", 2, 4, BountyCondition.RANGED_WEAPON, 120, 150, 12, 18),
            delivery("a_netherite_scrap", GuildRank.A, "netherite_scrap", 1, 2, 130, 160, 14, 20),
            delivery("a_diamond_cache", GuildRank.A, "diamond", 4, 6, 120, 145, 12, 16)
    );

    private static final Map<GuildRank, List<BountyTemplate>> TEMPLATES_BY_RANK = groupByRank();

    private BountyGenerator() {
    }

    public static List<BountyTemplate> allTemplates() {
        return ALL_TEMPLATES;
    }

    public static BountyContract generateForRank(RandomSource random, GuildRank rank) {
        List<BountyTemplate> candidates = TEMPLATES_BY_RANK.getOrDefault(rank, List.of());
        if (candidates.isEmpty()) {
            candidates = ALL_TEMPLATES;
        }
        BountyTemplate chosen = candidates.get(random.nextInt(candidates.size()));
        return chosen.instantiate(random);
    }

    /**
     * Generates a balanced board pool (typically 4-6 contracts):
     * - Always includes 2 Rank D contracts (1 Hunt + 1 Delivery) so new players are never softlocked;
     * - Includes higher-rank contracts (C, B, A) as progression goals;
     * - Never duplicates the same template on a single board;
     * - Returns contracts sorted by required rank (D -> C -> B -> A).
     */
    public static List<BountyContract> generatePool(RandomSource random, int poolSize) {
        int clampedSize = Math.clamp(poolSize, 1, ALL_TEMPLATES.size());
        Set<String> usedKeys = new HashSet<>();
        List<BountyContract> result = new ArrayList<>(clampedSize);

        // Slot 1 & 2: guarantee Novice (Rank D) Hunt + Delivery variety
        pickMatching(random, TEMPLATES_BY_RANK.get(GuildRank.D), BountyType.HUNT, usedKeys)
                .ifPresent(t -> result.add(t.instantiate(random)));
        if (result.size() < clampedSize) {
            pickMatching(random, TEMPLATES_BY_RANK.get(GuildRank.D), BountyType.DELIVERY, usedKeys)
                    .ifPresent(t -> result.add(t.instantiate(random)));
        }

        // Slot 3: Tracker (Rank C)
        if (result.size() < clampedSize) {
            pickAnyUnused(random, TEMPLATES_BY_RANK.get(GuildRank.C), usedKeys)
                    .ifPresent(t -> result.add(t.instantiate(random)));
        }

        // Slot 4: Veteran (Rank B)
        if (result.size() < clampedSize) {
            pickAnyUnused(random, TEMPLATES_BY_RANK.get(GuildRank.B), usedKeys)
                    .ifPresent(t -> result.add(t.instantiate(random)));
        }

        // Slot 5: Guild Master (Rank A)
        if (result.size() < clampedSize) {
            pickAnyUnused(random, TEMPLATES_BY_RANK.get(GuildRank.A), usedKeys)
                    .ifPresent(t -> result.add(t.instantiate(random)));
        }

        // Any remaining slots (e.g. poolSize == 6): fill from all unused templates weighted toward D/C/B
        while (result.size() < clampedSize) {
            GuildRank rollRank = switch (random.nextInt(4)) {
                case 0 -> GuildRank.D;
                case 1, 2 -> GuildRank.C;
                default -> GuildRank.B;
            };
            BountyTemplate extra = pickAnyUnused(random, TEMPLATES_BY_RANK.get(rollRank), usedKeys)
                    .or(() -> pickAnyUnused(random, ALL_TEMPLATES, usedKeys))
                    .orElse(null);
            if (extra == null) {
                break;
            }
            result.add(extra.instantiate(random));
        }

        result.sort(Comparator.comparingInt(c -> c.requiredRank().ordinal()));
        return List.copyOf(result);
    }

    private static java.util.Optional<BountyTemplate> pickMatching(
            RandomSource random,
            List<BountyTemplate> pool,
            BountyType preferredType,
            Set<String> usedKeys
    ) {
        if (pool == null || pool.isEmpty()) {
            return java.util.Optional.empty();
        }
        List<BountyTemplate> typed = pool.stream()
                .filter(t -> t.type() == preferredType && !usedKeys.contains(t.templateKey()))
                .toList();
        if (!typed.isEmpty()) {
            BountyTemplate picked = typed.get(random.nextInt(typed.size()));
            usedKeys.add(picked.templateKey());
            return java.util.Optional.of(picked);
        }
        return pickAnyUnused(random, pool, usedKeys);
    }

    private static java.util.Optional<BountyTemplate> pickAnyUnused(
            RandomSource random,
            List<BountyTemplate> pool,
            Set<String> usedKeys
    ) {
        if (pool == null || pool.isEmpty()) {
            return java.util.Optional.empty();
        }
        List<BountyTemplate> available = pool.stream()
                .filter(t -> !usedKeys.contains(t.templateKey()))
                .toList();
        if (available.isEmpty()) {
            return java.util.Optional.empty();
        }
        BountyTemplate picked = available.get(random.nextInt(available.size()));
        usedKeys.add(picked.templateKey());
        return java.util.Optional.of(picked);
    }

    private static Map<GuildRank, List<BountyTemplate>> groupByRank() {
        Map<GuildRank, List<BountyTemplate>> map = new EnumMap<>(GuildRank.class);
        for (GuildRank rank : GuildRank.values()) {
            List<BountyTemplate> list = ALL_TEMPLATES.stream()
                    .filter(t -> t.requiredRank() == rank)
                    .toList();
            map.put(rank, list);
        }
        return Map.copyOf(map);
    }

    private static BountyTemplate hunt(
            String key,
            GuildRank rank,
            String entityPath,
            int minCount,
            int maxCount,
            BountyCondition condition,
            int minRep,
            int maxRep,
            int minSeals,
            int maxSeals
    ) {
        return new BountyTemplate(
                key,
                rank,
                BountyType.HUNT,
                Identifier.withDefaultNamespace(entityPath),
                minCount,
                maxCount,
                condition,
                minRep,
                maxRep,
                minSeals,
                maxSeals
        );
    }

    private static BountyTemplate delivery(
            String key,
            GuildRank rank,
            String itemPath,
            int minCount,
            int maxCount,
            int minRep,
            int maxRep,
            int minSeals,
            int maxSeals
    ) {
        return new BountyTemplate(
                key,
                rank,
                BountyType.DELIVERY,
                Identifier.withDefaultNamespace(itemPath),
                minCount,
                maxCount,
                BountyCondition.NONE,
                minRep,
                maxRep,
                minSeals,
                maxSeals
        );
    }
}
