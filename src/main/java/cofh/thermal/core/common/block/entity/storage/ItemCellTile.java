package cofh.thermal.core.common.block.entity.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Compatibility name retained for integrations that referenced the dormant
 * Item Cell prototype before block entities adopted the current naming scheme.
 */
@Deprecated(forRemoval = false)
public class ItemCellTile extends ItemCellBlockEntity {

    public ItemCellTile(BlockPos pos, BlockState state) {

        super(pos, state);
    }
}
