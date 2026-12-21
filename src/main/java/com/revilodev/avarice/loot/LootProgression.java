package com.revilodev.avarice.loot;

import com.google.gson.*;
import java.util.*;
import net.minecraft.util.RandomSource;

public record LootProgression(List<Point> general, List<Metal> metals, List<String> materials, Map<String, String> items, Map<String, Integer> minimum_floors) {
    public record Point(int floor, double quality, double quantity) { }
    public record Metal(int floor, List<Double> weights) { }
    public LootProgression {
        general = List.copyOf(general); metals = List.copyOf(metals); materials = List.copyOf(materials); items = Map.copyOf(items); minimum_floors = Map.copyOf(minimum_floors);
        if (minimum_floors.values().stream().anyMatch(v -> v < 1)) throw new IllegalArgumentException("invalid item minimum floor");
        int last = 0;
        for (var point : general) {
            if (point.floor() <= last || !Double.isFinite(point.quality()) || point.quality() < 0 || point.quality() > 1 || !Double.isFinite(point.quantity()) || point.quantity() < 1 || point.quantity() > 10) throw new IllegalArgumentException("loot_progression general curve invalid");
            last = point.floor();
        }
        last = 0;
        for (var point : metals) {
            if (point.floor() <= last || point.weights().size() != materials.size() || point.weights().stream().anyMatch(v -> !Double.isFinite(v) || v < 0) || point.weights().stream().mapToDouble(v -> v).sum() <= 0) throw new IllegalArgumentException("loot_progression metal curve invalid");
            last = point.floor();
        }
        if (general.isEmpty() || metals.isEmpty() || general.getFirst().floor() != 1 || metals.getFirst().floor() != 1 || !materials.containsAll(items.values())) throw new IllegalArgumentException("loot_progression missing floor one or item material");
    }
    public static LootProgression parse(JsonObject json) {
        if (json.get("version").getAsInt() != 1) throw new IllegalArgumentException("loot_progression version must be 1");
        return new Gson().fromJson(json, LootProgression.class);
    }
    public double quantity(int floor) { return value(floor, false); }
    public double quality(int floor) { return value(floor, true); }
    private double value(int floor, boolean quality) {
        var a = general.getFirst();
        for (var b : general) {
            if (b.floor() > floor) {
                double t = Math.clamp((floor - a.floor()) / (double)(b.floor() - a.floor()), 0, 1);
                return quality ? a.quality() + (b.quality() - a.quality()) * t : a.quantity() + (b.quantity() - a.quantity()) * t;
            }
            a = b;
        }
        return quality ? a.quality() : a.quantity();
    }
    public double weight(String material, int floor) {
        int index = materials.indexOf(material);
        if (index < 0) return 0;
        var a = metals.getFirst();
        for (var b : metals) {
            if (b.floor() > floor) {
                // a new tier stays locked until its first configured floor
                if (a.weights().get(index) == 0) return 0;
                double t = Math.clamp((floor - a.floor()) / (double)(b.floor() - a.floor()), 0, 1);
                return a.weights().get(index) + (b.weights().get(index) - a.weights().get(index)) * t;
            }
            a = b;
        }
        return a.weights().get(index);
    }
    public double itemWeight(String id, int floor) {
        if (floor < minimum_floors.getOrDefault(id, 1)) return 0;
        String material = items.get(id);
        return material == null ? 1 : weight(material, floor) / 100;
    }
    public List<com.revilodev.avarice.runic.GearData.Entry> metalPool(List<com.revilodev.avarice.runic.GearData.Entry> base,
            Map<String, List<com.revilodev.avarice.runic.GearData.Entry>> pools) {
        var result = new ArrayList<com.revilodev.avarice.runic.GearData.Entry>();
        for (var entry : base) if (!entry.type().equals("item") || !items.containsKey(entry.id())) result.add(entry);
        var metals = new TreeMap<String, com.revilodev.avarice.runic.GearData.Entry>();
        for (var pool : new TreeMap<>(pools).values()) for (var entry : pool) {
            if (entry.type().equals("item") && items.containsKey(entry.id())) metals.putIfAbsent(entry.id(), entry);
        }
        result.addAll(metals.values());
        return List.copyOf(result);
    }
    public String weaponMaterial(int floor, RandomSource random) {
        double total = materials.stream().mapToDouble(m -> weight(m, floor)).sum();
        double roll = random.nextDouble() * total;
        for (int i = 0; i < materials.size(); i++) {
            roll -= weight(materials.get(i), floor);
            if (roll < 0) return materials.get(i).equals("ignium") ? "ignite" : materials.get(i);
        }
        return "mana_steel";
    }
}
