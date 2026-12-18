package com.mark.planetcraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/** Sky of the Singularity Frontier: black, with stars and a distant black hole in a nebula. */
public class SingularitySky extends DimensionSpecialEffects {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("planetcraft", "singularity_sky");
    private static final ResourceLocation BLACK_HOLE = ResourceLocation.fromNamespaceAndPath("planetcraft", "textures/environment/accretion_disk.png");
    private static final float DISTANCE = 100.0f;
    private static final int STARS = 1800;

    public SingularitySky() {
        super(Float.NaN, false, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return new Vec3(0.008, 0.004, 0.016);
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera,
                             Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        if (isFoggy) {
            return true;
        }
        setupFog.run();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder stars = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Random rng = new Random(10842L);
        for (int i = 0; i < STARS; i++) {
            Vector3f direction = new Vector3f((float) rng.nextGaussian(), (float) rng.nextGaussian(), (float) rng.nextGaussian()).normalize();
            float size = 0.08f + rng.nextFloat() * rng.nextFloat() * 0.22f;
            int alpha = 90 + rng.nextInt(166);
            // Bluish to warm white
            int warmth = rng.nextInt(70);
            int color = alpha << 24 | (185 + warmth) << 16 | 210 << 8 | (255 - warmth);
            square(direction, size, (corner, u, v) -> stars.addVertex(modelViewMatrix, corner.x, corner.y, corner.z).setColor(color));
        }
        BufferUploader.drawWithShader(stars.buildOrThrow());

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, BLACK_HOLE);
        BufferBuilder hole = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        square(new Vector3f(0.35f, 0.5f, -0.8f).normalize(), 48.0f,
                (corner, u, v) -> hole.addVertex(modelViewMatrix, corner.x, corner.y, corner.z).setUv(u, v));
        BufferUploader.drawWithShader(hole.buildOrThrow());

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        return true;
    }

    private interface Vertex {
        void add(Vector3f position, float u, float v);
    }

    /** A square of side 2 * half facing the viewer, in the given direction. */
    private static void square(Vector3f direction, float half, Vertex vertex) {
        Vector3f center = new Vector3f(direction).mul(DISTANCE);
        Vector3f up = Math.abs(direction.y) > 0.99f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f right = new Vector3f(direction).cross(up).normalize().mul(half);
        Vector3f top = new Vector3f(right).cross(direction).normalize().mul(half);
        vertex.add(new Vector3f(center).sub(right).add(top), 0, 0);
        vertex.add(new Vector3f(center).sub(right).sub(top), 0, 1);
        vertex.add(new Vector3f(center).add(right).sub(top), 1, 1);
        vertex.add(new Vector3f(center).add(right).add(top), 1, 0);
    }
}
