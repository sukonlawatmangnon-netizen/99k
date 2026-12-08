package com.kensei.item;

import com.kensei.client.AurorakanRenderer;
import com.kensei.entity.AllyChickenEntity;
import com.kensei.entity.SlashWaveEntity;
import com.kensei.registry.ModEntities;
import com.kensei.registry.ModItems;
import com.kensei.registry.ModSounds;
import com.kensei.util.KenseiUtil;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * อรุณขาน. Unbreakable, 120 damage, fast. In hand: Speed II, Regen II, Resistance I,
 * 25% dodge, no fall damage, double jump (see CommonEvents / ClientEvents).
 * GeckoLib item: geo model + "unseal" animation (blood flows over the blade).
 */
public class AurorakanItem extends SwordItem implements GeoItem {
    private static final Tier TIER = new Tier() {
        @Override public int getUses() { return 0; }
        @Override public float getSpeed() { return 8.0F; }
        @Override public float getAttackDamageBonus() { return 0.0F; }
        @Override public int getLevel() { return 4; }
        @Override public int getEnchantmentValue() { return 25; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    };

    private static final RawAnimation SEALED = RawAnimation.begin().thenLoop("animation.aurorakan.sealed_idle");
    private static final RawAnimation UNSEALED = RawAnimation.begin()
            .then("animation.aurorakan.unseal", Animation.LoopType.PLAY_ONCE)
            .thenLoop("animation.aurorakan.unsealed_idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public AurorakanItem() {
        // 1 (base) + 119 = 120 damage; 4.0 - 1.0 = 3.0 attack speed (vanilla swords: 1.6)
        super(TIER, 119, -1.0F, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    // ---------- cached display stacks (Kensei beak / spirit / shadow) ----------
    private static ItemStack sealedStack, unsealedStack;

    public static ItemStack display(boolean unsealed) {
        if (unsealed) {
            if (unsealedStack == null) {
                unsealedStack = new ItemStack(ModItems.AURORAKAN.get());
                unsealedStack.getOrCreateTag().putBoolean("Unsealed", true);
            }
            return unsealedStack;
        }
        if (sealedStack == null) sealedStack = new ItemStack(ModItems.AURORAKAN.get());
        return sealedStack;
    }

    // ---------- unbreakable ----------
    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public int getMaxDamage(ItemStack stack) { return 0; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack o, ItemStack n, boolean slot) {
        return slot || o.getItem() != n.getItem();
    }

    // ---------- unseal ----------
    public static void unseal(ServerPlayer p, ItemStack s) {
        CompoundTag t = s.getOrCreateTag();
        boolean was = t.getBoolean("Unsealed");
        t.putBoolean("Unsealed", true);
        t.putLong("UnsealUntil", p.level().getGameTime() + 200);
        if (!was) {
            KenseiUtil.sound(p, ModSounds.UNSEAL.get(), 1F, 1F);
            KenseiUtil.fx(p.level(), "unseal_mist", p.getX(), p.getY() + 0.2, p.getZ(), 0F, 0F, 1F, true);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide || !(entity instanceof Player p)) return;
        CompoundTag t = stack.getTag();
        if (t != null && t.getBoolean("Unsealed") && level.getGameTime() > t.getLong("UnsealUntil")) {
            t.remove("Unsealed");
            t.remove("UnsealUntil");
        }
        boolean held = selected || p.getOffhandItem() == stack;
        if (held && p.tickCount % 10 == 0) {
            effect(p, MobEffects.MOVEMENT_SPEED, 1);          // Speed II
            effect(p, MobEffects.REGENERATION, 1);            // Regeneration II
            effect(p, MobEffects.DAMAGE_RESISTANCE, 0);       // Resistance I
        }
    }

    private static void effect(Player p, MobEffect e, int amp) {
        p.addEffect(new MobEffectInstance(e, 40, amp, true, false, true));
    }

    // ---------- right click: aurora wave / master spirit ----------
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            long now = level.getGameTime();
            CompoundTag d = KenseiUtil.pdata(sp);
            if (!player.isShiftKeyDown()) {
                if (now < d.getLong("waveCd")) {
                    sp.displayClientMessage(Component.literal("คลื่นอรุณ: คูลดาวน์ " + ((d.getLong("waveCd") - now) / 20 + 1) + " วิ"), true);
                } else {
                    d.putLong("waveCd", now + 100);   // 5 s
                    waveSkill(sp, sl, s);
                }
            } else {
                if (now < d.getLong("spiritCd")) {
                    sp.displayClientMessage(Component.literal("วิญญาณอาจารย์: คูลดาวน์ " + ((d.getLong("spiritCd") - now) / 20 + 1) + " วิ"), true);
                } else {
                    d.putLong("spiritCd", now + 1800); // 90 s
                    spiritSkill(sp, sl, s);
                }
            }
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    private static void waveSkill(ServerPlayer p, ServerLevel sl, ItemStack s) {
        unseal(p, s);
        Vec3 look = p.getLookAngle();
        Vec3 eye = p.getEyePosition();
        SlashWaveEntity w = SlashWaveEntity.create(sl, p, 150F, look, true, 1.5F, 0F, false, 30, 1.1);
        w.setPos(eye.add(look.scale(0.9)));
        sl.addFreshEntity(w);
        KenseiUtil.sound(p, ModSounds.AURORA_WAVE.get(), 1.2F, 1F);
        KenseiUtil.fx(sl, "aurora_wave_cast", eye.x, eye.y - 0.3, eye.z, p.getYRot(), p.getXRot(), 1F, true);
    }

    private static void spiritSkill(ServerPlayer p, ServerLevel sl, ItemStack s) {
        unseal(p, s);
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        AllyChickenEntity sp = new AllyChickenEntity(ModEntities.SPIRIT.get(), sl);
        sp.moveTo(p.getX() + look.x * 2, p.getY(), p.getZ() + look.z * 2, p.getYRot(), 0F);
        sp.setMaster(p);
        sl.addFreshEntity(sp);
        KenseiUtil.sound(p, ModSounds.SPIRIT_CALL.get(), 1.2F, 1F);
        KenseiUtil.fx(sl, "spirit_summon", sp.getX(), sp.getY() + 0.1, sp.getZ(), 0F, 0F, 1F, true);
    }

    // ---------- GeckoLib ----------
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5, state -> {
            ItemStack st = state.getData(DataTickets.ITEMSTACK);
            boolean un = st != null && st.hasTag() && st.getTag().getBoolean("Unsealed");
            return state.setAndContinue(un ? UNSEALED : SEALED);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private AurorakanRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new AurorakanRenderer();
                return renderer;
            }
        });
    }
}
