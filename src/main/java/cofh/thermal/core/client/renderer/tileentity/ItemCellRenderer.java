package cofh.thermal.core.client.renderer.tileentity;

import cofh.core.client.event.CoreClientEvents;
import cofh.core.util.helpers.RenderHelper;
import cofh.thermal.core.common.block.entity.storage.ItemCellBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class ItemCellRenderer implements BlockEntityRenderer<ItemCellBlockEntity> {

    public ItemCellRenderer(BlockEntityRendererProvider.Context context) {

    }

    @Override
    public void render(ItemCellBlockEntity tile, float partialTicks, PoseStack poseStackIn, MultiBufferSource bufferIn, int combinedLightIn, int combinedOverlayIn) {

        ItemStack item = tile.getRenderItem();

        if (!item.isEmpty()) {
            poseStackIn.pushPose();
            float spin = (float) ((CoreClientEvents.renderTime + partialTicks) / Math.PI);
            float bob = (float) (Math.sin((CoreClientEvents.renderTime + spin) / 20.0F) * 0.075F + 0.15F);

            poseStackIn.translate(0.5, bob + 0.25, 0.5);
            poseStackIn.mulPose(Axis.YP.rotation((CoreClientEvents.renderTime + spin) / 30.0F));

            RenderHelper.renderItem().renderStatic(item, ItemDisplayContext.GROUND, combinedLightIn, OverlayTexture.NO_OVERLAY, poseStackIn, bufferIn, tile.getLevel(), 0);

            poseStackIn.popPose();
        }
    }

}
