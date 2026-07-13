package cofh.thermal.core.util.recipes.device;

import cofh.lib.util.recipes.SerializableRecipe;
import cofh.lib.util.recipes.JsonMapCodec;
import cofh.thermal.core.util.managers.device.RockGenManager;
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

import static cofh.lib.util.Utils.getRegistryName;
import static cofh.lib.util.recipes.RecipeJsonUtils.*;
import static cofh.thermal.core.init.registries.TCoreRecipeSerializers.ROCK_GEN_SERIALIZER;
import static cofh.thermal.core.init.registries.TCoreRecipeTypes.ROCK_GEN_MAPPING;

public class RockGenMapping extends SerializableRecipe {

    protected final int time;
    protected final Block below;
    protected final Block adjacent;
    protected final ItemStack result;

    public RockGenMapping(int time, Block below, Block adjacent, ItemStack result) {

        this.time = time;
        this.below = below;
        this.adjacent = adjacent;
        this.result = result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {

        return ROCK_GEN_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {

        return ROCK_GEN_MAPPING.get();
    }

    // region GETTERS
    public int getTime() {

        return time;
    }

    public Block getBelow() {

        return below;
    }

    public Block getAdjacent() {

        return adjacent;
    }

    public ItemStack getResult() {

        return result;
    }
    // endregion

    // region SERIALIZER
    public static class Serializer implements RecipeSerializer<RockGenMapping> {

        public static final MapCodec<RockGenMapping> CODEC = JsonMapCodec.INSTANCE.flatXmap(json -> {
            try {
                int time = json.has(TIME) ? json.get(TIME).getAsInt()
                        : json.has(TICKS) ? json.get(TICKS).getAsInt()
                        : RockGenManager.instance().getDefaultEnergy();
                Block below = json.has(BELOW) ? parseBlock(json.get(BELOW))
                        : json.has(BASE) ? parseBlock(json.get(BASE)) : Blocks.AIR;
                Block adjacent = json.has(ADJACENT) ? parseBlock(json.get(ADJACENT)) : Blocks.AIR;
                ItemStack result = json.has(RESULT) ? parseItemStack(json.get(RESULT))
                        : json.has(ITEM) ? parseItemStack(json.get(ITEM)) : ItemStack.EMPTY;
                return DataResult.success(new RockGenMapping(time, below, adjacent, result));
            } catch (JsonParseException e) {
                return DataResult.error(e::getMessage);
            }
        }, recipe -> {
            JsonObject json = new JsonObject();
            json.addProperty(TIME, recipe.time);
            if (recipe.below != Blocks.AIR) {
                json.addProperty(BELOW, getRegistryName(recipe.below).toString());
            }
            json.addProperty(ADJACENT, getRegistryName(recipe.adjacent).toString());
            json.add(RESULT, serializeItemStack(recipe.result));
            return DataResult.success(json);
        });

        @Override
        public MapCodec<RockGenMapping> codec() {

            return CODEC;
        }

        //        @Override
        //        public RockGenMapping fromJson(ResourceLocation recipeId, JsonObject json) {
        //
        //            int time = RockGenManager.instance().getDefaultEnergy();
        //
        //            Block below = Blocks.AIR;
        //            Block adjacent = Blocks.AIR;
        //            ItemStack result = ItemStack.EMPTY;
        //
        //            /* BELOW */
        //            if (json.has(BELOW)) {
        //                below = parseBlock(json.get(BELOW));
        //            } else if (json.has(BASE)) {
        //                below = parseBlock(json.get(BASE));
        //            }
        //            /* ADJACENT */
        //            if (json.has(ADJACENT)) {
        //                adjacent = parseBlock(json.get(ADJACENT));
        //            }
        //            /* RESULT */
        //            if (json.has(RESULT)) {
        //                result = parseItemStack(json.get(RESULT));
        //            } else if (json.has(ITEM)) {
        //                result = parseItemStack(json.get(ITEM));
        //            }
        //            /* TIME */
        //            if (json.has(TIME)) {
        //                time = json.get(TIME).getAsInt();
        //            } else if (json.has(TICKS)) {
        //                time = json.get(TICKS).getAsInt();
        //            }
        //            return new RockGenMapping(recipeId, time, below, adjacent, result);
        //        }

        private RockGenMapping fromNetwork(RegistryFriendlyByteBuf buffer) {

            int time = buffer.readInt();
            Block trunk = BuiltInRegistries.BLOCK.get(buffer.readResourceLocation());
            Block leaves = BuiltInRegistries.BLOCK.get(buffer.readResourceLocation());
            ItemStack result = ItemStack.STREAM_CODEC.decode(buffer);

            return new RockGenMapping(time, trunk, leaves, result);
        }

        private void toNetwork(RegistryFriendlyByteBuf buffer, RockGenMapping recipe) {

            buffer.writeInt(recipe.time);
            buffer.writeResourceLocation(getRegistryName(recipe.below));
            buffer.writeResourceLocation(getRegistryName(recipe.adjacent));
            ItemStack.STREAM_CODEC.encode(buffer, recipe.result);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RockGenMapping> streamCodec() {

            return StreamCodec.of(this::toNetwork, this::fromNetwork);
        }

    }
    // endregion
}
