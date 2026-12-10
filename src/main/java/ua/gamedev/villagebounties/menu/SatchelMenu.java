package ua.gamedev.villagebounties.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import ua.gamedev.villagebounties.registry.ModMenus;
import ua.gamedev.villagebounties.registry.ModUtilityItems;

public class SatchelMenu extends AbstractContainerMenu {
    public static final int ROWS = 2;
    public static final int COLUMNS = 9;
    public static final int SATCHEL_SIZE = ROWS * COLUMNS;

    private static final int OFFHAND_SWAP_BUTTON = 40;

    private final Player player;
    private final InteractionHand hand;
    private final int lockedHotbarSlot;
    private final ItemStack satchelStack;
    private final SimpleContainer satchelContainer;

    public SatchelMenu(
            int containerId,
            Inventory playerInventory,
            InteractionHand hand,
            int lockedHotbarSlot
    ) {
        super(ModMenus.QUARTERMASTERS_SATCHEL.get(), containerId);
        this.player = playerInventory.player;
        this.hand = hand;
        this.lockedHotbarSlot = lockedHotbarSlot;
        this.satchelStack = this.player.getItemInHand(hand);
        this.satchelContainer = new SimpleContainer(SATCHEL_SIZE) {
            @Override
            public void setChanged() {
                super.setChanged();
                SatchelMenu.this.onSatchelContentsChanged();
            }
        };

        loadFromStack();

        // 18 Satchel slots (2 rows x 9 columns)
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                this.addSlot(new SatchelSlot(
                        this.satchelContainer,
                        col + row * COLUMNS,
                        8 + col * 18,
                        18 + row * 18
                ));
            }
        }

        // Player extended inventory (3 rows x 9 columns)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(
                        playerInventory,
                        col + row * 9 + 9,
                        8 + col * 18,
                        68 + row * 18
                ));
            }
        }

        // Player hotbar (1 row x 9 columns, locking the open satchel slot)
        for (int col = 0; col < 9; col++) {
            if (col == this.lockedHotbarSlot) {
                this.addSlot(new LockedSlot(playerInventory, col, 8 + col * 18, 126));
            } else {
                this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 126));
            }
        }
    }

    public static SatchelMenu fromNetwork(
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf buf
    ) {
        boolean mainHand = buf.readBoolean();
        int lockedSlot = buf.readVarInt();
        return new SatchelMenu(
                containerId,
                playerInventory,
                mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND,
                lockedSlot
        );
    }

    public static void writeMenuData(
            RegistryFriendlyByteBuf buf,
            InteractionHand hand,
            int lockedHotbarSlot
    ) {
        buf.writeBoolean(hand == InteractionHand.MAIN_HAND);
        buf.writeVarInt(lockedHotbarSlot);
    }

    private boolean loading = false;

    private void loadFromStack() {
        if (this.satchelStack.isEmpty()) {
            return;
        }
        this.loading = true;
        try {
            ItemContainerContents contents = this.satchelStack.getOrDefault(
                    DataComponents.CONTAINER,
                    ItemContainerContents.EMPTY
            );
            NonNullList<ItemStack> items = NonNullList.withSize(SATCHEL_SIZE, ItemStack.EMPTY);
            contents.copyInto(items);
            for (int i = 0; i < SATCHEL_SIZE; i++) {
                this.satchelContainer.setItem(i, items.get(i));
            }
        } finally {
            this.loading = false;
        }
    }

    private void onSatchelContentsChanged() {
        if (!this.loading && !this.player.level().isClientSide()) {
            saveToStack();
        }
    }

    public void saveToStack() {
        if (this.satchelStack.isEmpty()
                || !this.satchelStack.is(ModUtilityItems.QUARTERMASTERS_SATCHEL.get())) {
            return;
        }
        List<ItemStack> snapshot = new ArrayList<>(SATCHEL_SIZE);
        for (int i = 0; i < SATCHEL_SIZE; i++) {
            snapshot.add(this.satchelContainer.getItem(i).copy());
        }
        this.satchelStack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(snapshot));
    }

    public static boolean mayStoreInSatchel(ItemStack stack) {
        return !stack.isEmpty()
                && !stack.is(ModUtilityItems.QUARTERMASTERS_SATCHEL.get())
                && stack.getItem().canFitInsideContainerItems();
    }

    public SimpleContainer satchelContainer() {
        return this.satchelContainer;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (clickType == ContainerInput.SWAP) {
            if (this.lockedHotbarSlot >= 0 && button == this.lockedHotbarSlot) {
                return;
            }
            if (this.hand == InteractionHand.OFF_HAND && button == OFFHAND_SWAP_BUTTON) {
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }

        ItemStack sourceStack = slot.getItem();
        ItemStack copy = sourceStack.copy();

        if (index < SATCHEL_SIZE) {
            if (!this.moveItemStackTo(sourceStack, SATCHEL_SIZE, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!mayStoreInSatchel(sourceStack)
                    || !this.moveItemStackTo(sourceStack, 0, SATCHEL_SIZE, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (sourceStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            saveToStack();
            player.level().playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                    SoundSource.PLAYERS,
                    0.7F,
                    0.9F
            );
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (!player.isAlive()) {
            return false;
        }
        ItemStack currentHeld = player.getItemInHand(this.hand);
        if (player.level().isClientSide()) {
            return currentHeld.is(ModUtilityItems.QUARTERMASTERS_SATCHEL.get());
        }
        return currentHeld == this.satchelStack
                && currentHeld.is(ModUtilityItems.QUARTERMASTERS_SATCHEL.get());
    }

    private static final class SatchelSlot extends Slot {
        SatchelSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return mayStoreInSatchel(stack);
        }
    }

    private static final class LockedSlot extends Slot {
        LockedSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }
}
