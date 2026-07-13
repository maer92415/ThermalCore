package cofh.thermal.core.common.block.entity.storage;

import cofh.core.common.network.packet.client.TileRenderPacket;
import cofh.core.common.network.packet.client.TileStatePacket;
import cofh.core.util.helpers.AugmentDataHelper;
import cofh.core.util.helpers.InventoryHelper;
import cofh.lib.api.block.entity.ITickableTile;
import cofh.lib.common.inventory.ItemHandlerRestrictionWrapper;
import cofh.lib.common.inventory.ItemStorageCoFH;
import cofh.lib.util.Utils;
import cofh.thermal.core.common.inventory.storage.ItemCellMenu;
import cofh.thermal.lib.common.block.entity.StorageCellBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import static cofh.core.client.renderer.model.ModelUtils.*;
import static cofh.core.util.helpers.AugmentableHelper.getAttributeMod;
import static cofh.core.util.helpers.AugmentableHelper.getAttributeModWithDefault;
import static cofh.core.util.helpers.ItemHelper.cloneStack;
import static cofh.core.util.helpers.ItemHelper.itemsEqualWithTags;
import static cofh.lib.api.StorageGroup.ACCESSIBLE;
import static cofh.lib.util.constants.NBTTags.*;
import static cofh.thermal.core.common.config.ThermalCoreConfig.storageAugments;
import static cofh.thermal.core.init.registries.TCoreBlockEntities.ITEM_CELL_TILE;
import static cofh.thermal.lib.util.ThermalAugmentRules.createAllowValidator;

/**
 * High-density, single-type item storage cell.
 *
 * Counts above vanilla's component codec limit stay in the CoFH {@code IntCount}
 * field written by {@link ItemStorageCoFH}; render and menu packets deliberately
 * send the item identity separately from the full integer count.
 */
public class ItemCellBlockEntity extends StorageCellBlockEntity implements ITickableTile.IServerTickable {

    public static final BiPredicate<ItemStack, List<ItemStack>> AUG_VALIDATOR = createAllowValidator(TAG_AUGMENT_TYPE_UPGRADE, TAG_AUGMENT_TYPE_FILTER);

    public static final int BASE_CAPACITY = 10000;
    public static final int BASE_RECV = 8;
    public static final int BASE_SEND = 8;

    protected ItemStorageCoFH itemStorage = new ItemStorageCoFH(BASE_CAPACITY, item -> filter.valid(item));
    protected ItemStack renderItem = ItemStack.EMPTY;
    protected boolean creativeItems;

    public ItemCellBlockEntity(BlockPos pos, BlockState state) {

        super(ITEM_CELL_TILE.get(), pos, state);

        amountInput = BASE_RECV;
        amountOutput = BASE_SEND;

        inventory.addSlot(itemStorage, ACCESSIBLE);
        transferControl.initControl(false, true);

        addAugmentSlots(storageAugments);
        initHandlers();
    }

    @Override
    public void tickServer() {

        if (redstoneControl.getState()) {
            transferOut();
            transferIn();
        }
        if (Utils.timeCheck() || !itemsEqualWithTags(renderItem, itemStorage.getItemStack())) {
            updateTrackers(true);
        }
    }

    protected void transferIn() {

        if (!transferControl.getTransferIn() || amountInput <= 0 || itemStorage.isFull()) {
            return;
        }
        for (int i = inputTracker; i < 6 && itemStorage.getSpace() > 0; ++i) {
            if (reconfigControl.getSideConfig(i).isInput()) {
                attemptTransferIn(Direction.from3DDataValue(i));
            }
        }
        for (int i = 0; i < inputTracker && itemStorage.getSpace() > 0; ++i) {
            if (reconfigControl.getSideConfig(i).isInput()) {
                attemptTransferIn(Direction.from3DDataValue(i));
            }
        }
        inputTracker = (inputTracker + 1) % 6;
    }

    protected void transferOut() {

        if (!transferControl.getTransferOut() || amountOutput <= 0 || itemStorage.isEmpty()) {
            return;
        }
        for (int i = outputTracker; i < 6 && !itemStorage.isEmpty(); ++i) {
            if (reconfigControl.getSideConfig(i).isOutput()) {
                attemptTransferOut(Direction.from3DDataValue(i));
            }
        }
        for (int i = 0; i < outputTracker && !itemStorage.isEmpty(); ++i) {
            if (reconfigControl.getSideConfig(i).isOutput()) {
                attemptTransferOut(Direction.from3DDataValue(i));
            }
        }
        outputTracker = (outputTracker + 1) % 6;
    }

    protected void attemptTransferIn(Direction side) {

        InventoryHelper.extractFromAdjacent(this, itemStorage, Math.min(amountInput, itemStorage.getSpace()), side);
    }

    protected void attemptTransferOut(Direction side) {

        InventoryHelper.insertIntoAdjacent(this, itemStorage, amountOutput, side);
    }

    @Override
    protected boolean keepItems() {

        return true;
    }

    public ItemStack getRenderItem() {

        return renderItem;
    }

    @Override
    public int getMaxInput() {

        return 64;
    }

    @Override
    public int getMaxOutput() {

        return 64;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {

        return new ItemCellMenu(id, level, worldPosition, inventory, player);
    }

    @Nonnull
    @Override
    public ModelData getModelData() {

        return ModelData.builder()
                .with(SIDES, reconfigControl().getRawSideConfig())
                .with(FACING, reconfigControl.getFacing())
                .with(LEVEL, levelTracker)
                .build();
    }

    @Override
    protected void updateTrackers(boolean send) {

        ItemStack currentRenderItem = cloneStack(itemStorage.getItemStack(), 1);
        if (!itemsEqualWithTags(renderItem, currentRenderItem)) {
            renderItem = currentRenderItem;
            if (send) {
                TileRenderPacket.sendToClient(this);
            }
        }

        int curScale = itemStorage.getCount() > 0 ? Math.min(15, 1 + (int) (itemStorage.getRatio() * 14)) : 0;
        if (curScale != compareTracker) {
            compareTracker = curScale;
            if (send) {
                setChanged();
            }
        }
        curScale = itemStorage.isCreative()
                ? 9
                : itemStorage.getCount() > 0 ? 1 + Math.min((int) (itemStorage.getRatio() * 8), 7) : 0;
        if (levelTracker != curScale) {
            levelTracker = curScale;
            if (send) {
                TileStatePacket.sendToClient(this);
            }
        }
    }

    // region NETWORK
    @Override
    public FriendlyByteBuf getGuiPacket(FriendlyByteBuf buffer) {

        super.getGuiPacket(buffer);
        writeItem(buffer, renderItem);
        buffer.writeInt(itemStorage.getCount());
        return buffer;
    }

    @Override
    public void handleGuiPacket(FriendlyByteBuf buffer) {

        super.handleGuiPacket(buffer);
        ItemStack stack = readItem(buffer);
        stack.setCount(buffer.readInt());
        itemStorage.setItemStack(stack);
    }

    @Override
    public FriendlyByteBuf getRenderPacket(FriendlyByteBuf buffer) {

        super.getRenderPacket(buffer);
        writeItem(buffer, renderItem);
        return buffer;
    }

    @Override
    public void handleRenderPacket(FriendlyByteBuf buffer) {

        super.handleRenderPacket(buffer);
        renderItem = readItem(buffer);
        if (level != null) {
            level.getModelDataManager().requestRefresh(this);
        }
    }

    private void writeItem(FriendlyByteBuf buffer, ItemStack stack) {

        buffer.writeNbt((CompoundTag) stack.saveOptional(level.registryAccess()));
    }

    private ItemStack readItem(FriendlyByteBuf buffer) {

        CompoundTag tag = buffer.readNbt();
        return tag == null ? ItemStack.EMPTY : ItemStack.parseOptional(level.registryAccess(), tag);
    }
    // endregion

    // region AUGMENTS
    @Override
    protected Predicate<ItemStack> augValidator() {

        return item -> AugmentDataHelper.hasAugmentData(item) && AUG_VALIDATOR.test(item, getAugmentsAsList());
    }

    @Override
    protected void resetAttributes() {

        super.resetAttributes();
        creativeItems = false;
    }

    @Override
    protected void setAttributesFromAugment(CompoundTag augmentData) {

        super.setAttributesFromAugment(augmentData);
        creativeItems |= getAttributeMod(augmentData, TAG_AUGMENT_ITEM_CREATIVE) > 0;
    }

    @Override
    protected void finalizeAttributes(ItemEnchantments enchantments) {

        super.finalizeAttributes(enchantments);

        float holdingMod = getHoldingMod(enchantments);
        float baseMod = getAttributeModWithDefault(augmentNBT, TAG_AUGMENT_BASE_MOD, 1.0F);
        float storageMod = getAttributeModWithDefault(augmentNBT, TAG_AUGMENT_ITEM_STORAGE, 1.0F);
        itemStorage.applyModifiers(holdingMod * baseMod * storageMod).setCreative(() -> creativeItems);
    }
    // endregion

    // region CAPABILITIES
    protected IItemHandler inputItemCap;
    protected IItemHandler outputItemCap;

    @Override
    protected void updateHandlers() {

        itemCap = itemStorage;
        inputItemCap = new ItemHandlerRestrictionWrapper(itemStorage, true, false);
        outputItemCap = new ItemHandlerRestrictionWrapper(itemStorage, false, true);
        if (level != null) {
            level.invalidateCapabilities(worldPosition);
        }
    }

    @Override
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {

        if (side == null) {
            return itemCap;
        }
        return switch (reconfigControl.getSideConfig(side)) {
            case SIDE_NONE -> null;
            case SIDE_INPUT -> inputItemCap;
            case SIDE_OUTPUT -> outputItemCap;
            default -> super.getItemHandlerCapability(side);
        };
    }
    // endregion
}
