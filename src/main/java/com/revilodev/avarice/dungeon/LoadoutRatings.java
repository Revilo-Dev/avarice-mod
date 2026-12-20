package com.revilodev.avarice.dungeon;

import java.util.List;
import com.revilodev.avarice.dungeon.LoadoutModels.*;

public final class LoadoutRatings {
    private LoadoutRatings() { }

    private static float stat(List<StatRollRange> stats, String id) {
        return stats.stream().filter(stat -> stat.statId().equals(id)).map(StatRollRange::min).findFirst().orElse(0F);
    }

    private static float damage(List<StatRollRange> stats) {
        return stat(stats, "attack_damage") + stat(stats, "power") * 20
                + stat(stats, "poison_chance") * 12 + stat(stats, "withering_chance") * 14
                + stat(stats, "bleeding_chance") * 10 + stat(stats, "undead_damage") * 3;
    }

    private static float control(List<StatRollRange> stats) {
        return stat(stats, "stun_chance") * 50 + stat(stats, "weakening_chance") * 30
                + stat(stats, "shocking_chance") * 30 + stat(stats, "freezing_chance") * 45
                + stat(stats, "fangs") * 30 + stat(stats, "sweeping_range") * 5
                + stat(stats, "attack_range") * 4;
    }

    private static float tempo(List<StatRollRange> stats, String kind) {
        float base = switch (kind) {
            case "dagger", "sickle", "cleaver", "machete", "short_bow", "dual_crossbow" -> .08F;
            case "heavy_crossbow", "hammer", "battleaxe" -> 0;
            default -> .04F;
        };
        return base + stat(stats, "attack_speed") + stat(stats, "draw_speed");
    }

    private static float[] scores(LoadoutDefinition d) {
        var a = d.armorStats();
        float defense = d.armorSet().armor() + stat(a, "health") * .6F + stat(a, "toughness") * .8F
                + d.armorSet().knockbackResistance() * 6 + stat(a, "projectile_resistance") * 10
                + stat(a, "blast_resistance") * 10 + (d.utilityItem() == net.minecraft.world.item.Items.SHIELD ? 2 : 0);
        return new float[]{stat(a, "movement_speed"),
                Math.max(damage(d.primaryStats()), damage(d.secondaryStats())),
                Math.max(control(d.primaryStats()), control(d.secondaryStats())), defense,
                Math.max(tempo(d.primaryStats(), d.primaryWeaponKind()), tempo(d.secondaryStats(), d.secondaryWeaponKind()))
                        + stat(a, "attack_speed")};
    }

    public static int[] of(LoadoutDefinition definition) {
        var values = scores(definition);
        var all = LoadoutPresetRegistry.all().stream().map(LoadoutRatings::scores).toList();
        var ratings = new int[5];
        for (int axis = 0; axis < ratings.length; axis++) {
            float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
            for (var build : all) { low = Math.min(low, build[axis]); high = Math.max(high, build[axis]); }
            ratings[axis] = high == low ? 3 : Math.clamp(1 + Math.round((values[axis] - low) / (high - low) * 4), 1, 5);
        }
        return ratings;
    }
}
