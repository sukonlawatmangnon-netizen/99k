package com.kensei.client.fx;

import com.kensei.KenseiMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Code-drawn fallback effects (no vanilla particles): slash arcs, rings and light pillars rendered as
 * translucent geometry. Normal = white/cyan glow. Aurorakan = black body with deep-red glow.
 */
public final class CodeFx {
    private CodeFx() {}

    private static final ResourceLocation SOLID = new ResourceLocation(KenseiMod.MODID, "textures/entity/solid.png");

    private enum Type { ARC, RING, PILLAR }

    private static final class Def {
        final Type type; final float r0, r1, life, thick, tilt, span, height;
        Def(Type t, float r0, float r1, float life, float thick, float tilt, float span, float height) {
            type = t; this.r0 = r0; this.r1 = r1; this.life = life; this.thick = thick; this.tilt = tilt; this.span = span; this.height = height;
        }
    }

    private static Def def(String id) {
        return switch (id) {
            // ---- slash arcs: (type, r0, r1, life, thickness, tilt(roll), span deg, -)
            case "slash_1" -> new Def(Type.ARC, 1.2F, 1.5F, 7, 0.55F, -35F, 150F, 0);
            case "slash_2" -> new Def(Type.ARC, 1.2F, 1.5F, 7, 0.55F, 35F, 150F, 0);
            case "slash_3" -> new Def(Type.ARC, 1.3F, 1.8F, 9, 0.7F, 90F, 170F, 0);
            case "spirit_slash", "formation_slash", "counter_slash" -> new Def(Type.ARC, 1.1F, 1.4F, 8, 0.6F, -20F, 160F, 0);
            case "crescent_cast" -> new Def(Type.ARC, 1.0F, 1.6F, 10, 0.6F, 80F, 130F, 0);
            case "crescent_wave" -> new Def(Type.ARC, 1.4F, 1.6F, 7, 0.5F, 80F, 120F, 0);
            case "aurora_wave_cast" -> new Def(Type.ARC, 1.2F, 2.2F, 12, 0.8F, 80F, 140F, 0);
            case "iai_line" -> new Def(Type.ARC, 3.0F, 3.0F, 12, 0.35F, 90F, 12F, 0);
            case "ultimate_slash" -> new Def(Type.ARC, 3.0F, 9.0F, 18, 1.4F, 0F, 220F, 0);
            case "giant_wave" -> new Def(Type.ARC, 3.0F, 26.0F, 30, 2.4F, 0F, 330F, 0);
            // ---- rings
            case "storm_spin" -> new Def(Type.RING, 0.8F, 4.8F, 12, 0.45F, 0, 0, 0.5F);
            case "summon_circle", "formation_array", "spirit_summon" -> new Def(Type.RING, 2.4F, 3.0F, 30, 0.35F, 0, 0, 0.1F);
            case "shadow_step", "air_step", "dodge_afterimage", "iai_afterimage" -> new Def(Type.RING, 0.3F, 1.4F, 10, 0.3F, 0, 0, 0.5F);
            case "unseal_mist" -> new Def(Type.RING, 0.5F, 3.5F, 40, 0.8F, 0, 0, 1.2F);
            case "golem_slam" -> new Def(Type.RING, 0.5F, 5.5F, 14, 0.7F, 0, 0, 0.2F);
            case "golem_roar", "roar_shout" -> new Def(Type.RING, 0.5F, 12F, 20, 0.8F, 0, 0, 1.2F);
            case "golem_explosion" -> new Def(Type.RING, 0.5F, 8.5F, 18, 1.2F, 0, 0, 1.0F);
            case "pet_glow", "summon_poof", "golem_throw" -> new Def(Type.RING, 0.2F, 0.9F, 14, 0.2F, 0, 0, 0.6F);
            case "blood_mist" -> new Def(Type.RING, 0.2F, 1.1F, 26, 0.55F, 0, 0, 0.35F);
            case "dawn_warning" -> new Def(Type.RING, 3.5F, 3.5F, 18, 0.25F, 0, 0, 0.05F);
            // ---- pillars
            case "dawn_pillar" -> new Def(Type.PILLAR, 2.8F, 3.4F, 22, 0, 0, 0, 40F);
            case "ultimate_sky" -> new Def(Type.PILLAR, 1.2F, 4.5F, 40, 0, 0, 0, 30F);
            default -> new Def(Type.RING, 0.3F, 1.2F, 10, 0.25F, 0, 0, 0.4F);
        };
    }

    private static final class Active {
        final Def d; final double x, y, z; final float yaw, pitch, scale; final boolean aurora; final long born;
        Active(Def d, double x, double y, double z, float yaw, float pitch, float scale, boolean aurora, long born) {
            this.d = d; this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.pitch = pitch;
            this.scale = scale; this.aurora = aurora; this.born = born;
        }
    }

    private static final List<Active> LIST = new ArrayList<>();

    public static void spawn(String id, double x, double y, double z, float yaw, float pitch, float scale, boolean aurora) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (LIST.size() > 200) LIST.remove(0);
        LIST.add(new Active(def(id), x, y, z, yaw, pitch, scale, aurora, mc.level.getGameTime()));
    }

    public static void clear() { LIST.clear(); }

    // ---------------------------------------------------------------- rendering
    public static class Renderer {
        @SubscribeEvent
        public void onRender(RenderLevelStageEvent e) {
            if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LIST.isEmpty()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            float now = mc.level.getGameTime() + e.getPartialTick();
            Vec3 cam = e.getCamera().getPosition();
            MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
            PoseStack ps = e.getPoseStack();

            // pass 0 = dark translucent body, pass 1 = additive glow (one RenderType at a time!)
            for (int pass = 0; pass < 2; pass++) {
                boolean glowPass = pass == 1;
                RenderType rt = glowPass ? RenderType.lightning() : RenderType.entityTranslucent(SOLID);
                VertexConsumer vc = bs.getBuffer(rt);
                for (Iterator<Active> it = LIST.iterator(); it.hasNext(); ) {
                    Active a = it.next();
                    float t = (now - a.born) / a.d.life;
                    if (t >= 1F) { if (glowPass) it.remove(); continue; }
                    if (t < 0F) t = 0F;
                    ps.pushPose();
                    ps.translate(a.x - cam.x, a.y - cam.y, a.z - cam.z);
                    ps.mulPose(Axis.YP.rotationDegrees(-a.yaw));
                    ps.mulPose(Axis.XP.rotationDegrees(a.pitch));
                    ps.mulPose(Axis.ZP.rotationDegrees(a.d.tilt));
                    float ease = 1F - (1F - t) * (1F - t);
                    float alpha = (1F - t * t);
                    float r = (a.d.r0 + (a.d.r1 - a.d.r0) * ease) * a.scale;
                    float th = a.d.thick * a.scale;
                    float[] col = glowPass ? glowCol(a.aurora, alpha) : bodyCol(a.aurora, alpha);
                    switch (a.d.type) {
                        case ARC -> arc(ps, vc, r, th, a.d.span, col, glowPass);
                        case RING -> {
                            ps.translate(0, a.d.height * ease * 0.5F, 0);
                            ring(ps, vc, r, th, col, glowPass);
                        }
                        case PILLAR -> {
                            float[] pc = col.clone();
                            pc[3] *= (t < 0.15F ? t / 0.15F : 1F);
                            pillar(ps, vc, r, a.d.height * a.scale, pc, glowPass);
                        }
                    }
                    ps.popPose();
                }
                bs.endBatch(rt);
            }
        }
    }

    // colors
    private static float[] bodyCol(boolean aurora, float alpha) {
        return aurora ? new float[]{0.04F, 0.0F, 0.02F, 0.85F * alpha} : new float[]{0.75F, 0.92F, 1.0F, 0.35F * alpha};
    }

    private static float[] glowCol(boolean aurora, float alpha) {
        return aurora ? new float[]{0.85F, 0.03F, 0.06F, 0.8F * alpha} : new float[]{0.55F, 0.85F, 1.0F, 0.75F * alpha};
    }

    private static void arc(PoseStack ps, VertexConsumer vc, float r, float th, float spanDeg, float[] c, boolean glow) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int seg = 18;
        float span = (float) Math.toRadians(spanDeg);
        for (int i = 0; i < seg; i++) {
            float a0 = -span / 2 + span * i / seg, a1 = -span / 2 + span * (i + 1) / seg;
            float w0 = th * (float) Math.sin(Math.PI * i / seg), w1 = th * (float) Math.sin(Math.PI * (i + 1) / seg);
            if (!glow) strip(vc, m, n, a0, a1, r, r - w0 * 1.15F, r, r - w1 * 1.15F, c, true);
            else strip(vc, m, n, a0, a1, r - w0 * 0.15F, r - w0 * 0.75F, r - w1 * 0.15F, r - w1 * 0.75F, c, false);
        }
    }

    private static void strip(VertexConsumer vc, Matrix4f m, Matrix3f n, float a0, float a1,
                              float ro0, float ri0, float ro1, float ri1, float[] c, boolean entityFmt) {
        float x0o = (float) Math.sin(a0) * ro0, z0o = (float) Math.cos(a0) * ro0;
        float x0i = (float) Math.sin(a0) * ri0, z0i = (float) Math.cos(a0) * ri0;
        float x1o = (float) Math.sin(a1) * ro1, z1o = (float) Math.cos(a1) * ro1;
        float x1i = (float) Math.sin(a1) * ri1, z1i = (float) Math.cos(a1) * ri1;
        quad(vc, m, n, x0o, 0, z0o, x1o, 0, z1o, x1i, 0, z1i, x0i, 0, z0i, c, entityFmt);
    }

    private static void ring(PoseStack ps, VertexConsumer vc, float r, float th, float[] c, boolean glow) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int seg = 32;
        float k = glow ? 0.3F : 0.6F;
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (Math.PI * 2 * i / seg), a1 = (float) (Math.PI * 2 * (i + 1) / seg);
            strip(vc, m, n, a0, a1, r + th * k, r - th * k, r + th * k, r - th * k, c, !glow);
        }
    }

    private static void pillar(PoseStack ps, VertexConsumer vc, float r, float h, float[] c, boolean glow) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int sides = 10;
        float rr = glow ? r * 0.55F : r;
        for (int i = 0; i < sides; i++) {
            float a0 = (float) (Math.PI * 2 * i / sides), a1 = (float) (Math.PI * 2 * (i + 1) / sides);
            float x0 = (float) Math.sin(a0), z0 = (float) Math.cos(a0), x1 = (float) Math.sin(a1), z1 = (float) Math.cos(a1);
            quad(vc, m, n, x0 * rr, 0, z0 * rr, x1 * rr, 0, z1 * rr, x1 * rr, h, z1 * rr, x0 * rr, h, z0 * rr, c, !glow);
        }
    }

    /** Emits the quad twice (both windings) so it is visible from every side regardless of culling. */
    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, float[] c, boolean entityFmt) {
        v(vc, m, n, ax, ay, az, c, entityFmt); v(vc, m, n, bx, by, bz, c, entityFmt);
        v(vc, m, n, cx, cy, cz, c, entityFmt); v(vc, m, n, dx, dy, dz, c, entityFmt);
        v(vc, m, n, dx, dy, dz, c, entityFmt); v(vc, m, n, cx, cy, cz, c, entityFmt);
        v(vc, m, n, bx, by, bz, c, entityFmt); v(vc, m, n, ax, ay, az, c, entityFmt);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float[] c, boolean entityFmt) {
        VertexConsumer b = vc.vertex(m, x, y, z).color(c[0], c[1], c[2], Math.max(0F, Math.min(1F, c[3])));
        if (entityFmt) {
            b.uv(0F, 0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0F, 1F, 0F);
        }
        b.endVertex();
    }
}
