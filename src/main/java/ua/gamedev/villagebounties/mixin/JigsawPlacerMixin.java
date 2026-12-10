package ua.gamedev.villagebounties.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import ua.gamedev.villagebounties.VillageBounties;

/**
 * Ensures at most one Village Guild Post structure is generated per village Jigsaw assembly,
 * preventing duplicate Bounty Boards / Quartermaster Shops inside the same settlement.
 */
@Mixin(targets = "net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement$Placer")
public abstract class JigsawPlacerMixin {
    @Shadow
    @Final
    private List<? super PoolElementStructurePiece> pieces;

    @WrapOperation(
            method = "tryPlacingChildren",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/pools/StructureTemplatePool;getShuffledTemplates(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"
            )
    )
    private List<StructurePoolElement> villageBounties$limitSingleGuildPostPerVillage(
            StructureTemplatePool pool,
            RandomSource random,
            Operation<List<StructurePoolElement>> original
    ) {
        List<StructurePoolElement> candidates = original.call(pool, random);
        if (candidates.isEmpty() || !villageBounties$hasGuildPostInCurrentStructure()) {
            return candidates;
        }

        List<StructurePoolElement> filtered = new ArrayList<>(candidates.size());
        for (StructurePoolElement element : candidates) {
            if (!villageBounties$isGuildPostElement(element)) {
                filtered.add(element);
            }
        }
        return filtered;
    }

    @Unique
    private boolean villageBounties$hasGuildPostInCurrentStructure() {
        for (Object entry : this.pieces) {
            if (entry instanceof PoolElementStructurePiece piece
                    && villageBounties$isGuildPostElement(piece.getElement())) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static boolean villageBounties$isGuildPostElement(StructurePoolElement element) {
        if (element instanceof SinglePoolElementAccessor accessor) {
            Optional<Identifier> templateId = accessor.villageBounties$getTemplate().left();
            if (templateId.isPresent()) {
                Identifier id = templateId.get();
                return VillageBounties.MODID.equals(id.getNamespace())
                        && id.getPath().startsWith("village_guild_post");
            }
        }
        return false;
    }
}
