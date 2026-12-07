package com.revilodev.avarice.room;

import net.minecraft.core.BlockPos;

public record Selection(BlockPos first, BlockPos second) {
    public BlockPos min() {
        return new BlockPos(Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()), Math.min(first.getZ(), second.getZ()));
    }

    public BlockPos max() {
        return new BlockPos(Math.max(first.getX(), second.getX()), Math.max(first.getY(), second.getY()), Math.max(first.getZ(), second.getZ()));
    }

    public long widthLong() {
        return (long) max().getX() - min().getX() + 1;
    }

    public long heightLong() {
        return (long) max().getY() - min().getY() + 1;
    }

    public long depthLong() {
        return (long) max().getZ() - min().getZ() + 1;
    }

    public long volume() {
        return Math.multiplyExact(Math.multiplyExact(widthLong(), heightLong()), depthLong());
    }

    public int width() { return dimension(widthLong()); }
    public int height() { return dimension(heightLong()); }
    public int depth() { return dimension(depthLong()); }

    private static int dimension(long value) {
        return Math.toIntExact(value);
    }
}
