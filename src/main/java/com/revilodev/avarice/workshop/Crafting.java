package com.revilodev.avarice.workshop;

import com.revilodev.avarice.inventory.AvariceInventorySlots;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import java.util.*;

public final class Crafting {
    public static final List<String> MATERIALS = List.of("mana_steel", "elixrite", "astrite", "lunarium", "ignite", "iridium", "mythril", "arcanium", "prismatic_steel");
    public static final List<String> WEAPONS = List.of("sword", "dagger", "broadsword", "longsword", "battleaxe", "cleaver", "rapier", "sickle", "glaive", "gaundao", "hammer", "machete", "spear", "javelin", "pitchfork", "short_bow", "long_bow", "heavy_crossbow", "scatter_crossbow", "dual_crossbow");
    private Crafting() { }
    public static boolean gear(ItemStack stack) {
        return !stack.isEmpty() && (AvariceInventorySlots.isWeapon(stack) || com.revilodev.avarice.combat.Ranged.weapon(stack) || stack.getItem() instanceof com.revilodev.avarice.item.PaxelItem
                || stack.getItem() instanceof com.revilodev.avarice.item.MagnetItem || stack.has(net.minecraft.core.component.DataComponents.EQUIPPABLE));
    }
    public static boolean inscription(ItemStack stack) {
        return List.of(net.revilodev.runic.item.ModItems.REPAIR_INSCRIPTION, net.revilodev.runic.item.ModItems.EXPANSION_INSCRIPTION,
                net.revilodev.runic.item.ModItems.NULLIFICATION_INSCRIPTION, net.revilodev.runic.item.ModItems.UPGRADE_INSCRIPTION,
                net.revilodev.runic.item.ModItems.REROLL_INSCRIPTION, net.revilodev.runic.item.ModItems.CURSED_INSCRIPTION,
                net.revilodev.runic.item.ModItems.WILD_INSCRIPTION, net.revilodev.runic.item.ModItems.EXTRACTION_INSCRIPTION,
                net.revilodev.runic.item.ModItems.RESONANCE_INSCRIPTION, net.revilodev.runic.item.ModItems.PURIFICATION_INSCRIPTION,
                net.revilodev.runic.item.ModItems.STABILIZATION_INSCRIPTION, net.revilodev.runic.item.ModItems.TEMPERING_INSCRIPTION,
                net.revilodev.runic.item.ModItems.RELIC_SOCKET_INSCRIPTION, net.revilodev.runic.item.ModItems.DISSONANT_INSCRIPTION).stream().anyMatch(item -> stack.is(item.get()));
    }
    public static String material(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return MATERIALS.stream().filter(m -> path.startsWith(m + "_")).findFirst().orElse("");
    }
    public static ItemStack item(String id) {
        var key = Identifier.tryParse(id);
        return key != null && BuiltInRegistries.ITEM.containsKey(key) ? new ItemStack(BuiltInRegistries.ITEM.getValue(key)) : ItemStack.EMPTY;
    }
    public static ItemStack next(ItemStack source) {
        if (!gear(source) || source.has(net.minecraft.core.component.DataComponents.EQUIPPABLE)) return ItemStack.EMPTY;
        var id = BuiltInRegistries.ITEM.getKey(source.getItem());
        String material = material(source);
        int tier = MATERIALS.indexOf(material);
        if (tier < 0 || tier + 1 >= MATERIALS.size()) return ItemStack.EMPTY;
        return item(id.getNamespace() + ":" + MATERIALS.get(tier + 1) + id.getPath().substring(material.length()));
    }
    public static ItemStack weapon(ItemStack source, String kind) {
        String material = material(source);
        if (material.isBlank()) material = "mana_steel";
        if (kind.contains("bow")) return item("arsenal:" + kind);
        var target = item("arsenal:" + material + "_" + kind);
        return target.isEmpty() ? item("avarice:" + material + "_" + kind) : target;
    }
    public static ItemStack transfer(ItemStack source, ItemStack target) {
        var result = target.copyWithCount(1);
        result.applyComponents(source.getComponentsPatch());
        result.remove(net.revilodev.runic.registry.ModDataComponents.RUNE_BASE_ITEM.get());
        result.remove(net.revilodev.runic.registry.ModDataComponents.RUNE_BASE_MAX_DAMAGE.get());
        if (target.isDamageableItem()) result.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE, target.getMaxDamage());
        result.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, target.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY));
        if (result.isDamageableItem() && source.isDamageableItem()) result.setDamageValue((int)((double)source.getDamageValue() / Math.max(1, source.getMaxDamage()) * result.getMaxDamage()));
        net.revilodev.runic.api.RunicUpgradeService.rebuildDerivedState(result);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, result, tag -> {
            var data = tag.getCompoundOrEmpty("avarice");
            if (data.contains("loadout_material")) { data.putString("loadout_material", material(target)); tag.put("avarice", data); }
        });
        return result;
    }
}
