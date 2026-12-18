package com.revilodev.avarice.world.block;

import com.google.gson.Gson;
import com.revilodev.avarice.registry.AvariceBlockEntities;
import com.revilodev.avarice.room.RoomMarker;
import com.revilodev.avarice.room.RoomRotation;
import com.revilodev.avarice.room.RoomType;
import com.revilodev.avarice.room.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import com.revilodev.avarice.registry.AvariceBlocks;
import java.util.ArrayList;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import java.util.List;

public final class RoomEditData extends BlockEntity {
    private static final Gson GSON = new Gson();
    private Controller controller = Controller.DEFAULT;
    private RoomMarker marker;
    private BlockPos first;
    private BlockPos second;
    private boolean editing;

    public RoomEditData(BlockPos pos, BlockState state) {
        super(AvariceBlockEntities.ROOM_EDIT.get(), pos, state);
        if (state.is(AvariceBlocks.MINI_CONTROLLER.get())) controller = new Controller("archive", "new_mini", "01", RoomType.MINI_STRUCTURE, List.of(RoomRotation.values()), 0, 0, 0, List.of(), 1);
    }

    public Controller controller() { return controller; }
    public RoomMarker marker() { return marker; }
    public Selection selection() { return first == null || second == null ? null : new Selection(first, second); }
    public BlockPos first() { return first; }
    public BlockPos second() { return second; }
    public boolean editing() { return editing; }

    public String label() { return controller.theme() + "-" + controller.name() + "-" + controller.variant(); }

    public boolean isController() {
        return getBlockState().is(AvariceBlocks.ROOM_CONTROLLER.get()) || getBlockState().is(AvariceBlocks.MINI_CONTROLLER.get());
    }

    public static List<RoomEditData> nearby(Level level, BlockPos center, int radius) {
        var result = new ArrayList<RoomEditData>();
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                var access = level instanceof ServerLevel server ? server.getChunkSource().getChunkNow(x, z)
                        : level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (!(access instanceof net.minecraft.world.level.chunk.LevelChunk chunk)) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof RoomEditData edit && !edit.isRemoved()
                            && edit.getBlockPos().distSqr(center) <= (double) radius * radius) result.add(edit);
                }
            }
        }
        return result;
    }

    public static RoomEditData nearestEditing(Level level, BlockPos center, int radius) {
        return nearby(level, center, radius).stream().filter(RoomEditData::isController).filter(RoomEditData::editing)
                .min(java.util.Comparator.comparingDouble((RoomEditData edit) -> edit.getBlockPos().distSqr(center))
                        .thenComparing(edit -> edit.getBlockPos())).orElse(null);
    }

    public void setController(Controller controller, Selection selection) {
        this.controller = controller;
        first = selection == null ? null : selection.first();
        second = selection == null ? null : selection.second();
        sync();
    }

    public void setEditing(boolean value) {
        editing = value;
        sync();
    }

    public void setCorner(BlockPos position, boolean firstCorner) {
        if (firstCorner) first = position.immutable();
        else second = position.immutable();
        sync();
    }

    public void setMarker(RoomMarker marker) {
        this.marker = marker;
        if (getLevel() != null && isMarker() && (getBlockState().getValue(RoomMarkerBlock.TYPE) != marker.type() || !getBlockState().getValue(RoomMarkerBlock.FACING).getSerializedName().equals(marker.facing()))) {
            getLevel().setBlock(getBlockPos(), getBlockState().setValue(RoomMarkerBlock.TYPE, marker.type()).setValue(RoomMarkerBlock.FACING, net.minecraft.core.Direction.byName(marker.facing())),
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        sync();
    }

    private boolean isMarker() { return getBlockState().is(AvariceBlocks.ROOM_MARKER.get()); }

    private void sync() {
        setChanged();
        if (getLevel() instanceof ServerLevel level) level.getChunkSource().blockChanged(getBlockPos());
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("controller", GSON.toJson(controller));
        if (marker != null) output.putString("marker", GSON.toJson(marker));
        if (first != null) output.store("first", BlockPos.CODEC, first);
        if (second != null) output.store("second", BlockPos.CODEC, second);
        if (editing) output.putBoolean("editing", true);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        controller = input.getString("controller").map(value -> GSON.fromJson(value, Controller.class)).orElse(Controller.DEFAULT);
        marker = input.getString("marker").map(value -> GSON.fromJson(value, RoomMarker.class)).orElse(null);
        first = input.read("first", BlockPos.CODEC).orElse(null);
        second = input.read("second", BlockPos.CODEC).orElse(null);
        editing = input.getBooleanOr("editing", false);
    }

    public record Controller(String theme, String name, String variant, RoomType type, List<RoomRotation> rotations,
                             int originX, int originY, int originZ, List<String> tags, int weight) {
        public static final Controller DEFAULT = new Controller("archive", "new_room", "01", RoomType.ROOM,
                List.of(RoomRotation.values()), 0, 0, 0, List.of(), 1);
    }
}
