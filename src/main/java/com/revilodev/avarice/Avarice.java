package com.revilodev.avarice;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;

import com.revilodev.avarice.core.config.UiConfigStore;
import com.revilodev.avarice.core.reload.AvariceReloads;
import com.revilodev.avarice.devtools.values.Values;
import com.revilodev.avarice.devtools.items.ItemDefs;
import com.revilodev.avarice.registry.AvariceDataComponents;
import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.registry.AvariceCreativeTabs;
import com.revilodev.avarice.registry.AvariceItems;
import com.revilodev.avarice.registry.AvariceMenus;
import com.revilodev.avarice.registry.AvariceParticles;
import com.revilodev.avarice.datagen.AvariceDataGenerators;
import com.revilodev.avarice.network.Network;

@Mod(Avarice.MODID)
public class Avarice {
    public static final String MODID = "avarice";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static void itemRarities(net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) {
        event.modifyMatching((item, components) -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft"),
                (builder, context, item) -> builder.set(net.minecraft.core.component.DataComponents.RARITY,
                        switch (com.revilodev.avarice.loot.LootRarity.vanilla(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item))) {
                            case UNCOMMON -> net.minecraft.world.item.Rarity.UNCOMMON;
                            case RARE -> net.minecraft.world.item.Rarity.RARE;
                            default -> net.minecraft.world.item.Rarity.COMMON;
                        }));
    }

    private static void stackSizes(net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) {
        var maxStack = net.minecraft.core.component.DataComponents.MAX_STACK_SIZE;
        var durability = net.minecraft.core.component.DataComponents.MAX_DAMAGE;
        event.modifyMatching((item, components) -> item != net.minecraft.world.item.Items.AIR
                        && !(item instanceof net.revilodev.runic.item.custom.RuneItem)
                        && !(item instanceof com.revilodev.avarice.item.Pouch)
                        && item != AvariceItems.HUNTERS_COMPASS.get() && components.get(durability) == null,
                (builder, context, item) -> builder.set(maxStack,
                        item instanceof net.minecraft.world.item.PotionItem
                                || item instanceof net.minecraft.world.item.ThrowablePotionItem ? 16 : 99));
    }

    public Avarice(IEventBus modEventBus, ModContainer modContainer) {
        if (Boolean.getBoolean("avarice.runicChecks")) com.revilodev.avarice.runic.GearChecks.register(modEventBus);
        modEventBus.addListener(AvariceDataGenerators::gatherData);
        modEventBus.addListener(AvariceCreativeTabs::buildOperatorItems);
        com.revilodev.avarice.devtools.Debug.logging(false);
        modEventBus.addListener(Network::register);
        modEventBus.addListener(Avarice::stackSizes);
        modEventBus.addListener(Avarice::itemRarities);
        AvariceDataComponents.COMPONENTS.register(modEventBus);
        AvariceBlocks.BLOCKS.register(modEventBus);
        com.revilodev.avarice.registry.AvariceBlockEntities.TYPES.register(modEventBus);
        AvariceItems.ITEMS.register(modEventBus);
        AvariceMenus.MENUS.register(modEventBus);
        AvariceParticles.PARTICLES.register(modEventBus);
        AvariceCreativeTabs.TABS.register(modEventBus);
        UiConfigStore.initialize();
        Values.initialize();
        ItemDefs.initialize();
        AvariceReloads.initialize();
    }

}
