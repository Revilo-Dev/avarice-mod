package com.revilodev.avarice.combat;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import com.revilodev.avarice.dungeon.LoadoutModels.LoadoutTheme;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class ScavengerArmor {
    private static final Set<String> SETS = java.util.Arrays.stream(LoadoutTheme.values())
            .map(theme -> theme.name().toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    private ScavengerArmor() { }

    public static boolean matching(String... sets) {
        if (sets.length != 4 || !SETS.contains(sets[0])) return false;
        for (String set : sets) if (!sets[0].equals(set)) return false;
        return true;
    }

    public static boolean equipped(Player player) {
        String[] sets = new String[4];
        var slots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int index = 0; index < slots.length; index++) {
            var stack = player.getItemBySlot(slots[index]);
            var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty("avarice");
            sets[index] = data.getBooleanOr("runic_generated", false) ? data.getStringOr("loadout_id", "") : "";
        }
        return matching(sets);
    }

    @SubscribeEvent public static void visibility(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && event.getLookingEntity() instanceof Mob && equipped(player)) event.modifyVisibility(.5);
    }
}
