package com.revilodev.avarice.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class Armaments extends SimplePreparableReloadListener<Armaments.Rates> {
    public record Rates(double normal, double elite) {
        public static final Codec<Rates> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0, 1).fieldOf("normal").forGetter(Rates::normal),
                Codec.doubleRange(0, 1).fieldOf("elite").forGetter(Rates::elite)).apply(i, Rates::new));
    }
    private static volatile Rates rates = new Rates(.15, .65);
    @SubscribeEvent public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("avarice:mob_weapons"), new Armaments());
    }
    @Override protected Rates prepare(ResourceManager resources, ProfilerFiller profiler) {
        try (var reader = resources.getResourceOrThrow(Identifier.parse("avarice:combat/mob_weapons.json")).openAsReader()) {
            return Rates.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseReader(reader)).getOrThrow();
        } catch (Exception error) {
            com.revilodev.avarice.Avarice.LOGGER.error("combat/mob_weapons.json rejected keeping previous rates", error);
            return rates;
        }
    }
    @Override protected void apply(Rates value, ResourceManager resources, ProfilerFiller profiler) { rates = value; }
    public static void equip(Mob mob) { equip(mob, rates); }
    public static void equip(Mob mob, double bonus) { equip(mob, new Rates(Math.clamp(rates.normal() + bonus, 0, 1), Math.clamp(rates.elite() + bonus, 0, 1))); }
    public static void equip(Mob mob, double bonus, double multiplier) {
        equip(mob, new Rates(Math.clamp((rates.normal() + bonus) * multiplier, 0, 1), Math.clamp((rates.elite() + bonus) * multiplier, 0, 1)));
    }
    public static void equip(Mob mob, Rates chance) {
        if (!(mob instanceof net.minecraft.world.entity.monster.zombie.Zombie || mob instanceof net.minecraft.world.entity.monster.skeleton.WitherSkeleton)) return;
        if (!mob.getMainHandItem().isEmpty() && !mob.getMainHandItem().is(Items.STONE_SWORD)) return;
        double roll = mob.entityTags().contains("avarice_elite") ? chance.elite() : chance.normal();
        if (mob.getRandom().nextDouble() >= roll) return;
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(mob.getRandom().nextBoolean() ? Items.IRON_SWORD : Items.IRON_AXE));

    }
}
