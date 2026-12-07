package net.samplecraft.superwars.registry;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.entity.CannonEntity;
import net.samplecraft.superwars.entity.ShadowCloneEntity;
import net.samplecraft.superwars.entity.TrainingDummyEntity;

/** Registers custom entities used by Superwars. */
public class SuperwarsEntities {

    public static EntityType<ShadowCloneEntity> SHADOW_CLONE;
    public static EntityType<CannonEntity> CANNON;
    public static EntityType<TrainingDummyEntity> TRAINING_DUMMY;

    public static void register() {
        Identifier tdId = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "training_dummy");
        TRAINING_DUMMY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, tdId,
            EntityType.Builder.<TrainingDummyEntity>of(TrainingDummyEntity::new, MobCategory.MISC)
                .sized(0.6f, 2f)
                .build(ResourceKey.create(Registries.ENTITY_TYPE, tdId))
        );
        Identifier scId = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "shadow_clone");
        SHADOW_CLONE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, scId,
            EntityType.Builder.<ShadowCloneEntity>of(ShadowCloneEntity::new, MobCategory.MISC)
                .sized(0.6f, 1.8f)
                .build(ResourceKey.create(Registries.ENTITY_TYPE, scId))
        );
        Identifier cnId = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "cannon");
        CANNON = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, cnId,
            EntityType.Builder.<CannonEntity>of(CannonEntity::new, MobCategory.MISC)
                .sized(1f, 1f)
                .build(ResourceKey.create(Registries.ENTITY_TYPE, cnId))
        );

        // Mob entity types must have attributes registered before they are spawned.
        FabricDefaultAttributeRegistry.register(TRAINING_DUMMY, TrainingDummyEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SHADOW_CLONE, ShadowCloneEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CANNON, CannonEntity.createAttributes());
    }
}
