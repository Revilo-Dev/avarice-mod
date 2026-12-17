package com.revilodev.avarice.combat;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

@EventBusSubscriber(modid = "avarice")
public final class RangedBalance extends SimplePreparableReloadListener<RangedBalance.Values> {
    public record Values(double drawSpeed, double damage) {
        public static final Codec<Values> CODEC =
                RecordCodecBuilder.create(
                        i ->
                                i.group(
                                                Codec.doubleRange(1, 20)
                                                        .fieldOf("draw_speed")
                                                        .forGetter(Values::drawSpeed),
                                                Codec.doubleRange(1, 20)
                                                        .fieldOf("damage")
                                                        .forGetter(Values::damage))
                                        .apply(i, Values::new));
    }

    private static volatile Values active = new Values(3, 2);

    public static Values current() {
        return active;
    }

    @SubscribeEvent
    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("avarice:ranged_balance"), new RangedBalance());
    }

    @Override
    protected Values prepare(ResourceManager manager, ProfilerFiller profiler) {
        try (var reader =
                manager.getResourceOrThrow(Identifier.parse("avarice:combat/ranged.json"))
                        .openAsReader()) {
            return Values.CODEC
                    .parse(
                            com.mojang.serialization.JsonOps.INSTANCE,
                            JsonParser.parseReader(reader))
                    .getOrThrow();
        } catch (Exception e) {
            com.revilodev.avarice.Avarice.LOGGER.error(
                    "combat/ranged.json rejected keeping last valid balance {}", e.getMessage());
            return active;
        }
    }

    @Override
    protected void apply(Values values, ResourceManager manager, ProfilerFiller profiler) {
        active = values;
    }
}
