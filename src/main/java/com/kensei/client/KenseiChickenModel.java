package com.kensei.client;

import com.kensei.entity.KenseiBase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * The VANILLA chicken model (geometry + texture untouched). We only pose existing parts
 * (head / wings) for skill animations, petting and attacks.
 */
public class KenseiChickenModel<T extends KenseiBase> extends ChickenModel<T> {
    public final ModelPart head, beak, redThing, rightWing, leftWing, body;

    private static ModelPart part(ModelPart root, String n) { return root.hasChild(n) ? root.getChild(n) : null; }

    public KenseiChickenModel(ModelPart root) {
        super(root);
        head = part(root, "head");
        beak = part(root, "beak");
        redThing = part(root, "red_thing");
        rightWing = part(root, "right_wing");
        leftWing = part(root, "left_wing");
        body = part(root, "body");
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (head == null) return;
        if (e.isPetting()) {              // petting: tilt head (eyes close in ClosedEyesLayer)
            head.zRot = 0.45F;
            head.xRot += 0.35F;
        }
        float p = e.getAnimProgress(Minecraft.getInstance().getFrameTime());
        if (p >= 0F) apply(e.getAnimId(), p);
        sync(beak);
        sync(redThing);
    }

    private void sync(ModelPart m) {
        if (m == null) return;
        m.xRot = head.xRot; m.yRot = head.yRot; m.zRot = head.zRot;
    }

    private void wings(float r, float l) {
        if (rightWing != null) rightWing.zRot = r;
        if (leftWing != null) leftWing.zRot = l;
    }

    private static float lerp(float p, float a, float b) { return Mth.lerp(p * p * (3F - 2F * p), a, b); }

    /** one pose per skill / attack (ids from KenseiBase.A_*) */
    private void apply(int id, float p) {
        float s = Mth.sin(p * (float) Math.PI);
        switch (id) {
            case KenseiBase.A_SLASH1 -> { head.xRot += lerp(p, -0.9F, 1.0F); wings(s * 1.0F, -s * 1.0F); }
            case KenseiBase.A_SLASH2 -> { head.yRot += lerp(p, 1.0F, -1.0F); head.zRot += 0.3F; wings(s * 1.2F, -s * 0.4F); }
            case KenseiBase.A_SLASH3 -> { head.zRot += lerp(p, -1.0F, 1.0F); head.xRot += 0.6F * s; wings(s * 1.4F, -s * 1.4F); }
            case KenseiBase.A_CRESCENT -> {
                head.xRot += p < 0.45F ? -1.1F * (p / 0.45F) : lerp((p - 0.45F) / 0.55F, -1.1F, 0.9F);
                wings(s * 1.3F, -s * 1.3F);
            }
            case KenseiBase.A_STORM -> { head.xRot += 0.5F; wings(1.4F, -1.4F); }
            case KenseiBase.A_IAI -> { head.xRot += p < 0.35F ? -0.2F : 1.2F; wings(0.3F, -0.3F); }
            case KenseiBase.A_SUMMON -> { head.xRot -= 1.1F * s; float f = Mth.sin(p * 40F) * 0.6F + 0.8F; wings(f, -f); }
            case KenseiBase.A_FORMATION -> { head.xRot += 0.7F * s; head.yRot += Mth.sin(p * 20F) * 0.4F; wings(0.8F, -0.8F); }
            case KenseiBase.A_ULTIMATE -> {
                head.xRot += p < 0.5F ? -1.4F * (p / 0.5F) : lerp((p - 0.5F) / 0.5F, -1.4F, 1.3F);
                wings(1.6F * s, -1.6F * s);
            }
            case KenseiBase.A_ROAR -> { head.xRot -= 1.0F * s; wings(1.5F * s, -1.5F * s); }
            case KenseiBase.A_DAWN -> { head.xRot -= 1.3F * Math.min(1F, s * 2F); wings(1.7F * s, -1.7F * s); }
            case KenseiBase.A_DEATH -> { head.xRot -= 0.5F * s; head.zRot += 0.3F; wings(0.3F, -0.3F); }
            case KenseiBase.A_STEP -> head.zRot += Mth.sin(p * 30F) * 0.3F;
            case KenseiBase.A_COUNTER -> { head.xRot += lerp(p, -0.6F, 1.0F); wings(s, -s); }
            case KenseiBase.A_UNSEAL -> { head.zRot += Mth.sin(p * 50F) * 0.15F; head.xRot -= 0.5F * s; }
            default -> { }
        }
    }
}
