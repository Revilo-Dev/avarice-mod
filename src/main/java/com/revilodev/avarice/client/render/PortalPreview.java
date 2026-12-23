package com.revilodev.avarice.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.*;
import com.revilodev.avarice.world.block.PortalBlock;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class PortalPreview {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(id("pipeline/portal_preview")).withVertexShader(id("core/portal_preview"))
            .withFragmentShader(id("core/portal_preview"))
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false).build();
    private record Surface(BlockPos pos, Direction.Axis axis) { }
    private static final List<Surface> surfaces = new ArrayList<>();
    private static Set<PortalBlock> held = Set.of();
    private static net.minecraft.client.multiplayer.ClientLevel cachedLevel;
    private static BlockPos scannedPos;
    private static long scanned = Long.MIN_VALUE;

    private PortalPreview() { }
    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("avarice", path); }
    @SubscribeEvent public static void register(RegisterRenderPipelinesEvent event) { event.registerPipeline(PIPELINE); }

    private static void held(ItemStack stack, Set<PortalBlock> blocks) {
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof PortalBlock portal && portal.kind() != PortalBlock.Kind.ENTER)
            blocks.add(portal);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent.AfterLevel event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { cachedLevel = null; surfaces.clear(); return; }
        var blocks = new HashSet<PortalBlock>();
        held(mc.player.getMainHandItem(), blocks);
        held(mc.player.getOffhandItem(), blocks);
        if (blocks.isEmpty()) { held = Set.of(); surfaces.clear(); return; }
        var level = mc.level;
        var center = mc.player.blockPosition();
        long tick = level.getGameTime();
        if (cachedLevel != level || !held.equals(blocks) || !center.equals(scannedPos) || tick < scanned || tick - scanned >= 5) {
            cachedLevel = level; held = Set.copyOf(blocks); scannedPos = center; scanned = tick;
            surfaces.clear();
            for (var pos : BlockPos.betweenClosed(center.offset(-12, -12, -12), center.offset(12, 12, 12))) {
                if (!level.hasChunkAt(pos)) continue;
                var state = level.getBlockState(pos);
                if (blocks.contains(state.getBlock())) surfaces.add(new Surface(pos.immutable(), state.getValue(BlockStateProperties.HORIZONTAL_AXIS)));
            }
        }
        if (surfaces.isEmpty()) return;
        var sprite = mc.getModelManager().getBlockStateModelSet().getParticleMaterial(Blocks.NETHER_PORTAL.defaultBlockState()).sprite();
        var texture = mc.getTextureManager().getTexture(sprite.atlasLocation());
        var camera = event.getLevelRenderState().cameraRenderState;
        var transforms = new ArrayList<com.mojang.renderpearl.api.buffers.GpuBufferSlice>();
        for (var surface : surfaces) {
            if (!blocks.contains(level.getBlockState(surface.pos).getBlock())) continue;
            double x = surface.pos.getX() + (surface.axis == Direction.Axis.Z ? .5 : 0);
            double z = surface.pos.getZ() + (surface.axis == Direction.Axis.X ? .5 : 0);
            var matrix = new Matrix4f(camera.projectionMatrix).mul(event.getModelViewMatrix())
                    .translate((float)(x - camera.pos.x), (float)(surface.pos.getY() - camera.pos.y), (float)(z - camera.pos.z));
            if (surface.axis == Direction.Axis.Z) matrix.rotateY(-(float)Math.PI / 2);
            transforms.add(RenderSystem.getDynamicUniforms().writeTransform(matrix, new Vector4f(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1())));
        }
        var target = mc.gameRenderer.mainRenderTarget();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Held portal preview",
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
            for (var transform : transforms) {
                pass.setUniform("DynamicTransforms", transform);
                pass.draw(6, 1, 0, 0);
            }
        }
    }
}
