package cofh.thermal.lib.util;

import cofh.thermal.lib.util.managers.IManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.ArrayList;
import java.util.List;

public class ThermalRecipeManagers {

    private static final ThermalRecipeManagers INSTANCE = new ThermalRecipeManagers();

    private RecipeManager clientRecipeManager;
    private RecipeManager serverRecipeManager;
    private HolderLookup.Provider clientRegistries;
    private HolderLookup.Provider serverRegistries;
    private final List<IManager> managers = new ArrayList<>();

    public static ThermalRecipeManagers instance() {

        return INSTANCE;
    }

    public void setClientRecipeManager(RecipeManager recipeManager) {

        this.clientRecipeManager = recipeManager;
        this.clientRegistries = null;
    }

    public void setClientRecipeManager(RecipeManager recipeManager, HolderLookup.Provider registries) {

        this.clientRecipeManager = recipeManager;
        this.clientRegistries = registries;
    }

    public void setServerRecipeManager(RecipeManager recipeManager) {

        this.serverRecipeManager = recipeManager;
        this.serverRegistries = null;
    }

    public void setServerRecipeManager(RecipeManager recipeManager, HolderLookup.Provider registries) {

        this.serverRecipeManager = recipeManager;
        this.serverRegistries = registries;
    }

    public static void registerManager(IManager manager) {

        if (!instance().managers.contains(manager)) {
            instance().managers.add(manager);
        }
    }

    public void config() {

        for (IManager sub : managers) {
            sub.config();
        }
    }

    public void refreshServer() {

        if (this.serverRecipeManager == null) {
            return;
        }
        for (IManager sub : managers) {
            sub.refresh(this.serverRecipeManager, this.serverRegistries);
        }
    }

    public void refreshServer(PotionBrewing potionBrewing) {

        if (this.serverRecipeManager == null) {
            return;
        }
        for (IManager sub : managers) {
            sub.refresh(this.serverRecipeManager, this.serverRegistries, potionBrewing);
        }
    }

    public void refreshClient() {

        if (this.clientRecipeManager == null) {
            return;
        }
        for (IManager sub : managers) {
            sub.refresh(this.clientRecipeManager, this.clientRegistries);
        }
    }
    // endregion
}
