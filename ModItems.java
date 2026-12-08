package com.kensei.registry;

import com.kensei.KenseiMod;
import com.kensei.entity.HeroGolemEntity;
import com.kensei.entity.KenseiEntity;
import com.kensei.item.AurorakanItem;
import com.kensei.item.JournalItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, KenseiMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, KenseiMod.MODID);

    public static final RegistryObject<Item> KENSEI_EGG = ITEMS.register("kensei_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.KENSEI, 0xE8E0CC, 0x1A1414, new Item.Properties()));

    public static final RegistryObject<Item> GOLEM_EGG = ITEMS.register("hero_golem_spawn_egg",
            () -> new GolemEgg(ModEntities.HERO_GOLEM, 0x7A7F86, 0xB3202A, new Item.Properties()));

    /** เครื่องรางเซียนดาบ */
    public static final RegistryObject<Item> CHARM = ITEMS.register("sword_immortal_charm",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));

    public static final RegistryObject<Item> OLD_KATANA = ITEMS.register("old_katana",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SCABBARD = ITEMS.register("aurorakan_scabbard",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant()));

    public static final RegistryObject<Item> HILT = ITEMS.register("aurorakan_hilt",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant()));

    public static final RegistryObject<Item> JOURNAL = ITEMS.register("aurorakan_journal",
            () -> new JournalItem(new Item.Properties().stacksTo(1).fireResistant()));

    public static final RegistryObject<Item> AURORAKAN = ITEMS.register("aurorakan", AurorakanItem::new);

    public static final RegistryObject<Item> ALTAR_ITEM = ITEMS.register("shrine_altar",
            () -> new BlockItem(ModBlocks.SHRINE_ALTAR.get(), new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("kensei",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.kensei"))
                    .icon(() -> new ItemStack(AURORAKAN.get()))
                    .displayItems((params, out) -> ITEMS.getEntries().forEach(e -> out.accept(e.get())))
                    .build());

    /** Spawn egg that also assigns the nearest freshly spawned golem to the player. */
    public static class GolemEgg extends ForgeSpawnEggItem {
        public GolemEgg(Supplier<? extends EntityType<? extends Mob>> type, int bg, int hl, Properties p) {
            super(type, bg, hl, p);
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            InteractionResult r = super.useOn(ctx);
            if (!ctx.getLevel().isClientSide && ctx.getPlayer() != null) {
                AABB box = new AABB(ctx.getClickedPos()).inflate(4);
                for (HeroGolemEntity g : ctx.getLevel().getEntitiesOfClass(HeroGolemEntity.class, box,
                        x -> x.getOwnerId() == null && x.tickCount < 5)) {
                    g.setOwnerId(ctx.getPlayer().getUUID());
                }
            }
            return r;
        }
    }
}
