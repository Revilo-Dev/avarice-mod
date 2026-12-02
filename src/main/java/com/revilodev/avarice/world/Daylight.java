package com.revilodev.avarice.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.network.DaylightPayload;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Daylight extends SavedData {
    private static final Codec<Daylight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.optionalFieldOf("source").forGetter(data -> data.source),
            Codec.BOOL.optionalFieldOf("active", false).forGetter(data -> data.active),
            Codec.LONG.optionalFieldOf("changed_at", -(long) DaylightPayload.TRANSITION_TICKS).forGetter(data -> data.changedAt)
    ).apply(instance, Daylight::new));
    private static final SavedDataType<Daylight> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("avarice", "daylight"),
            () -> new Daylight(Optional.empty(), false, -DaylightPayload.TRANSITION_TICKS), CODEC);

    private Optional<BlockPos> source;
    private boolean active;
    private long changedAt;

    private Daylight(Optional<BlockPos> source, boolean active, long changedAt) {
        this.source = source;
        this.active = active && source.isPresent();
        this.changedAt = changedAt;
    }

    public static Daylight get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean toggle(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(AvariceDimensions.ABYSS)
                || level.getGameTime() - changedAt < DaylightPayload.TRANSITION_TICKS
                || active && source.filter(pos::equals).isEmpty()) return false;
        source = Optional.of(pos.immutable());
        change(level, !active);
        level.playSound(null, pos, active ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                SoundSource.BLOCKS, 1F, active ? 0.82F : 0.9F);
        return true;
    }

    public void removed(ServerLevel level, BlockPos pos) {
        if (!active || source.filter(pos::equals).isEmpty()) return;
        long elapsed = Math.clamp(level.getGameTime() - changedAt, 0, DaylightPayload.TRANSITION_TICKS);
        update(level, false, level.getGameTime() - (DaylightPayload.TRANSITION_TICKS - elapsed));
    }

    private void change(ServerLevel level, boolean enabled) {
        update(level, enabled, level.getGameTime());
    }

    private void update(ServerLevel level, boolean enabled, long tick) {
        active = enabled;
        changedAt = tick;
        setDirty();
        PacketDistributor.sendToPlayersInDimension(level, snapshot());
    }

    public void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, snapshot());
    }

    private DaylightPayload snapshot() {
        return new DaylightPayload(source.orElse(BlockPos.ZERO), active, changedAt);
    }
}
