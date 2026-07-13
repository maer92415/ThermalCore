package cofh.thermal.core.common.fluid;

import cofh.lib.common.fluid.FluidCoFH;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import org.joml.Vector3f;

import java.util.function.Supplier;

import static cofh.lib.util.Utils.itemProperties;
import static cofh.lib.util.helpers.BlockHelper.lightValue;
import static cofh.thermal.core.ThermalCore.*;
import static cofh.thermal.core.init.registries.ThermalCreativeTabs.toolsTab;
import static cofh.thermal.lib.util.ThermalIDs.ID_FLUID_REDSTONE;
import static net.minecraft.world.level.block.state.BlockBehaviour.Properties.of;

public class RedstoneFluid extends FluidCoFH {

    private static RedstoneFluid INSTANCE;

    public static RedstoneFluid instance() {

        if (INSTANCE == null) {
            INSTANCE = new RedstoneFluid();
        }
        return INSTANCE;
    }

    protected RedstoneFluid() {

        super(FLUIDS, ID_FLUID_REDSTONE);

        particleColor = new Vector3f(0.4F, 0.0F, 0.0F);

        block = BLOCKS.register(fluid(ID_FLUID_REDSTONE), () -> new FluidBlock(stillFluid.get(), of().mapColor(MapColor.COLOR_RED).lightLevel(lightValue(7)).replaceable().noCollission().strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable()));
        bucket = toolsTab(1000, ITEMS.register(bucket(ID_FLUID_REDSTONE), () -> new BucketItem(stillFluid.get(), itemProperties().craftRemainder(Items.BUCKET).stacksTo(1))));
    }

    @Override
    protected BaseFlowingFluid.Properties fluidProperties() {

        return new BaseFlowingFluid.Properties(type(), stillFluid, flowingFluid).block(block).bucket(bucket);
    }

    @Override
    protected Supplier<FluidType> type() {

        return TYPE;
    }

    public Vector3f getParticleColor() {

        return particleColor;
    }

    public static final Supplier<FluidType> TYPE = FLUID_TYPES.register(ID_FLUID_REDSTONE, () -> new FluidType(FluidType.Properties.create()
            .fallDistanceModifier(0F)
            .lightLevel(7)
            .density(1200)
            .viscosity(1500)
            .rarity(Rarity.UNCOMMON)
            .canDrown(true)
            .canSwim(false)
            .supportsBoating(true)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));

    // region BLOCK CLASS
    public static class FluidBlock extends LiquidBlock {

        public FluidBlock(FlowingFluid fluid, Properties properties) {

            super(fluid, properties);
        }

        @Override
        public boolean isSignalSource(BlockState state) {

            return true;
            // return redstoneMushroomSignal.get();
        }

        @Override
        public int getSignal(BlockState blockState, BlockGetter blockAccess, BlockPos pos, Direction side) {

            return Math.max(15 - 2 * blockState.getValue(LEVEL), 1);
            // return redstoneMushroomSignal.get() && blockState.getValue(AGE_0_4) == 4 ? 7 : 0;
        }

    }
    // endregion
}
