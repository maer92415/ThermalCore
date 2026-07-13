package cofh.thermal.core.util.recipes.device;

import cofh.lib.util.recipes.SerializableRecipe;
import cofh.lib.util.recipes.JsonMapCodec;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;

import static cofh.lib.util.Utils.getRegistryName;
import static cofh.lib.util.recipes.RecipeJsonUtils.*;
import static cofh.thermal.core.init.registries.TCoreRecipeSerializers.HIVE_EXTRACTOR_SERIALIZER;
import static cofh.thermal.core.init.registries.TCoreRecipeTypes.HIVE_EXTRACTOR_MAPPING;

public class HiveExtractorMapping extends SerializableRecipe {

    protected final Block hive;
    protected final ItemStack item;
    protected final FluidStack fluid;

    public HiveExtractorMapping(Block hive, ItemStack item, FluidStack fluid) {

        this.hive = hive;
        this.item = item;
        this.fluid = fluid;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {

        return HIVE_EXTRACTOR_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {

        return HIVE_EXTRACTOR_MAPPING.get();
    }

    // region GETTERS
    public Block getHive() {

        return hive;
    }

    public ItemStack getItem() {

        return item;
    }

    public FluidStack getFluid() {

        return fluid;
    }
    // endregion

    // region SERIALIZER
    public static class Serializer implements RecipeSerializer<HiveExtractorMapping> {

        public static final MapCodec<HiveExtractorMapping> CODEC = JsonMapCodec.INSTANCE.flatXmap(json -> {
            try {
                Block hive = json.has(HIVE) ? parseBlock(json.get(HIVE)) : Blocks.AIR;
                ItemStack item = json.has(ITEM) ? parseItemStack(json.get(ITEM)) : ItemStack.EMPTY;
                FluidStack fluid = json.has(FLUID) ? parseFluidStack(json.get(FLUID)) : FluidStack.EMPTY;
                return DataResult.success(new HiveExtractorMapping(hive, item, fluid));
            } catch (JsonParseException e) {
                return DataResult.error(e::getMessage);
            }
        }, recipe -> {
            JsonObject json = new JsonObject();
            json.addProperty(HIVE, getRegistryName(recipe.hive).toString());
            json.add(ITEM, serializeItemStack(recipe.item));
            json.add(FLUID, serializeFluidStack(recipe.fluid));
            return DataResult.success(json);
        });

        @Override
        public MapCodec<HiveExtractorMapping> codec() {

            return CODEC;
        }

        //        @Override
        //        public HiveExtractorMapping fromJson(ResourceLocation recipeId, JsonObject json) {
        //
        //            Block hive = Blocks.AIR;
        //            ItemStack item = ItemStack.EMPTY;
        //            FluidStack fluid = FluidStack.EMPTY;
        //
        //            if (json.has(HIVE)) {
        //                hive = parseBlock(json.get(HIVE));
        //            }
        //            if (json.has(ITEM)) {
        //                item = parseItemStack(json.get(ITEM));
        //            }
        //            if (json.has(FLUID)) {
        //                fluid = parseFluidStack(json.get(FLUID));
        //            }
        //            return new HiveExtractorMapping(recipeId, hive, item, fluid);
        //        }

        private HiveExtractorMapping fromNetwork(RegistryFriendlyByteBuf buffer) {

            Block hive = BuiltInRegistries.BLOCK.get(buffer.readResourceLocation());
            ItemStack item = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
            FluidStack fluid = FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer);

            return new HiveExtractorMapping(hive, item, fluid);
        }

        private void toNetwork(RegistryFriendlyByteBuf buffer, HiveExtractorMapping recipe) {

            buffer.writeResourceLocation(getRegistryName(recipe.hive));
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, recipe.item);
            FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, recipe.fluid);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, HiveExtractorMapping> streamCodec() {

            return StreamCodec.of(this::toNetwork, this::fromNetwork);
        }

    }
    // endregion
}
