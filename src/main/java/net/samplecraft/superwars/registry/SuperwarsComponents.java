package net.samplecraft.superwars.registry;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;

/**
 * SuperwarsComponents — registers persistent player data attachments.
 *
 * Uses Fabric's built-in AttachmentRegistry (fabric-data-attachment-api-v1),
 * which is included in Fabric API 0.119.0+ with no extra dependency needed.
 *
 * This uses Fabric's attachment system directly and does not require
 * Cardinal Components API (CCA).
 *
 * Attachments are automatically serialised to NBT and survive server restarts.
 * They are copied on player respawn by default.
 */
public class SuperwarsComponents {

    /** Mana state attachment — current/max mana, regen rate, upgrade levels. */
    public static AttachmentType<ManaComponent> MANA;

    /** Quirk state attachment — quirk ID, level, sub-abilities, MP, cooldowns. */
    public static AttachmentType<QuirkComponent> QUIRK;

    public static void register() {
        MANA = AttachmentRegistry.<ManaComponent>builder()
            .persistent(ManaComponent.CODEC)
            .copyOnDeath()
            .buildAndRegister(Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "mana"));

        QUIRK = AttachmentRegistry.<QuirkComponent>builder()
            .persistent(QuirkComponent.CODEC)
            .copyOnDeath()
            .buildAndRegister(Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "quirk"));

        SuperwarsMain.LOGGER.info("[Superwars] Attachment types registered (Fabric AttachmentRegistry).");
    }

    /** Get Mana component from a player. Creates default if absent. */
    public static ManaComponent getMana(Player player) {
        return player.getAttachedOrCreate(MANA, () -> new ManaComponent(player));
    }

    /** Get Quirk component from a player. Creates default if absent. */
    public static QuirkComponent getQuirk(Player player) {
        return player.getAttachedOrCreate(QUIRK, QuirkComponent::new);
    }
}
