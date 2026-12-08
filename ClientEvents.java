package com.kensei.client;

import com.kensei.client.fx.CodeFx;
import com.kensei.client.fx.Fx;
import com.kensei.item.AurorakanItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Client Forge-bus events: cutscene zoom, double jump (Aurorakan), cleanup. */
public class ClientEvents {
    private boolean wasJumpDown;
    private int airTicks;
    private int jumps;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;

        // safety net: never leave the camera stuck on Kensei
        if (ClientHooks.cutsceneActive && mc.level.getGameTime() > ClientHooks.cutsceneStart + ClientHooks.cutsceneLen + 60) {
            ClientHooks.endCutscene();
        }

        // ---- Aurorakan double jump ----
        boolean held = p.getMainHandItem().getItem() instanceof AurorakanItem || p.getOffhandItem().getItem() instanceof AurorakanItem;
        boolean down = mc.options.keyJump.isDown();
        boolean grounded = p.onGround() || p.isInWater() || p.onClimbable() || p.getAbilities().flying || p.isPassenger();
        if (grounded) { jumps = 0; airTicks = 0; } else airTicks++;
        if (down && !wasJumpDown && held && !grounded && airTicks >= 2 && jumps < 1 && !p.isFallFlying()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.62, v.z);
            p.fallDistance = 0F;
            jumps++;
            Fx.play("air_step", p.getX(), p.getY() - 0.1, p.getZ(), p.getYRot(), 0F, 1F, true);
            p.playSound(net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 1.6F);
        }
        wasJumpDown = down;

        // unsealed Aurorakan in hand: blood drips and becomes black-red mist
        net.minecraft.world.item.ItemStack hs = p.getMainHandItem();
        if (hs.getItem() instanceof AurorakanItem && hs.hasTag() && hs.getTag().getBoolean("Unsealed") && p.tickCount % 12 == 0) {
            Vec3 look = Vec3.directionFromRotation(0, p.getYRot()).scale(0.5);
            Fx.play("blood_mist", p.getX() + look.x, p.getY() + 0.05, p.getZ() + look.z, 0F, 0F, 0.6F, true);
        }
    }

    @SubscribeEvent
    public void onFov(ViewportEvent.ComputeFov e) {
        if (!ClientHooks.cutsceneActive) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float t = ((mc.level.getGameTime() - ClientHooks.cutsceneStart) + (float) e.getPartialTick()) / 40F;
        t = Mth.clamp(t, 0F, 1F);
        e.setFOV(e.getFOV() * (1.0 - 0.45 * t));        // slow zoom-in
    }

    @SubscribeEvent
    public void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientHooks.cutsceneActive = false;
        ClientHooks.questActive = false;
        CodeFx.clear();
    }
}
