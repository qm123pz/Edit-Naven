package tech.naven.security;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class HwidScreen extends Screen {
    private final String hwid;
    private long openTime;
    private static final int AUTO_EXIT_MS = 15000;

    public HwidScreen(String hwid) {
        super(Component.literal("HWID Verification Failed"));
        this.hwid = hwid;
    }
    @Override
    protected void init() {
        super.init();
        this.openTime = System.currentTimeMillis();
        int centerX = this.width / 2;
        int y = this.height / 2 + 20;
        this.addRenderableWidget(Button.builder(Component.literal("Copy HWID & Exit"), btn -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.keyboardHandler != null) {
                mc.keyboardHandler.setClipboard(hwid);
            }
            safeExit();
        }).bounds(centerX - 75, y, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        guiGraphics.fill(0, 0, this.width, this.height, 0xFF101010);
        int centerX = this.width / 2;
        int y = this.height / 2 - 20;

        String title = "HWID not in whitelist";
        guiGraphics.drawString(this.font, title, centerX - this.font.width(title) / 2, y - 20, 0xFF5555);

        String label = "Your HWID:";
        guiGraphics.drawString(this.font, label, centerX - this.font.width(label) / 2, y, 0xFFFFFF);

        guiGraphics.drawString(this.font, hwid, centerX - this.font.width(hwid) / 2, y + 12, 0xAAAAAA);

        long left = Math.max(0, AUTO_EXIT_MS - (System.currentTimeMillis() - openTime));
        String countdown = "Auto exit in " + (left / 1000.0f) + "s";
        guiGraphics.drawString(this.font, countdown, centerX - this.font.width(countdown) / 2, y + 28, 0xCCCCCC);

        super.render(guiGraphics, mouseX, mouseY, partialTicks);

        if (System.currentTimeMillis() - openTime >= AUTO_EXIT_MS) {
            safeExit();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private void safeExit() {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc != null) mc.stop();
        } catch (Throwable ignored) {}
        try {
            System.exit(0);
        } catch (Throwable ignored) {}
    }
}
