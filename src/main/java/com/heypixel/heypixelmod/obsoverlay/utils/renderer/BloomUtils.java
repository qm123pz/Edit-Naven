package com.heypixel.heypixelmod.obsoverlay.utils.renderer;

import com.heypixel.heypixelmod.obsoverlay.Naven;
import com.heypixel.heypixelmod.obsoverlay.events.api.types.EventType;
import com.heypixel.heypixelmod.obsoverlay.events.impl.EventRender2D;
import com.heypixel.heypixelmod.obsoverlay.events.impl.EventShader;
import com.heypixel.heypixelmod.obsoverlay.utils.TimeHelper;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

public class BloomUtils {
    private static final TimeHelper timer = new TimeHelper();
    private static Framebuffer fboPing;
    private static Framebuffer fboPong;
    private static Framebuffer fboCapture;
    private static Shader blurShader;
    private static long lastWorldCaptureTick = -1L;
    private static boolean captureBegun = false;
    public static boolean worldCaptureEnabled = false;
    public static boolean isWorldCaptureEnabled() { return worldCaptureEnabled; }
    public static boolean beginWorldCapture() {
        if (!worldCaptureEnabled) return false;
        if (blurShader == null) {
            blurShader = new Shader("shadow.vert", "shadow.frag");
            fboPing = new Framebuffer();
            fboPong = new Framebuffer();
            fboCapture = new Framebuffer();
            PostProcessRenderer.init();
            System.out.println("[Bloom] init shader+fbos done (world capture)");
        }
        if (captureBegun) return false;
        fboCapture.resize();
        fboCapture.bind();
        fboCapture.setViewport();
        com.mojang.blaze3d.platform.GlStateManager._clearColor(0f, 0f, 0f, 0f);
        com.mojang.blaze3d.platform.GlStateManager._clear(16384, false);
        captureBegun = true;
        System.out.println("[Bloom] beginWorldCapture -> tex=" + fboCapture.texture);
        return true;
    }
    public static void endWorldCapture() {
        if (!captureBegun) return;
        fboCapture.unbind();
        captureBegun = false;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level != null) lastWorldCaptureTick = mc.level.getGameTime();
        System.out.println("[Bloom] endWorldCapture (tick=" + lastWorldCaptureTick + ")");
    }
    public static void onRenderAfterWorld(EventRender2D e, float fps, int strength) {
        Window window = Minecraft.getInstance().getWindow();
        if (blurShader == null) {
            blurShader = new Shader("shadow.vert", "shadow.frag");
            fboPing = new Framebuffer();
            fboPong = new Framebuffer();
            fboCapture = new Framebuffer();
            PostProcessRenderer.init();
            System.out.println("[Bloom] init shader+fbos done");
        }
        boolean shouldRefresh = false;
        if (timer.delay(1000.0 / fps)) {
            shouldRefresh = true;
            timer.reset();
        }
        if (shouldRefresh) {
            if (strength < 1) strength = 1;
            System.out.println("[Bloom] refresh frame. fps=" + fps + ", strength=" + strength +
                    ", win=" + window.getWidth() + "x" + window.getHeight());
            fboPing.resize();
            fboPong.resize();
            boolean usedWorldCapture = false;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level != null && lastWorldCaptureTick == mc.level.getGameTime()) {
                usedWorldCapture = true;
                System.out.println("[Bloom] using world-captured mask for this frame");
                fboCapture.bind();
                fboCapture.setViewport();
                GL.enableBlend();
                com.mojang.blaze3d.platform.GlStateManager._blendFunc(1, 1); // GL_ONE, GL_ONE
                GL.disableDepth();
                Naven.getInstance().getEventManager().call(new EventShader(e.getStack(), EventType.SHADOW));
                fboCapture.unbind();
                GL.enableDepth();
                GL.disableBlend();
                System.out.println("[Bloom] appended 2D SHADOW masks onto world-captured buffer");
            } else {
                fboCapture.resize();
                fboCapture.bind();
                fboCapture.setViewport();
                System.out.println("[Bloom] viewport capture=" + fboCapture.width + "x" + fboCapture.height);
                com.mojang.blaze3d.platform.GlStateManager._clearColor(0f, 0f, 0f, 0f);
                com.mojang.blaze3d.platform.GlStateManager._clear(16384, false);
                GL.disableDepth();
                GL.enableBlend();
                com.mojang.blaze3d.platform.GlStateManager._blendFunc(1, 1);
                Naven.getInstance().getEventManager().call(new EventShader(e.getStack(), EventType.SHADOW));
                int errAfterMask = org.lwjgl.opengl.GL11.glGetError();
                if (errAfterMask != 0) System.out.println("[Bloom] GL error after mask: " + errAfterMask);
                fboCapture.unbind();
                GL.enableDepth();
                GL.disableBlend();
                System.out.println("[Bloom] mask captured (2D fallback) -> tex=" + fboCapture.texture +
                        ", size=" + fboCapture.width + "x" + fboCapture.height);
            }
        }
        //修bug用的，改成false就不会在你的控制台拉屎了
        boolean DEBUG_VIS_MASK = false;
        if (DEBUG_VIS_MASK) {
            GL.enableBlend();
            com.mojang.blaze3d.platform.GlStateManager._blendFunc(1, 1);
            GL.bindTexture(fboCapture.texture);
            com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
            PostProcessRenderer.beginRender(e.getStack());
            PostProcessRenderer.render(e.getStack());
            PostProcessRenderer.endRender();
            com.mojang.blaze3d.platform.GlStateManager._blendFunc(770, 771);
            GL.disableBlend();
            System.out.println("[Bloom] DEBUG overlay: showing raw capture");
        }
        GL.enableBlend();
        blurShader.bind();
        blurShader.set("u_Size", (double) window.getWidth(), (double) window.getHeight());
        PostProcessRenderer.beginRender(e.getStack());
        if (shouldRefresh) {
            fboPing.bind();
            fboPing.setViewport();
            System.out.println("[Bloom] viewport ping=" + fboPing.width + "x" + fboPing.height);
            GL.bindTexture(fboCapture.texture);
            blurShader.set("u_Direction", 1.0, 0.0);
            PostProcessRenderer.render(e.getStack());
            fboPong.bind();
            fboPong.setViewport();
            System.out.println("[Bloom] viewport pong=" + fboPong.width + "x" + fboPong.height);
            GL.bindTexture(fboPing.texture);
            blurShader.set("u_Direction", 0.0, 1.0);
            PostProcessRenderer.render(e.getStack());
            int extraPairs = Math.max(0, strength - 1);
            System.out.println("[Bloom] extra blur pairs=" + extraPairs);
            for (int i = 0; i < extraPairs; i++) {
                fboPing.bind();
                fboPing.setViewport();
                GL.bindTexture(fboPong.texture);
                blurShader.set("u_Direction", 1.0, 0.0);
                PostProcessRenderer.render(e.getStack());
                fboPong.bind();
                fboPong.setViewport();
                GL.bindTexture(fboPing.texture);
                blurShader.set("u_Direction", 0.0, 1.0);
                PostProcessRenderer.render(e.getStack());
            }
            fboPong.unbind();
            System.out.println("[Bloom] blur finished -> tex=" + fboPong.texture +
                    ", size=" + fboPong.width + "x" + fboPong.height);
        }
        com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        GL.enableBlend();
        com.mojang.blaze3d.platform.GlStateManager._blendFunc(1, 1);
        GL.bindTexture(fboPong.texture);
        PostProcessRenderer.render(e.getStack());
        int errAfterComposite = org.lwjgl.opengl.GL11.glGetError();
        if (errAfterComposite != 0) System.out.println("[Bloom] GL error after composite: " + errAfterComposite);
        System.out.println("[Bloom] composite pass done");
        com.mojang.blaze3d.platform.GlStateManager._blendFunc(770, 771);
        GL.disableBlend();
        PostProcessRenderer.endRender();
    }
}
