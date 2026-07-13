package cofh.thermal.core.common.item;

import cofh.core.init.CoreDataComponents;
import cofh.core.util.helpers.AugmentDataHelper;
import cofh.lib.api.item.IContainerItem;
import cofh.lib.api.item.IInventoryContainerItem;
import cofh.lib.common.inventory.ItemStorageCoFH;
import cofh.lib.common.inventory.SimpleItemInv;
import cofh.lib.util.helpers.LegacyStackDataHelper;
import cofh.thermal.core.common.block.entity.storage.ItemCellBlockEntity;
import cofh.thermal.lib.common.item.BlockItemAugmentable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.WeakHashMap;

import static cofh.core.util.helpers.AugmentableHelper.getPropertyWithDefault;
import static cofh.core.util.helpers.AugmentableHelper.setAttributeFromAugmentMax;
import static cofh.lib.api.ContainerType.ITEM;
import static cofh.lib.util.constants.NBTTags.*;
import static cofh.thermal.core.init.registries.TCoreBlockEntities.ITEM_CELL_TILE;
import static net.minecraft.nbt.Tag.TAG_COMPOUND;

/** Item form of the high-density Item Cell. */
public class ItemCellBlockItem extends BlockItemAugmentable implements IInventoryContainerItem, IContainerItem {

    private static final int MAP_CAPACITY = 128;
    private static final RegistryAccess.Frozen BUILTIN_REGISTRY_ACCESS = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    private static final WeakHashMap<ItemStack, SimpleItemInv> INVENTORIES = new WeakHashMap<>(MAP_CAPACITY);

    public ItemCellBlockItem(Block blockIn, Properties builder) {

        super(blockIn, builder);
        setEnchantability(5);
    }

    protected void setAttributesFromAugment(CompoundTag properties, CompoundTag augmentData) {

        setAttributeFromAugmentMax(properties, augmentData, TAG_AUGMENT_BASE_MOD);
        setAttributeFromAugmentMax(properties, augmentData, TAG_AUGMENT_ITEM_STORAGE);
        setAttributeFromAugmentMax(properties, augmentData, TAG_AUGMENT_ITEM_CREATIVE);
    }

    public int getCapacity(ItemStack container) {

        float base = getPropertyWithDefault(container, TAG_AUGMENT_BASE_MOD, 1.0F);
        float mod = getPropertyWithDefault(container, TAG_AUGMENT_ITEM_STORAGE, 1.0F);
        return getMaxStored(container, Math.round(ItemCellBlockEntity.BASE_CAPACITY * base * mod));
    }

    // region IInventoryContainerItem
    @Override
    public SimpleItemInv getContainerInventory(ItemStack container) {

        SimpleItemInv cached = INVENTORIES.get(container);
        if (cached != null) {
            return cached;
        }
        if (INVENTORIES.size() > MAP_CAPACITY) {
            INVENTORIES.clear();
        }

        ItemStorageCoFH storage = new ItemStorageCoFH(getCapacity(container));
        storage.setItemStack(readStoredItem(container));
        storage.setCreative(() -> isCreative(container, ITEM));

        SimpleItemInv inventory = new SimpleItemInv(List.of(storage));
        INVENTORIES.put(container, inventory);
        return inventory;
    }

    @Override
    public int getContainerSlots(ItemStack container) {

        return 1;
    }

    @Override
    public void onContainerInventoryChanged(ItemStack container) {

        SimpleItemInv inventory = INVENTORIES.remove(container);
        if (inventory != null) {
            writeStoredItem(container, inventory.getSlot(0));
        }
    }

    private ItemStack readStoredItem(ItemStack container) {

        CompoundTag blockData = container.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
        ListTag itemInv = blockData.getList(TAG_ITEM_INV, TAG_COMPOUND);
        for (int i = 0; i < itemInv.size(); ++i) {
            CompoundTag slot = itemInv.getCompound(i);
            if (slot.getByte(TAG_SLOT) == 0) {
                ItemStack stored = ItemStorageCoFH.loadItemStack(BUILTIN_REGISTRY_ACCESS, slot);
                if (!stored.isEmpty() || !slot.contains("id", Tag.TAG_STRING) || !slot.contains("Count", Tag.TAG_ANY_NUMERIC)) {
                    return stored;
                }
                ResourceLocation id = ResourceLocation.tryParse(slot.getString("id"));
                if (id == null) {
                    return ItemStack.EMPTY;
                }
                return BuiltInRegistries.ITEM.getOptional(id).map(item -> {
                    ItemStack legacy = new ItemStack(item, slot.getByte("Count") & 255);
                    if (slot.contains("tag", Tag.TAG_COMPOUND)) {
                        LegacyStackDataHelper.applyLegacyTag(legacy, slot.getCompound("tag"));
                    }
                    if (slot.contains("IntCount", Tag.TAG_ANY_NUMERIC)) {
                        legacy.setCount(slot.getInt("IntCount"));
                    }
                    return legacy;
                }).orElse(ItemStack.EMPTY);
            }
        }

        ItemContainerContents contents = container.getOrDefault(CoreDataComponents.ITEM_STORAGE, ItemContainerContents.EMPTY);
        return contents.getSlots() > 0 ? contents.getStackInSlot(0).copy() : ItemStack.EMPTY;
    }

    private void writeStoredItem(ItemStack container, ItemStorageCoFH storage) {

        ItemStack stored = storage.getItemStack();
        CompoundTag blockData = container.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
        if (stored.isEmpty()) {
            blockData.remove(TAG_ITEM_INV);
        } else {
            CompoundTag slot = new CompoundTag();
            slot.putByte(TAG_SLOT, (byte) 0);
            storage.write(BUILTIN_REGISTRY_ACCESS, slot);
            ListTag itemInv = new ListTag();
            itemInv.add(slot);
            blockData.put(TAG_ITEM_INV, itemInv);
        }
        BlockItem.setBlockEntityData(container, ITEM_CELL_TILE.get(), blockData);

        // Vanilla ItemContainerContents is useful to consumers but its ItemStack
        // codec caps counts at 99. The raw ItemInv/IntCount payload above remains
        // authoritative for larger cell contents.
        if (!stored.isEmpty() && stored.getCount() <= 99) {
            container.set(CoreDataComponents.ITEM_STORAGE, ItemContainerContents.fromItems(List.of(stored.copy())));
        } else {
            container.remove(CoreDataComponents.ITEM_STORAGE);
        }
    }
    // endregion

    // region IAugmentableItem
    @Override
    public void updateAugmentState(ItemStack container, List<ItemStack> augments) {

        SimpleItemInv cached = INVENTORIES.remove(container);
        ItemStack stored = cached == null ? readStoredItem(container) : cached.getStackInSlot(0).copy();

        CompoundTag properties = new CompoundTag();
        for (ItemStack augment : augments) {
            CompoundTag augmentData = AugmentDataHelper.getAugmentData(augment);
            if (augmentData != null) {
                setAttributesFromAugment(properties, augmentData);
            }
        }
        CompoundTag blockData = container.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
        blockData.put(TAG_PROPERTIES, properties);
        BlockItem.setBlockEntityData(container, ITEM_CELL_TILE.get(), blockData);

        int capacity = getCapacity(container);
        if (!stored.isEmpty()) {
            stored.setCount(isCreative(container, ITEM) ? capacity : Math.min(stored.getCount(), capacity));
        }
        ItemStorageCoFH storage = new ItemStorageCoFH(capacity);
        storage.setItemStack(stored);
        storage.setCreative(() -> isCreative(container, ITEM));
        writeStoredItem(container, storage);
    }
    // endregion
}
