package com.revilodev.avarice.registry;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.flag.FeatureFlags;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;

public final class AvariceMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Avarice.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<com.revilodev.avarice.dungeon.SummonMenu>> SUMMON = MENUS.register("summon", () -> IMenuTypeExtension.create(com.revilodev.avarice.dungeon.SummonMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<com.revilodev.avarice.workshop.StationMenu>> STATION = MENUS.register("station", () -> IMenuTypeExtension.create(com.revilodev.avarice.workshop.StationMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<AvariceInventoryMenu>> INVENTORY = MENUS.register("inventory", () -> new MenuType<>(AvariceInventoryMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<com.revilodev.avarice.stash.StashMenu>> STASH =
            MENUS.register("stash", () -> new MenuType<>(com.revilodev.avarice.stash.StashMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<com.revilodev.avarice.knowledge.ArchiveMenu>> ARCHIVE =
            MENUS.register("archive", () -> new MenuType<>(com.revilodev.avarice.knowledge.ArchiveMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<com.revilodev.avarice.dungeon.DungeonWaveMenu>> DUNGEON_WAVE =
            MENUS.register("dungeon_wave", () -> IMenuTypeExtension.create(com.revilodev.avarice.dungeon.DungeonWaveMenu.clientFactory()));

    public static final DeferredHolder<MenuType<?>, MenuType<com.revilodev.avarice.dungeon.DeckMenu>> DECK = MENUS.register("deck", () -> IMenuTypeExtension.create(com.revilodev.avarice.dungeon.DeckMenu::new));
    private AvariceMenus() { }
}
