package scp682;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class Scp682Mod implements ModInitializer {
    public static EntityType<Scp682Entity> SCP682;
    public static Item CAGE;
    public static Item FILLED_CAGE;
    public static SoundEvent ROAR;

    public static Identifier id(String path) {
        return Identifier.of("scp682", path);
    }

    @Override
    public void onInitialize() {
        RegistryKey<EntityType<?>> entityKey = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("scp682"));
        SCP682 = Registry.register(Registries.ENTITY_TYPE, entityKey,
                EntityType.Builder.<Scp682Entity>create(Scp682Entity::new, SpawnGroup.MISC)
                        .dimensions(1.9f, 1.8f).eyeHeight(1.2f).maxTrackingRange(10).makeFireImmune()
                        .build(entityKey));
        FabricDefaultAttributeRegistry.register(SCP682, Scp682Entity.createAttributes());

        RegistryKey<Item> cageKey = RegistryKey.of(RegistryKeys.ITEM, id("cage"));
        CAGE = Registry.register(Registries.ITEM, cageKey, new CageItem(
                new Item.Settings().registryKey(cageKey).useItemPrefixedTranslationKey().maxCount(16)));
        RegistryKey<Item> filledKey = RegistryKey.of(RegistryKeys.ITEM, id("filled_cage"));
        FILLED_CAGE = Registry.register(Registries.ITEM, filledKey, new FilledCageItem(
                new Item.Settings().registryKey(filledKey).useItemPrefixedTranslationKey().maxCount(1).fireproof()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(CAGE));

        ROAR = Registry.register(Registries.SOUND_EVENT, id("roar"), SoundEvent.of(id("roar")));
        ServerTickEvents.END_SERVER_TICK.register(Containment::tick);

        // ловим клик раньше игры, чтобы она не очистила слот с заполненной клеткой
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!(entity instanceof Scp682Entity scp) || !player.getStackInHand(hand).isOf(CAGE)
                    || player.isSpectator()) {
                return ActionResult.PASS;
            }
            if (!world.isClient) Containment.capture(scp, player, hand);
            return ActionResult.SUCCESS;
        });
    }
}
