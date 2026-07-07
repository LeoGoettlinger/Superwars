package net.samplecraft.superwars.effect;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;

/**
 * Registers custom status effects unique to Superwars.
 *
 * Effects:
 *
 *  • MANA_SHIELD   (beneficial) — Absorbs a portion of incoming ability damage.
 *                                  Applied by Yaoyorozu Insulator Suit, Aizawa passive.
 *
 *  • QUIRK_BURN    (harmful)    — Deals 0.5 hearts/s fire damage unaffected by armour.
 *                                  Applied by fire Quirks (Todoroki fire, Blaze Shoot).
 *
 *  • ADRENALINE    (beneficial) — Briefly increases speed and attack by 30% for 3s.
 *                                  Applied when HP drops below 2 hearts (near-death).
 *
 *  • OVERCHARGE    (harmful)    — Applied during Kaminari's Whacky Mode. Prevents ability use.
 *
 *  • BRAINWASHED   (harmful)    — Prevents Quirk/UA activation. Applied by Shinsou.
 */
public class SuperwarsEffectRegistry {

    public static MobEffect MANA_SHIELD;
    public static MobEffect QUIRK_BURN;
    public static MobEffect ADRENALINE;
    public static MobEffect OVERCHARGE;
    public static MobEffect BRAINWASHED;

    public static void register() {
        MANA_SHIELD = reg("mana_shield",   new ManaShieldEffect());
        QUIRK_BURN  = reg("quirk_burn",    new QuirkBurnEffect());
        ADRENALINE  = reg("adrenaline",    new AdrenalineEffect());
        OVERCHARGE  = reg("overcharge",    new OverchargeEffect());
        BRAINWASHED = reg("brainwashed",   new BrainwashedEffect());

        SuperwarsMain.LOGGER.info("[Superwars] {} custom status effects registered.", 5);
    }

    private static MobEffect reg(String name, MobEffect effect) {
        return Registry.register(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, name), effect);
    }

    // ── Effect implementations ────────────────────────────────────────────

    /** Mana Shield — absorbs 20% of incoming damage per amplifier level. */
    public static class ManaShieldEffect extends MobEffect {
        public ManaShieldEffect() {
            super(MobEffectCategory.BENEFICIAL, 0x4499FF);
        }
    }

    /**
     * Quirk Burn — fire DoT unaffected by armour.
     * Does 0.5 hearts/s (1 damage/s) per amplifier.
     */
    public static class QuirkBurnEffect extends MobEffect {
        public QuirkBurnEffect() {
            super(MobEffectCategory.HARMFUL, 0xFF4400);
        }

        @Override
        public boolean applyEffectTick(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity entity, int amplifier) {
            if (!entity.level().isClientSide()) {
                entity.hurt(entity.level().damageSources().campfire(), (amplifier + 1) * 1.0f);
            }
            return true;
        }

        @Override
        
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            // Apply every 20 ticks (1 second)
            int interval = Math.max(1, 20 >> amplifier);
            return duration % interval == 0;
        }
    }

    /**
     * Adrenaline — +30% speed and attack, triggered near death.
     * Only activates once per life (handled externally via mixin).
     */
    public static class AdrenalineEffect extends MobEffect {
        public AdrenalineEffect() {
            super(MobEffectCategory.BENEFICIAL, 0xFFAA00);
            addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "adrenaline_speed"),
                0.30,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
            );
            addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "adrenaline_attack"),
                0.30,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
            );
        }
    }

    /**
     * Overcharge — Kaminari's Whacky Mode.
     * Prevents ability activation. Displayed with a "stunned" icon.
     */
    public static class OverchargeEffect extends MobEffect {
        public OverchargeEffect() {
            super(MobEffectCategory.HARMFUL, 0xFFFF00);
        }
    }

    /**
     * Brainwashed — Shinsou's effect.
     * Prevents Quirk and UA activation. Displayed with a glazed-eye icon.
     */
    public static class BrainwashedEffect extends MobEffect {
        public BrainwashedEffect() {
            super(MobEffectCategory.HARMFUL, 0x8800AA);
        }
    }
}
