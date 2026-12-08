package com.kensei.client;

import com.kensei.KenseiMod;
import com.kensei.entity.KenseiBase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** While being petted: two thin dark bars over the eyes ("closed eyes"). */
public class ClosedEyesLayer<T extends KenseiBase> extends RenderLayer<T, KenseiChickenModel<T>> {
    static final ResourceLocation SOLID = new ResourceLocation(KenseiMod.MODID, "textures/entity/solid.png");

    public ClosedEyesLayer(RenderLayerParent<T, KenseiChickenModel<T>> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limbSwing, float limbSwingAmount,
                       float partial, float age, float netHeadYaw, float headPitch) {
        if (!e.isPetting() || getParentModel().head == null) return;
        ps.pushPose();
        getParentModel().head.translateAndRotate(ps);
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(SOLID));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        // head front face is at z=-2px; eyes sit in the upper half of the head
        bar(vc, m, n, -1.7F, -4.45F, -0.55F, -3.9F, light);
        bar(vc, m, n, 0.55F, -4.45F, 1.7F, -3.9F, light);
        ps.popPose();
    }

    private static void bar(VertexConsumer vc, Matrix4f m, Matrix3f n, float x0, float y0, float x1, float y1, int light) {
        float z = -2.04F / 16F;
        x0 /= 16F; x1 /= 16F; y0 /= 16F; y1 /= 16F;
        v(vc, m, n, x0, y1, z, 0, 1, light);
        v(vc, m, n, x1, y1, z, 1, 1, light);
        v(vc, m, n, x1, y0, z, 1, 0, light);
        v(vc, m, n, x0, y0, z, 0, 0, light);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, int light) {
        vc.vertex(m, x, y, z).color(12, 8, 8, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, -1).endVertex();
    }
}
