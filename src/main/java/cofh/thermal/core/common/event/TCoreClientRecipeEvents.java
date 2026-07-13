package cofh.thermal.core.common.event;

import cofh.thermal.lib.util.ThermalRecipeManagers;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;

import static cofh.lib.util.constants.ModIds.ID_THERMAL;

/** Client-only recipe synchronization kept separate from common reload listeners. */
@EventBusSubscriber(value = Dist.CLIENT, modid = ID_THERMAL)
public final class TCoreClientRecipeEvents {

    private TCoreClientRecipeEvents() {

    }

    // Mojang sends recipe and tag synchronization in different orders during different reload paths.
    @SubscribeEvent
    public static void recipesUpdated(final RecipesUpdatedEvent event) {

        if (Minecraft.getInstance().level == null) {
            return;
        }
        ThermalRecipeManagers.instance().setClientRecipeManager(event.getRecipeManager(), Minecraft.getInstance().level.registryAccess());
        ThermalRecipeManagers.instance().refreshClient();
    }
}
