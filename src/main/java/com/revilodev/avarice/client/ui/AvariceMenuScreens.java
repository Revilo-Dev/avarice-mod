package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.registry.AvariceMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;

@EventBusSubscriber(modid = Avarice.MODID, value = Dist.CLIENT)
public final class AvariceMenuScreens {
    private AvariceMenuScreens() { }
    @SubscribeEvent public static void summon(RegisterMenuScreensEvent event) { event.register(AvariceMenus.SUMMON.get(), SummonScreen::new); }
    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) { event.register(AvariceMenus.STATION.get(), StationScreen::new); event.register(AvariceMenus.INVENTORY.get(), InventoryOverrideScreen::new); event.register(AvariceMenus.STASH.get(), StashScreen::new); event.register(AvariceMenus.ARCHIVE.get(), ArchiveScreen::new); event.register(AvariceMenus.DUNGEON_WAVE.get(), DungeonWaveScreen::new); event.register(AvariceMenus.DECK.get(), DeckScreen::new); }
    @SubscribeEvent public static void registerTooltips(RegisterClientTooltipComponentFactoriesEvent event) { event.register(com.revilodev.avarice.item.PouchTooltip.class, PouchTooltipRenderer::new); }
}
