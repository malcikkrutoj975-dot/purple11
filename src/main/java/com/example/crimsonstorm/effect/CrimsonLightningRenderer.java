package com.example.crimsonstorm.effect;

import com.example.crimsonstorm.item.CrimsonGauntletItem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 100% кастомный 3D-рендер багровых молний, энергетических осколков,
 * ударных колец, вспышек и дуг на руке. Ни одна ванильная частица Minecraft не используется.
 */
public class CrimsonLightningRenderer {

    private static class BoltSegment {
        final List<Vec3d> points;
        final float thickness;
        final boolean darkCore;

        BoltSegment(List<Vec3d> points, float thickness, boolean darkCore) {
            this.points = points;
            this.thickness = thickness;
            this.darkCore = darkCore;
        }
    }

    private static class ShockwaveRing {
        final Vec3d center;
        final float maxRadius;
        final long createdAt;
        final long durationMs;
        final boolean darkCore;

        ShockwaveRing(Vec3d center, float maxRadius, long durationMs, boolean darkCore) {
            this.center = center;
            this.maxRadius = maxRadius;
            this.createdAt = System.currentTimeMillis();
            this.durationMs = durationMs;
            this.darkCore = darkCore;
        }
    }

    private static class EnergyShard {
        Vec3d pos;
        Vec3d vel;
        final float size;
        final boolean darkCore;
        final long createdAt;
        final long durationMs;

        EnergyShard(Vec3d pos, Vec3d vel, float size, boolean darkCore, long durationMs) {
            this.pos = pos;
            this.vel = vel;
            this.size = size;
            this.darkCore = darkCore;
            this.createdAt = System.currentTimeMillis();
            this.durationMs = durationMs;
        }
    }

    private static class ImpactFlashOrb {
        final Vec3d center;
        final float maxRadius;
        final long createdAt;
        final long durationMs;

        ImpactFlashOrb(Vec3d center, float maxRadius, long durationMs) {
            this.center = center;
            this.maxRadius = maxRadius;
            this.createdAt = System.currentTimeMillis();
            this.durationMs = durationMs;
        }
    }

    private static class BoltInstance {
        final Vec3d start;
        final Vec3d end;
        final int mode;
        final float intensity;
        final long createdAt;
        final long durationMs;
        final List<BoltSegment> segments = new ArrayList<>();

        BoltInstance(Vec3d start, Vec3d end, int mode, float intensity, Random random) {
            this.start = start;
            this.end = end;
            this.mode = mode;
            this.intensity = intensity;
            this.createdAt = System.currentTimeMillis();
            this.durationMs = switch (mode) {
                case 1 -> 480L;
                case 2 -> 560L;
                case 3 -> 360L;
                case 4 -> 540L;
                case 5 -> 160L; // Быстрая дуга на руке
                default -> 280L;
            };

            if (mode == 2) {
                // Сфера и корона багровых молний вокруг игрока
                for (int ring = 0; ring < 14; ring++) {
                    double angle1 = (Math.PI * 2 * ring) / 14.0;
                    double angle2 = angle1 + (Math.PI * 2 / 14.0);
                    double r = 4.6 * intensity;
                    Vec3d p1 = start.add(Math.cos(angle1) * r, (random.nextDouble() - 0.3) * 2.6, Math.sin(angle1) * r);
                    Vec3d p2 = start.add(Math.cos(angle2) * r, (random.nextDouble() - 0.3) * 2.6, Math.sin(angle2) * r);
                    segments.add(new BoltSegment(generateBoltPoints(p1, p2, 8, 0.55f, random), 0.17f, false));
                    segments.add(new BoltSegment(generateBoltPoints(start, p1, 10, 0.72f, random), 0.22f, true));
                }
            } else if (mode == 5) {
                // Мини-дуги вокруг перчатки в руке
                segments.add(new BoltSegment(generateBoltPoints(start, end, 6, 0.14f, random), 0.045f, false));
            } else {
                int steps = (mode == 1 || mode == 4) ? 20 : 13;
                float mainThick = (mode == 4) ? 0.36f : ((mode == 1) ? 0.28f : 0.16f);
                List<Vec3d> mainPts = generateBoltPoints(start, end, steps, 0.68f * intensity, random);
                segments.add(new BoltSegment(mainPts, mainThick, mode == 1 || mode == 4));

                // Двойная переплетённая спиральная дуга
                List<Vec3d> twinPts = generateBoltPoints(start, end, steps, 0.88f * intensity, random);
                segments.add(new BoltSegment(twinPts, mainThick * 0.68f, false));

                int branchCount = (mode == 1 || mode == 4) ? 12 : (mode == 3 ? 7 : 4);
                for (int b = 0; b < branchCount; b++) {
                    double t = 0.10 + random.nextDouble() * 0.82;
                    Vec3d origin = start.lerp(end, t);
                    Vec3d target = origin.add(
                            (random.nextDouble() - 0.5) * 6.0 * intensity,
                            (random.nextDouble() - 0.35) * 4.5 * intensity,
                            (random.nextDouble() - 0.5) * 6.0 * intensity
                    );
                    segments.add(new BoltSegment(
                            generateBoltPoints(origin, target, 7, 0.58f * intensity, random),
                            mainThick * 0.50f,
                            b % 2 == 0 && (mode == 1 || mode == 4)
                    ));
                }
            }
        }

        private List<Vec3d> generateBoltPoints(Vec3d a, Vec3d b, int steps, float jitter, Random random) {
            List<Vec3d> pts = new ArrayList<>(steps + 1);
            pts.add(a);
            for (int i = 1; i < steps; i++) {
                double frac = (double) i / steps;
                Vec3d base = a.lerp(b, frac);
                double env = Math.sin(frac * Math.PI);
                pts.add(base.add(
                        (random.nextDouble() - 0.5) * 2.0 * jitter * env,
                        (random.nextDouble() - 0.5) * 2.0 * jitter * env,
                        (random.nextDouble() - 0.5) * 2.0 * jitter * env
                ));
            }
            pts.add(b);
            return pts;
        }
    }

    private static final List<BoltInstance> ACTIVE_BOLTS = new ArrayList<>();
    private static final List<ShockwaveRing> ACTIVE_RINGS = new ArrayList<>();
    private static final List<EnergyShard> ACTIVE_SHARDS = new ArrayList<>();
    private static final List<ImpactFlashOrb> ACTIVE_FLASH_ORBS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static float screenShake = 0.0f;
    private static float impactFlashAlpha = 0.0f;
    private static int handAuraTicks = 0;

    public static void spawnBolt(Vec3d start, Vec3d end, int mode, float intensity) {
        ACTIVE_BOLTS.add(new BoltInstance(start, end, mode, intensity, RANDOM));

        if (mode == 1) {
            screenShake = Math.max(screenShake, 0.36f * intensity);
            impactFlashAlpha = Math.max(impactFlashAlpha, 0.40f);
            ACTIVE_RINGS.add(new ShockwaveRing(end, 4.8f * intensity, 440L, true));
            ACTIVE_RINGS.add(new ShockwaveRing(end, 3.0f * intensity, 300L, false));
            ACTIVE_FLASH_ORBS.add(new ImpactFlashOrb(end, 2.2f * intensity, 220L));
        } else if (mode == 2) {
            screenShake = Math.max(screenShake, 0.30f * intensity);
            impactFlashAlpha = Math.max(impactFlashAlpha, 0.34f);
            ACTIVE_RINGS.add(new ShockwaveRing(start.subtract(0, 0.85, 0), 7.8f * intensity, 540L, true));
            ACTIVE_RINGS.add(new ShockwaveRing(start.subtract(0, 0.85, 0), 5.2f * intensity, 390L, false));
            ACTIVE_FLASH_ORBS.add(new ImpactFlashOrb(start, 3.2f * intensity, 260L));
        } else if (mode == 3) {
            screenShake = Math.max(screenShake, 0.18f * intensity);
            impactFlashAlpha = Math.max(impactFlashAlpha, 0.22f);
            ACTIVE_RINGS.add(new ShockwaveRing(end.subtract(0, 0.85, 0), 3.8f * intensity, 340L, false));
            ACTIVE_FLASH_ORBS.add(new ImpactFlashOrb(end, 1.8f * intensity, 200L));
        } else if (mode == 4) {
            screenShake = Math.max(screenShake, 0.44f * intensity);
            impactFlashAlpha = Math.max(impactFlashAlpha, 0.50f);
            ACTIVE_RINGS.add(new ShockwaveRing(end.add(0, 0.1, 0), 6.8f * intensity, 500L, true));
            ACTIVE_RINGS.add(new ShockwaveRing(end.add(0, 0.1, 0), 4.2f * intensity, 360L, false));
            ACTIVE_FLASH_ORBS.add(new ImpactFlashOrb(end.add(0, 0.5, 0), 3.5f * intensity, 280L));
        } else if (mode == 0) {
            ACTIVE_FLASH_ORBS.add(new ImpactFlashOrb(end, 1.2f * intensity, 160L));
        }

        // Спавн кастомных 3D-осколков/искр энергии (вместо ванильных частиц)
        int shardCount = (mode == 1 || mode == 2 || mode == 4) ? 55 : 26;
        for (int i = 0; i < shardCount; i++) {
            double t = RANDOM.nextDouble();
            Vec3d origin = (mode == 2)
                    ? start.add((RANDOM.nextDouble() - 0.5) * 4.5, (RANDOM.nextDouble() - 0.2) * 2.5, (RANDOM.nextDouble() - 0.5) * 4.5)
                    : start.lerp(end, t);

            Vec3d velocity = new Vec3d(
                    (RANDOM.nextDouble() - 0.5) * 0.42 * intensity,
                    (RANDOM.nextDouble() - 0.25) * 0.38 * intensity,
                    (RANDOM.nextDouble() - 0.5) * 0.42 * intensity
            );
            float shardSize = (0.05f + RANDOM.nextFloat() * 0.08f) * intensity;
            long lifeMs = 260L + RANDOM.nextInt(260);
            ACTIVE_SHARDS.add(new EnergyShard(origin, velocity, shardSize, i % 3 == 0 && (mode == 1 || mode == 4), lifeMs));
        }
    }

    public static void tickClientAura(MinecraftClient client) {
        if (client.player == null || client.world == null) return;

        boolean holding = client.player.getMainHandStack().getItem() instanceof CrimsonGauntletItem
                || client.player.getOffHandStack().getItem() instanceof CrimsonGauntletItem;

        if (!holding) return;

        handAuraTicks++;
        if (handAuraTicks % 4 == 0) {
            Vec3d look = client.player.getRotationVec(1.0f).normalize();
            Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
            if (right.lengthSquared() < 1e-4) right = new Vec3d(1, 0, 0);
            else right = right.normalize();

            Vec3d handPos = client.player.getEyePos()
                    .add(look.multiply(0.55))
                    .add(right.multiply(0.32))
                    .subtract(0, 0.25, 0);

            Vec3d p1 = handPos.add(
                    (RANDOM.nextDouble() - 0.5) * 0.28,
                    (RANDOM.nextDouble() - 0.5) * 0.28,
                    (RANDOM.nextDouble() - 0.5) * 0.28
            );
            Vec3d p2 = handPos.add(
                    (RANDOM.nextDouble() - 0.5) * 0.32,
                    (RANDOM.nextDouble() - 0.5) * 0.32,
                    (RANDOM.nextDouble() - 0.5) * 0.32
            );
            ACTIVE_BOLTS.add(new BoltInstance(p1, p2, 5, 0.5f, RANDOM));
        }
    }

    public static void renderHudFlash(DrawContext drawContext, float tickDelta) {
        if (impactFlashAlpha <= 0.005f) return;

        MinecraftClient client = MinecraftClient.getInstance();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();

        int alpha = MathHelper.clamp((int) (impactFlashAlpha * 255), 0, 145);
        int color = (alpha << 24) | 0xDC0A1E;
        drawContext.fill(0, 0, width, height, color);

        impactFlashAlpha *= 0.84f;
    }

    public static void onWorldRender(WorldRenderContext context) {
        long now = System.currentTimeMillis();
        ACTIVE_BOLTS.removeIf(b -> now - b.createdAt > b.durationMs);
        ACTIVE_RINGS.removeIf(r -> now - r.createdAt > r.durationMs);
        ACTIVE_SHARDS.removeIf(s -> now - s.createdAt > s.durationMs);
        ACTIVE_FLASH_ORBS.removeIf(o -> now - o.createdAt > o.durationMs);

        if (ACTIVE_BOLTS.isEmpty() && ACTIVE_RINGS.isEmpty() && ACTIVE_SHARDS.isEmpty()
                && ACTIVE_FLASH_ORBS.isEmpty() && screenShake <= 0.001f) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (screenShake > 0.001f && client.player != null) {
            float yawOffset = (RANDOM.nextFloat() - 0.5f) * 2.0f * screenShake * 18.0f;
            float pitchOffset = (RANDOM.nextFloat() - 0.5f) * 2.0f * screenShake * 14.0f;
            client.player.setYaw(client.player.getYaw() + yawOffset * 0.16f);
            client.player.setPitch(MathHelper.clamp(client.player.getPitch() + pitchOffset * 0.16f, -90f, 90f));
            screenShake *= 0.80f;
        }

        MatrixStack matrices = context.matrixStack();
        Vec3d camPos = context.camera().getPos();
        if (matrices == null) return;

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SrcFactor.SRC_ALPHA,
                GlStateManager.DstFactor.ONE,
                GlStateManager.SrcFactor.ONE,
                GlStateManager.DstFactor.ZERO
        );
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        Tessellator tessellator = Tessellator.getInstance();
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // 1. Рендер объёмных 3D-лент молний
        for (BoltInstance bolt : ACTIVE_BOLTS) {
            long elapsed = now - bolt.createdAt;
            float life = 1.0f - ((float) elapsed / bolt.durationMs);
            int outerAlpha = MathHelper.clamp((int) (life * 195), 0, 255);
            int coreAlpha = MathHelper.clamp((int) (life * 255), 0, 255);

            for (BoltSegment seg : bolt.segments) {
                BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
                List<Vec3d> pts = seg.points;
                float wOuter = seg.thickness * (0.75f + 0.55f * life);
                float wInner = wOuter * 0.42f;

                for (int i = 0; i < pts.size() - 1; i++) {
                    Vec3d p1 = pts.get(i);
                    Vec3d p2 = pts.get(i + 1);
                    Vec3d dir = p2.subtract(p1);
                    if (dir.lengthSquared() < 1e-6) continue;

                    Vec3d toCam = camPos.subtract(p1);
                    Vec3d side = dir.crossProduct(toCam);
                    if (side.lengthSquared() < 1e-6) {
                        side = new Vec3d(0, 1, 0);
                    } else {
                        side = side.normalize();
                    }

                    drawRibbonQuad(buffer, matrix, p1, p2, side.multiply(wOuter), 245, 14, 30, outerAlpha);

                    if (seg.darkCore) {
                        drawRibbonQuad(buffer, matrix, p1, p2, side.multiply(wInner), 35, 0, 8, coreAlpha);
                    } else {
                        drawRibbonQuad(buffer, matrix, p1, p2, side.multiply(wInner), 255, 155, 165, coreAlpha);
                    }
                }
                BufferRenderer.drawWithGlobalProgram(buffer.end());
            }
        }

        // 2. Рендер расширяющихся ударных волн на земле
        for (ShockwaveRing ring : ACTIVE_RINGS) {
            long elapsed = now - ring.createdAt;
            float progress = (float) elapsed / ring.durationMs;
            float life = 1.0f - progress;
            float radius = 0.5f + ring.maxRadius * (float) Math.sqrt(progress);
            float bandWidth = 0.48f * life;
            int alpha = MathHelper.clamp((int) (life * 220), 0, 255);

            BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            int steps = 40;
            for (int i = 0; i < steps; i++) {
                double a1 = (Math.PI * 2 * i) / steps;
                double a2 = (Math.PI * 2 * (i + 1)) / steps;

                Vec3d in1 = ring.center.add(Math.cos(a1) * Math.max(0.1, radius - bandWidth), 0.05, Math.sin(a1) * Math.max(0.1, radius - bandWidth));
                Vec3d out1 = ring.center.add(Math.cos(a1) * radius, 0.05, Math.sin(a1) * radius);
                Vec3d out2 = ring.center.add(Math.cos(a2) * radius, 0.05, Math.sin(a2) * radius);
                Vec3d in2 = ring.center.add(Math.cos(a2) * Math.max(0.1, radius - bandWidth), 0.05, Math.sin(a2) * Math.max(0.1, radius - bandWidth));

                int r = ring.darkCore ? 185 : 255;
                int g = ring.darkCore ? 8 : 45;
                int b = ring.darkCore ? 20 : 60;

                buffer.vertex(matrix, (float) in1.x, (float) in1.y, (float) in1.z).color(r, g, b, alpha);
                buffer.vertex(matrix, (float) out1.x, (float) out1.y, (float) out1.z).color(r, g, b, 0);
                buffer.vertex(matrix, (float) out2.x, (float) out2.y, (float) out2.z).color(r, g, b, 0);
                buffer.vertex(matrix, (float) in2.x, (float) in2.y, (float) in2.z).color(r, g, b, alpha);
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end());
        }

        // 3. Рендер кастомных 3D-осколков/искр энергии (вытянутые по вектору скорости светящиеся ромбы)
        if (!ACTIVE_SHARDS.isEmpty()) {
            BufferBuilder shardBuf = tessellator.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (EnergyShard shard : ACTIVE_SHARDS) {
                long elapsed = now - shard.createdAt;
                float life = 1.0f - ((float) elapsed / shard.durationMs);
                shard.pos = shard.pos.add(shard.vel.multiply(0.18));
                shard.vel = shard.vel.multiply(0.95).add(0, -0.008, 0);

                Vec3d tail = shard.pos.subtract(shard.vel.multiply(3.2));
                Vec3d dir = shard.pos.subtract(tail);
                if (dir.lengthSquared() < 1e-6) dir = new Vec3d(0, 0.1, 0);

                Vec3d toCam = camPos.subtract(shard.pos);
                Vec3d side = dir.crossProduct(toCam);
                if (side.lengthSquared() < 1e-6) side = new Vec3d(1, 0, 0);
                else side = side.normalize().multiply(shard.size * life);

                int alpha = MathHelper.clamp((int) (life * 240), 0, 255);
                if (shard.darkCore) {
                    drawRibbonQuad(shardBuf, matrix, tail, shard.pos, side, 90, 0, 12, alpha);
                } else {
                    drawRibbonQuad(shardBuf, matrix, tail, shard.pos, side, 255, 55, 70, alpha);
                }
            }
            BufferRenderer.drawWithGlobalProgram(shardBuf.end());
        }

        // 4. Рендер 3D-сфер вспышки в точке удара
        for (ImpactFlashOrb orb : ACTIVE_FLASH_ORBS) {
            long elapsed = now - orb.createdAt;
            float progress = (float) elapsed / orb.durationMs;
            float life = 1.0f - progress;
            float r = orb.maxRadius * (float) Math.sin(progress * Math.PI * 0.75);
            int alpha = MathHelper.clamp((int) (life * 190), 0, 255);

            Vec3d toCam = camPos.subtract(orb.center);
            if (toCam.lengthSquared() < 1e-6) toCam = new Vec3d(0, 0, 1);
            else toCam = toCam.normalize();

            Vec3d right = toCam.crossProduct(new Vec3d(0, 1, 0));
            if (right.lengthSquared() < 1e-6) right = new Vec3d(1, 0, 0);
            else right = right.normalize();
            Vec3d up = right.crossProduct(toCam).normalize();

            BufferBuilder orbBuf = tessellator.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            int slices = 24;
            for (int i = 0; i < slices; i++) {
                double a1 = (Math.PI * 2 * i) / slices;
                double a2 = (Math.PI * 2 * (i + 1)) / slices;
                Vec3d p1 = orb.center.add(right.multiply(Math.cos(a1) * r)).add(up.multiply(Math.sin(a1) * r));
                Vec3d p2 = orb.center.add(right.multiply(Math.cos(a2) * r)).add(up.multiply(Math.sin(a2) * r));

                orbBuf.vertex(matrix, (float) orb.center.x, (float) orb.center.y, (float) orb.center.z).color(255, 180, 185, alpha);
                orbBuf.vertex(matrix, (float) p1.x, (float) p1.y, (float) p1.z).color(235, 12, 28, 0);
                orbBuf.vertex(matrix, (float) p2.x, (float) p2.y, (float) p2.z).color(235, 12, 28, 0);
                orbBuf.vertex(matrix, (float) orb.center.x, (float) orb.center.y, (float) orb.center.z).color(255, 180, 185, alpha);
            }
            BufferRenderer.drawWithGlobalProgram(orbBuf.end());
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        matrices.pop();
    }

    private static void drawRibbonQuad(BufferBuilder buffer, Matrix4f matrix, Vec3d p1, Vec3d p2, Vec3d offset,
                                       int r, int g, int b, int a) {
        Vec3d v1 = p1.subtract(offset);
        Vec3d v2 = p1.add(offset);
        Vec3d v3 = p2.add(offset);
        Vec3d v4 = p2.subtract(offset);

        buffer.vertex(matrix, (float) v1.x, (float) v1.y, (float) v1.z).color(r, g, b, a);
        buffer.vertex(matrix, (float) v2.x, (float) v2.y, (float) v2.z).color(r, g, b, a);
        buffer.vertex(matrix, (float) v3.x, (float) v3.y, (float) v3.z).color(r, g, b, a);
        buffer.vertex(matrix, (float) v4.x, (float) v4.y, (float) v4.z).color(r, g, b, a);
    }
}
