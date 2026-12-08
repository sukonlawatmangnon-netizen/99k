package com.kensei;

import com.kensei.client.ClientSetup;
import com.kensei.event.CommonEvents;
import com.kensei.net.ModNet;
import com.kensei.registry.ModBlocks;
import com.kensei.registry.ModEntities;
import com.kensei.registry.ModItems;
import com.kensei.registry.ModSounds;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(KenseiMod.MODID)
public class KenseiMod {
    public static final String MODID = "kensei";

    public KenseiMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        ModItems.TABS.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModSounds.SOUNDS.register(bus);

        bus.addListener(ModEntities::registerAttributes);
        bus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(new CommonEvents());

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSetup.init(bus));
    }

    private void commonSetup(FMLCommonSetupEvent e) {
        e.enqueueWork(ModNet::init);
    }
}
