package com.kensei.client;

import com.kensei.entity.KenseiBase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the katana held ACROSS the chicken's beak (follows the head so animations move it). */
public class BeakItemLayer<T extends KenseiBase> extends RenderLayer<T, KenseiChickenModel<T>> {
    public BeakItemLayer(RenderLayerParent<T, KenseiChickenModel<T>> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limbSwing, float limbSwingAmount,
                       float partial, float age, float netHeadYaw, float headPitch) {
        ItemStack s = e.getBeakItem();
        if (s.isEmpty() || getParentModel().head == null) return;
        ps.pushPose();
        getParentModel().head.translateAndRotate(ps);
        ps.translate(0.0F, -3.0F / 16.0F, -3.5F / 16.0F);   // mouth position (model space px)
        ps.mulPose(Axis.ZP.rotationDegrees(180F));          // entity model space is flipped
        ps.mulPose(Axis.ZP.rotationDegrees(90F));           // blade lies sideways across the mouth
        ps.mulPose(Axis.XP.rotationDegrees(8F));
        ps.scale(0.62F, 0.62F, 0.62F);
        Minecraft.getInstance().getItemRenderer().renderStatic(e, s, ItemDisplayContext.FIXED, false, ps, buf,
                e.level(), light, OverlayTexture.NO_OVERLAY, e.getId());
        ps.popPose();
    }
}
