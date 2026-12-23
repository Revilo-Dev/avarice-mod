package com.revilodev.avarice.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.*;
import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.world.AvariceDimensions;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class TowerPortal {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(id("pipeline/tower_portal")).withVertexShader(id("core/tower_portal"))
            .withFragmentShader(id("core/tower_portal"))
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false).build();
    private record Strip(int start, int end, int y, int plane, Direction.Axis axis) { }
    private static final List<Strip> strips = new ArrayList<>();
    private static net.minecraft.client.multiplayer.ClientLevel cachedLevel;
    private static long scanned = Long.MIN_VALUE;
    private TowerPortal() { }
    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("avarice", path); }
    @SubscribeEvent public static void register(RegisterRenderPipelinesEvent event) { event.registerPipeline(PIPELINE); }
    @SubscribeEvent public static void render(RenderLevelStageEvent.AfterLevel event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || !level.dimension().equals(AvariceDimensions.ABYSS)) { cachedLevel = null; strips.clear(); return; }
        var camera = event.getLevelRenderState().cameraRenderState;
        var center = AvariceDimensions.ABYSS_GATEWAY;
        if (camera.pos.distanceToSqr(center.getX(), center.getY(), center.getZ()) > 160 * 160) return;
        long tick = level.getGameTime();
        if (cachedLevel != level || scanned == Long.MIN_VALUE || tick < scanned || tick - scanned >= 20) {
            cachedLevel = level; scanned = tick; strips.clear();
            for (var axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
                for (int plane = -8; plane <= 8; plane++) for (int y = 0; y < 64; y++) {
                    int start = Integer.MIN_VALUE;
                    for (int horizontal = -32; horizontal <= 33; horizontal++) {
                        var pos = axis == Direction.Axis.X ? center.offset(horizontal, y - 1, plane) : center.offset(plane, y - 1, horizontal);
                        boolean portal = horizontal <= 32 && level.hasChunkAt(pos) && level.getBlockState(pos).is(AvariceBlocks.DUNGEON_GATEWAY.get())
                                && level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_AXIS) == axis;
                        if (portal && start == Integer.MIN_VALUE) start = horizontal;
                        if (!portal && start != Integer.MIN_VALUE) { strips.add(new Strip(start, horizontal, y, plane, axis)); start = Integer.MIN_VALUE; }
                    }
                }
            }
        }
        if (strips.isEmpty()) return;
        var target = mc.gameRenderer.mainRenderTarget();
        float seconds = (tick + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 20F;
        var transforms = new ArrayList<com.mojang.renderpearl.api.buffers.GpuBufferSlice>();
        for (var strip : strips) {
            double x = center.getX() + (strip.axis == Direction.Axis.X ? strip.start : strip.plane + .5);
            double z = center.getZ() + (strip.axis == Direction.Axis.X ? strip.plane + .5 : strip.start);
            var matrix = new Matrix4f(camera.projectionMatrix).mul(event.getModelViewMatrix())
                    .translate((float)(x - camera.pos.x), (float)(strip.y - camera.pos.y), (float)(z - camera.pos.z));
            if (strip.axis == Direction.Axis.Z) matrix.rotateY(-(float)Math.PI / 2);
            var parameters = new Vector4f(strip.start, strip.y, strip.end - strip.start, seconds);
            float across = (float)(strip.axis == Direction.Axis.X ? camera.pos.x - center.getX() : camera.pos.z - center.getZ());
            float distance = (float)Math.abs(strip.axis == Direction.Axis.X ? camera.pos.z - z : camera.pos.x - x);
            var eye = new org.joml.Vector3f(across, (float)camera.pos.y, distance);
            transforms.add(RenderSystem.getDynamicUniforms().writeTransform(matrix, parameters, eye, new Matrix4f()));
        }
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Black tower entrance",
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            for (var transform : transforms) {
                pass.setUniform("DynamicTransforms", transform);
                pass.draw(6, 1, 0, 0);
            }
        }
    }
}
