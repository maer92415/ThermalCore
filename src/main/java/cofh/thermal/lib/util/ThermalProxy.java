package cofh.thermal.lib.util;

import cofh.thermal.core.common.block.entity.device.DevicePotionDiffuserBlockEntity;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class ThermalProxy {

    public PotionBrewing getPotionBrewing() {

        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? PotionBrewing.EMPTY : server.potionBrewing();
    }

    public void spawnDiffuserParticles(DevicePotionDiffuserBlockEntity tile) {

    }

}
