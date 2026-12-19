package com.revilodev.avarice.dungeon;

import java.util.List;
import com.revilodev.avarice.dungeon.LoadoutModels.*;

public final class LoadoutRatings {
    private LoadoutRatings() { }
    private static float stat(List<StatRollRange> stats, String id) {
        return stats.stream().filter(stat -> stat.statId().equals(id)).map(StatRollRange::max).max(Float::compare).orElse(0F);
    }
    private static int points(float value, float a, float b, float c, float d) {
        return value >= d ? 5 : value >= c ? 4 : value >= b ? 3 : value >= a ? 2 : 1;
    }
    public static int[] of(LoadoutDefinition definition) {
        float power = stat(definition.armorStats(), "aura:ability_power");
        float damage = Math.max(stat(definition.primaryStats(), "attack_damage"), stat(definition.secondaryStats(), "attack_damage"));
        float speed = Math.max(Math.max(stat(definition.primaryStats(), "attack_speed"), stat(definition.secondaryStats(), "attack_speed")),
                Math.max(stat(definition.primaryStats(), "draw_speed"), stat(definition.secondaryStats(), "draw_speed")));
        return new int[]{points(stat(definition.armorStats(), "movement_speed"), .025F, .05F, .08F, .11F),
                points(damage + power * 3, 1.5F, 3, 4, 5), points(power, .15F, .3F, .5F, .7F),
                points(definition.armorSet().armor() + definition.armorSet().baseResistance() * 30, 8, 11, 15, 19),
                points(speed, .025F, .045F, .06F, .075F)};
    }
}
