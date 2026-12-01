package ua.gamedev.villagebounties.client.key;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import ua.gamedev.villagebounties.VillageBounties;

public final class ModKeyMappings {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "general")
    );

    public static final KeyMapping TOGGLE_HUD = new KeyMapping(
            "key." + VillageBounties.MODID + ".toggle_hud",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_J,
            CATEGORY
    );

    private ModKeyMappings() {
    }
}
