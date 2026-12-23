package com.revilodev.avarice.client.ui;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class DeckInput {
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        if (event.getScreen() instanceof DeckScreen screen && screen.mouseScrolled(event.getMouseX(), event.getMouseY(), event.getScrollDeltaX(), event.getScrollDeltaY())) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void press(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof DeckScreen screen && screen.cardInput(event.getMouseX(), event.getMouseY())
                && screen.mouseClicked(event.getMouseButtonEvent(), event.isDoubleClick())) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getScreen() instanceof DeckScreen screen && screen.holdingCard()) {
            screen.mouseReleased(event.getMouseButtonEvent()); event.setCanceled(true);
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void drag(ScreenEvent.MouseDragged.Pre event) {
        if (event.getScreen() instanceof DeckScreen screen && screen.holdingCard()) {
            screen.mouseDragged(event.getMouseButtonEvent(), event.getDragX(), event.getDragY()); event.setCanceled(true);
        }
    }
}
