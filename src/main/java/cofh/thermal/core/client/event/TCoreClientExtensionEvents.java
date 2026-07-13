package cofh.thermal.core.client.event;

import cofh.core.client.renderer.entity.model.ArmorFullSuitModel;
import cofh.thermal.core.common.fluid.*;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import javax.annotation.Nonnull;
import java.util.function.Supplier;

import static cofh.lib.common.fluid.FluidCoFH.UNDERWATER_LOCATION;
import static cofh.lib.common.fluid.FluidCoFH.WATER_OVERLAY;
import static cofh.lib.util.constants.ModIds.ID_THERMAL;
import static cofh.thermal.core.ThermalCore.ITEMS;
import static cofh.thermal.lib.util.ThermalIDs.*;

/** Registers client extensions without loading rendering classes from common item and fluid types. */
@EventBusSubscriber(value = Dist.CLIENT, modid = ID_THERMAL)
public final class TCoreClientExtensionEvents {

    private TCoreClientExtensionEvents() {

    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {

        event.registerFluidType(texturedFluid("creosote"), CreosoteFluid.TYPE.get());
        event.registerFluidType(fogFluid("crude_oil", () -> CrudeOilFluid.instance().getParticleColor(), 4.0F), CrudeOilFluid.TYPE.get());
        event.registerFluidType(fogFluid("ender", () -> EnderFluid.instance().getParticleColor(), 4.0F), EnderFluid.TYPE.get());
        event.registerFluidType(texturedFluid("glowstone"), GlowstoneFluid.TYPE.get());
        event.registerFluidType(texturedFluid("heavy_oil"), HeavyOilFluid.TYPE.get());
        event.registerFluidType(texturedFluid("latex"), LatexFluid.TYPE.get());
        event.registerFluidType(texturedFluid("light_oil"), LightOilFluid.TYPE.get());
        event.registerFluidType(fogFluid("redstone", () -> RedstoneFluid.instance().getParticleColor(), 8.0F), RedstoneFluid.TYPE.get());
        event.registerFluidType(texturedFluid("refined_fuel"), RefinedFuelFluid.TYPE.get());
        event.registerFluidType(texturedFluid("resin"), ResinFluid.TYPE.get());
        event.registerFluidType(texturedFluid("sap"), SapFluid.TYPE.get());
        event.registerFluidType(texturedFluid("syrup"), SyrupFluid.TYPE.get());
        event.registerFluidType(texturedFluid("tree_oil"), TreeOilFluid.TYPE.get());

        event.registerItem(fullSuitArmor(),
                ITEMS.get(ID_BEEKEEPER_HELMET), ITEMS.get(ID_BEEKEEPER_CHESTPLATE), ITEMS.get(ID_BEEKEEPER_LEGGINGS), ITEMS.get(ID_BEEKEEPER_BOOTS),
                ITEMS.get(ID_DIVING_HELMET), ITEMS.get(ID_DIVING_CHESTPLATE), ITEMS.get(ID_DIVING_LEGGINGS), ITEMS.get(ID_DIVING_BOOTS),
                ITEMS.get(ID_HAZMAT_HELMET), ITEMS.get(ID_HAZMAT_CHESTPLATE), ITEMS.get(ID_HAZMAT_LEGGINGS), ITEMS.get(ID_HAZMAT_BOOTS));
    }

    private static IClientItemExtensions fullSuitArmor() {

        return new IClientItemExtensions() {

            @Override
            @Nonnull
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entityLiving, ItemStack itemStack, EquipmentSlot armorSlot, HumanoidModel<?> defaultModel) {

                return armorSlot == EquipmentSlot.LEGS || armorSlot == EquipmentSlot.FEET ? defaultModel : ArmorFullSuitModel.INSTANCE.get();
            }
        };
    }

    private static IClientFluidTypeExtensions texturedFluid(String name) {

        return new IClientFluidTypeExtensions() {

            private final ResourceLocation still = texture(name, "still");
            private final ResourceLocation flowing = texture(name, "flow");

            @Override
            public ResourceLocation getStillTexture() {

                return still;
            }

            @Override
            public ResourceLocation getFlowingTexture() {

                return flowing;
            }
        };
    }

    private static IClientFluidTypeExtensions fogFluid(String name, Supplier<Vector3f> fogColor, float fogEnd) {

        return new IClientFluidTypeExtensions() {

            private final ResourceLocation still = texture(name, "still");
            private final ResourceLocation flowing = texture(name, "flow");

            @Override
            public ResourceLocation getStillTexture() {

                return still;
            }

            @Override
            public ResourceLocation getFlowingTexture() {

                return flowing;
            }

            @Nullable
            @Override
            public ResourceLocation getOverlayTexture() {

                return WATER_OVERLAY;
            }

            @Override
            public ResourceLocation getRenderOverlayTexture(Minecraft mc) {

                return UNDERWATER_LOCATION;
            }

            @Override
            public @NotNull Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darkenWorldAmount, Vector3f fluidFogColor) {

                return fogColor.get();
            }

            @Override
            public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick, float nearDistance, float farDistance, FogShape shape) {

                nearDistance = -8.0F;
                farDistance = fogEnd;

                if (farDistance > renderDistance) {
                    farDistance = renderDistance;
                    shape = FogShape.CYLINDER;
                }

                RenderSystem.setShaderFogStart(nearDistance);
                RenderSystem.setShaderFogEnd(farDistance);
                RenderSystem.setShaderFogShape(shape);
            }
        };
    }

    private static ResourceLocation texture(String name, String state) {

        return ResourceLocation.fromNamespaceAndPath(ID_THERMAL, "block/fluids/" + name + "_" + state);
    }

}
