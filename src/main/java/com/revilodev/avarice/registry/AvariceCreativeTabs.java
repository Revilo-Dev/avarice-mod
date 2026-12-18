package com.revilodev.avarice.registry;

import com.revilodev.avarice.Avarice;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

public final class AvariceCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Avarice.MODID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> AVARICE = TABS.register(
            "avarice",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.avarice"))
                    .icon(() -> new ItemStack(AvariceItems.DUNGEON_GATEWAY.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(AvariceItems.DUNGEON_GATEWAY.get());
                        output.accept(AvariceItems.DUNGEON_EXIT.get());
                        output.accept(AvariceItems.NEXT_FLOOR.get());
                        output.accept(AvariceItems.COIN_PILE.get());
                        output.accept(AvariceItems.KNOWLEDGE_BOOK_BLOCK.get());
                        output.accept(AvariceItems.LOOT_CRATE.get());
                        output.accept(AvariceItems.STASH.get());
                        output.accept(AvariceItems.ARCHIVE.get());
                        output.accept(AvariceItems.DAYLIGHT.get());
                        output.accept(AvariceItems.SACRIFICE.get());
                        output.accept(AvariceItems.HUNTERS_COMPASS.get());
                        output.accept(AvariceItems.TEST_CRAFTER.get());
                        output.accept(AvariceItems.POUCH.get());
                        output.accept(AvariceItems.POUCH_8.get());
                        output.accept(AvariceItems.POUCH_16.get());
                        output.accept(AvariceItems.POUCH_32.get());
                        output.accept(AvariceItems.KNOWLEDGE_BOOK.get());
                        output.accept(AvariceItems.GATEWAY_CARD.get());
                        output.accept(AvariceItems.BAIL_STONE.get());
                        output.accept(AvariceItems.COMMON_BOOSTER_PACK.get());
                        output.accept(AvariceItems.UNCOMMON_BOOSTER_PACK.get());
                        output.accept(AvariceItems.RARE_BOOSTER_PACK.get());
                        output.accept(AvariceItems.EPIC_BOOSTER_PACK.get());
                        output.accept(AvariceItems.LEGENDARY_BOOSTER_PACK.get());
                        AvariceItems.MATERIALS.forEach(item -> output.accept(item.get()));
                        AvariceItems.CONTENT.stream().filter(item -> !isGear(item.getId().getPath())).forEach(item -> output.accept(item.get()));
                    })
                    .build()
    );
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ARMOR_AND_GEAR = TABS.register(
            "armor_and_gear",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.avarice.armor_and_gear"))
                    .icon(() -> new ItemStack(AvariceItems.KNIGHT_HELMET.get()))
                    .displayItems((parameters, output) -> {
                        AvariceItems.ARMOR.forEach(item -> output.accept(item.get()));
                        AvariceItems.CONTENT.stream()
                                .filter(item -> isGear(item.getId().getPath()))
                                .forEach(item -> output.accept(item.get()));
                    })
                    .build()
    );

    private static boolean isGear(String path) {
        return path.endsWith("_sword") || path.endsWith("_paxel") || path.endsWith("_magnet");
    }

    public static void buildOperatorItems(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().equals(CreativeModeTabs.OP_BLOCKS) || !event.hasPermissions()) return;
        event.accept(AvariceItems.ROOM_CONTROLLER.get());
        event.accept(AvariceItems.MINI_CONTROLLER.get());
        event.accept(AvariceItems.ROOM_MARKER.get());
        event.accept(AvariceItems.DUNGEON_SPACE.get());
    }

    private AvariceCreativeTabs() { }
}
