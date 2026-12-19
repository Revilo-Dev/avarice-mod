package com.revilodev.avarice.combat;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

@EventBusSubscriber(modid = "avarice")
public final class Elites extends SimplePreparableReloadListener<Double> {
    private static volatile double chance = .05;
    @SubscribeEvent public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("avarice:elites"), new Elites());
    }
    @Override protected Double prepare(ResourceManager resources, ProfilerFiller profiler) {
        try (var reader = resources.getResourceOrThrow(Identifier.parse("avarice:combat/elites.json")).openAsReader()) {
            return Codec.doubleRange(0, 1).parse(com.mojang.serialization.JsonOps.INSTANCE,
                    com.google.gson.JsonParser.parseReader(reader).getAsJsonObject().get("chance")).getOrThrow();
        } catch (Exception error) {
            com.revilodev.avarice.Avarice.LOGGER.error("combat/elites.json rejected keeping previous chance {}", error.getMessage());
            return chance;
        }
    }
    @Override protected void apply(Double value, ResourceManager resources, ProfilerFiller profiler) { chance = value; }
    public static double chance(double bonus) { return Math.clamp(chance + bonus, 0, 1); }
    public static void apply(Mob mob) {
        if (mob.entityTags().contains("avarice_elite")) return;
        mob.addTag("avarice_elite");
        var scale = mob.getAttribute(Attributes.SCALE);
        if (scale != null) scale.addPermanentModifier(new AttributeModifier(Identifier.parse("avarice:elite_scale"), .15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setCustomName(Component.literal("Elite ").append(mob.getType().getDescription()).withStyle(style -> style.withColor(0x880D18).withInsertion("avarice:elite")));
        mob.setCustomNameVisible(true);
    }
}
