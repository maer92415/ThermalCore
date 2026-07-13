package cofh.thermal.core.common.inventory.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Compatibility alias for the pre-menu-renaming Item Cell API. */
@Deprecated(forRemoval = false)
public class ItemCellContainer extends ItemCellMenu {

    public ItemCellContainer(int windowId, Level world, BlockPos pos, Inventory inventory, Player player) {

        super(windowId, world, pos, inventory, player);
    }
}
