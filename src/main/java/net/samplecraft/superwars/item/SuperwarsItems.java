package net.samplecraft.superwars.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;

/**
 * Registers all Superwars custom items:
 *
 * • Quirk Crystal     — Drops from mobs. Right-click to re-roll your Quirk.
 * • Magic Point Scroll — Consumable. Grants 25 MP on use.
 * • Ability Tome       — Rare item. Grants a random Universal Ability upgrade.
 * • Training Token     — Spawns a Training Dummy entity.
 * • Mana Potion        — Instantly restores 50 Mana.
 * • Duel Gauntlet      — Right-click a player to instantly challenge them.
 */
public class SuperwarsItems {

    public static Item QUIRK_CRYSTAL;
    public static Item MAGIC_POINT_SCROLL;
    public static Item ABILITY_TOME;
    public static Item TRAINING_TOKEN;
    public static Item MANA_POTION;
    public static Item DUEL_GAUNTLET;


    public static void register() {
        QUIRK_CRYSTAL      = reg("quirk_crystal", new QuirkCrystalItem(properties("quirk_crystal", 1)));
        MAGIC_POINT_SCROLL = reg("magic_point_scroll", new MagicPointScrollItem(properties("magic_point_scroll", 16)));
        ABILITY_TOME       = reg("ability_tome", new AbilityTomeItem(properties("ability_tome", 1)));
        TRAINING_TOKEN     = reg("training_token", new TrainingTokenItem(properties("training_token", 16)));
        MANA_POTION        = reg("mana_potion", new ManaPotionItem(properties("mana_potion", 16)));
        DUEL_GAUNTLET      = reg("duel_gauntlet", new DuelGauntletItem(properties("duel_gauntlet", 1)));

        // Creative tab registration skipped for MC 26.1 compatibility
    }

    private static Item.Properties properties(String name, int maxStackSize) {
        Identifier id = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, name);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
        return new Item.Properties().setId(itemKey).stacksTo(maxStackSize);
    }

    private static Item reg(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, name), item);
    }
}
