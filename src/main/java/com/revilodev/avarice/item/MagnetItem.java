package com.revilodev.avarice.item;

import java.util.List;
import net.minecraft.world.item.ItemStack;

public final class MagnetItem extends TierItem {
    private final int rangeBonus;
    private final int pullSpeed;

    public MagnetItem(Properties properties, List<String> stats, int rangeBonus, int pullSpeed) {
        super(properties, stats);
        this.rangeBonus = rangeBonus;
        this.pullSpeed = pullSpeed;
    }

    public int rangeBonus(ItemStack stack) {
        return rangeBonus;
    }

    public int pullSpeed(ItemStack stack) {
        return pullSpeed;
    }

    public double attractionRange(ItemStack stack) {
        return 3.0D + rangeBonus(stack);
    }

    public double attractionForce(ItemStack stack) {
        return 0.025D + pullSpeed(stack) * 0.03D;
    }
}
