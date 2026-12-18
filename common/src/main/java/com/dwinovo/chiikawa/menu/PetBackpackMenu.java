package com.dwinovo.chiikawa.menu;

import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.init.InitMenu;
import com.dwinovo.chiikawa.item.BagItem;
import com.dwinovo.chiikawa.network.PetPayloads;
import com.dwinovo.chiikawa.network.PetPayloads.PetOutlookPayload;
import com.dwinovo.chiikawa.platform.Services;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.SimpleContainer;
import com.dwinovo.chiikawa.shop.Wallet;

public class PetBackpackMenu extends AbstractContainerMenu {
    // Where the slots are, from the panel's top-left corner. The screen draws a well behind each one by asking the slot
    // where it is, so these numbers are the layout and there is no second copy of them. An item sits a pixel inside its
    // 18px well, and wells sit side by side. The pet's own are in a card on the left and the player's to the right of it,
    // the hotbar level with the bag's first row; see PetScreenLayout for the card they are in.
    public static final int SLOT_PITCH = 18;
    /** The pet's hand, level with the middle of its own fifteen. */
    public static final int MAINHAND_X = 9;
    public static final int MAINHAND_Y = 97;
    /** The pet's own fifteen: three rows of five, to the right of its hand. */
    public static final int PET_GRID_X = 30;
    public static final int PET_GRID_Y = 79;
    /** How wide the pet's own grid is, and the bag's under it. */
    public static final int GRID_COLUMNS = 5;
    /** The bag the pet wears, level with the middle of the bag's own ten. */
    public static final int BAG_X = MAINHAND_X;
    public static final int BAG_Y = 146;
    /** Where the bag's rows start: under the pockets, across a line that says they are another thing. */
    public static final int BAG_ROWS_Y = 137;
    public static final int PLAYER_INV_X = 129;
    public static final int PLAYER_INV_Y = 79;
    public static final int HOTBAR_Y = 137;
    /**
     * The pet's armour, on the equipment tab, in the card under the section's title: a chestplate and boots side by side.
     * The hand and the bag are on the other tab, and there is nothing of the armour's where they are.
     */
    public static final int CHESTPLATE_X = 12;
    public static final int BOOTS_X = CHESTPLATE_X + SLOT_PITCH + 4;
    public static final int ARMOR_Y = 94;
    /** What a tab button is pressed with: the bag tab, and the equipment tab. */
    public static final int TAB_BAG = 0;
    public static final int TAB_EQUIPMENT = 1;
    /** The traits tab: where what the pet is like is shown. It has no slots of its own. */
    public static final int TAB_TRAITS = 2;

    private final AbstractPet pet;
    private final Level level;
    private final SimpleContainer petContainer;
    private final int petSlotCount;
    /** Where the pet's armour starts in the menu's slots: after everything else, so no other slot's place has moved. */
    private final int armorStart;
    /** Whether the equipment tab is the one open, on this side: the client's and the server's are told the same. */
    private boolean equipmentTab;
    /** Whether the traits tab is the one open, on this side; then neither the bag's slots nor the armour's are there. */
    private boolean traitsTab;
    /** Which entity the pet is, fixed when the menu is opened; the client finds the pet in its level by it. */
    private final int petId;
    /** How often the server tells the player who has the menu open what the pet would do next and why it is not at work. */
    private static final int OUTLOOK_INTERVAL = 20;
    /** Who has the menu open, on the server; the outlook is for them alone. */
    private final ServerPlayer viewer;
    /** Ticks of the server's sync left before the outlook is sent again; the first is sent at once. */
    private int untilOutlook;
    /** What the server last said of the pet, on the client. */
    private Optional<PetOutlookPayload> outlook = Optional.empty();

    /**
     * How the pet's id travels when the menu is opened, as the horse screen's does: a whole int in the
     * opening data. It cannot ride in a data slot, which the game sends as a short.
     */
    public static void writeOpeningData(FriendlyByteBuf buf, int petId) {
        buf.writeInt(petId);
    }

    /** @return the pet's id the server wrote with {@link #writeOpeningData} */
    public static int readOpeningData(FriendlyByteBuf buf) {
        return buf.readInt();
    }

    /** What the opening data holds when there is no pet. */
    public static final int NO_PET = -1;

    /** What the server opens for a pet; each loader opens it with the pet's id as the opening data. */
    public static MenuProvider providerFor(AbstractPet pet) {
        return new SimpleMenuProvider((containerId, inventory, player) -> new PetBackpackMenu(containerId, inventory, pet),
            Component.translatable("menu.chiikawa.pet_backpack"));
    }

    /** The client's menu: the pet is the entity with the id the server opened it with. */
    public PetBackpackMenu(int containerId, Inventory playerInventory, int petId) {
        this(containerId, playerInventory, null, petId);
    }

    /** The server's menu, which has the pet in hand. */
    public PetBackpackMenu(int containerId, Inventory playerInventory, AbstractPet pet) {
        this(containerId, playerInventory, pet, pet != null ? pet.getId() : NO_PET);
    }

    private PetBackpackMenu(int containerId, Inventory playerInventory, AbstractPet pet, int petId) {
        super(InitMenu.PET_BACKPACK.get(), containerId);
        this.pet = pet;
        this.petId = petId;
        this.level = playerInventory.player.level();
        this.viewer = playerInventory.player instanceof ServerPlayer player ? player : null;

        SimpleContainer handler = pet != null ? pet.getBackpack() : new SimpleContainer(petSlots());
        this.petContainer = handler;
        this.petSlotCount = handler.getContainerSize();
        // Avoid SimpleContainer.startOpen to keep cross-loader bytecode free of ContainerUser.
        if (petSlotCount > 0) {
            this.addSlot(new PageSlot(handler, AbstractPet.MAINHAND_SLOT, MAINHAND_X, MAINHAND_Y));
            this.addSlot(new BagSlot(handler, BAG_X, BAG_Y));
            int slot = AbstractPet.BAG_SLOT + 1;
            for (int row = 0; slot < Math.min(petSlotCount, AbstractPet.BACKPACK_SIZE); row++) {
                for (int col = 0; col < GRID_COLUMNS && slot < AbstractPet.BACKPACK_SIZE; col++) {
                    this.addSlot(new PageSlot(handler, slot++,
                        PET_GRID_X + col * SLOT_PITCH, PET_GRID_Y + row * SLOT_PITCH));
                }
            }
            // The bag's own ten, waiting under the pet's grid for a bag to be worn.
            for (int row = 0; slot < petSlotCount; row++) {
                for (int col = 0; col < GRID_COLUMNS && slot < petSlotCount; col++) {
                    this.addSlot(new BagContentSlot(handler, slot++,
                        PET_GRID_X + col * SLOT_PITCH, BAG_ROWS_Y + row * SLOT_PITCH));
                }
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, PLAYER_INV_X + col * SLOT_PITCH, PLAYER_INV_Y + row * SLOT_PITCH));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, PLAYER_INV_X + col * SLOT_PITCH, HOTBAR_Y));
        }

        // What the pet wears. The client's menu has no pet in hand and lays out the same three all the same.
        SimpleContainer worn = pet != null ? pet.getArmor() : new SimpleContainer(AbstractPet.ARMOR_SLOTS);
        this.armorStart = this.slots.size();
        this.addSlot(new ArmorSlot(worn, AbstractPet.ARMOR_CHEST, EquipmentSlot.CHEST, CHESTPLATE_X, ARMOR_Y));
        this.addSlot(new ArmorSlot(worn, AbstractPet.ARMOR_FEET, EquipmentSlot.FEET, BOOTS_X, ARMOR_Y));
    }

    /**
     * How many pockets a pet has, and so how many slots a menu builds for one. The client
     * is handed a menu without the pet in it and has to lay out the same slots all the
     * same: one fewer and the first packet of contents falls off the end of the list, which
     * is a disconnect rather than a missing slot.
     */
    public static int petSlots() {
        return AbstractPet.FULL_BACKPACK_SIZE;
    }

    /**
     * The pet this menu is about, on either side. The server has it in hand; the client
     * looks it up by the id the menu carries, which is what lets a slot know whether the
     * pet is wearing its bag.
     */
    private AbstractPet pet() {
        return pet != null ? pet : getPet(level);
    }

    /**
     * As a container menu syncs its slots, the server also tells the player who has the menu open what the pet would do next
     * and why it is not at work, every {@link #OUTLOOK_INTERVAL} ticks: not to anyone else, and not from the pet's tick,
     * which knows nothing of who is looking.
     */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer != null && pet != null && --untilOutlook <= 0) {
            untilOutlook = OUTLOOK_INTERVAL;
            if (pet.level() instanceof ServerLevel level && Services.NETWORK.canReceive(viewer, PetPayloads.PET_OUTLOOK)) {
                Services.NETWORK.sendToClient(viewer, PetOutlookPayload.of(pet.getId(), pet.getMind().look(level),
                    pet.getMind().whyNot()));
            }
        }
    }

    /** Takes what the server said of the pet, if it is of this menu's pet. Client only. */
    public void receive(PetOutlookPayload said) {
        if (said.pet() == petId) {
            this.outlook = Optional.of(said);
        }
    }

    /** @return what the server last said of the pet, once it has said anything. Client only. */
    public Optional<PetOutlookPayload> outlook() {
        return outlook;
    }

    /** Whether a slot is the one the worn bag goes in. */
    public boolean isBagSlot(Slot slot) {
        return slot instanceof BagSlot;
    }

    /** @return which piece of armour a slot is for, {@link AbstractPet#ARMOR_CHEST} and the other, or -1 if it is not one */
    public int armorSlotOf(Slot slot) {
        return slot instanceof ArmorSlot armor ? armor.kind : -1;
    }

    /** @return whether the equipment tab is the one open */
    public boolean onEquipmentTab() {
        return equipmentTab;
    }

    /** Opens the equipment tab, or the bag tab: the slots of the other are not there, to be seen or pressed. */
    public void showEquipmentTab(boolean equipment) {
        this.equipmentTab = equipment;
        this.traitsTab = false;
    }

    /** @return whether the bag tab is the one open: neither the equipment tab nor the traits tab is */
    public boolean onBagTab() {
        return !equipmentTab && !traitsTab;
    }

    /** @return whether the traits tab is the one open */
    public boolean onTraitsTab() {
        return traitsTab;
    }

    /** @return which tab is open: {@link #TAB_BAG}, {@link #TAB_EQUIPMENT} or {@link #TAB_TRAITS} */
    public int currentTab() {
        return traitsTab ? TAB_TRAITS : equipmentTab ? TAB_EQUIPMENT : TAB_BAG;
    }

    /** Opens a tab by its number, as the screen does when a tab is pressed. */
    public void showTab(int tab) {
        this.equipmentTab = tab == TAB_EQUIPMENT;
        this.traitsTab = tab == TAB_TRAITS;
    }

    /**
     * A tab button was pressed: the screen has opened the tab on its own side and tells the server, which opens the same, so
     * that the slots that are there are the same on both.
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == TAB_BAG || id == TAB_EQUIPMENT || id == TAB_TRAITS) {
            showTab(id);
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    /** One of the pet's own slots on the bag tab: it is there, and can be pressed, only while that tab is open. */
    private final class PageSlot extends Slot {
        private PageSlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean isActive() {
            return onBagTab();
        }
    }

    /** Where one piece of the pet's armour goes: that piece, and nothing else, one at a time. Only on the equipment tab. */
    private final class ArmorSlot extends Slot {
        private final int kind;
        private final EquipmentSlot equips;

        private ArmorSlot(SimpleContainer worn, int kind, EquipmentSlot equips, int x, int y) {
            super(worn, kind, x, y);
            this.kind = kind;
            this.equips = equips;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == equips;
        }

        @Override
        public boolean isActive() {
            return equipmentTab;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** Whether a slot is one of the bag's own ten, which are there to be used only while a bag is worn. */
    public boolean isBagContent(Slot slot) {
        return slot instanceof BagContentSlot;
    }

    /** How much money the pet has on it, as the owner sees its pockets. */
    public int petMoney() {
        return Wallet.count(petContainer);
    }

    /** Where the worn bag goes: one bag, and nothing else. */
    private final class BagSlot extends Slot {
        private BagSlot(SimpleContainer handler, int x, int y) {
            super(handler, AbstractPet.BAG_SLOT, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return BagItem.isBag(stack);
        }

        @Override
        public boolean isActive() {
            return onBagTab();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            super.onTake(player, stack);
            // Taking the bag off empties it where the owner can see, rather than leaving
            // ten slots of things in a bag nobody is wearing.
            AbstractPet wearer = pet();
            if (wearer != null && !wearer.isWearingBag()) {
                wearer.dropBagContents();
            }
        }
    }

    /** One of the bag's own slots: there to be used only while a bag is worn. */
    private final class BagContentSlot extends Slot {
        private BagContentSlot(SimpleContainer handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean isActive() {
            AbstractPet wearer = pet();
            return onBagTab() && wearer != null && wearer.isWearingBag();
        }
    }

    public AbstractPet getPet() {
        return pet;
    }

    public AbstractPet getPet(Level level) {
        if (pet != null) {
            return pet;
        }
        if (level == null) {
            return null;
        }
        Entity entity = level.getEntity(petId);
        return entity instanceof AbstractPet ? (AbstractPet) entity : null;
    }

    @Override
    public boolean stillValid(Player player) {
        return pet == null || (pet.isAlive() && player.distanceToSqr(pet) <= 64.0D);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // Avoid SimpleContainer.stopOpen to keep cross-loader bytecode free of ContainerUser.
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (player.level().isClientSide()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = ItemStack.EMPTY;
        if (slotIndex < 0 || slotIndex >= this.slots.size()) {
            return result;
        }
        Slot slot = this.slots.get(slotIndex);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();

            int playerInvStart = petSlotCount;
            int playerInvEnd = playerInvStart + 27;
            int hotbarEnd = playerInvEnd + 9;

            if (slotIndex >= armorStart) {
                // What the pet wears goes back to the player.
                if (!this.moveItemStackTo(stack, playerInvStart, hotbarEnd, true)) {
                    return ItemStack.EMPTY;
                }
            }
            else if (slotIndex < petSlotCount) {
                if (!this.moveItemStackTo(stack, playerInvStart, hotbarEnd, true)) {
                    return ItemStack.EMPTY;
                }
            }
            else {
                // A piece of armour goes on the pet first; whatever is not, or does not fit, goes in its pockets.
                if (!this.moveItemStackTo(stack, armorStart, this.slots.size(), false)
                    && !this.moveItemStackTo(stack, 0, petSlotCount, false)) {
                    if (slotIndex < playerInvEnd) {
                        if (!this.moveItemStackTo(stack, playerInvEnd, hotbarEnd, false)) {
                            return ItemStack.EMPTY;
                        }
                    }
                    else if (!this.moveItemStackTo(stack, playerInvStart, playerInvEnd, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (stack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            }
            else {
                slot.setChanged();
            }
            if (stack.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
            this.broadcastChanges();
        }
        return result;
    }
}
