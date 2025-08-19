package com.heypixel.heypixelmod.obsoverlay.modules.impl.render;

import com.heypixel.heypixelmod.obsoverlay.events.api.EventTarget;
import com.heypixel.heypixelmod.obsoverlay.events.impl.EventRender;
import com.heypixel.heypixelmod.obsoverlay.events.impl.EventShader;
import com.heypixel.heypixelmod.obsoverlay.events.api.types.EventType;
import com.heypixel.heypixelmod.obsoverlay.utils.renderer.BloomUtils;
import net.minecraft.world.phys.AABB;
import com.heypixel.heypixelmod.obsoverlay.modules.Category;
import com.heypixel.heypixelmod.obsoverlay.modules.Module;
import com.heypixel.heypixelmod.obsoverlay.modules.ModuleInfo;
import com.heypixel.heypixelmod.obsoverlay.modules.impl.combat.Aura;
import com.heypixel.heypixelmod.obsoverlay.utils.MathUtils;
import com.heypixel.heypixelmod.obsoverlay.utils.RenderUtils;
import com.heypixel.heypixelmod.obsoverlay.values.ValueBuilder;
import com.heypixel.heypixelmod.obsoverlay.values.impl.BooleanValue;
import com.heypixel.heypixelmod.obsoverlay.values.impl.FloatValue;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

@ModuleInfo(
        name = "TargetESP",
        description = "SM Play Target ESP with glow, pulse and chains",
        category = Category.RENDER
)
public class TargetESP extends Module {
    private static final Minecraft mc = Minecraft.getInstance();

    private final BooleanValue outline = ValueBuilder.create(this, "Outline/Box").setDefaultBooleanValue(true).build().getBooleanValue();
    private final BooleanValue glowHalo = ValueBuilder.create(this, "Glow Halo").setDefaultBooleanValue(true).build().getBooleanValue();
    private final BooleanValue chainRing = ValueBuilder.create(this, "Chain Ring (Upper)\u2605").setDefaultBooleanValue(true).build().getBooleanValue();
    private final BooleanValue tracer = ValueBuilder.create(this, "Tracer").setDefaultBooleanValue(true).build().getBooleanValue();
    private final FloatValue r = ValueBuilder.create(this, "Red").setDefaultFloatValue(0.95f).setMinFloatValue(0f).setMaxFloatValue(1f).setFloatStep(0.01f).build().getFloatValue();
    private final FloatValue g = ValueBuilder.create(this, "Green").setDefaultFloatValue(0.35f).setMinFloatValue(0f).setMaxFloatValue(1f).setFloatStep(0.01f).build().getFloatValue();
    private final FloatValue b = ValueBuilder.create(this, "Blue").setDefaultFloatValue(0.15f).setMinFloatValue(0f).setMaxFloatValue(1f).setFloatStep(0.01f).build().getFloatValue();
    private final FloatValue alpha = ValueBuilder.create(this, "Alpha").setDefaultFloatValue(0.9f).setMinFloatValue(0.05f).setMaxFloatValue(1f).setFloatStep(0.05f).build().getFloatValue();
    private final FloatValue pulseSpeed = ValueBuilder.create(this, "Halo Speed").setDefaultFloatValue(1.6f).setMinFloatValue(0.25f).setMaxFloatValue(6f).setFloatStep(0.05f).build().getFloatValue();
    private final FloatValue haloHeight = ValueBuilder.create(this, "Halo Height").setDefaultFloatValue(0.6f).setMinFloatValue(0.2f).setMaxFloatValue(1.6f).setFloatStep(0.05f).build().getFloatValue();
    private final FloatValue haloStrength = ValueBuilder.create(this, "Halo Glow Strength").setDefaultFloatValue(0.9f).setMinFloatValue(0.2f).setMaxFloatValue(1.5f).setFloatStep(0.05f).build().getFloatValue();
    private final FloatValue chainRadius = ValueBuilder.create(this, "Chain Radius").setDefaultFloatValue(0.7f).setMinFloatValue(0.2f).setMaxFloatValue(1.5f).setFloatStep(0.05f).build().getFloatValue();
    private final FloatValue chainWidth = ValueBuilder.create(this, "Chain Width").setDefaultFloatValue(0.22f).setMinFloatValue(0.05f).setMaxFloatValue(0.8f).setFloatStep(0.01f).build().getFloatValue();
    private final FloatValue chainRotSpeed = ValueBuilder.create(this, "Chain Rotate Speed").setDefaultFloatValue(1.2f).setMinFloatValue(0.2f).setMaxFloatValue(5f).setFloatStep(0.05f).build().getFloatValue();
    private final FloatValue chainGlow = ValueBuilder.create(this, "Chain Glow Strength").setDefaultFloatValue(0.8f).setMinFloatValue(0.2f).setMaxFloatValue(1.6f).setFloatStep(0.05f).build().getFloatValue();
    private final FloatValue lineWidth = ValueBuilder.create(this, "Line Width").setDefaultFloatValue(2.0f).setMinFloatValue(1.0f).setMaxFloatValue(6.0f).setFloatStep(0.5f).build().getFloatValue();
    private static final ResourceLocation CHAIN_TEX = new ResourceLocation("minecraft", "textures/block/chain.png");

    @EventTarget
    public void onWorldRender(EventRender e) {
        Entity raw = Aura.target;
        if (!(raw instanceof LivingEntity living)) return;
        if (mc.player == null || mc.level == null) return;
        PoseStack stack = e.getPMatrixStack();
        float pt = e.getRenderPartialTicks();
        double ix = MathUtils.interpolate(pt, raw.xo, raw.getX());
        double iz = MathUtils.interpolate(pt, raw.zo, raw.getZ());
        if ((mc.level.getGameTime() % 20) == 0) {
            System.out.println("[测试] onWorldRender: target=" + raw.getName().getString() +
                    ", halo=" + glowHalo.getCurrentValue() + ", chain=" + chainRing.getCurrentValue() +
                    ", tracer=" + tracer.getCurrentValue());
        }
        stack.pushPose();
        RenderUtils.applyRegionalRenderOffset(stack);
        boolean started = BloomUtils.beginWorldCapture();
        if (started) {
            try {
                GL11.glDepthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                GL11.glDisable(GL11.GL_CULL_FACE);
                AABB bb = living.getBoundingBox();
                if (glowHalo.getCurrentValue()) {
                    double baseY = bb.minY + 0.02;
                    float baseRadius = (float) (Math.max(0.35, living.getBbWidth() * 0.48));
                    drawGlowHalo(stack, ix, baseY, iz, baseRadius, haloHeight.getCurrentValue(), pulseSpeed.getCurrentValue(), haloStrength.getCurrentValue() * 1.2f, pt);
                }
                if (chainRing.getCurrentValue()) {
                    double yUpper = bb.maxY - Math.max(0.25, living.getBbHeight() * 0.35);
                    float radius = (float) (living.getBbWidth() * chainRadius.getCurrentValue());
                    drawUpperChainRing(stack, ix, yUpper, iz, radius, chainWidth.getCurrentValue(), chainRotSpeed.getCurrentValue(), chainGlow.getCurrentValue() * 1.2f, pt);
                }
                if ((mc.level.getGameTime() % 20) == 0) {
                    System.out.println("[测试] world mask drawn (halo=" + glowHalo.getCurrentValue() + ", chain=" + chainRing.getCurrentValue() + ")");
                }
            } finally {
                GL11.glEnable(GL11.GL_CULL_FACE);
                GL11.glDepthMask(true);
                RenderSystem.disableBlend();
                BloomUtils.endWorldCapture();
            }
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(lineWidth.getCurrentValue());
        float cr = r.getCurrentValue();
        float cg = g.getCurrentValue();
        float cb = b.getCurrentValue();
        float ca = alpha.getCurrentValue();
        AABB bb = living.getBoundingBox();
        double mx = raw.getX() - raw.xo;
        double my = raw.getY() - raw.yo;
        double mz = raw.getZ() - raw.zo;
        bb = bb.move(-mx, -my, -mz).move(mx * pt, my * pt, mz * pt);
        if (outline.getCurrentValue()) {
            AABB filled = bb.inflate(0.01);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            drawSolidBoxColored(stack, filled, cr, cg, cb, ca * 0.20f);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            drawOutlinedBoxColored(stack, bb.inflate(0.005), cr, cg, cb, ca);
        }
        if (glowHalo.getCurrentValue()) {
            double baseY = bb.minY + 0.02;
            float baseRadius = (float) (Math.max(0.35, living.getBbWidth() * 0.48));
            drawGlowHalo(stack, ix, baseY, iz, baseRadius, haloHeight.getCurrentValue(), pulseSpeed.getCurrentValue(), haloStrength.getCurrentValue(), pt);
        }
        if (chainRing.getCurrentValue()) {
            double yUpper = bb.maxY - Math.max(0.25, living.getBbHeight() * 0.35);
            float radius = (float) (living.getBbWidth() * chainRadius.getCurrentValue());
            drawUpperChainRing(stack, ix, yUpper, iz, radius, chainWidth.getCurrentValue(), chainRotSpeed.getCurrentValue(), chainGlow.getCurrentValue(), pt);
        }
        if (tracer.getCurrentValue()) {
            drawTracerToTarget(stack, ix, (bb.minY + bb.maxY) * 0.66, iz, cr, cg, cb, ca);
        }
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glDepthMask(true);
        RenderSystem.disableBlend();
        stack.popPose();
    }
    @EventTarget
    public void onShader(EventShader e) {
        if (e.getType() != EventType.SHADOW) return;
        Entity raw = Aura.target;
        if (!(raw instanceof LivingEntity living)) return;
        if (mc.player == null || mc.level == null) return;
        PoseStack stack = e.getStack();
        float pt = mc.getFrameTime();
        double ix = MathUtils.interpolate(pt, raw.xo, raw.getX());
        double iz = MathUtils.interpolate(pt, raw.zo, raw.getZ());
        AABB bb = living.getBoundingBox();
        double mx = raw.getX() - raw.xo;
        double my = raw.getY() - raw.yo;
        double mz = raw.getZ() - raw.zo;
        bb = bb.move(-mx, -my, -mz).move(mx * pt, my * pt, mz * pt);
        stack.pushPose();
        RenderUtils.applyRegionalRenderOffset(stack);
        if ((mc.level.getGameTime() % 20) == 0) {
            System.out.println("[测试] onShader(SHADOW): drawing mask. halo=" + glowHalo.getCurrentValue() +
                    ", chain=" + chainRing.getCurrentValue());
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_CULL_FACE);
        if (glowHalo.getCurrentValue()) {
            double baseY = bb.minY + 0.02;
            float baseRadius = (float) (Math.max(0.35, living.getBbWidth() * 0.48));
            drawGlowHalo(stack, ix, baseY, iz, baseRadius, haloHeight.getCurrentValue(), pulseSpeed.getCurrentValue(), haloStrength.getCurrentValue() * 1.2f, pt);
        }
        if (chainRing.getCurrentValue()) {
            double yUpper = bb.maxY - Math.max(0.25, living.getBbHeight() * 0.35);
            float radius = (float) (living.getBbWidth() * chainRadius.getCurrentValue());
            drawUpperChainRing(stack, ix, yUpper, iz, radius, chainWidth.getCurrentValue(), chainRotSpeed.getCurrentValue(), chainGlow.getCurrentValue() * 1.2f, pt);
        }
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_CULL_FACE);
        RenderSystem.disableBlend();
        stack.popPose();
    }
    private void drawSolidBoxColored(PoseStack stack, AABB bb, float r, float g, float b, float a) {
        Matrix4f matrix = stack.last().pose();
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        Tesselator.getInstance().end();
    }
    private void drawOutlinedBoxColored(PoseStack stack, AABB bb, float r, float g, float b, float a) {
        Matrix4f matrix = stack.last().pose();
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buf.begin(Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ, r, g, b, a);
        v(buf, matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ, r, g, b, a);
        Tesselator.getInstance().end();
    }
    private void drawGlowHalo(PoseStack stack, double cx, double yBase, double cz, float baseRadius, float height, float speed, float strength, float pt) {
        double t = (mc.level.getGameTime() + pt) * speed;
        float lift = (float) (Math.sin(t) * (height * 0.5f));
        float yCenter = (float) (yBase + lift + height * 0.5f);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        Matrix4f m = stack.last().pose();
        int seg = 96;
        float[] layerScale = {1.0f, 1.18f, 1.38f};
        float[] layerAlpha = {Math.min(1.0f, 0.85f * strength), 0.45f * strength, 0.22f * strength};
        float[] layerThick = {0.08f, 0.16f, 0.24f};
        for (int L = 0; L < layerScale.length; L++) {
            float radius = baseRadius * layerScale[L];
            float halfH = layerThick[L];
            GL11.glDisable(GL11.GL_CULL_FACE);
            buf.begin(Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= seg; i++) {
                double ang = Math.PI * 2 * (i / (double) seg);
                float sin = (float) Math.sin(ang);
                float cos = (float) Math.cos(ang);
                float x = (float) (cx + cos * radius);
                float z = (float) (cz + sin * radius);
                v(buf, m, x, yCenter + halfH, z, 1f, 1f, 1f, layerAlpha[L]);
                v(buf, m, x, yCenter - halfH, z, 1f, 1f, 1f, layerAlpha[L] * 0.9f);
            }
            {
                float x0 = (float) (cx + Math.cos(0.0) * radius);
                float z0 = (float) (cz + Math.sin(0.0) * radius);
                v(buf, m, x0, yCenter + halfH, z0, 1f, 1f, 1f, layerAlpha[L]);
                v(buf, m, x0, yCenter - halfH, z0, 1f, 1f, 1f, layerAlpha[L] * 0.9f);
            }
            Tesselator.getInstance().end();
            GL11.glEnable(GL11.GL_CULL_FACE);
        }
        RenderSystem.defaultBlendFunc();
    }
    private void drawUpperChainRing(PoseStack stack, double cx, double y, double cz, float radius, float width, float rotSpeed, float glowStrength, float pt) {
        double t = (mc.level.getGameTime() + pt) * rotSpeed;
        float angleOffset = (float) (t % (Math.PI * 2));
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        Matrix4f m = stack.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, CHAIN_TEX);
        int seg = 96;
        float half = width * 0.5f;
        float v0 = 0f, v1 = 1f;
        GL11.glDisable(GL11.GL_CULL_FACE);
        buf.begin(Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR_TEX);
        for (int i = 0; i <= seg; i++) {
            float k = i / (float) seg;
            double ang = angleOffset + Math.PI * 2 * k;
            float sin = (float) Math.sin(ang);
            float cos = (float) Math.cos(ang);
            float x = (float) (cx + cos * radius);
            float z = (float) (cz + sin * radius);
            float u = k * 5.0f;
            v(buf, m, x, (float) (y + half), z, 1f, 1f, 1f, 1f, u, v0);
            v(buf, m, x, (float) (y - half), z, 1f, 1f, 1f, 1f, u, v1);
        }{
            float x0 = (float) (cx + Math.cos(angleOffset) * radius);
            float z0 = (float) (cz + Math.sin(angleOffset) * radius);
            v(buf, m, x0, (float) (y + half), z0, 1f, 1f, 1f, 1f, 0f, v0);
            v(buf, m, x0, (float) (y - half), z0, 1f, 1f, 1f, 1f, 0f, v1);
        }
        Tesselator.getInstance().end();
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        float glowAlpha = Math.min(1.0f, 0.55f * glowStrength);
        for (int pass = 0; pass < 2; pass++) {
            float grow = (pass == 0 ? 0.08f : 0.16f);
            float r2 = radius + grow;
            GL11.glDisable(GL11.GL_CULL_FACE);
            buf.begin(Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= seg; i++) {
                float k = i / (float) seg;
                double ang = angleOffset + Math.PI * 2 * k;
                float sin = (float) Math.sin(ang);
                float cos = (float) Math.cos(ang);
                float x = (float) (cx + cos * r2);
                float z = (float) (cz + sin * r2);
                float a = glowAlpha * (pass == 0 ? 1.0f : 0.6f);
                v(buf, m, x, (float) (y + half * 1.15f), z, 1f, 1f, 1f, a);
                v(buf, m, x, (float) (y - half * 1.15f), z, 1f, 1f, 1f, a * 0.9f);
            }{
                float x0 = (float) (cx + Math.cos(angleOffset) * r2);
                float z0 = (float) (cz + Math.sin(angleOffset) * r2);
                float a0 = glowAlpha * (pass == 0 ? 1.0f : 0.6f);
                v(buf, m, x0, (float) (y + half * 1.15f), z0, 1f, 1f, 1f, a0);
                v(buf, m, x0, (float) (y - half * 1.15f), z0, 1f, 1f, 1f, a0 * 0.9f);
            }
            Tesselator.getInstance().end();
            GL11.glEnable(GL11.GL_CULL_FACE);
        }
        RenderSystem.defaultBlendFunc();
    }
    private void drawTracerToTarget(PoseStack stack, double tx, double ty, double tz, float cr, float cg, float cb, float ca) {
        Vec3 cam = RenderUtils.getCameraPos();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        Matrix4f m = stack.last().pose();
        GL11.glLineWidth(lineWidth.getCurrentValue());
        buf.begin(Mode.LINES, DefaultVertexFormat.POSITION_COLOR);
        v(buf, m, (float) cam.x, (float) cam.y, (float) cam.z, cr, cg, cb, ca * 0.9f);
        v(buf, m, (float) tx, (float) ty, (float) tz, cr, cg, cb, ca * 0.9f);
        Tesselator.getInstance().end();
    }
    private static void v(BufferBuilder b, Matrix4f m, float x, float y, float z, float r, float g, float bl, float a) {
        b.vertex(m, x, y, z).color(r, g, bl, a).endVertex();
    }
    private static void v(BufferBuilder b, Matrix4f m, float x, float y, float z, float r, float g, float bl, float a, float u, float v) {
        b.vertex(m, x, y, z).color(r, g, bl, a).uv(u, v).endVertex();
    }
}