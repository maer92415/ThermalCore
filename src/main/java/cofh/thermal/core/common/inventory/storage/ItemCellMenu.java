package cofh.thermal.core.common.inventory.storage;

import cofh.core.common.inventory.BlockEntityCoFHMenu;
import cofh.lib.common.inventory.wrapper.InvWrapperCoFH;
import cofh.thermal.core.common.block.entity.storage.ItemCellBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import static cofh.thermal.core.init.registries.TCoreMenus.ITEM_CELL_CONTAINER;

public class ItemCellMenu extends BlockEntityCoFHMenu {

    public final ItemCellBlockEntity tile;

    public ItemCellMenu(int windowId, Level world, BlockPos pos, Inventory inventory, Player player) {

        super(ITEM_CELL_CONTAINER.get(), windowId, world, pos, inventory, player);
        this.tile = (ItemCellBlockEntity) world.getBlockEntity(pos);
        InvWrapperCoFH tileInv = new InvWrapperCoFH(this.tile.getItemInv());

        // Slot zero is the high-density storage itself and is manipulated by the
        // cell controls/capability; only augment slots are exposed in this menu.
        bindAugmentSlots(tileInv, 1, this.tile.augSize());
        bindPlayerInventory(inventory);
    }
}
