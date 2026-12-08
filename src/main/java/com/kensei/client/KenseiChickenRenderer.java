package com.kensei.client;

import com.kensei.entity.AllyChickenEntity;
import com.kensei.entity.AncestorShadowEntity;
import com.kensei.entity.KenseiBase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Renders every Kensei-family entity with the unmodified vanilla chicken texture. */
public class KenseiChickenRenderer<T extends KenseiBase> extends MobRenderer<T, KenseiChickenModel<T>> {
    private static final ResourceLocation CHICKEN = new ResourceLocation("textures/entity/chicken.png");

    public KenseiChickenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KenseiChickenModel<>(ctx.bakeLayer(ModelLayers.CHICKEN)), 0.3F);
        addLayer(new BeakItemLayer<>(this));
        addLayer(new ClosedEyesLayer<>(this));
    }

    @Override public ResourceLocation getTextureLocation(T e) { return CHICKEN; }

    // same flap maths as the vanilla ChickenRenderer
    @Override
    protected float getBob(T e, float pt) {
        float f = Mth.lerp(pt, e.oFlap, e.flap);
        float f1 = Mth.lerp(pt, e.oFlapSpeed, e.flapSpeed);
        return (Mth.sin(f) + 1.0F) * f1;
    }

    @Override
    protected void scale(T e, PoseStack ps, float pt) {
        if (e instanceof AncestorShadowEntity) ps.scale(1.5F, 1.5F, 1.5F);   // looming shadow
    }

    @Override
    protected void setupRotations(T e, PoseStack ps, float bob, float yBodyRot, float pt) {
        super.setupRotations(e, ps, bob, yBodyRot, pt);
        float p = e.getAnimProgress(pt);
        if (p >= 0F) {
            if (e.getAnimId() == KenseiBase.A_STORM) ps.mulPose(Axis.YP.rotationDegrees(p * 720F));      // feather storm spin
            if (e.getAnimId() == KenseiBase.A_IAI) ps.mulPose(Axis.XP.rotationDegrees(-25F * Mth.sin(p * (float) Math.PI)));
        }
    }

    // master spirit: ghost-like (translucent)
    @Override
    protected boolean isBodyVisible(T e) {
        return !(e instanceof AllyChickenEntity a && a.isSpirit()) && super.isBodyVisible(e);
    }

    @Override
    protected RenderType getRenderType(T e, boolean visible, boolean invisible, boolean glowing) {
        if (e instanceof AllyChickenEntity a && a.isSpirit()) return RenderType.entityTranslucent(CHICKEN);
        return super.getRenderType(e, visible, invisible, glowing);
    }
}
