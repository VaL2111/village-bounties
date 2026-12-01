package ua.gamedev.villagebounties.client.hud;

import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import ua.gamedev.villagebounties.Config;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.bounty.ActiveBounty;
import ua.gamedev.villagebounties.bounty.BountyCondition;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.client.key.ModKeyMappings;
import ua.gamedev.villagebounties.client.screen.BountyBoardScreen;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.event.BountyEventHandler;
import ua.gamedev.villagebounties.registry.ModAttachments;

public final class ActiveBountyHudOverlay {
    public static final Identifier LAYER_ID =
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "active_bounty_hud");

    private static final int HUD_X = 8;
    private static final int HUD_Y = 8;
    private static final int HUD_WIDTH = 162;
    private static final int HEADER_HEIGHT = 15;

    private static boolean visible = true;

    private ActiveBountyHudOverlay() {
    }

    public static boolean isVisible() {
        return visible;
    }

    public static void setVisible(boolean state) {
        visible = state;
    }

    public static boolean toggleVisible() {
        visible = !visible;
        return visible;
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!visible) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }

        PlayerGuildData guildData = player.getData(ModAttachments.PLAYER_GUILD_DATA);
        List<ActiveBounty> activeBounties = guildData.activeBounties();
        if (activeBounties.isEmpty()) {
            return;
        }

        Font font = mc.font;
        int totalHeight = HEADER_HEIGHT + 4;
        for (ActiveBounty active : activeBounties) {
            totalHeight += cardHeight(active.contract()) + 3;
        }

        // Outer translucent parchment-slate frame
        graphics.fill(HUD_X, HUD_Y, HUD_X + HUD_WIDTH, HUD_Y + totalHeight, 0xB818120C);
        graphics.outline(HUD_X, HUD_Y, HUD_WIDTH, totalHeight, 0xCC7A5A34);

        // Header strip
        graphics.fill(HUD_X + 1, HUD_Y + 1, HUD_X + HUD_WIDTH - 1, HUD_Y + HEADER_HEIGHT, 0xCC2C1E12);
        Component headerTitle = Component.translatable(
                "gui.village_bounties.hud.title",
                activeBounties.size(),
                Config.MAX_ACTIVE_BOUNTIES.getAsInt()
        );
        String keyHint = "[" + ModKeyMappings.TOGGLE_HUD.getTranslatedKeyMessage().getString() + "]";
        int keyHintW = font.width(keyHint);

        graphics.text(
                font,
                ellipsize(font, headerTitle.getString(), HUD_WIDTH - keyHintW - 12),
                HUD_X + 5,
                HUD_Y + 4,
                0xFFF2D28B,
                true
        );
        graphics.text(
                font,
                keyHint,
                HUD_X + HUD_WIDTH - keyHintW - 4,
                HUD_Y + 4,
                0xFFA89F91,
                false
        );

        int cursorY = HUD_Y + HEADER_HEIGHT + 3;
        for (ActiveBounty active : activeBounties) {
            int h = cardHeight(active.contract());
            renderBountyCard(graphics, font, player, active, HUD_X + 3, cursorY, HUD_WIDTH - 6, h);
            cursorY += h + 3;
        }
    }

    private static int cardHeight(BountyContract contract) {
        return contract.condition() == BountyCondition.NONE ? 26 : 35;
    }

    private static void renderBountyCard(
            GuiGraphicsExtractor graphics,
            Font font,
            Player player,
            ActiveBounty active,
            int x,
            int y,
            int width,
            int height
    ) {
        BountyContract contract = active.contract();
        int current = active.currentAmount(player);
        int target = contract.targetCount();
        boolean completed = current >= target;

        int cardBg = completed ? 0xB0172B1F : 0xA8241A11;
        int cardBorder = completed ? 0xCC3FA362 : 0x995E452B;
        graphics.fill(x, y, x + width, y + height, cardBg);
        graphics.outline(x, y, width, height, cardBorder);

        // Rank color accent strip
        int rankColor = BountyBoardScreen.rankAccentColor(contract.requiredRank());
        graphics.fill(x + 1, y + 1, x + 3, y + height - 1, rankColor);

        // Target icon
        ItemStack icon = BountyBoardScreen.resolveContractIcon(contract);
        graphics.fakeItem(icon, x + 5, y + 4);

        // Counter on right ("10/10" or "Ready")
        String countStr = completed
                ? Component.translatable("gui.village_bounties.hud.ready").getString()
                : (current + "/" + target);
        int countWidth = font.width(countStr);
        int countColor = completed ? 0xFF66E08C : 0xFFF5E6C8;
        graphics.text(font, countStr, x + width - countWidth - 4, y + 4, countColor, true);

        // Target name
        String targetName = ellipsize(font, contract.targetDisplayName().getString(), width - 29 - countWidth);
        graphics.text(font, targetName, x + 23, y + 4, 0xFFF2E6D0, true);

        // Progress bar
        int barX = x + 23;
        int barY = y + 15;
        int barW = width - 27;
        graphics.fill(barX, barY, barX + barW, barY + 4, 0xCC120D08);
        float progressRatio = Math.clamp((float) current / Math.max(1, target), 0.0F, 1.0F);
        int fillW = Math.round(barW * progressRatio);
        if (fillW > 0) {
            int fillColor = completed ? 0xFF3CB371 : 0xFFD99B38;
            graphics.fill(barX, barY, barX + fillW, barY + 4, fillColor);
        }

        // Optional combat/environment condition indicator
        if (contract.condition() != BountyCondition.NONE) {
            boolean condActive = isConditionCurrentlyActive(player, contract.condition());
            String prefix = condActive ? "• " : "○ ";
            String condLabel = prefix + contract.condition().displayName().getString();
            int condColor = condActive ? 0xFF7BE098 : 0xFFD8A657;
            graphics.text(
                    font,
                    ellipsize(font, condLabel, width - 27),
                    x + 23,
                    y + 23,
                    condColor,
                    false
            );
        }
    }

    private static boolean isConditionCurrentlyActive(Player player, BountyCondition condition) {
        Level level = player.level();
        return switch (condition) {
            case NONE -> true;
            case NIGHT_ONLY -> BountyEventHandler.isNightTime(level);
            case RAIN_OR_THUNDER -> level.isRaining() || level.isThundering();
            case NETHER_ONLY -> level.dimension() == Level.NETHER;
            case RANGED_WEAPON -> player.getMainHandItem().getItem() instanceof ProjectileWeaponItem
                    || player.getOffhandItem().getItem() instanceof ProjectileWeaponItem;
        };
    }

    private static String ellipsize(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "..";
        int available = Math.max(0, maxWidth - font.width(ellipsis));
        return font.plainSubstrByWidth(text, available) + ellipsis;
    }
}
