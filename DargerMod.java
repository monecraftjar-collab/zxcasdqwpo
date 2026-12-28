package com.darger;

import net.fabricmc.api.ModInitializer;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class DargerMod implements ModInitializer {
    public static final String ID = "darger";

    @Override
    public void onInitialize() {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(ID, "mystery"));
        Registry.register(Registries.ITEM, key,
                new MysteryItem(new Item.Settings().registryKey(key).maxCount(1).rarity(Rarity.EPIC)));
        Net.register();
        Powers.register();
    }
}
