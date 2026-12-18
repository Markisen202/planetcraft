package com.mark.planetcraft.client;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.block.HarvesterLauncherBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** While a T4 harvester devours a planet: a black hole above the launcher, and the harvester falling into it. */
public class HarvesterLauncherRenderer implements BlockEntityRenderer<HarvesterLauncherBlockEntity> {
    private static final float HEIGHT = 4.0f; // of the black hole above the launcher's centre
    private static final float FALL_TICKS = 100;
    private static final int SEGMENTS = 64;
    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "textures/misc/white.png");

    public HarvesterLauncherRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(HarvesterLauncherBlockEntity launcher, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (!launcher.isDevouring() || launcher.getLevel() == null) return;
        float age = Math.max(0, launcher.getLevel().getGameTime() - launcher.getDevourStart() + partialTick);
        float opened = Math.min(1, age / 40);

        pose.pushPose();
        pose.translate(0.5, 0.5 + HEIGHT, 0.5);

        blackHole(pose, buffers, age, opened);

        // The harvester spirals up into it, shrinking
        if (age < FALL_TICKS) {
            float fallen = age / FALL_TICKS;
            float radius = 2.0f * (float) Math.sin(fallen * Math.PI);
            float angle = fallen * fallen * 30;
            pose.translate(Math.cos(angle) * radius, -HEIGHT * (1 - fallen * fallen), Math.sin(angle) * radius);
            pose.mulPose(Axis.YP.rotationDegrees(age * age * 0.3f));
            float shrink = 2.0f * (1 - fallen * fallen);
            pose.scale(shrink, shrink, shrink);
            item(launcher.getHarvester(), launcher, pose, buffers, ItemDisplayContext.GROUND);
        }
        pose.popPose();
    }

    /** A black sphere, the bright ring hugging it and the disk of matter spiralling in. */
    private static void blackHole(PoseStack pose, MultiBufferSource buffers, float age, float opened) {
        if (opened <= 0) return;
        float pulse = 1 + 0.03f * (float) Math.sin(age * 0.15);
        pose.pushPose();
        pose.scale(opened * pulse, opened * pulse, opened * pulse);

        sphere(pose.last(), buffers.getBuffer(RenderType.entitySolid(WHITE)), 1.0f);
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));

        // Light bent around the horizon: always a circle, whichever side it is seen from
        pose.pushPose();
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        ring(pose.last(), glow, 0.98f, 1.12f, new int[] {255, 245, 255, 255}, new int[] {220, 130, 255, 230}, 0, 0);
        ring(pose.last(), glow, 1.12f, 1.75f, new int[] {190, 80, 255, 170}, new int[] {70, 10, 160, 0}, age * 0.05f, 0.25f);
        pose.popPose();

        // The accretion disk, slightly tilted; the inner lanes run ahead of the outer ones
        pose.mulPose(Axis.XP.rotationDegrees(12));
        pose.mulPose(Axis.ZP.rotationDegrees(8));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        float[] radii = {1.25f, 1.6f, 2.0f, 2.5f, 3.1f, 3.8f};
        int[][] colors = {{255, 240, 255, 0}, {255, 215, 255, 250}, {225, 110, 255, 220},
                {150, 50, 240, 160}, {90, 20, 190, 90}, {40, 0, 110, 0}};
        for (int i = 0; i + 1 < radii.length; i++) {
            ring(pose.last(), glow, radii[i], radii[i + 1], colors[i], colors[i + 1], age * (0.22f - 0.03f * i), 0.45f);
        }
        pose.popPose();
    }

    /** A flat ring in the XY plane. {@code streaks} is how strongly spiral arms, turned by {@code spin}, show. */
    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, float inner, float outer, int[] innerColor,
                             int[] outerColor, float spin, float streaks) {
        for (int i = 0; i < SEGMENTS; i++) {
            double from = Math.PI * 2 * i / SEGMENTS;
            double to = Math.PI * 2 * (i + 1) / SEGMENTS;
            corner(pose, buffer, inner, from, innerColor, spin, streaks);
            corner(pose, buffer, outer, from, outerColor, spin, streaks);
            corner(pose, buffer, outer, to, outerColor, spin, streaks);
            corner(pose, buffer, inner, to, innerColor, spin, streaks);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float radius, double angle, int[] color,
                               float spin, float streaks) {
        // Spiral arms: their phase depends on the radius, so they wind inwards
        double wave = 0.5 + 0.3 * Math.sin(3 * (angle - spin) + radius * 3.5) + 0.2 * Math.sin(7 * (angle - spin) - radius * 2);
        int alpha = (int) (color[3] * (1 - streaks * (1 - wave)));
        float x = (float) Math.cos(angle) * radius;
        float y = (float) Math.sin(angle) * radius;
        vertex(pose, buffer, x, y, 0, color[0], color[1], color[2], alpha);
    }

    private static void sphere(PoseStack.Pose pose, VertexConsumer buffer, float radius) {
        int rows = 16;
        for (int row = 0; row < rows; row++) {
            double low = Math.PI * row / rows - Math.PI / 2;
            double high = Math.PI * (row + 1) / rows - Math.PI / 2;
            for (int i = 0; i < SEGMENTS; i++) {
                double from = Math.PI * 2 * i / SEGMENTS;
                double to = Math.PI * 2 * (i + 1) / SEGMENTS;
                point(pose, buffer, radius, low, from);
                point(pose, buffer, radius, high, from);
                point(pose, buffer, radius, high, to);
                point(pose, buffer, radius, low, to);
            }
        }
    }

    private static void point(PoseStack.Pose pose, VertexConsumer buffer, float radius, double latitude, double longitude) {
        double around = Math.cos(latitude) * radius;
        vertex(pose, buffer, (float) (Math.cos(longitude) * around), (float) (Math.sin(latitude) * radius),
                (float) (Math.sin(longitude) * around), 0, 0, 0, 255);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z,
                               int red, int green, int blue, int alpha) {
        buffer.addVertex(pose, x, y, z).setColor(red, green, blue, alpha).setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private static void item(ItemStack stack, HarvesterLauncherBlockEntity launcher, PoseStack pose,
                             MultiBufferSource buffers, ItemDisplayContext context) {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, context, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, launcher.getLevel(), 0);
    }

    @Override
    public boolean shouldRenderOffScreen(HarvesterLauncherBlockEntity launcher) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(HarvesterLauncherBlockEntity launcher) {
        return new AABB(launcher.getBlockPos()).inflate(5, 0, 5).expandTowards(0, HEIGHT + 3, 0);
    }
}
