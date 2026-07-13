package cofh.thermal.core.util.managers.machine;

import cofh.core.common.fluid.PotionFluid;
import cofh.core.util.helpers.FluidHelper;
import cofh.lib.api.fluid.IFluidStackHolder;
import cofh.lib.api.inventory.IItemStackHolder;
import cofh.lib.common.fluid.FluidIngredient;
import cofh.lib.util.crafting.ComparableItemStack;
import cofh.thermal.core.ThermalCore;
import cofh.thermal.core.util.recipes.machine.BrewerRecipe;
import cofh.thermal.lib.util.managers.AbstractManager;
import cofh.thermal.lib.util.managers.IRecipeManager;
import cofh.thermal.lib.util.recipes.IThermalInventory;
import cofh.thermal.lib.util.recipes.ThermalRecipe;
import cofh.thermal.lib.util.recipes.internal.IMachineRecipe;
import cofh.thermal.lib.util.recipes.internal.SimpleMachineRecipe;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.*;

import static cofh.lib.util.Constants.BUCKET_VOLUME;
import static cofh.lib.util.constants.ModIds.ID_THERMAL;
import static cofh.thermal.core.init.registries.TCoreRecipeTypes.BREWER_RECIPE;
import static java.util.Arrays.asList;

public class BrewerRecipeManager extends AbstractManager implements IRecipeManager {

    private static final BrewerRecipeManager INSTANCE = new BrewerRecipeManager();
    protected static final int DEFAULT_ENERGY = 4000;

    protected boolean defaultPotionRecipes = true;

    protected int defaultPotion = BUCKET_VOLUME;

    protected Map<List<Integer>, IMachineRecipe> recipeMap = new Object2ObjectOpenHashMap<>();
    protected Set<Fluid> validFluids = new ObjectOpenHashSet<>();
    protected Set<ComparableItemStack> validItems = new ObjectOpenHashSet<>();

    protected int maxOutputItems;
    protected int maxOutputFluids;

    public static BrewerRecipeManager instance() {

        return INSTANCE;
    }

    private BrewerRecipeManager() {

        super(DEFAULT_ENERGY);
        this.maxOutputItems = 0;
        this.maxOutputFluids = 1;
    }

    public void setDefaultPotionRecipes(boolean defaultPotionRecipes) {

        this.defaultPotionRecipes = defaultPotionRecipes;
    }

    public void addRecipe(ThermalRecipe recipe) {

        for (ItemStack recipeInput : recipe.getInputItems().get(0).getItems()) {
            for (FluidStack fluidInput : recipe.getInputFluids().get(0).getFluids()) {
                addRecipe(recipe.getEnergy(), recipe.getXp(), Collections.singletonList(recipeInput), Collections.singletonList(fluidInput), recipe.getOutputItems(), recipe.getOutputItemChances(), recipe.getOutputFluids());
            }
        }
    }

    public boolean validItem(ItemStack item) {

        return validItems.contains(makeNBTComparable(item));
    }

    public boolean validFluid(FluidStack fluid) {

        return validFluids.contains(fluid.getFluid());
    }

    protected void clear() {

        recipeMap.clear();
        validFluids.clear();
        validItems.clear();
        convertedRecipes.clear();
    }

    // region RECIPES
    protected IMachineRecipe getRecipe(List<? extends IItemStackHolder> inputSlots, List<? extends IFluidStackHolder> inputTanks) {

        if (inputSlots.isEmpty() || inputSlots.get(0).isEmpty() || inputTanks.isEmpty() || inputTanks.get(0).isEmpty()) {
            return null;
        }
        ItemStack inputItem = inputSlots.get(0).getItemStack();
        FluidStack inputFluid = inputTanks.get(0).getFluidStack();
        return recipeMap.get(asList(makeNBTComparable(inputItem).hashCode(), FluidHelper.fluidHashcode(inputFluid)));
    }

    protected IMachineRecipe addRecipe(int energy, float experience, List<ItemStack> inputItems, List<FluidStack> inputFluids, List<ItemStack> outputItems, List<Float> chance, List<FluidStack> outputFluids) {

        if (inputItems.isEmpty() || inputFluids.isEmpty() || outputFluids.isEmpty() || outputItems.size() > maxOutputItems || outputFluids.size() > maxOutputFluids || energy <= 0) {
            return null;
        }
        ItemStack inputItem = inputItems.get(0);
        if (inputItem.isEmpty()) {
            return null;
        }
        FluidStack inputFluid = inputFluids.get(0);
        if (inputFluid.isEmpty()) {
            return null;
        }
        for (FluidStack stack : outputFluids) {
            if (stack.isEmpty()) {
                return null;
            }
        }
        energy = (int) (energy * getDefaultScale());

        SimpleMachineRecipe recipe = new SimpleMachineRecipe(energy, experience, inputItems, inputFluids, outputItems, chance, outputFluids);
        recipeMap.put(asList(makeNBTComparable(inputItem).hashCode(), FluidHelper.fluidHashcode(inputFluid)), recipe);
        validItems.add(makeNBTComparable(inputItem));
        validFluids.add(inputFluid.getFluid());
        return recipe;
    }
    // endregion

    // region IRecipeManager
    @Override
    public IMachineRecipe getRecipe(IThermalInventory inventory) {

        return getRecipe(inventory.inputSlots(), inventory.inputTanks());
    }

    @Override
    public List<IMachineRecipe> getRecipeList() {

        return new ArrayList<>(recipeMap.values());
    }
    // endregion

    // region IManager
    @Override
    public void refresh(RecipeManager recipeManager) {

        throw new IllegalStateException("BrewerRecipeManager requires dynamic registry access when recipes are refreshed");
    }

    @Override
    public void refresh(RecipeManager recipeManager, HolderLookup.Provider registries) {

        refresh(recipeManager, registries, ThermalCore.PROXY.getPotionBrewing());
    }

    @Override
    public void refresh(RecipeManager recipeManager, HolderLookup.Provider registries, PotionBrewing potionBrewing) {

        if (registries == null) {
            throw new IllegalStateException("BrewerRecipeManager requires dynamic registry access when recipes are refreshed");
        }
        clear();
        var recipes = recipeManager.getAllRecipesFor(BREWER_RECIPE.get());
        for (var entry : recipes) {
            addRecipe(entry.value());
        }

        if (defaultPotionRecipes) {
            ThermalCore.LOG.debug("Adding default Brewing Stand recipes to the Alchemical Imbuer...");
            createConvertedRecipes(registries, potionBrewing);
            for (var recipe : getConvertedRecipes()) {
                addRecipe(recipe.value());
            }
        }
    }
    // endregion

    // region CONVERSION
    protected List<RecipeHolder<BrewerRecipe>> convertedRecipes = new ArrayList<>();

    public List<RecipeHolder<BrewerRecipe>> getConvertedRecipes() {

        return convertedRecipes;
    }

    protected void createConvertedRecipes(HolderLookup.Provider registries, PotionBrewing brewing) {

        if (brewing == PotionBrewing.EMPTY) {
            throw new IllegalStateException("Potion brewing data is unavailable while Thermal recipe managers are refreshing");
        }
        for (Holder.Reference<Potion> inputPotion : registries.lookupOrThrow(Registries.POTION).listElements().toList()) {
            ItemStack inputStack = PotionContents.createItemStack(Items.POTION, inputPotion);
            for (Item reagent : BuiltInRegistries.ITEM) {
                ItemStack output = brewing.mix(new ItemStack(reagent), inputStack);
                if (!output.is(Items.POTION)) {
                    continue;
                }
                var outputPotion = output.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion();
                if (outputPotion.isPresent() && !outputPotion.get().is(inputPotion)) {
                    createConvertedRecipe(inputPotion, Ingredient.of(reagent), outputPotion.get());
                }
            }
        }
    }

    protected boolean createConvertedRecipe(Holder<Potion> inputPotion, Ingredient reagent, Holder<Potion> outputPotion) {

        if (inputPotion == null || reagent == null || outputPotion == null) {
            return false;
        }
        convertedRecipes.add(convert(inputPotion, reagent, outputPotion));
        return true;
    }

    protected RecipeHolder<BrewerRecipe> convert(Holder<Potion> inputPotion, Ingredient reagent, Holder<Potion> outputPotion) {

        String inputName = inputPotion.unwrapKey().map(key -> key.location().getPath()).orElse("unknown");
        String outputName = outputPotion.unwrapKey().map(key -> key.location().getPath()).orElse("unknown");
        ItemStack[] reagentStacks = reagent.getItems();
        String reagentName = reagentStacks.length == 0 ? "unknown" : BuiltInRegistries.ITEM.getKey(reagentStacks[0].getItem()).getPath();
        return new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ID_THERMAL, "brewer_" + inputName + "_" + reagentName + "_" + outputName),
                new BrewerRecipe(defaultEnergy, 0.0F,
                        Collections.singletonList(reagent),
                        Collections.singletonList(FluidIngredient.of(PotionFluid.getPotionAsFluid(defaultPotion, inputPotion))),
                        Collections.emptyList(), Collections.emptyList(),
                        Collections.singletonList(PotionFluid.getPotionAsFluid(defaultPotion, outputPotion))));
    }
    // endregion
}
