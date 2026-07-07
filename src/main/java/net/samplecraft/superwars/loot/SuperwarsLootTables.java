package net.samplecraft.superwars.loot;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.item.SuperwarsItems;

import java.util.Set;

/**
 * Injects Superwars items into vanilla loot tables.
 *
 * Quirk Crystal (0.5%) → All hostile mob loot tables
 * Magic Point Scroll (2%) → Dungeon, Stronghold, Nether Fortress chests
 * Ability Tome (0.1%) → End City, Ancient City chests
 * Training Token (5%) → Village chests
 * Mana Potion (3%) → Bastion Remnant chests
 */
public class SuperwarsLootTables {

    // Hostile mob pools
    private static final Set<String> HOSTILE_MOB_POOLS = Set.of(
        "minecraft:entities/zombie",
        "minecraft:entities/skeleton",
        "minecraft:entities/creeper",
        "minecraft:entities/spider",
        "minecraft:entities/enderman",
        "minecraft:entities/blaze",
        "minecraft:entities/witch",
        "minecraft:entities/drowned",
        "minecraft:entities/husk",
        "minecraft:entities/phantom",
        "minecraft:entities/pillager",
        "minecraft:entities/vindicator",
        "minecraft:entities/ravager",
        "minecraft:entities/warden",
        "minecraft:entities/elder_guardian"
    );

    // Dungeon/chest pools
    private static final Set<String> DUNGEON_CHESTS = Set.of(
        "minecraft:chests/simple_dungeon",
        "minecraft:chests/stronghold_corridor",
        "minecraft:chests/stronghold_crossing",
        "minecraft:chests/nether_bridge"
    );

    private static final Set<String> RARE_CHESTS = Set.of(
        "minecraft:chests/end_city_treasure",
        "minecraft:chests/ancient_city"
    );

    private static final Set<String> VILLAGE_CHESTS = Set.of(
        "minecraft:chests/village/village_butcher",
        "minecraft:chests/village/village_temple",
        "minecraft:chests/village/village_toolsmith"
    );

    private static final Set<String> BASTION_CHESTS = Set.of(
        "minecraft:chests/bastion_treasure",
        "minecraft:chests/bastion_bridge",
        "minecraft:chests/bastion_hoglin_stable"
    );

    public static void register() {
        LootTableEvents.MODIFY.register((key, tableBuilder, source, wrapperLookup) -> {
            String path = key.toString();

            // Quirk Crystal → hostile mobs
            if (HOSTILE_MOB_POOLS.contains(path)) {
                tableBuilder.pool(LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1f))
                    .add(LootItem.lootTableItem(SuperwarsItems.QUIRK_CRYSTAL)
                        .when(LootItemRandomChanceCondition.randomChance(0.005f)))
                    .build());
            }

            // Magic Point Scroll → dungeon chests
            if (DUNGEON_CHESTS.contains(path)) {
                tableBuilder.pool(LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1f))
                    .add(LootItem.lootTableItem(SuperwarsItems.MAGIC_POINT_SCROLL)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1f, 3f)))
                        .when(LootItemRandomChanceCondition.randomChance(0.25f)))
                    .build());
            }

            // Ability Tome → rare chests
            if (RARE_CHESTS.contains(path)) {
                tableBuilder.pool(LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1f))
                    .add(LootItem.lootTableItem(SuperwarsItems.ABILITY_TOME)
                        .when(LootItemRandomChanceCondition.randomChance(0.15f)))
                    .build());
                tableBuilder.pool(LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1f))
                    .add(LootItem.lootTableItem(SuperwarsItems.QUIRK_CRYSTAL)
                        .when(LootItemRandomChanceCondition.randomChance(0.2f)))
                    .build());
            }

            // Training Token → village chests
            if (VILLAGE_CHESTS.contains(path)) {
                tableBuilder.pool(LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1f))
                    .add(LootItem.lootTableItem(SuperwarsItems.TRAINING_TOKEN)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1f, 2f)))
                        .when(LootItemRandomChanceCondition.randomChance(0.15f)))
                    .build());
            }

            // Mana Potion → bastion chests
            if (BASTION_CHESTS.contains(path)) {
                tableBuilder.pool(LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1f))
                    .add(LootItem.lootTableItem(SuperwarsItems.MANA_POTION)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1f, 3f)))
                        .when(LootItemRandomChanceCondition.randomChance(0.3f)))
                    .build());
            }
        });

        SuperwarsMain.LOGGER.info("Superwars loot tables registered.");
    }
}
