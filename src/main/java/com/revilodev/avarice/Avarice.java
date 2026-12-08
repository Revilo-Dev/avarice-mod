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

    private static void stackSizes(net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) {
        var maxStack = net.minecraft.core.component.DataComponents.MAX_STACK_SIZE;
        var durability = net.minecraft.core.component.DataComponents.MAX_DAMAGE;
        event.modifyMatching((item, components) -> item != net.minecraft.world.item.Items.AIR
                        && !(item instanceof com.revilodev.avarice.item.Pouch) && components.get(durability) == null,
                (builder, context, item) -> builder.set(maxStack,
                        item instanceof net.minecraft.world.item.PotionItem
                                || item instanceof net.minecraft.world.item.ThrowablePotionItem ? 16 : 99));
    }

    public Avarice(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(AvariceDataGenerators::gatherData);
        modEventBus.addListener(AvariceCreativeTabs::buildOperatorItems);
        modEventBus.addListener(Network::register);
        modEventBus.addListener(Avarice::stackSizes);
        AvariceDataComponents.COMPONENTS.register(modEventBus);
        AvariceBlocks.BLOCKS.register(modEventBus);
        com.revilodev.avarice.registry.AvariceBlockEntities.TYPES.register(modEventBus);
        AvariceItems.ITEMS.register(modEventBus);
        AvariceMenus.MENUS.register(modEventBus);
        AvariceParticles.PARTICLES.register(modEventBus);
        registerClientParticles(modEventBus);
        AvariceCreativeTabs.TABS.register(modEventBus);
        UiConfigStore.initialize();
        Values.initialize();
        ItemDefs.initialize();
        AvariceReloads.initialize();
    }

    private static void registerClientParticles(IEventBus modEventBus) {
        if (!net.neoforged.fml.loading.FMLEnvironment.getDist().isClient()) return;
        try {
            Class.forName("com.revilodev.avarice.client.CoinParticleClient")
                    .getMethod("register", IEventBus.class).invoke(null, modEventBus);
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("Could not register coin particle provider", exception);
        }
    }
}
