package ua.gamedev.villagebounties.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.menu.GuildShopMenu;
import ua.gamedev.villagebounties.menu.GuildShopMenu.ShopOfferView;
import ua.gamedev.villagebounties.network.BuyShopItemPayload;
import ua.gamedev.villagebounties.registry.ModItems;

public class GuildShopScreen extends AbstractContainerScreen<GuildShopMenu> {
    public static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "textures/gui/guild_shop.png");

    private static final int PANEL_WIDTH = 248;
    private static final int PANEL_HEIGHT = 196;

    private static final int LIST_X = 10;
    private static final int LIST_Y = 52;
    private static final int LIST_WIDTH = 114;
    private static final int LIST_HEIGHT = 134;
    private static final int ROW_HEIGHT = 25;
    private static final int ROW_STEP = 26;
    private static final int VISIBLE_ROWS = 5;

    private static final int DETAIL_X = 128;
    private static final int DETAIL_Y = 52;
    private static final int DETAIL_WIDTH = 110;
    private static final int DETAIL_HEIGHT = 134;

    private enum ShopFilter {
        ALL,
        SUPPLIES,
        ARTIFACTS
    }

    private ShopFilter currentFilter = ShopFilter.ALL;
    private int selectedIndex = 0;
    private int scrollOffset = 0;

    private Button allFilterButton;
    private Button suppliesFilterButton;
    private Button artifactsFilterButton;
    private Button buyButton;

    public GuildShopScreen(GuildShopMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, PANEL_WIDTH, PANEL_HEIGHT);
        this.titleLabelX = 10;
        this.titleLabelY = 9;
    }

    @Override
    protected void init() {
        super.init();

        this.allFilterButton = this.addRenderableWidget(
                Button.builder(Component.empty(), btn -> switchFilter(ShopFilter.ALL))
                        .bounds(this.leftPos + 10, this.topPos + 31, 68, 16)
                        .build()
        );

        this.suppliesFilterButton = this.addRenderableWidget(
                Button.builder(
                                Component.translatable("gui.village_bounties.guild_shop.filter.supplies"),
                                btn -> switchFilter(ShopFilter.SUPPLIES)
                        )
                        .bounds(this.leftPos + 80, this.topPos + 31, 76, 16)
                        .build()
        );

        this.artifactsFilterButton = this.addRenderableWidget(
                Button.builder(
                                Component.translatable("gui.village_bounties.guild_shop.filter.artifacts"),
                                btn -> switchFilter(ShopFilter.ARTIFACTS)
                        )
                        .bounds(this.leftPos + 158, this.topPos + 31, 80, 16)
                        .build()
        );

        this.buyButton = this.addRenderableWidget(
                Button.builder(
                                Component.translatable("gui.village_bounties.guild_shop.button.buy"),
                                btn -> getSelectedOffer().ifPresent(this::onBuyOffer)
                        )
                        .bounds(this.leftPos + DETAIL_X + 5, this.topPos + 163, DETAIL_WIDTH - 10, 18)
                        .build()
        );

        refreshWidgets();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshWidgets();
    }

    private void switchFilter(ShopFilter filter) {
        if (this.currentFilter != filter) {
            this.currentFilter = filter;
            this.selectedIndex = 0;
            this.scrollOffset = 0;
            refreshWidgets();
        }
    }

    private List<ShopOfferView> filteredOffers() {
        return switch (this.currentFilter) {
            case ALL -> this.menu.offers();
            case SUPPLIES -> this.menu.offers().stream()
                    .filter(offer -> !offer.isGuildArtifact())
                    .toList();
            case ARTIFACTS -> this.menu.offers().stream()
                    .filter(ShopOfferView::isGuildArtifact)
                    .toList();
        };
    }

    private Optional<ShopOfferView> getSelectedOffer() {
        List<ShopOfferView> list = filteredOffers();
        if (list.isEmpty() || this.selectedIndex < 0 || this.selectedIndex >= list.size()) {
            return Optional.empty();
        }
        return Optional.of(list.get(this.selectedIndex));
    }

    private void clampSelectionAndScroll(int count) {
        if (count <= 0) {
            this.selectedIndex = 0;
            this.scrollOffset = 0;
            return;
        }
        this.selectedIndex = Math.clamp(this.selectedIndex, 0, count - 1);
        int maxScroll = Math.max(0, count - VISIBLE_ROWS);
        this.scrollOffset = Math.clamp(this.scrollOffset, 0, maxScroll);
    }

    private void refreshWidgets() {
        List<ShopOfferView> list = filteredOffers();
        clampSelectionAndScroll(list.size());

        if (this.allFilterButton != null) {
            this.allFilterButton.setMessage(Component.translatable(
                    "gui.village_bounties.guild_shop.filter.all",
                    this.menu.offers().size()
            ));
            this.allFilterButton.active = this.currentFilter != ShopFilter.ALL;
        }
        if (this.suppliesFilterButton != null) {
            this.suppliesFilterButton.active = this.currentFilter != ShopFilter.SUPPLIES;
        }
        if (this.artifactsFilterButton != null) {
            this.artifactsFilterButton.active = this.currentFilter != ShopFilter.ARTIFACTS;
        }

        if (this.buyButton == null) {
            return;
        }

        Optional<ShopOfferView> selectedOpt = getSelectedOffer();
        if (selectedOpt.isEmpty()) {
            this.buyButton.visible = false;
            return;
        }

        ShopOfferView offer = selectedOpt.get();
        this.buyButton.visible = true;
        boolean rankOk = this.menu.hasRequiredRank(offer);
        boolean sealsOk = this.menu.canAfford(offer);

        if (!rankOk) {
            this.buyButton.active = false;
            this.buyButton.setTooltip(Tooltip.create(
                    Component.translatable(
                            "gui.village_bounties.guild_shop.tooltip.rank_locked",
                            offer.requiredRank().displayName()
                    ).withStyle(ChatFormatting.RED)
            ));
        } else if (!sealsOk) {
            this.buyButton.active = false;
            this.buyButton.setTooltip(Tooltip.create(
                    Component.translatable(
                            "gui.village_bounties.guild_shop.tooltip.not_enough_seals",
                            this.menu.countPlayerSeals(),
                            offer.sealCost()
                    ).withStyle(ChatFormatting.GOLD)
            ));
        } else {
            this.buyButton.active = true;
            this.buyButton.setTooltip(null);
        }
    }

    protected void onBuyOffer(ShopOfferView offer) {
        ClientPacketDistributor.sendToServer(new BuyShopItemPayload(this.menu.shopPos(), offer.offerId()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                this.leftPos,
                this.topPos,
                0.0F,
                0.0F,
                this.imageWidth,
                this.imageHeight,
                256,
                256
        );

        renderHeaderStatus(graphics);
        renderOfferList(graphics, mouseX, mouseY);
        renderOfferShowcase(graphics);
    }

    private void renderHeaderStatus(GuiGraphicsExtractor graphics) {
        PlayerGuildData guildData = this.menu.playerGuildData();
        GuildRank rank = guildData.rank();
        int playerSeals = this.menu.countPlayerSeals();

        String rankTag = "[" + rank.id().toUpperCase() + "]";
        int rankX = this.leftPos + 150;
        graphics.fill(rankX, this.topPos + 6, rankX + 26, this.topPos + 22, 0xFF1A2921);
        graphics.outline(rankX, this.topPos + 6, 26, 16, BountyBoardScreen.rankAccentColor(rank));
        graphics.centeredText(
                this.font,
                rankTag,
                rankX + 13,
                this.topPos + 10,
                BountyBoardScreen.rankAccentColor(rank)
        );

        int sealBoxX = this.leftPos + 180;
        int sealBoxW = 58;
        graphics.fill(sealBoxX, this.topPos + 6, sealBoxX + sealBoxW, this.topPos + 22, 0xFF23180F);
        graphics.outline(sealBoxX, this.topPos + 6, sealBoxW, 16, 0xFFC79842);
        graphics.fakeItem(new ItemStack(ModItems.GUILD_SEAL.get()), sealBoxX + 2, this.topPos + 6);

        String sealText = "×" + playerSeals;
        graphics.text(
                this.font,
                ellipsize(sealText, 36),
                sealBoxX + 20,
                this.topPos + 10,
                0xFFF5D889,
                true
        );
    }

    private void renderOfferList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<ShopOfferView> list = filteredOffers();
        int total = list.size();
        int listAbsX = this.leftPos + LIST_X;
        int listAbsY = this.topPos + LIST_Y;

        if (total == 0) {
            graphics.textWithWordWrap(
                    this.font,
                    Component.translatable("gui.village_bounties.guild_shop.empty"),
                    listAbsX + 6,
                    listAbsY + 50,
                    LIST_WIDTH - 12,
                    0xFF9EB0A3,
                    false
            );
            return;
        }

        int playerSeals = this.menu.countPlayerSeals();
        int visibleEnd = Math.min(total, this.scrollOffset + VISIBLE_ROWS);

        for (int i = this.scrollOffset; i < visibleEnd; i++) {
            int rowSlot = i - this.scrollOffset;
            int rowX = listAbsX + 2;
            int rowY = listAbsY + 2 + rowSlot * ROW_STEP;
            int rowW = LIST_WIDTH - (total > VISIBLE_ROWS ? 8 : 4);

            ShopOfferView offer = list.get(i);
            ItemStack preview = offer.createPreviewStack();
            boolean selected = (i == this.selectedIndex);
            boolean hovered = mouseX >= rowX && mouseX < rowX + rowW && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            boolean rankUnlocked = this.menu.hasRequiredRank(offer);
            boolean canAfford = playerSeals >= offer.sealCost();

            int bgColor;
            if (!rankUnlocked) {
                bgColor = selected ? 0xFF393232 : 0xFF2B2525;
            } else {
                bgColor = selected ? 0xFF2D4739 : (hovered ? 0xFF243B30 : 0xFF1D3027);
            }
            int borderColor = selected ? 0xFFD9A94B : (rankUnlocked ? 0xFF456654 : 0xFF5E3A3A);

            graphics.fill(rowX, rowY, rowX + rowW, rowY + ROW_HEIGHT, bgColor);
            graphics.outline(rowX, rowY, rowW, ROW_HEIGHT, borderColor);

            int rankStrip = BountyBoardScreen.rankAccentColor(offer.requiredRank());
            graphics.fill(rowX + 1, rowY + 1, rowX + 4, rowY + ROW_HEIGHT - 1, rankStrip);

            graphics.fakeItem(preview, rowX + 6, rowY + 4);
            graphics.itemDecorations(this.font, preview, rowX + 6, rowY + 4);

            String itemName = ellipsize(preview.getHoverName().getString(), rowW - 30);
            int nameColor = rankUnlocked ? 0xFFF2E9D5 : 0xFF9E9286;
            graphics.text(this.font, itemName, rowX + 25, rowY + 4, nameColor, false);

            String meta = "[" + offer.requiredRank().id().toUpperCase() + "]  " + offer.sealCost() + " ●";
            int metaColor = !rankUnlocked ? 0xFFD06060 : (canAfford ? 0xFFE6C167 : 0xFFC78542);
            graphics.text(this.font, meta, rowX + 25, rowY + 14, metaColor, false);
        }

        if (total > VISIBLE_ROWS) {
            int trackX = listAbsX + LIST_WIDTH - 4;
            int trackY = listAbsY + 2;
            int trackH = LIST_HEIGHT - 4;
            graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, 0xFF132019);
            int thumbH = Math.max(14, (trackH * VISIBLE_ROWS) / total);
            int maxScroll = total - VISIBLE_ROWS;
            int thumbY = trackY + ((trackH - thumbH) * this.scrollOffset) / Math.max(1, maxScroll);
            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFFD4A445);
        }
    }

    private void renderOfferShowcase(GuiGraphicsExtractor graphics) {
        Optional<ShopOfferView> offerOpt = getSelectedOffer();
        if (offerOpt.isEmpty()) {
            return;
        }

        ShopOfferView offer = offerOpt.get();
        ItemStack stack = offer.createPreviewStack();
        int boxX = this.leftPos + DETAIL_X;
        int boxY = this.topPos + DETAIL_Y;

        graphics.fill(boxX + 6, boxY + 6, boxX + 28, boxY + 28, 0xFF1A2921);
        graphics.outline(boxX + 6, boxY + 6, 22, 22, 0xFFD4A445);
        graphics.fakeItem(stack, boxX + 9, boxY + 9);
        graphics.itemDecorations(this.font, stack, boxX + 9, boxY + 9);

        String titleLine = stack.getHoverName().getString();
        List<FormattedCharSequence> nameLines = this.font.split(Component.literal(titleLine), DETAIL_WIDTH - 36);
        for (int i = 0; i < Math.min(2, nameLines.size()); i++) {
            graphics.text(this.font, nameLines.get(i), boxX + 32, boxY + 7 + i * 10, 0xFFF5E6C8, false);
        }

        graphics.horizontalLine(boxX + 6, boxX + DETAIL_WIDTH - 7, boxY + 31, 0xFF456654);

        Component desc = resolveOfferDescription(offer);
        List<FormattedCharSequence> descLines = this.font.split(desc, DETAIL_WIDTH - 12);
        for (int i = 0; i < Math.min(4, descLines.size()); i++) {
            graphics.text(this.font, descLines.get(i), boxX + 6, boxY + 35 + i * 9, 0xFFC5D4C9, false);
        }

        int costBoxY = boxY + 75;
        graphics.fill(boxX + 5, costBoxY, boxX + DETAIL_WIDTH - 5, costBoxY + 32, 0xFF192820);
        graphics.outline(boxX + 5, costBoxY, DETAIL_WIDTH - 10, 32, 0xFF456654);

        boolean rankOk = this.menu.hasRequiredRank(offer);
        Component reqRankLine = Component.translatable(
                "gui.village_bounties.guild_shop.required_rank",
                offer.requiredRank().id().toUpperCase()
        );
        graphics.text(
                this.font,
                ellipsize(reqRankLine.getString(), DETAIL_WIDTH - 14),
                boxX + 8,
                costBoxY + 4,
                rankOk ? 0xFF66D189 : 0xFFE06C6C,
                false
        );

        graphics.fakeItem(new ItemStack(ModItems.GUILD_SEAL.get()), boxX + 7, costBoxY + 14);
        boolean canAfford = this.menu.canAfford(offer);
        Component costLine = Component.translatable("gui.village_bounties.guild_shop.cost", offer.sealCost());
        graphics.text(
                this.font,
                ellipsize(costLine.getString(), DETAIL_WIDTH - 32),
                boxX + 25,
                costBoxY + 18,
                canAfford ? 0xFFF5D889 : 0xFFE07A5F,
                false
        );
    }

    private Component resolveOfferDescription(ShopOfferView offer) {
        if (offer.isGuildArtifact()) {
            return Component.translatable("tooltip." + VillageBounties.MODID + "." + offer.itemId().getPath() + ".desc");
        }
        return Component.translatable("gui.village_bounties.guild_shop.supply_desc");
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFF5E6C8, true);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);

        if (isHovering(150, 6, 88, 16, mouseX, mouseY)) {
            PlayerGuildData data = this.menu.playerGuildData();
            List<Component> tip = new ArrayList<>();
            tip.add(data.rank().displayName().copy().withStyle(ChatFormatting.GOLD));
            tip.add(Component.translatable(
                    "gui.village_bounties.bounty_board.reputation.tooltip.current",
                    data.reputation()
            ).withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable(
                    "gui.village_bounties.guild_shop.seals_balance",
                    this.menu.countPlayerSeals()
            ).withStyle(ChatFormatting.YELLOW));
            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            return;
        }

        Optional<ShopOfferView> offerOpt = getSelectedOffer();
        if (offerOpt.isPresent()) {
            ShopOfferView offer = offerOpt.get();
            if (isHovering(DETAIL_X + 6, DETAIL_Y + 6, 22, 22, mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(this.font, offer.createPreviewStack(), mouseX, mouseY);
            } else if (isHovering(DETAIL_X + 7, DETAIL_Y + 89, 16, 16, mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(this.font, new ItemStack(ModItems.GUILD_SEAL.get()), mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            List<ShopOfferView> list = filteredOffers();
            int total = list.size();
            int listAbsX = this.leftPos + LIST_X + 2;
            int listAbsY = this.topPos + LIST_Y + 2;
            int rowW = LIST_WIDTH - (total > VISIBLE_ROWS ? 8 : 4);
            int visibleEnd = Math.min(total, this.scrollOffset + VISIBLE_ROWS);

            for (int i = this.scrollOffset; i < visibleEnd; i++) {
                int rowY = listAbsY + (i - this.scrollOffset) * ROW_STEP;
                if (event.x() >= listAbsX && event.x() < listAbsX + rowW
                        && event.y() >= rowY && event.y() < rowY + ROW_HEIGHT) {
                    if (this.selectedIndex != i) {
                        this.selectedIndex = i;
                        refreshWidgets();
                    }
                    if (this.minecraft != null) {
                        AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int total = filteredOffers().size();
        if (total > 1) {
            if (event.key() == InputConstants.KEY_UP && this.selectedIndex > 0) {
                this.selectedIndex--;
                if (this.selectedIndex < this.scrollOffset) {
                    this.scrollOffset = this.selectedIndex;
                }
                refreshWidgets();
                return true;
            }
            if (event.key() == InputConstants.KEY_DOWN && this.selectedIndex < total - 1) {
                this.selectedIndex++;
                if (this.selectedIndex >= this.scrollOffset + VISIBLE_ROWS) {
                    this.scrollOffset = this.selectedIndex - VISIBLE_ROWS + 1;
                }
                refreshWidgets();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int total = filteredOffers().size();
        if (total > VISIBLE_ROWS && isHovering(LIST_X, LIST_Y, LIST_WIDTH, LIST_HEIGHT, mouseX, mouseY)) {
            int delta = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
            if (delta != 0) {
                int maxScroll = total - VISIBLE_ROWS;
                this.scrollOffset = Math.clamp(this.scrollOffset + delta, 0, maxScroll);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private String ellipsize(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int available = Math.max(0, maxWidth - this.font.width(ellipsis));
        return this.font.plainSubstrByWidth(text, available) + ellipsis;
    }
}
