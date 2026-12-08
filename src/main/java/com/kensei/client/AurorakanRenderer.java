package com.kensei.client;

import com.kensei.KenseiMod;
import com.kensei.item.AurorakanItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedItemGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/**
 * GeckoLib renderer for the Aurorakan katana (hand, GUI, ground, kensei's beak).
 * Files: geo/item/aurorakan.geo.json, animations/item/aurorakan.animation.json,
 *        textures/item/aurorakan.png
 */
public class AurorakanRenderer extends GeoItemRenderer<AurorakanItem> {
    public AurorakanRenderer() {
        super(new DefaultedItemGeoModel<>(new ResourceLocation(KenseiMod.MODID, "aurorakan")));
    }
}
