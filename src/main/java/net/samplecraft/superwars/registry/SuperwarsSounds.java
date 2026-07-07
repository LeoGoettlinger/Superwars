package net.samplecraft.superwars.registry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;

/** Registers custom sound events for Superwars. */
public class SuperwarsSounds {

    public static SoundEvent RASENGAN_CHARGE;
    public static SoundEvent RASENGAN_IMPACT;
    public static SoundEvent CHIDORI_CHARGE;
    public static SoundEvent CHIDORI_IMPACT;
    public static SoundEvent DOMAIN_EXPANSION_OPEN;
    public static SoundEvent DOMAIN_EXPANSION_CLOSE;
    public static SoundEvent QUIRK_ACTIVATE;
    public static SoundEvent MANA_EMPTY;
    public static SoundEvent QUEST_COMPLETE;

    public static void register() {
        RASENGAN_CHARGE       = reg("rasengan_charge");
        RASENGAN_IMPACT       = reg("rasengan_impact");
        CHIDORI_CHARGE        = reg("chidori_charge");
        CHIDORI_IMPACT        = reg("chidori_impact");
        DOMAIN_EXPANSION_OPEN = reg("domain_expansion_open");
        DOMAIN_EXPANSION_CLOSE= reg("domain_expansion_close");
        QUIRK_ACTIVATE        = reg("quirk_activate");
        MANA_EMPTY            = reg("mana_empty");
        QUEST_COMPLETE        = reg("quest_complete");
    }

    private static SoundEvent reg(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
