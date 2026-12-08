package com.kensei.registry;

import com.kensei.KenseiMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Every skill has its own sound event. sounds.json currently redirects each one to a
 * vanilla sound ("type":"event") as a placeholder; replace with your own .ogg later.
 */
public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, KenseiMod.MODID);

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(KenseiMod.MODID, name)));
    }

    public static final RegistryObject<SoundEvent> SLASH1 = reg("slash1");
    public static final RegistryObject<SoundEvent> SLASH2 = reg("slash2");
    public static final RegistryObject<SoundEvent> SLASH3 = reg("slash3");
    public static final RegistryObject<SoundEvent> SHADOW_STEP = reg("shadow_step");
    public static final RegistryObject<SoundEvent> COUNTER = reg("counter");
    public static final RegistryObject<SoundEvent> AIR_STEP = reg("air_step");
    public static final RegistryObject<SoundEvent> CRESCENT = reg("crescent");
    public static final RegistryObject<SoundEvent> STORM = reg("storm");
    public static final RegistryObject<SoundEvent> IAI = reg("iai");
    public static final RegistryObject<SoundEvent> SUMMON = reg("summon");
    public static final RegistryObject<SoundEvent> FORMATION = reg("formation");
    public static final RegistryObject<SoundEvent> ULTIMATE = reg("ultimate");
    public static final RegistryObject<SoundEvent> ROAR = reg("roar");
    public static final RegistryObject<SoundEvent> DAWN = reg("dawn");
    public static final RegistryObject<SoundEvent> UNSEAL = reg("unseal");
    public static final RegistryObject<SoundEvent> AURORA_WAVE = reg("aurora_wave");
    public static final RegistryObject<SoundEvent> SPIRIT_CALL = reg("spirit_call");
    public static final RegistryObject<SoundEvent> PET = reg("pet");
    public static final RegistryObject<SoundEvent> CHARM = reg("charm");
    public static final RegistryObject<SoundEvent> DEATH_MUSIC = reg("death_music");
    public static final RegistryObject<SoundEvent> DEATH_WAVE = reg("death_wave");
    public static final RegistryObject<SoundEvent> GOLEM_ROAR = reg("golem_roar");
    public static final RegistryObject<SoundEvent> GOLEM_SLAM = reg("golem_slam");
    public static final RegistryObject<SoundEvent> GOLEM_EXPLODE = reg("golem_explode");
    public static final RegistryObject<SoundEvent> GOLEM_THROW = reg("golem_throw");
}
