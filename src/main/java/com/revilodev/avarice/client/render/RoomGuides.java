package com.revilodev.avarice.client.render;

import com.revilodev.avarice.devtools.DevEnv;
import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.room.Selection;
import com.revilodev.avarice.room.RoomMarkerType;
import com.revilodev.avarice.world.block.RoomEditData;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class RoomGuides {
    private static final int EDITING_COLOR = 0xffe9a7ff;
    private static final int BOUNDS_COLOR = 0xff8267bf;
    private static final ContextKey<Snapshot> GUIDES = new ContextKey<>(Identifier.fromNamespaceAndPath("avarice", "room_guides"));
    private static volatile Snapshot snapshot = new Snapshot(null, List.of(), List.of());

    private RoomGuides() { }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        var level = client.level;
        if (client.player == null || level == null || !DevEnv.enabled()) {
            snapshot = new Snapshot(null, List.of(), List.of());
            return;
        }
        var guides = RoomEditData.nearby(level, client.player.blockPosition(), RoomAuthoring.AXE_RANGE).stream()
                .filter(RoomEditData::isController)
                .map(editor -> new Guide(editor.getBlockPos(), editor.first(), editor.second(), editor.editing(), editor.label()))
                .toList();
        var markers = RoomEditData.nearby(level, client.player.blockPosition(), RoomAuthoring.AXE_RANGE).stream()
                .filter(editor -> !editor.isController() && editor.marker() != null)
                .filter(editor -> editor.marker().type() == RoomMarkerType.MOB_SPAWN || editor.marker().type() == RoomMarkerType.LOOT_SPAWN)
                .map(editor -> new MarkerGuide(level, editor.getBlockPos(), editor.marker().radius()))
                .toList();
        snapshot = new Snapshot(level, guides, markers);
    }

    @SubscribeEvent
    public static void extract(ExtractLevelRenderStateEvent event) {
        var current = snapshot;
        event.getRenderState().setRenderData(GUIDES, current.level() == event.getLevel() ? current : new Snapshot(null, List.of(), List.of()));
    }

    @SubscribeEvent
    public static void render(SubmitCustomGeometryEvent event) {
        var visible = event.getLevelRenderState().getRenderData(GUIDES);
        if (visible == null) return;
        try (var ignored = Minecraft.getInstance().levelRenderer.collectPerFrameRenderThreadGizmos()) {
            for (var guide : visible.guides()) {
                Gizmos.billboardTextOverBlock(guide.name(), guide.controller(), 0, 0xfff0ddff, 0.8F);
                if (guide.first() != null && guide.second() != null) {
                    var selection = new Selection(guide.first(), guide.second());
                    var min = selection.min();
                    var max = selection.max();
                    var box = new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1.0, max.getY() + 1.0, max.getZ() + 1.0).inflate(0.002);
                    var outline = Gizmos.cuboid(box, GizmoStyle.stroke(guide.editing() ? EDITING_COLOR : BOUNDS_COLOR, guide.editing() ? 2.5F : 1.5F));
                    if (guide.editing()) outline.setAlwaysOnTop();
                } else if (guide.editing()) {
                    var corner = guide.first() == null ? guide.second() : guide.first();
                    if (corner != null) Gizmos.cuboid(corner, GizmoStyle.stroke(EDITING_COLOR, 2.5F)).setAlwaysOnTop();
                }
            }
            for (var marker : visible.markers()) {
                renderMarkerRadius(marker);
            }
        }
    }

    private static void renderMarkerRadius(MarkerGuide marker) {
        var center = net.minecraft.world.phys.Vec3.atCenterOf(marker.pos());
        net.minecraft.world.phys.Vec3 previous = null;
        int segments = 96;
        for (int index = 0; index <= segments; index++) {
            double angle = Math.PI * 2.0D * index / segments;
            double radius = visibleRadius(marker.level(), marker.pos(), marker.radius(), angle);
            var current = center.add(Math.cos(angle) * radius, 0.05D, Math.sin(angle) * radius);
            if (previous != null) Gizmos.line(previous, current, 0xffff4f65, 2.0F).setAlwaysOnTop();
            previous = current;
        }
    }

    private static double visibleRadius(ClientLevel level, BlockPos center, int radius, double angle) {
        for (double distance = 0.25D; distance <= radius; distance += 0.25D) {
            int x = Mth.floor(center.getX() + 0.5D + Math.cos(angle) * distance);
            int z = Mth.floor(center.getZ() + 0.5D + Math.sin(angle) * distance);
            BlockPos position = new BlockPos(x, center.getY(), z);
            if (!position.equals(center) && (blocksMarkerPath(level, position) || blocksMarkerPath(level, position.above()))) {
                return Math.max(0.15D, distance - 0.2D);
            }
        }
        return radius;
    }

    private static boolean blocksMarkerPath(ClientLevel level, BlockPos position) {
        return !level.getBlockState(position).getCollisionShape(level, position).isEmpty();
    }

    private record Snapshot(ClientLevel level, List<Guide> guides, List<MarkerGuide> markers) { }

    private record Guide(BlockPos controller, BlockPos first, BlockPos second, boolean editing, String name) { }
    private record MarkerGuide(ClientLevel level, BlockPos pos, int radius) { }
}
