package com.kensei.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.world.entity.animal.IronGolem;

/** Vanilla iron golem model/texture, slightly larger (placeholder until a custom texture exists). */
public class HeroGolemRenderer extends IronGolemRenderer {
    public HeroGolemRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    protected void scale(IronGolem e, PoseStack ps, float pt) {
        ps.scale(1.15F, 1.15F, 1.15F);
    }
}
