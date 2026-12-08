package com.kensei.registry;

import com.kensei.KenseiMod;
import com.kensei.block.ShrineAltarBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, KenseiMod.MODID);

    public static final RegistryObject<Block> SHRINE_ALTAR = BLOCKS.register("shrine_altar",
            () -> new ShrineAltarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(30.0F, 3600000.0F).lightLevel(s -> 7)));
}
