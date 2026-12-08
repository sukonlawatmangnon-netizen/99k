package com.kensei.client;

import com.kensei.client.fx.CodeFx;
import com.kensei.entity.AllyChickenEntity;
import com.kensei.entity.AncestorShadowEntity;
import com.kensei.entity.KenseiEntity;
import com.kensei.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

public final class ClientSetup {
    private ClientSetup() {}

    public static void init(IEventBus bus) {
        bus.addListener(ClientSetup::renderers);
        bus.addListener(ClientSetup::overlays);
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        MinecraftForge.EVENT_BUS.register(new CodeFx.Renderer());
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.KENSEI.get(), KenseiChickenRenderer<KenseiEntity>::new);
        e.registerEntityRenderer(ModEntities.DISCIPLE.get(), KenseiChickenRenderer<AllyChickenEntity>::new);
        e.registerEntityRenderer(ModEntities.SPIRIT.get(), KenseiChickenRenderer<AllyChickenEntity>::new);
        e.registerEntityRenderer(ModEntities.ANCESTOR_SHADOW.get(), KenseiChickenRenderer<AncestorShadowEntity>::new);
        e.<IronGolem>registerEntityRenderer(ModEntities.HERO_GOLEM.get(), HeroGolemRenderer::new);
        e.registerEntityRenderer(ModEntities.SLASH_WAVE.get(), NoopRenderer::new);
    }

    private static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("kensei_hud", ClientSetup::hud);
    }

    private static void hud(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        // recruit-quest kill counter
        if (ClientHooks.questActive) {
            String s = "\u00A76ภารกิจ Kensei: \u00A7fฆ่ามอนสเตอร์ " + ClientHooks.kills + "/" + ClientHooks.goal;
            if (ClientHooks.kills >= ClientHooks.goal) s += " \u00A7a(ครบแล้ว! กลับไปคุยกับ Kensei)";
            g.drawString(mc.font, s, 8, 8, 0xFFFFFF, true);
        }

        // death cutscene: letterbox + subtitle
        if (ClientHooks.cutsceneActive) {
            float now = mc.level.getGameTime() + pt;
            float in = Mth.clamp((now - ClientHooks.cutsceneStart) / 20F, 0F, 1F);
            int bar = (int) (h * 0.12F * in);
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
            if (now < ClientHooks.subtitleUntil && !ClientHooks.subtitle.isEmpty()) {
                float left = ClientHooks.subtitleUntil - now;
                int alpha = (int) (255 * Mth.clamp(left / 10F, 0F, 1F));
                if (alpha > 8) {
                    g.pose().pushPose();
                    g.pose().translate(w / 2F, h - bar - 34, 0);
                    g.pose().scale(1.6F, 1.6F, 1F);
                    g.drawCenteredString(mc.font, Component.literal(ClientHooks.subtitle), 0, 0, (alpha << 24) | 0xFFFFFF);
                    g.pose().popPose();
                }
            }
        }
    }
}
