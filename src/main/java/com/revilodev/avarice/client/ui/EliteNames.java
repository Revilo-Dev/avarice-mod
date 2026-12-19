package com.revilodev.avarice.client.ui;

import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class EliteNames {
    @SubscribeEvent public static void name(RenderNameTagEvent.CanRender event) {
        var name = event.getEntity().getCustomName();
        if (name == null || !"avarice:elite".equals(name.getStyle().getInsertion())) return;
        double phase = (System.currentTimeMillis() % 1800) / 1800.0;
        int[] letters = name.getString().codePoints().toArray();
        var result = Component.empty();
        double sweep = phase * (letters.length + 8) - 4;
        for (int index = 0; index < letters.length; index++) {
            double distance = Math.abs(index - sweep);
            int color = distance < .6 ? 0xFF9E9E : distance < 1.6 ? 0xD43A48 : distance < 2.8 ? 0xA81828 : 0x690715;
            result.append(Component.literal(Character.toString(letters[index])).withColor(color));
        }
        event.setContent(result);
    }
}
