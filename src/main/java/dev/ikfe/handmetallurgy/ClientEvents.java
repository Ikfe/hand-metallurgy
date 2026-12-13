package dev.ikfe.handmetallurgy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** The firebox can be aimed at as a whole cell, but its selection frame is drawn only around the clay tray. */
public final class ClientEvents {
    private static final VoxelShape TRAY = Block.box(0, 0, 0, 16, 4, 16);

    private ClientEvents() {
    }

    public static void onHighlight(RenderHighlightEvent.Block event) {
        HitResult target = event.getTarget();
        Level level = Minecraft.getInstance().level;
        if (level == null || !(target instanceof BlockHitResult hit)) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.getBlockState(pos).is(ModBlocks.FURNACE_CORE.get())) {
            return;
        }
        event.setCanceled(true);
        Vec3 camera = event.getCamera().getPosition();
        VertexConsumer consumer = event.getMultiBufferSource().getBuffer(RenderType.lines());
        PoseStack.Pose pose = event.getPoseStack().last();
        double ox = pos.getX() - camera.x;
        double oy = pos.getY() - camera.y;
        double oz = pos.getZ() - camera.z;
        TRAY.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float dx = (float) (x2 - x1);
            float dy = (float) (y2 - y1);
            float dz = (float) (z2 - z1);
            float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= length;
            dy /= length;
            dz /= length;
            consumer.addVertex(pose, (float) (x1 + ox), (float) (y1 + oy), (float) (z1 + oz))
                    .setColor(0, 0, 0, 102).setNormal(pose, dx, dy, dz);
            consumer.addVertex(pose, (float) (x2 + ox), (float) (y2 + oy), (float) (z2 + oz))
                    .setColor(0, 0, 0, 102).setNormal(pose, dx, dy, dz);
        });
    }
}
