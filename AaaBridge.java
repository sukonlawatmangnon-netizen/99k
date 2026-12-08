package com.kensei.client.fx;

import com.kensei.KenseiMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Thin REFLECTION bridge to AAA Particles (Effekseer loader). Reflection keeps the mod building and
 * running even if AAA Particles is missing or its API shifts; in that case callers fall back to CodeFx.
 *
 * Effect files:  assets/kensei/effeks/<name>.efkefc
 * API used:      new ParticleEmitterInfo(ResourceLocation).position(x,y,z).rotation(x,y,z).scale(s)
 *                AAALevel.addParticle(level, info)
 */
public final class AaaBridge {
    private AaaBridge() {}

    private static boolean tried, available;
    private static Constructor<?> infoCtor;
    private static Method addParticle, position, rotation, scale;

    private static void init() {
        if (tried) return;
        tried = true;
        try {
            Class<?> info = Class.forName("mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo");
            Class<?> lvl = Class.forName("mod.chloeprime.aaaparticles.api.common.AAALevel");
            infoCtor = info.getConstructor(ResourceLocation.class);
            addParticle = lvl.getMethod("addParticle", Level.class, info);
            position = byName(info, "position", 3);
            rotation = byName(info, "rotation", 3);
            scale = byName(info, "scale", 1);
            available = position != null && addParticle != null;
        } catch (Throwable t) {
            available = false;
        }
    }

    private static Method byName(Class<?> c, String n, int params) {
        for (Method m : c.getMethods()) if (m.getName().equals(n) && m.getParameterCount() == params) return m;
        return null;
    }

    public static boolean isAvailable() { init(); return available; }

    /** true when AAA is loaded AND the .efkefc exists in a loaded resource pack / the mod jar */
    public static boolean exists(String name) {
        init();
        if (!available) return false;
        return Minecraft.getInstance().getResourceManager()
                .getResource(new ResourceLocation(KenseiMod.MODID, "effeks/" + name + ".efkefc")).isPresent();
    }

    private static Object num(Class<?> type, double v) {
        if (type == float.class || type == Float.class) return (float) v;
        return v;
    }

    public static boolean play(String name, double x, double y, double z, float yawDeg, float pitchDeg, float s) {
        init();
        if (!available) return false;
        try {
            Object info = infoCtor.newInstance(new ResourceLocation(KenseiMod.MODID, name));
            Object r = position.invoke(info, x, y, z);
            if (r != null) info = r;
            if (rotation != null) {
                Class<?>[] t = rotation.getParameterTypes();
                r = rotation.invoke(info, num(t[0], Math.toRadians(pitchDeg)), num(t[1], Math.toRadians(-yawDeg)), num(t[2], 0));
                if (r != null) info = r;
            }
            if (scale != null && s != 1F) {
                r = scale.invoke(info, num(scale.getParameterTypes()[0], s));
                if (r != null) info = r;
            }
            addParticle.invoke(null, Minecraft.getInstance().level, info);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
