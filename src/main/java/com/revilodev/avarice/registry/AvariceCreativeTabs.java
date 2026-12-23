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
                    .displayItems((parameters, output) -> AvariceItems.ITEMS.getEntries().stream()
                            .filter(entry -> !(entry.get() instanceof net.minecraft.world.item.BlockItem) && !isGear(entry.getId().getPath()) || functional(entry.getId().getPath()))
                            .sorted(java.util.Comparator.comparing(entry -> group(entry.getId().getPath()) + entry.getId().getPath()))
                            .forEach(entry -> output.accept(entry.get())))
                    .build()
    );
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ARMOR_AND_GEAR = TABS.register(
            "armor_and_gear",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.avarice.armor_and_gear"))
                    .icon(() -> new ItemStack(AvariceItems.KNIGHT_HELMET.get()))
                    .displayItems((parameters, output) -> AvariceItems.ITEMS.getEntries().stream()
                            .filter(entry -> isGear(entry.getId().getPath()))
                            .sorted(java.util.Comparator.comparing(entry -> entry.getId().getPath()))
                            .forEach(entry -> output.accept(entry.get())))
                    .build()
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BLOCKS = TABS.register("blocks",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.avarice.blocks"))
                    .icon(() -> new ItemStack(AvariceItems.BOOKSHELF.get()))
                    .displayItems((parameters, output) -> AvariceItems.ITEMS.getEntries().stream()
                            .filter(entry -> entry.get() instanceof net.minecraft.world.item.BlockItem)
                            .filter(entry -> !functional(entry.getId().getPath()) && !java.util.Set.of("room_controller", "mini_controller", "room_marker", "dungeon_space").contains(entry.getId().getPath()))
                            .sorted(java.util.Comparator.comparing(entry -> entry.getId().getPath()))
                            .forEach(entry -> output.accept(entry.get())))
                    .build());

    private static String group(String path) {
        if (functional(path)) return "0";
        if (path.contains("pouch") || path.contains("apple") || path.contains("compass") || path.contains("book")) return "1";
        if (path.endsWith("_ingot")) return "20";
        if (path.endsWith("_scrap")) return "21";
        if (path.contains("clump") || path.contains("chunk")) return "22";
        if (AvariceItems.LOOT.containsKey(path) || com.revilodev.avarice.shop.GatewaySellValues.unitValue(net.minecraft.resources.Identifier.parse("avarice:" + path)) > 0) return "23";
        return "3";
    }

    private static boolean functional(String path) {
        return AvariceBlocks.STATIONS.containsKey(path) || java.util.Set.of("dungeon_gateway", "dungeon_exit", "early_dungeon_exit", "next_floor", "coin_pile", "knowledge_book_block", "loot_crate", "stash", "archive", "daylight_generator", "sacrifice_altar", "summoning_altar").contains(path);
    }
    private static boolean isGear(String path) {
        return path.endsWith("_helmet") || path.endsWith("_chestplate") || path.endsWith("_leggings") || path.endsWith("_boots") || path.endsWith("_battleaxe") || path.endsWith("_sword") || path.endsWith("_paxel") || path.endsWith("_magnet");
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
