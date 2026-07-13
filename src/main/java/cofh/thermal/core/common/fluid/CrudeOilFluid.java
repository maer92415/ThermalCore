package cofh.thermal.core.common.fluid;

import cofh.lib.common.fluid.FluidCoFH;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import org.joml.Vector3f;

import java.util.function.Supplier;

import static cofh.lib.util.Utils.itemProperties;
import static cofh.thermal.core.ThermalCore.*;
import static cofh.thermal.core.init.registries.ThermalCreativeTabs.toolsTab;
import static cofh.thermal.lib.util.ThermalIDs.ID_FLUID_CRUDE_OIL;
import static net.minecraft.world.level.block.state.BlockBehaviour.Properties.of;

public class CrudeOilFluid extends FluidCoFH {

    private static CrudeOilFluid INSTANCE;

    public static CrudeOilFluid instance() {

        if (INSTANCE == null) {
            INSTANCE = new CrudeOilFluid();
        }
        return INSTANCE;
    }

    protected CrudeOilFluid() {

        super(FLUIDS, ID_FLUID_CRUDE_OIL);

        particleColor = new Vector3f(0.05F, 0.05F, 0.05F);

        block = BLOCKS.register(fluid(ID_FLUID_CRUDE_OIL), () -> new FluidBlock(stillFluid.get(), of().mapColor(MapColor.COLOR_BLACK).replaceable().noCollission().strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable()));
        bucket = toolsTab(1000, ITEMS.register(bucket(ID_FLUID_CRUDE_OIL), () -> new BucketItem(stillFluid.get(), itemProperties().craftRemainder(Items.BUCKET).stacksTo(1))));
    }

    @Override
    protected BaseFlowingFluid.Properties fluidProperties() {

        return new BaseFlowingFluid.Properties(type(), stillFluid, flowingFluid).block(block).bucket(bucket).levelDecreasePerBlock(2);
    }

    @Override
    protected Supplier<FluidType> type() {

        return TYPE;
    }

    public Vector3f getParticleColor() {

        return particleColor;
    }

    public static final Supplier<FluidType> TYPE = FLUID_TYPES.register(ID_FLUID_CRUDE_OIL, () -> new FluidType(FluidType.Properties.create()
            .fallDistanceModifier(0F)
            .density(850)
            .viscosity(1400)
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

    }
    // endregion
}
