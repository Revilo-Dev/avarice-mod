package com.revilodev.avarice.combat;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.revilodev.runic.stat.*;

import java.util.*;

public final class BuildStats {
    public record Row(
            String id,
            String label,
            double value,
            double base,
            boolean percent,
            List<Component> sources) {
        public Row {
            sources = List.copyOf(sources);
        }

        public String formatted() {
            return number(value) + (percent ? "%" : "");
        }
    }

    public record Build(String type, List<Row> summary, List<Row> rows) {
        public Build {
            summary = List.copyOf(summary);
            rows = List.copyOf(rows);
        }
    }

    private record Piece(String name, ItemStack item, EquipmentSlot slot) {}

    private BuildStats() {}

    public static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value).replaceAll("\\.?0+$", "");
    }

    public static Build read(Player player, RangedBalance.Values balance) {
        var weapon = player.getMainHandItem();
        if (!com.revilodev.avarice.inventory.AvariceInventorySlots.isWeapon(weapon) && !Ranged.weapon(weapon))
            weapon = player.getInventory().getItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PRIMARY_SLOT);
        List<Piece> pieces = new ArrayList<>();
        for (var slot :
                List.of(
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET,
                        EquipmentSlot.MAINHAND,
                        EquipmentSlot.OFFHAND)) {
            var stack = slot == EquipmentSlot.MAINHAND ? weapon : player.getItemBySlot(slot);
            if (!stack.isEmpty())
                pieces.add(
                        new Piece(
                                slot.getName() + ": " + stack.getHoverName().getString(),
                                stack,
                                slot));
        }
        Row health = attribute(player, pieces, "health", "Health", Attributes.MAX_HEALTH);
        Row damage = attribute(player, pieces, "attack_damage", "Damage", Attributes.ATTACK_DAMAGE);
        Row speed =
                attribute(player, pieces, "attack_speed", "Attack speed", Attributes.ATTACK_SPEED);
        Row armor = attribute(player, pieces, "armor", "Armor", Attributes.ARMOR);
        Row resistance = rune(pieces, RuneStatType.RESISTANCE);
        boolean ranged = Ranged.weapon(weapon);
        Row power = rune(pieces, RuneStatType.POWER);
        List<Component> powerSources = new ArrayList<>(power.sources());
        powerSources.add(
                Component.literal(
                        "Ranged balance: " + number(balance.damage()) + "� projectile damage"));
        powerSources.add(
                Component.literal(
                        "Full-charge estimate before criticals target defence and arrow effects"));
        double velocity = weapon.getItem() instanceof CrossbowItem ? 3.15 : 3;
        double enchant =
                weapon
                        .getOrDefault(
                                DataComponents.ENCHANTMENTS,
                                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)
                        .entrySet()
                        .stream()
                        .filter(
                                e ->
                                        e.getKey()
                                                .unwrapKey()
                                                .orElseThrow()
                                                .identifier()
                                                .toString()
                                                .equals("minecraft:power"))
                        .mapToInt(e -> e.getIntValue())
                        .max()
                        .orElse(0);
        if (enchant > 0)
            powerSources.add(Component.literal("Weapon Power enchantment: " + (int) enchant));
        double projectile =
                (2 + (enchant > 0 ? .5 * enchant + .5 : 0))
                        * velocity
                        * (1 + power.value() / 100)
                        * balance.damage();
        Row projectilePower =
                new Row(
                        "power",
                        "Power",
                        ranged ? projectile : power.value(),
                        ranged ? 2 * velocity : 0,
                        !ranged,
                        powerSources);
        Row shownSpeed = speed;
        if (ranged) {
            var draw = rune(pieces, RuneStatType.DRAW_SPEED);
            List<Component> sources = new ArrayList<>(draw.sources());
            sources.add(
                    Component.literal(
                            "Ranged balance: " + number(balance.drawSpeed()) + "� draw speed"));
            shownSpeed =
                    new Row(
                            "draw_speed",
                            "Draw speed",
                            balance.drawSpeed() * (1 + draw.value() / 100),
                            1,
                            false,
                            sources);
        }
        List<Row> rows =
                new ArrayList<>(
                        List.of(health, damage, projectilePower, shownSpeed, resistance, armor));
        List<Component> regen = new ArrayList<>();
        double regenValue = 0;
        var effect = player.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
        if (effect != null) {
            regenValue = 20.0 / Math.max(1, 50 >> Math.min(30, effect.getAmplifier()));
            regen.add(
                    Component.literal(
                            "Active regeneration effect level " + (effect.getAmplifier() + 1)));
        }
        regen.add(Component.literal("Natural regeneration is disabled in the tower"));
        rows.add(new Row("renewal", "Regen / s", regenValue, 0, false, regen));
        Set<RuneStatType> covered =
                Set.of(
                        RuneStatType.HEALTH,
                        RuneStatType.ATTACK_DAMAGE,
                        RuneStatType.ATTACK_SPEED,
                        RuneStatType.RESISTANCE,
                        RuneStatType.POWER,
                        RuneStatType.DRAW_SPEED);
        for (var type : RuneStatType.values())
            if (!covered.contains(type)) {
                var row = rune(pieces, type);
                if (row.value() != 0) rows.add(row);
            }
        Set<Holder<Attribute>> attributes = new LinkedHashSet<>();
        for (var piece : pieces)
            for (var entry :
                    piece.item()
                            .getOrDefault(
                                    DataComponents.ATTRIBUTE_MODIFIERS,
                                    ItemAttributeModifiers.EMPTY)
                            .modifiers())
                if (entry.slot().test(piece.slot())) attributes.add(entry.attribute());
        Set<Holder<Attribute>> coveredAttributes =
                Set.of(
                        Attributes.MAX_HEALTH,
                        Attributes.ATTACK_DAMAGE,
                        Attributes.ATTACK_SPEED,
                        Attributes.ARMOR);
        for (var attribute : attributes)
            if (!coveredAttributes.contains(attribute)) {
                String id =
                        net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE
                                .getKey(attribute.value())
                                .getPath();
                if (rows.stream().noneMatch(row -> row.id().equals(id)))
                    rows.add(
                            attribute(
                                    player,
                                    pieces,
                                    icon(id),
                                    Component.translatable(attribute.value().getDescriptionId())
                                            .getString(),
                                    attribute));
            }
        rows.sort(
                Comparator.comparingInt((Row row) -> priority(row.id()))
                        .thenComparing(Row::label));
        var custom =
                player.getItemBySlot(EquipmentSlot.CHEST)
                        .getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .getCompoundOrEmpty("avarice");
        String type = custom.getStringOr("loadout_id", "");
        if (type.isBlank()) type = ranged ? "Ranged" : "Custom";
        else type = title(type);
        return new Build(
                type,
                List.of(
                        ranged ? projectilePower : damage,
                        health,
                        shownSpeed,
                        new Row(
                                "armor",
                                "Defence",
                                armor.value(),
                                armor.base(),
                                false,
                                armor.sources())),
                rows);
    }

    public static int priority(String id) {
        return switch (id) {
            case "health" -> 0;
            case "attack_damage" -> 1;
            case "ability_power", "power" -> 2;
            case "defence", "armor" -> 3;
            case "resistance", "armor_toughness" -> 4;
            case "attack_speed", "draw_speed" -> 5;
            case "soul_capacity", "soul_collection" -> 6;
            case "skills_spent", "abilities_spent" -> 20;
            default -> 10;
        };
    }

    private static String icon(String id) {
        return switch (id) {
            case "armor" -> "toughness";
            case "max_health" -> "health";
            case "ability_power" -> "power";
            default -> id;
        };
    }

    private static Row rune(List<Piece> pieces, RuneStatType type) {
        double total = 0;
        List<Component> sources = new ArrayList<>();
        for (var piece : pieces) {
            double amount = RuneStats.get(piece.item()).get(type);
            if (amount != 0) {
                total += amount;
                sources.add(
                        Component.literal(
                                piece.name()
                                        + ": +"
                                        + number(amount)
                                        + (type.isPercentBased() ? "%" : "")));
            }
        }
        return new Row(type.id(), title(type.id()), total, 0, type.isPercentBased(), sources);
    }

    private static Row attribute(
            Player player,
            List<Piece> pieces,
            String id,
            String label,
            Holder<Attribute> attribute) {
        double base =
                player.getAttribute(attribute) == null
                        ? attribute.value().getDefaultValue()
                        : player.getAttributeBaseValue(attribute);
        double add = 0, multBase = 0, multTotal = 1;
        List<Component> sources = new ArrayList<>();
        for (var piece : pieces)
            for (var entry :
                    piece.item()
                            .getOrDefault(
                                    DataComponents.ATTRIBUTE_MODIFIERS,
                                    ItemAttributeModifiers.EMPTY)
                            .modifiers()) {
                if (!entry.attribute().equals(attribute) || !entry.slot().test(piece.slot()))
                    continue;
                double amount = entry.modifier().amount();
                switch (entry.modifier().operation()) {
                    case ADD_VALUE -> add += amount;
                    case ADD_MULTIPLIED_BASE -> multBase += amount;
                    case ADD_MULTIPLIED_TOTAL -> multTotal *= 1 + amount;
                }
                sources.add(
                        Component.literal(
                                piece.name()
                                        + ": "
                                        + (amount >= 0 ? "+" : "")
                                        + number(
                                                entry.modifier().operation()
                                                                == AttributeModifier.Operation
                                                                        .ADD_VALUE
                                                        ? amount
                                                        : amount * 100)
                                        + (entry.modifier().operation()
                                                        == AttributeModifier.Operation.ADD_VALUE
                                                ? ""
                                                : "%")));
            }
        double value =
                attribute
                        .value()
                        .sanitizeValue(
                                net.revilodev.runic.item.FundamentalStats.combine(
                                        base, add, multBase, multTotal));
        return new Row(id, label, value, base, false, sources);
    }

    private static String title(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.replace(':', '_').split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
