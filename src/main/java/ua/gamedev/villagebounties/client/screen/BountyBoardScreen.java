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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import ua.gamedev.villagebounties.VillageBounties;
import ua.gamedev.villagebounties.bounty.ActiveBounty;
import ua.gamedev.villagebounties.bounty.BountyCondition;
import ua.gamedev.villagebounties.bounty.BountyContract;
import ua.gamedev.villagebounties.bounty.BountyType;
import ua.gamedev.villagebounties.data.GuildRank;
import ua.gamedev.villagebounties.data.PlayerGuildData;
import ua.gamedev.villagebounties.menu.BountyBoardMenu;
import ua.gamedev.villagebounties.network.AbandonBountyPayload;
import ua.gamedev.villagebounties.network.AcceptBountyPayload;
import ua.gamedev.villagebounties.network.ClaimBountyPayload;
import ua.gamedev.villagebounties.registry.ModItems;

public class BountyBoardScreen extends AbstractContainerScreen<BountyBoardMenu> {
    public static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(VillageBounties.MODID, "textures/gui/bounty_board.png");

    private static final int PANEL_WIDTH = 248;
    private static final int PANEL_HEIGHT = 196;

    private static final int LIST_X = 10;
    private static final int LIST_Y = 52;
    private static final int LIST_WIDTH = 102;
    private static final int LIST_HEIGHT = 134;
    private static final int ROW_HEIGHT = 25;
    private static final int ROW_STEP = 26;
    private static final int VISIBLE_ROWS = 5;

    private static final int DETAIL_X = 116;
    private static final int DETAIL_Y = 52;
    private static final int DETAIL_WIDTH = 122;
    private static final int DETAIL_HEIGHT = 134;

    private enum BoardTab {
        AVAILABLE,
        ACTIVE
    }

    private BoardTab currentTab = BoardTab.AVAILABLE;
    private int selectedIndex = 0;
    private int scrollOffset = 0;

    private Button availableTabButton;
    private Button activeTabButton;
    private Button acceptButton;
    private Button claimButton;
    private Button abandonButton;

    public BountyBoardScreen(BountyBoardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, PANEL_WIDTH, PANEL_HEIGHT);
        this.titleLabelX = 10;
        this.titleLabelY = 9;
    }

    @Override
    protected void init() {
        super.init();

        this.availableTabButton = this.addRenderableWidget(
                Button.builder(Component.empty(), btn -> switchTab(BoardTab.AVAILABLE))
                        .bounds(this.leftPos + 10, this.topPos + 31, 86, 16)
                        .build()
        );

        this.activeTabButton = this.addRenderableWidget(
                Button.builder(Component.empty(), btn -> switchTab(BoardTab.ACTIVE))
                        .bounds(this.leftPos + 98, this.topPos + 31, 88, 16)
                        .build()
        );

        this.acceptButton = this.addRenderableWidget(
                Button.builder(
                                Component.translatable("gui.village_bounties.bounty_board.button.accept"),
                                btn -> getSelectedAvailableContract().ifPresent(this::onAcceptContract)
                        )
                        .bounds(this.leftPos + DETAIL_X + 5, this.topPos + 163, DETAIL_WIDTH - 10, 18)
                        .build()
        );

        this.claimButton = this.addRenderableWidget(
                Button.builder(
                                Component.translatable("gui.village_bounties.bounty_board.button.claim"),
                                btn -> getSelectedActiveBounty().ifPresent(this::onClaimContract)
                        )
                        .bounds(this.leftPos + DETAIL_X + 5, this.topPos + 163, 66, 18)
                        .build()
        );

        this.abandonButton = this.addRenderableWidget(
                Button.builder(
                                Component.translatable("gui.village_bounties.bounty_board.button.abandon"),
                                btn -> getSelectedActiveBounty().ifPresent(this::onAbandonContract)
                        )
                        .bounds(this.leftPos + DETAIL_X + 73, this.topPos + 163, 44, 18)
                        .tooltip(Tooltip.create(Component.translatable("gui.village_bounties.bounty_board.tooltip.abandon")))
                        .build()
        );

        refreshWidgets();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshWidgets();
    }

    private void switchTab(BoardTab tab) {
        if (this.currentTab != tab) {
            this.currentTab = tab;
            this.selectedIndex = 0;
            this.scrollOffset = 0;
            refreshWidgets();
        }
    }

    private int currentEntryCount() {
        return this.currentTab == BoardTab.AVAILABLE
                ? this.menu.availableContracts().size()
                : this.menu.playerGuildData().activeBounties().size();
    }

    private void clampSelectionAndScroll() {
        int count = currentEntryCount();
        if (count <= 0) {
            this.selectedIndex = 0;
            this.scrollOffset = 0;
            return;
        }
        this.selectedIndex = Math.clamp(this.selectedIndex, 0, count - 1);
        int maxScroll = Math.max(0, count - VISIBLE_ROWS);
        this.scrollOffset = Math.clamp(this.scrollOffset, 0, maxScroll);
    }

    private Optional<BountyContract> getSelectedAvailableContract() {
        if (this.currentTab != BoardTab.AVAILABLE) {
            return Optional.empty();
        }
        List<BountyContract> list = this.menu.availableContracts();
        if (list.isEmpty() || this.selectedIndex < 0 || this.selectedIndex >= list.size()) {
            return Optional.empty();
        }
        return Optional.of(list.get(this.selectedIndex));
    }

    private Optional<ActiveBounty> getSelectedActiveBounty() {
        if (this.currentTab != BoardTab.ACTIVE) {
            return Optional.empty();
        }
        List<ActiveBounty> list = this.menu.playerGuildData().activeBounties();
        if (list.isEmpty() || this.selectedIndex < 0 || this.selectedIndex >= list.size()) {
            return Optional.empty();
        }
        return Optional.of(list.get(this.selectedIndex));
    }

    private Optional<BountyContract> getSelectedContract() {
        return this.currentTab == BoardTab.AVAILABLE
                ? getSelectedAvailableContract()
                : getSelectedActiveBounty().map(ActiveBounty::contract);
    }

    private void refreshWidgets() {
        clampSelectionAndScroll();
        PlayerGuildData guildData = this.menu.playerGuildData();
        int availableCount = this.menu.availableContracts().size();
        int activeCount = guildData.activeBounties().size();
        int maxActive = this.menu.maxActiveBounties();

        if (this.availableTabButton != null) {
            this.availableTabButton.setMessage(Component.translatable(
                    "gui.village_bounties.bounty_board.tab.available",
                    availableCount
            ));
            this.availableTabButton.active = this.currentTab != BoardTab.AVAILABLE;
        }

        if (this.activeTabButton != null) {
            this.activeTabButton.setMessage(Component.translatable(
                    "gui.village_bounties.bounty_board.tab.active",
                    activeCount,
                    maxActive
            ));
            this.activeTabButton.active = this.currentTab != BoardTab.ACTIVE;
        }

        if (this.acceptButton == null || this.claimButton == null || this.abandonButton == null) {
            return;
        }

        if (this.currentTab == BoardTab.AVAILABLE) {
            this.claimButton.visible = false;
            this.abandonButton.visible = false;

            Optional<BountyContract> selectedOpt = getSelectedAvailableContract();
            if (selectedOpt.isEmpty()) {
                this.acceptButton.visible = false;
            } else {
                BountyContract contract = selectedOpt.get();
                this.acceptButton.visible = true;
                boolean alreadyAccepted = guildData.hasActiveContract(contract.contractId());
                boolean rankOk = guildData.rank().isAtLeast(contract.requiredRank());
                boolean slotOk = guildData.canAcceptMore(maxActive);

                if (alreadyAccepted) {
                    this.acceptButton.active = false;
                    this.acceptButton.setMessage(Component.translatable("gui.village_bounties.bounty_board.button.accepted"));
                    this.acceptButton.setTooltip(Tooltip.create(
                            Component.translatable("gui.village_bounties.bounty_board.tooltip.already_accepted")
                    ));
                } else if (!rankOk) {
                    this.acceptButton.active = false;
                    this.acceptButton.setMessage(Component.translatable("gui.village_bounties.bounty_board.button.accept"));
                    this.acceptButton.setTooltip(Tooltip.create(
                            Component.translatable(
                                    "gui.village_bounties.bounty_board.tooltip.rank_locked",
                                    contract.requiredRank().displayName()
                            ).withStyle(ChatFormatting.RED)
                    ));
                } else if (!slotOk) {
                    this.acceptButton.active = false;
                    this.acceptButton.setMessage(Component.translatable("gui.village_bounties.bounty_board.button.accept"));
                    this.acceptButton.setTooltip(Tooltip.create(
                            Component.translatable(
                                    "gui.village_bounties.bounty_board.tooltip.limit_reached",
                                    activeCount,
                                    maxActive
                            ).withStyle(ChatFormatting.GOLD)
                    ));
                } else {
                    this.acceptButton.active = true;
                    this.acceptButton.setMessage(Component.translatable("gui.village_bounties.bounty_board.button.accept"));
                    this.acceptButton.setTooltip(null);
                }
            }
        } else {
            this.acceptButton.visible = false;
            Optional<ActiveBounty> activeOpt = getSelectedActiveBounty();
            if (activeOpt.isEmpty()) {
                this.claimButton.visible = false;
                this.abandonButton.visible = false;
            } else {
                ActiveBounty active = activeOpt.get();
                this.claimButton.visible = true;
                this.abandonButton.visible = true;
                this.abandonButton.active = true;

                boolean completed = active.isCompleted(this.menu.player());
                this.claimButton.active = completed;
                if (!completed) {
                    int current = active.currentAmount(this.menu.player());
                    int target = active.contract().targetCount();
                    this.claimButton.setTooltip(Tooltip.create(
                            Component.translatable(
                                    "gui.village_bounties.bounty_board.tooltip.incomplete",
                                    current,
                                    target
                            ).withStyle(ChatFormatting.YELLOW)
                    ));
                } else {
                    this.claimButton.setTooltip(null);
                }
            }
        }
    }

    protected void onAcceptContract(BountyContract contract) {
        ClientPacketDistributor.sendToServer(new AcceptBountyPayload(this.menu.boardPos(), contract.contractId()));
    }

    protected void onClaimContract(ActiveBounty active) {
        ClientPacketDistributor.sendToServer(
                new ClaimBountyPayload(this.menu.boardPos(), active.contract().contractId())
        );
    }

    protected void onAbandonContract(ActiveBounty active) {
        ClientPacketDistributor.sendToServer(new AbandonBountyPayload(active.contract().contractId()));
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

        renderReputationHeader(graphics);
        renderRotationTimer(graphics);
        renderContractList(graphics, mouseX, mouseY);
        renderSelectedDetail(graphics);
    }

    private void renderReputationHeader(GuiGraphicsExtractor graphics) {
        PlayerGuildData data = this.menu.playerGuildData();
        GuildRank rank = data.rank();
        int rep = data.reputation();

        int barX = this.leftPos + 138;
        int barY = this.topPos + 19;
        int barWidth = 100;
        int barHeight = 5;

        graphics.fill(barX, barY, barX + barWidth, barY + barHeight, 0xFF24180F);
        graphics.outline(barX - 1, barY - 1, barWidth + 2, barHeight + 2, 0xFF5A4028);

        float ratio;
        Optional<GuildRank> nextRankOpt = rank.nextRank();
        Component repLabel;
        if (nextRankOpt.isPresent()) {
            int min = rank.minReputation();
            int next = nextRankOpt.get().minReputation();
            ratio = Math.clamp((float) (rep - min) / Math.max(1, next - min), 0.0F, 1.0F);
            repLabel = Component.translatable("gui.village_bounties.bounty_board.reputation", rep, next);
        } else {
            ratio = 1.0F;
            repLabel = Component.translatable("gui.village_bounties.bounty_board.reputation.max", rep);
        }

        int filled = Math.round(barWidth * ratio);
        if (filled > 0) {
            graphics.fill(barX, barY, barX + filled, barY + barHeight, rankAccentColor(rank));
        }

        String rankShort = "[" + rank.id().toUpperCase() + "]";
        graphics.text(this.font, rankShort, barX, this.topPos + 8, rankAccentColor(rank), true);
        int repWidth = this.font.width(repLabel);
        graphics.text(this.font, repLabel, barX + barWidth - repWidth, this.topPos + 8, 0xFFE8D8B8, false);
    }

    private void renderRotationTimer(GuiGraphicsExtractor graphics) {
        String formatted = formatDuration(this.menu.secondsUntilRotation());
        Component label = Component.translatable("gui.village_bounties.bounty_board.rotation", formatted);
        int textWidth = this.font.width(label);
        graphics.text(
                this.font,
                label,
                this.leftPos + PANEL_WIDTH - 10 - textWidth,
                this.topPos + 35,
                0xFFD8C5A0,
                false
        );
    }

    private void renderContractList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        PlayerGuildData guildData = this.menu.playerGuildData();
        int total = currentEntryCount();
        int listAbsX = this.leftPos + LIST_X;
        int listAbsY = this.topPos + LIST_Y;

        if (total == 0) {
            Component emptyText = Component.translatable(
                    this.currentTab == BoardTab.AVAILABLE
                            ? "gui.village_bounties.bounty_board.empty.available"
                            : "gui.village_bounties.bounty_board.empty.active"
            );
            graphics.textWithWordWrap(
                    this.font,
                    emptyText,
                    listAbsX + 6,
                    listAbsY + 46,
                    LIST_WIDTH - 12,
                    0xFF8C7A62,
                    false
            );
            return;
        }

        int visibleEnd = Math.min(total, this.scrollOffset + VISIBLE_ROWS);
        for (int i = this.scrollOffset; i < visibleEnd; i++) {
            int rowSlot = i - this.scrollOffset;
            int rowX = listAbsX + 2;
            int rowY = listAbsY + 2 + rowSlot * ROW_STEP;
            int rowW = LIST_WIDTH - (total > VISIBLE_ROWS ? 8 : 4);

            BountyContract contract;
            ActiveBounty activeBounty = null;
            if (this.currentTab == BoardTab.AVAILABLE) {
                contract = this.menu.availableContracts().get(i);
                activeBounty = guildData.findActive(contract.contractId()).orElse(null);
            } else {
                activeBounty = guildData.activeBounties().get(i);
                contract = activeBounty.contract();
            }

            boolean selected = (i == this.selectedIndex);
            boolean hovered = mouseX >= rowX && mouseX < rowX + rowW && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            boolean unlocked = guildData.rank().isAtLeast(contract.requiredRank());

            int bgColor = selected ? 0xFFEADAB8 : (hovered ? 0xFFDECBA4 : 0xFFD1BC93);
            if (!unlocked && this.currentTab == BoardTab.AVAILABLE) {
                bgColor = selected ? 0xFFC7B89E : 0xFFB8A98E;
            }
            int borderColor = selected ? 0xFF8F6224 : 0xFF6E5233;

            graphics.fill(rowX, rowY, rowX + rowW, rowY + ROW_HEIGHT, bgColor);
            graphics.outline(rowX, rowY, rowW, ROW_HEIGHT, borderColor);

            // Rank wax strip on the left edge of the card
            int rankColor = rankAccentColor(contract.requiredRank());
            graphics.fill(rowX + 1, rowY + 1, rowX + 4, rowY + ROW_HEIGHT - 1, rankColor);

            ItemStack icon = resolveContractIcon(contract);
            graphics.fakeItem(icon, rowX + 6, rowY + 4);

            String titleStr = ellipsize(contract.targetDisplayName().getString(), rowW - 30);
            int titleColor = unlocked ? 0xFF2B1D0E : 0xFF5C4E3E;
            graphics.text(this.font, titleStr, rowX + 25, rowY + 4, titleColor, false);

            String subLine;
            int subColor;
            if (activeBounty != null) {
                int cur = activeBounty.currentAmount(this.menu.player());
                subLine = cur + "/" + contract.targetCount() + "  +" + contract.sealReward() + "●";
                subColor = activeBounty.isCompleted(this.menu.player()) ? 0xFF1E6B3A : 0xFF5A4228;
            } else {
                subLine = "[" + contract.requiredRank().id().toUpperCase() + "] ×"
                        + contract.targetCount() + "  +" + contract.sealReward() + "●";
                subColor = unlocked ? 0xFF5A4228 : 0xFF8B2626;
            }
            graphics.text(this.font, ellipsize(subLine, rowW - 28), rowX + 25, rowY + 14, subColor, false);
        }

        if (total > VISIBLE_ROWS) {
            int trackX = listAbsX + LIST_WIDTH - 4;
            int trackY = listAbsY + 2;
            int trackH = LIST_HEIGHT - 4;
            graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, 0xFF3A2818);
            int thumbH = Math.max(14, (trackH * VISIBLE_ROWS) / total);
            int maxScroll = total - VISIBLE_ROWS;
            int thumbY = trackY + ((trackH - thumbH) * this.scrollOffset) / Math.max(1, maxScroll);
            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFFC89B4B);
        }
    }

    private void renderSelectedDetail(GuiGraphicsExtractor graphics) {
        int boxX = this.leftPos + DETAIL_X;
        int boxY = this.topPos + DETAIL_Y;

        Optional<BountyContract> contractOpt = getSelectedContract();
        if (contractOpt.isEmpty()) {
            return;
        }

        BountyContract contract = contractOpt.get();
        PlayerGuildData guildData = this.menu.playerGuildData();
        Optional<ActiveBounty> activeOpt = this.currentTab == BoardTab.ACTIVE
                ? getSelectedActiveBounty()
                : guildData.findActive(contract.contractId());

        ItemStack targetIcon = resolveContractIcon(contract);
        graphics.fill(boxX + 6, boxY + 6, boxX + 26, boxY + 26, 0xFFC6AE82);
        graphics.outline(boxX + 6, boxY + 6, 20, 20, 0xFF7A5A36);
        graphics.fakeItem(targetIcon, boxX + 8, boxY + 8);

        String targetHeader = contract.targetDisplayName().getString() + " ×" + contract.targetCount();
        graphics.text(
                this.font,
                ellipsize(targetHeader, DETAIL_WIDTH - 34),
                boxX + 30,
                boxY + 7,
                0xFF26180B,
                false
        );

        String typeBadge = contract.type().displayName().getString();
        int typeColor = contract.type() == BountyType.HUNT ? 0xFF7A2323 : 0xFF1F5C3A;
        graphics.text(this.font, ellipsize(typeBadge, DETAIL_WIDTH - 34), boxX + 30, boxY + 17, typeColor, false);

        graphics.horizontalLine(boxX + 6, boxX + DETAIL_WIDTH - 7, boxY + 29, 0xFFAD9468);

        boolean rankMet = guildData.rank().isAtLeast(contract.requiredRank());
        String rankLine = Component.translatable(
                "gui.village_bounties.bounty_board.required_rank",
                contract.requiredRank().id().toUpperCase()
        ).getString();
        graphics.text(
                this.font,
                ellipsize(rankLine, DETAIL_WIDTH - 12),
                boxX + 6,
                boxY + 33,
                rankMet ? 0xFF1E5E34 : 0xFF962424,
                false
        );

        Component condText = Component.translatable(
                "gui.village_bounties.bounty_board.condition",
                contract.condition().displayName()
        );
        int condColor = contract.condition() == BountyCondition.NONE ? 0xFF5C4934 : 0xFF7D480E;
        List<FormattedCharSequence> condLines = this.font.split(condText, DETAIL_WIDTH - 12);
        for (int lineIdx = 0; lineIdx < Math.min(2, condLines.size()); lineIdx++) {
            graphics.text(this.font, condLines.get(lineIdx), boxX + 6, boxY + 44 + lineIdx * 9, condColor, false);
        }

        if (activeOpt.isPresent()) {
            ActiveBounty active = activeOpt.get();
            int cur = active.currentAmount(this.menu.player());
            int total = contract.targetCount();
            Component progLabel = Component.translatable("gui.village_bounties.bounty_board.progress", cur, total);
            graphics.text(this.font, progLabel, boxX + 6, boxY + 64, 0xFF2E2012, false);

            int pBarX = boxX + 6;
            int pBarY = boxY + 74;
            int pBarW = DETAIL_WIDTH - 12;
            graphics.fill(pBarX, pBarY, pBarX + pBarW, pBarY + 4, 0xFF3B2B1B);
            int pFill = Math.round(pBarW * Math.clamp((float) cur / Math.max(1, total), 0.0F, 1.0F));
            if (pFill > 0) {
                graphics.fill(pBarX, pBarY, pBarX + pFill, pBarY + 4, 0xFF2E8B57);
            }
        }

        // Rewards block
        int rewardY = boxY + 82;
        graphics.fill(boxX + 5, rewardY, boxX + DETAIL_WIDTH - 5, rewardY + 25, 0xFFD7C39B);
        graphics.outline(boxX + 5, rewardY, DETAIL_WIDTH - 10, 25, 0xFF9C8156);

        ItemStack sealStack = new ItemStack(ModItems.GUILD_SEAL.get(), Math.max(1, contract.sealReward()));
        graphics.fakeItem(sealStack, boxX + 8, rewardY + 4);

        Component sealsReward = Component.translatable(
                "gui.village_bounties.bounty_board.reward.seals",
                contract.sealReward()
        );
        Component repReward = Component.translatable(
                "gui.village_bounties.bounty_board.reward.reputation",
                contract.reputationReward()
        );
        graphics.text(this.font, ellipsize(sealsReward.getString(), DETAIL_WIDTH - 34), boxX + 27, rewardY + 4, 0xFF6B3F12, false);
        graphics.text(this.font, ellipsize(repReward.getString(), DETAIL_WIDTH - 34), boxX + 27, rewardY + 14, 0xFF215936, false);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFF5E6C8, true);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);

        // Reputation bar tooltip
        if (isHovering(138, 7, 100, 19, mouseX, mouseY)) {
            PlayerGuildData data = this.menu.playerGuildData();
            GuildRank rank = data.rank();
            List<Component> lines = new ArrayList<>();
            lines.add(rank.displayName().copy().withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("gui.village_bounties.bounty_board.reputation.tooltip.current", data.reputation())
                    .withStyle(ChatFormatting.GRAY));
            rank.nextRank().ifPresentOrElse(
                    next -> lines.add(Component.translatable(
                            "gui.village_bounties.bounty_board.reputation.tooltip.next",
                            next.displayName(),
                            next.minReputation()
                    ).withStyle(ChatFormatting.YELLOW)),
                    () -> lines.add(Component.translatable("gui.village_bounties.bounty_board.reputation.tooltip.max_reached")
                            .withStyle(ChatFormatting.GREEN))
            );
            graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
            return;
        }

        // Rotation timer tooltip
        if (isHovering(188, 32, 50, 14, mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(
                    this.font,
                    Component.translatable(
                            "gui.village_bounties.bounty_board.rotation.tooltip",
                            formatDuration(this.menu.secondsUntilRotation())
                    ),
                    mouseX,
                    mouseY
            );
            return;
        }

        // Detail target icon & seal icon tooltips
        Optional<BountyContract> contractOpt = getSelectedContract();
        if (contractOpt.isPresent()) {
            BountyContract contract = contractOpt.get();
            if (isHovering(DETAIL_X + 6, DETAIL_Y + 6, 20, 20, mouseX, mouseY)) {
                List<Component> tip = List.of(
                        contract.targetDisplayName().copy().withStyle(ChatFormatting.GOLD),
                        contract.requiredRank().displayName().copy().withStyle(ChatFormatting.GRAY),
                        contract.condition().displayName().copy().withStyle(ChatFormatting.YELLOW)
                );
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            } else if (isHovering(DETAIL_X + 8, DETAIL_Y + 86, 16, 16, mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(
                        this.font,
                        new ItemStack(ModItems.GUILD_SEAL.get()),
                        mouseX,
                        mouseY
                );
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int total = currentEntryCount();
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
        int total = currentEntryCount();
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
        int total = currentEntryCount();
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

    public static ItemStack resolveContractIcon(BountyContract contract) {
        if (contract.type() == BountyType.DELIVERY) {
            return BuiltInRegistries.ITEM.getOptional(contract.targetId())
                    .map(ItemStack::new)
                    .orElseGet(() -> new ItemStack(Items.CHEST));
        }
        Identifier eggId = Identifier.fromNamespaceAndPath(
                contract.targetId().getNamespace(),
                contract.targetId().getPath() + "_spawn_egg"
        );
        return BuiltInRegistries.ITEM.getOptional(eggId)
                .map(ItemStack::new)
                .orElseGet(() -> new ItemStack(Items.IRON_SWORD));
    }

    public static int rankAccentColor(GuildRank rank) {
        return switch (rank) {
            case D -> 0xFFB8A483;
            case C -> 0xFF3FA362;
            case B -> 0xFF3E88D6;
            case A -> 0xFFE09B2D;
        };
    }

    private String ellipsize(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int available = Math.max(0, maxWidth - this.font.width(ellipsis));
        return this.font.plainSubstrByWidth(text, available) + ellipsis;
    }

    private static String formatDuration(int totalSeconds) {
        int clamped = Math.max(0, totalSeconds);
        int minutes = clamped / 60;
        int seconds = clamped % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
