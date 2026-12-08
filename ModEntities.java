package com.kensei.registry;

import com.kensei.KenseiMod;
import com.kensei.entity.AllyChickenEntity;
import com.kensei.entity.AncestorShadowEntity;
import com.kensei.entity.HeroGolemEntity;
import com.kensei.entity.KenseiEntity;
import com.kensei.entity.SlashWaveEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, KenseiMod.MODID);

    // Same hitbox as a vanilla chicken (0.4 x 0.7)
    public static final RegistryObject<EntityType<KenseiEntity>> KENSEI = ENTITIES.register("kensei",
            () -> EntityType.Builder.<KenseiEntity>of(KenseiEntity::new, MobCategory.CREATURE)
                    .sized(0.4F, 0.7F).clientTrackingRange(10).build("kensei"));

    public static final RegistryObject<EntityType<AllyChickenEntity>> DISCIPLE = ENTITIES.register("disciple",
            () -> EntityType.Builder.<AllyChickenEntity>of(AllyChickenEntity::new, MobCategory.MISC)
                    .sized(0.4F, 0.7F).clientTrackingRange(10).build("disciple"));

    public static final RegistryObject<EntityType<AllyChickenEntity>> SPIRIT = ENTITIES.register("master_spirit",
            () -> EntityType.Builder.<AllyChickenEntity>of(AllyChickenEntity::new, MobCategory.MISC)
                    .sized(0.4F, 0.7F).clientTrackingRange(10).build("master_spirit"));

    public static final RegistryObject<EntityType<AncestorShadowEntity>> ANCESTOR_SHADOW = ENTITIES.register("ancestor_shadow",
            () -> EntityType.Builder.<AncestorShadowEntity>of(AncestorShadowEntity::new, MobCategory.MONSTER)
                    .sized(0.4F, 0.7F).clientTrackingRange(10).build("ancestor_shadow"));

    public static final RegistryObject<EntityType<HeroGolemEntity>> HERO_GOLEM = ENTITIES.register("hero_golem",
            () -> EntityType.Builder.<HeroGolemEntity>of(HeroGolemEntity::new, MobCategory.MISC)
                    .sized(1.4F, 2.7F).clientTrackingRange(10).build("hero_golem"));

    public static final RegistryObject<EntityType<SlashWaveEntity>> SLASH_WAVE = ENTITIES.register("slash_wave",
            () -> EntityType.Builder.<SlashWaveEntity>of(SlashWaveEntity::new, MobCategory.MISC)
                    .sized(1.4F, 0.8F).noSave().fireImmune().clientTrackingRange(10).updateInterval(1).build("slash_wave"));

    private static AttributeSupplier.Builder chicken(double hp, double dmg, double speed) {
        return Chicken.createAttributes()
                .add(Attributes.MAX_HEALTH, hp)
                .add(Attributes.ATTACK_DAMAGE, dmg)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    public static void registerAttributes(EntityAttributeCreationEvent e) {
        e.put(KENSEI.get(), chicken(500, 35, 0.34).build());
        e.put(DISCIPLE.get(), chicken(60, 12, 0.36).build());
        e.put(SPIRIT.get(), chicken(1000, 100, 0.42).build());
        e.put(ANCESTOR_SHADOW.get(), chicken(800, 20, 0.30).build());
        e.put(HERO_GOLEM.get(), IronGolem.createAttributes()
                .add(Attributes.MAX_HEALTH, 1000)
                .add(Attributes.ATTACK_DAMAGE, 80)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 40.0).build());
    }
}
