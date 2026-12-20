package com.revilodev.avarice.dungeon;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class LoadoutModels {
    private LoadoutModels() { }

    public record LoadoutDefinition(
            String id,
            String displayName,
            LoadoutTheme theme,
            LoadoutSpecType specType,
            String primaryWeaponKind,
            String secondaryWeaponKind,
            Item utilityItem,
            ArmorSetDefinition armorSet,
            List<StatRollRange> armorStats,
            List<StatRollRange> primaryStats,
            List<StatRollRange> secondaryStats,
            List<EffectSpec> armorEffects,
            List<EffectSpec> primaryEffects,
            List<EffectSpec> secondaryEffects,
            List<FoodSupplySpec> supplies,
            List<AmmoSupplySpec> ammunition
    ) {
        public LoadoutDefinition {
            armorStats = List.copyOf(armorStats);
            primaryStats = List.copyOf(primaryStats);
            secondaryStats = List.copyOf(secondaryStats);
            armorEffects = List.copyOf(armorEffects);
            primaryEffects = List.copyOf(primaryEffects);
            secondaryEffects = List.copyOf(secondaryEffects);
            supplies = List.copyOf(supplies);
            ammunition = List.copyOf(ammunition);
        }
    }

    public enum LoadoutTheme {
        ASSASSIN, KNIGHT, BERSERKER, VANGUARD, SAMURAI, REAPER,
        RANGER, MARKSMAN, GLADIATOR, SPELLBLADE, WARLORD, NOMAD
    }

    public enum LoadoutSpecType { MELEE, RANGED, SPELL_CASTER }

    public record ArmorSetDefinition(
            String setId,
            String displayName,
            float armor,
            float baseResistance,
            float knockbackResistance
    ) { }

    public record StatRollRange(String statId, float min, float max) {
        public StatRollRange {
            if (statId.isBlank() || min > max) throw new IllegalArgumentException("invalid loadout stat");
        }
    }

    public record EffectSpec(String effectId, int minLevel, int maxLevel) {
        public EffectSpec {
            if (effectId.isBlank() || minLevel < 1 || minLevel > maxLevel) throw new IllegalArgumentException("invalid loadout effect");
        }
    }

    public record FoodSupplySpec(Item item, int minCount, int maxCount) {
        public FoodSupplySpec {
            if (minCount < 0 || maxCount < minCount) throw new IllegalArgumentException("invalid food supply range");
        }
    }

    public record AmmoSupplySpec(String ammoId, int countPerWave, int bonusEveryFiveLevels) {
        public int count(int level) {
            return countPerWave + Math.max(0, level) / 5 * bonusEveryFiveLevels;
        }
        public AmmoSupplySpec {
            if (ammoId.isBlank() || countPerWave < 0 || bonusEveryFiveLevels < 0) throw new IllegalArgumentException("invalid ammunition supply");
        }
    }

    public record LoadoutOption(
            String loadoutId,
            Component title,
            Component description,
            ItemStack head,
            ItemStack chest,
            ItemStack legs,
            ItemStack feet,
            ItemStack primary,
            ItemStack secondary,
            ItemStack utility,
            List<ItemStack> supplies,
            List<AmmoSupplySpec> ammunition,
            List<String> armorDetails,
            List<String> primaryDetails,
            List<String> secondaryDetails
    ) {
        public LoadoutOption {
            supplies = supplies.stream().map(ItemStack::copy).toList();
            ammunition = List.copyOf(ammunition);
            armorDetails = List.copyOf(armorDetails);
            primaryDetails = List.copyOf(primaryDetails);
            secondaryDetails = List.copyOf(secondaryDetails);
        }
    }
}
