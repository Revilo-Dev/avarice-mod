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

    public boolean contains(BlockPos pos) {
        var min = min();
        var max = max();
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public BlockPos at(long index) {
        long width = widthLong();
        long depth = depthLong();
        return min().offset(Math.toIntExact(index % width), Math.toIntExact(index / width / depth),
                Math.toIntExact(index / width % depth));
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
