package com.kensei.client.fx;

/**
 * Single entry point for every visual effect.
 *  1. If AAA Particles is installed and assets/kensei/effeks/<id>[_aurora].efkefc exists -> Effekseer effect.
 *  2. Otherwise -> CodeFx (slash arcs / rings / pillars drawn by code; black-red for Aurorakan).
 */
public final class Fx {
    private Fx() {}

    public static void play(String id, double x, double y, double z, float yaw, float pitch, float scale, boolean aurora) {
        try {
            if (aurora && AaaBridge.exists(id + "_aurora")) {
                if (AaaBridge.play(id + "_aurora", x, y, z, yaw, pitch, scale)) return;
            } else if (AaaBridge.exists(id)) {
                if (AaaBridge.play(id, x, y, z, yaw, pitch, scale)) return;
            }
        } catch (Throwable ignored) { }
        CodeFx.spawn(id, x, y, z, yaw, pitch, scale, aurora);
    }
}
