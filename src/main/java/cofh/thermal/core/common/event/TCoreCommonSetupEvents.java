package cofh.thermal.core.common.event;

import cofh.thermal.lib.util.ThermalRecipeManagers;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import static cofh.lib.util.constants.ModIds.ID_THERMAL;

@EventBusSubscriber (modid = ID_THERMAL)
public class TCoreCommonSetupEvents {

    private TCoreCommonSetupEvents() {

    }

    //    @SubscribeEvent
    //    public static void setupVillagerTrades(final VillagerTradesEvent event) {
    //
    //        if (!ThermalConfig.enableVillagerTrades.get()) {
    //            return;
    //        }
    //    }

    // region RELOAD
    @SubscribeEvent
    public static void addReloadListener(final AddReloadListenerEvent event) {

        event.addListener((ResourceManagerReloadListener) manager ->
                ThermalRecipeManagers.instance().setServerRecipeManager(event.getServerResources().getRecipeManager(), event.getRegistryAccess())
        );
    }

    // Recipes reload during TagsUpdatedEvent
    @SubscribeEvent
    public static void tagsUpdated(final TagsUpdatedEvent event) {

        // A physical client with an integrated server also receives the client
        // tag-sync event on the render thread. Never treat that packet as a
        // server reload: the client level (and its PotionBrewing data) is not
        // installed until configuration finishes. Server data loads use the
        // exact live server supplied by the lifecycle hook; the initial load is
        // still covered by serverAboutToStart below.
        var server = ServerLifecycleHooks.getCurrentServer();
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && server != null) {
            ThermalRecipeManagers.instance().refreshServer(server.potionBrewing());
        }
        ThermalRecipeManagers.instance().refreshClient();
    }

    @SubscribeEvent
    public static void serverAboutToStart(final ServerAboutToStartEvent event) {

        // An integrated server is not yet exposed through ServerLifecycleHooks
        // while this event is posted. Use the event's exact server context so
        // recipes contributed through RegisterBrewingRecipesEvent are present.
        ThermalRecipeManagers.instance().refreshServer(event.getServer().potionBrewing());
    }

    // endregion
}
