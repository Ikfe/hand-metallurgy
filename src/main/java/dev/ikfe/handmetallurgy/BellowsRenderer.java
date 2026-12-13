package dev.ikfe.handmetallurgy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the bellows and moves the top board smoothly: resting position is open, a squeeze closes it and lets it
 * open again (cosine curve, 1.5 s). Geometry is written in pixels for the bellows facing south (tuyere at +z).
 */
public class BellowsRenderer implements BlockEntityRenderer<BellowsBlockEntity> {
    private static final ResourceLocation PLANKS = ResourceLocation.withDefaultNamespace("block/oak_planks");
    private static final ResourceLocation LEATHER =
            ResourceLocation.fromNamespaceAndPath(HandMetallurgy.MOD_ID, "block/bellows_leather");
    private static final double MAX_OPEN = Math.toRadians(32);
    private static final int FOLDS = 6;
    private static final float X1 = 2;
    private static final float X2 = 14;
    private static final float HINGE_Y = 6;
    private static final float HINGE_Z = 11;
    private static final float LENGTH = 11;

    public BellowsRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BellowsBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int light, int overlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.is(ModBlocks.BELLOWS.get())) {
            return;
        }
        double t = (level.getGameTime() - be.animStart + partialTick) / BellowsBlockEntity.ANIMATION_TICKS;
        double open = t < 0 || t >= 1 ? 1.0 : 0.5 + 0.5 * Math.cos(2 * Math.PI * t);
        double theta = MAX_OPEN * open;

        var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        TextureAtlasSprite planks = atlas.apply(PLANKS);
        TextureAtlasSprite leather = atlas.apply(LEATHER);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));

        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.getValue(BellowsBlock.FACING).toYRot()));
        poseStack.translate(-0.5, 0, -0.5);
        poseStack.scale(1 / 16f, 1 / 16f, 1 / 16f);

        // fixed boards: back plate (against the nozzle) and bottom board
        box(vc, poseStack, planks, X1, 0, HINGE_Z, X2, 8, HINGE_Z + 2, light, overlay);
        box(vc, poseStack, planks, X1, 0, 0, X2, 2, HINGE_Z, light, overlay);

        // leather folds fan out between the bottom board and the lifted top board
        float yFar = (float) (HINGE_Y + LENGTH * Math.sin(theta));
        float zFar = (float) (HINGE_Z - LENGTH * Math.cos(theta));
        for (int i = 0; i < FOLDS; i++) {
            float a0 = i / (float) FOLDS;
            float a1 = (i + 1) / (float) FOLDS;
            float shade = i % 2 == 0 ? 1.0f : 0.68f;
            for (float x : new float[]{X1, X2}) {
                float nx = x == X1 ? -1 : 1;
                float b0 = 2 + 4 * a0;
                float b1 = 2 + 4 * a1;
                float f0 = 2 + (yFar - 2) * a0;
                float f1 = 2 + (yFar - 2) * a1;
                quad(vc, poseStack, leather, light, overlay, shade, nx, 0, 0,
                        x, b0, HINGE_Z, HINGE_Z, b0,
                        x, b1, HINGE_Z, HINGE_Z, b1,
                        x, f1, zFar, zFar, f1,
                        x, f0, zFar, zFar, f0);
            }
        }
        // far end of the folds, so the bellows are not hollow
        quad(vc, poseStack, leather, light, overlay, 0.55f, 0, 0, -1,
                X1, 2, zFar, X1, 2,
                X2, 2, zFar, X2, 2,
                X2, yFar, zFar, X2, yFar,
                X1, yFar, zFar, X1, yFar);

        // top board turns about the hinge at the back
        poseStack.pushPose();
        poseStack.translate(0, HINGE_Y, HINGE_Z);
        poseStack.mulPose(Axis.XP.rotation((float) theta));
        box(vc, poseStack, planks, X1, 0, -LENGTH, X2, 2, 0, light, overlay);
        poseStack.popPose();

        poseStack.popPose();
    }

    /** Axis-aligned box, texture mapped from the coordinates. */
    private static void box(VertexConsumer vc, PoseStack ps, TextureAtlasSprite s, float x1, float y1, float z1,
                            float x2, float y2, float z2, int light, int overlay) {
        float w = x2 - x1;
        float h = y2 - y1;
        float d = z2 - z1;
        quad(vc, ps, s, light, overlay, 0.8f, 0, 0, -1, x1, y1, z1, 0, h, x2, y1, z1, w, h, x2, y2, z1, w, 0, x1, y2, z1, 0, 0);
        quad(vc, ps, s, light, overlay, 0.8f, 0, 0, 1, x1, y1, z2, 0, h, x2, y1, z2, w, h, x2, y2, z2, w, 0, x1, y2, z2, 0, 0);
        quad(vc, ps, s, light, overlay, 0.6f, 1, 0, 0, x2, y1, z1, 0, h, x2, y1, z2, d, h, x2, y2, z2, d, 0, x2, y2, z1, 0, 0);
        quad(vc, ps, s, light, overlay, 0.6f, -1, 0, 0, x1, y1, z1, 0, h, x1, y1, z2, d, h, x1, y2, z2, d, 0, x1, y2, z1, 0, 0);
        quad(vc, ps, s, light, overlay, 1.0f, 0, 1, 0, x1, y2, z1, 0, 0, x2, y2, z1, w, 0, x2, y2, z2, w, d, x1, y2, z2, 0, d);
        quad(vc, ps, s, light, overlay, 0.5f, 0, -1, 0, x1, y1, z1, 0, 0, x2, y1, z1, w, 0, x2, y1, z2, w, d, x1, y1, z2, 0, d);
    }

    /** One quad: four points (x, y, z, u, v), u and v in texture pixels (0..16). */
    private static void quad(VertexConsumer vc, PoseStack ps, TextureAtlasSprite s, int light, int overlay,
                             float shade, float nx, float ny, float nz,
                             float x0, float y0, float z0, float u0, float v0,
                             float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2,
                             float x3, float y3, float z3, float u3, float v3) {
        vertex(vc, ps, s, light, overlay, shade, nx, ny, nz, x0, y0, z0, u0, v0);
        vertex(vc, ps, s, light, overlay, shade, nx, ny, nz, x1, y1, z1, u1, v1);
        vertex(vc, ps, s, light, overlay, shade, nx, ny, nz, x2, y2, z2, u2, v2);
        vertex(vc, ps, s, light, overlay, shade, nx, ny, nz, x3, y3, z3, u3, v3);
    }

    private static void vertex(VertexConsumer vc, PoseStack ps, TextureAtlasSprite s, int light, int overlay,
                               float shade, float nx, float ny, float nz, float x, float y, float z, float u, float v) {
        int c = Math.round(255 * shade);
        vc.addVertex(ps.last(), x, y, z).setColor(c, c, c, 255)
                .setUv(s.getU0() + (s.getU1() - s.getU0()) * u / 16f, s.getV0() + (s.getV1() - s.getV0()) * v / 16f)
                .setOverlay(overlay).setLight(light).setNormal(ps.last(), nx, ny, nz);
    }
}
