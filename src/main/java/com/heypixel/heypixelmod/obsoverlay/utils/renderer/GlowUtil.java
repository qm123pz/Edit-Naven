package com.heypixel.heypixelmod.obsoverlay.utils.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;
import com.jhlabs.image.GaussianFilter;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL11.*;

public final class GlowUtil {
    private static final Map<Integer, Integer> textureCache = new HashMap<>();
    private GlowUtil() {}
    public static void drawGlow(float x, float y, float width, float height, int blurRadius, Color color) {
        if (blurRadius < 1) blurRadius = 1;
        int texW = Math.max(1, Math.round(width + blurRadius * 2f));
        int texH = Math.max(1, Math.round(height + blurRadius * 2f));
        float drawX = x - blurRadius;
        float drawY = y - blurRadius;
        float quadX = drawX - 0.25f;
        float quadY = drawY + 0.25f;
        int identifier = (texW * 73471) ^ (texH * 31337) ^ (blurRadius * 911);
        glEnable(GL_TEXTURE_2D);
        glDisable(GL_CULL_FACE);
        RenderSystem.enableBlend();
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        int texId;
        if (textureCache.containsKey(identifier)) {
            texId = textureCache.get(identifier);
            glBindTexture(GL_TEXTURE_2D, texId);
        } else {
            BufferedImage blurred = buildBlurredImage(texW, texH, blurRadius);
            texId = uploadTexture(blurred);
            textureCache.put(identifier, texId);
        }
        glColor4f(color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f, color.getAlpha() / 255f);
        glBegin(GL_QUADS);
        glTexCoord2f(0f, 0f); glVertex2f(quadX,quadY);
        glTexCoord2f(0f, 1f); glVertex2f(quadX,quadY + texH);
        glTexCoord2f(1f, 1f); glVertex2f(quadX + texW,quadY + texH);
        glTexCoord2f(1f, 0f); glVertex2f(quadX + texW,quadY);
        glEnd();
        glEnable(GL_CULL_FACE);
        RenderSystem.disableBlend();
        glDisable(GL_TEXTURE_2D);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }
    private static BufferedImage buildBlurredImage(int width, int height, int blurRadius) {
        BufferedImage original = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = original.createGraphics();
        try {
            g2.setComposite(AlphaComposite.Src);
            g2.setColor(new Color(255, 255, 255, 255));
            g2.fillRect(blurRadius, blurRadius, Math.max(1, width - blurRadius * 2), Math.max(1, height - blurRadius * 2));
        } finally {
            g2.dispose();
        }
        GaussianFilter gaussian = new GaussianFilter(blurRadius);
        return gaussian.filter(original, null);
    }
    private static int uploadTexture(BufferedImage image) {
        int texId = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, texId);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        int w = image.getWidth();
        int h = image.getHeight();
        ByteBuffer buffer = null;
        try {
            buffer = imageToRGBA(image);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, buffer);
        } finally {
            if (buffer != null) MemoryUtil.memFree(buffer);
        }
        return texId;
    }
    private static ByteBuffer imageToRGBA(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] pixels = new int[w * h];
        image.getRGB(0, 0, w, h, pixels, 0, w);
        ByteBuffer buffer = MemoryUtil.memAlloc(w * h * 4);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = pixels[y * w + x];
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = (argb) & 0xFF;
                buffer.put((byte) r).put((byte) g).put((byte) b).put((byte) a);
            }
        }
        buffer.flip();
        return buffer;
    }
}