package com.heypixel.heypixelmod.obsoverlay.modules.impl.combat;

import com.heypixel.heypixelmod.obsoverlay.events.api.EventTarget;
import com.heypixel.heypixelmod.obsoverlay.events.api.types.EventType;
import com.heypixel.heypixelmod.obsoverlay.events.impl.EventPacket;
import com.heypixel.heypixelmod.obsoverlay.events.impl.EventRender2D;
import com.heypixel.heypixelmod.obsoverlay.events.impl.EventRunTicks;
import com.heypixel.heypixelmod.obsoverlay.modules.Category;
import com.heypixel.heypixelmod.obsoverlay.utils.renderer.Fonts;
import com.heypixel.heypixelmod.obsoverlay.modules.Module;
import com.heypixel.heypixelmod.obsoverlay.modules.ModuleInfo;
import com.heypixel.heypixelmod.obsoverlay.utils.ChatUtils;
import com.heypixel.heypixelmod.obsoverlay.utils.RenderUtils;
import com.heypixel.heypixelmod.obsoverlay.values.ValueBuilder;
import com.heypixel.heypixelmod.obsoverlay.values.impl.BooleanValue;
import com.heypixel.heypixelmod.obsoverlay.values.impl.FloatValue;
import com.heypixel.heypixelmod.obsoverlay.values.impl.ModeValue;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.lang.reflect.Method;

@ModuleInfo(
        name = "Backtrack",
        description = "Stuck Network,but adversaries",
        category = Category.COMBAT
)
public class Backtrack extends Module {
    public BooleanValue log = ValueBuilder.create(this, "Logging")
            .setDefaultBooleanValue(false)
            .build()
            .getBooleanValue();
    public BooleanValue OnGroundStop = ValueBuilder.create(this, "OnGroundStop")
            .setDefaultBooleanValue(false)
            .build()
            .getBooleanValue();
    public FloatValue maxpacket = ValueBuilder.create(this, "Max Packet number")
            .setDefaultFloatValue(1000F)
            .setFloatStep(5F)
            .setMinFloatValue(1F)
            .setMaxFloatValue(5000F)
            .build()
            .getFloatValue();
    FloatValue range = ValueBuilder.create(this, "Range")
            .setDefaultFloatValue(3F)
            .setFloatStep(0.5F)
            .setMinFloatValue(1F)
            .setMaxFloatValue(6F)
            .build()
            .getFloatValue();
    FloatValue delay = ValueBuilder.create(this, "Delay(Tick)")
            .setDefaultFloatValue(20F)
            .setFloatStep(1F)
            .setMinFloatValue(1F)
            .setMaxFloatValue(200F)
            .build()
            .getFloatValue();
    public BooleanValue btrender = ValueBuilder.create(this, "Render")
            .setDefaultBooleanValue(false)
            .build()
            .getBooleanValue();
    public ModeValue btrendermode = ValueBuilder.create(this, "Render Mode")
            .setVisibility(this.btrender::getCurrentValue)
            .setDefaultModeIndex(0)
            .setModes("Normal", "LingDong")
            .build()
            .getModeValue();
    public BooleanValue targetNearbyCheck = ValueBuilder.create(this, "Target Nearby Check")
            .setDefaultBooleanValue(true)
            .build()
            .getBooleanValue();
    public ModeValue interceptMode = ValueBuilder.create(this, "Intercept Mode")
            .setDefaultModeIndex(1)
            .setModes("Original", "AllExceptSelf", "OnlyTarget")
            .build()
            .getModeValue();
    public BooleanValue debugFilter = ValueBuilder.create(this, "Debug Filter")
            .setDefaultBooleanValue(false)
            .build()
            .getBooleanValue();
    public BooleanValue releaseWhenTP = ValueBuilder.create(this, "Release When TP/BPS Abnormal")
            .setDefaultBooleanValue(true)
            .build()
            .getBooleanValue();
    public FloatValue bpsThreshold = ValueBuilder.create(this, "BPS Threshold")
            .setDefaultFloatValue(12.0F)
            .setFloatStep(0.5F)
            .setMinFloatValue(5.0F)
            .setMaxFloatValue(50.0F)
            .build()
            .getFloatValue();
    public boolean btwork = false;
    private final LinkedBlockingDeque<Packet<?>> airKBQueue = new LinkedBlockingDeque<>();
    private final List<Integer> knockbackPositions = new ArrayList<>();
    private boolean isInterceptingAirKB = false;
    private int interceptedPacketCount = 0;
    private int delayTicks = 0;
    private boolean shouldCheckGround = false;
    public String trackingText = "";
    private static final float PROGRESS_BAR_WIDTH = 200.0f;
    private static final float PROGRESS_BAR_HEIGHT = 10.0f;
    private static final float PROGRESS_BAR_Y_OFFSET = 100.0f;
    private static final int BACKGROUND_COLOR = 0x80FFFFFF;
    private static final int PROGRESS_COLOR = 0xFF00FF00;
    private static final int OVERFLOW_COLOR = 0xFF00FF00;
    private static final float CORNER_RADIUS = 3.0f;
    private double lastPosX = Double.NaN;
    private double lastPosZ = Double.NaN;
    private boolean attackRequested = false;
    @Override
    public void onEnable() {
        reset();
        if (mc != null && mc.player != null) {
            lastPosX = mc.player.getX();
            lastPosZ = mc.player.getZ();
        } else {
            lastPosX = Double.NaN;
            lastPosZ = Double.NaN;
        }
    }
    @Override
    public void onDisable() {
        reset();
    }
    public int getPacketCount() {
        return airKBQueue.size();
    }
    public void reset() {
        releaseAirKBQueue();
        isInterceptingAirKB = false;
        interceptedPacketCount = 0;
        delayTicks = 0;
        shouldCheckGround = false;
        btwork = false;
        knockbackPositions.clear();
        lastPosX = Double.NaN;
        lastPosZ = Double.NaN;
        attackRequested = false;
    }
    private void releaseAirKBQueue() {
        int packetCount = airKBQueue.size();
        while (!this.airKBQueue.isEmpty()) {
            try {
                Packet<?> packet = this.airKBQueue.poll();
                if (packet != null && mc.getConnection() != null) {
                    ((Packet<ClientGamePacketListener>) packet).handle(mc.getConnection());
                }
            } catch (Exception var3) {
                var3.printStackTrace();
            }
        }
        if (packetCount > 0) {
            log("Release " + packetCount + " Packets");
        }
        interceptedPacketCount = 0;
        knockbackPositions.clear();
    }
    private boolean hasNearbyPlayers(float range) {
        if (mc.level == null || mc.player == null) return false;

        for (Player player : mc.level.players()) {
            if (player == mc.player) continue;
            if (player.isAlive() && mc.player.distanceTo(player) <= range) {
                return true;
            }
        }
        return false;
    }

    private void log(String message) {
        if (this.log.getCurrentValue()) {
            ChatUtils.addChatMessage("[Backtrack] " + message);
        }
    }
    private boolean isSelfRelatedPacket(Packet<?> packet) {
        if (packet instanceof ClientboundPlayerPositionPacket) return true;
        if (packet instanceof ClientboundSetEntityMotionPacket) return false;
        try {
            Method m = packet.getClass().getMethod("getId");
            if (m.getReturnType() == int.class && mc.player != null) {
                int id = (int) m.invoke(packet);
                boolean self = id == mc.player.getId();
                if (debugFilter.getCurrentValue())
                    log("getId Checker: packet=" + packet.getClass().getSimpleName() + ", id=" + id + ", self=" + self);
                if (self) return true;
            }
        } catch (NoSuchMethodException ignored) {
        } catch (Exception e) {
            if (debugFilter.getCurrentValue()) log("Reflection acquisition failed: " + e.getClass().getSimpleName());
        }
        return false;
    }

    // 获取当前准星下的玩家目标（不含自身）
    private Player getAimedPlayer() {
        if (mc == null || mc.player == null || mc.hitResult == null) return null;
        HitResult hr = mc.hitResult;
        if (hr.getType() == HitResult.Type.ENTITY && hr instanceof EntityHitResult ehr) {
            if (ehr.getEntity() instanceof Player p && p != mc.player && p.isAlive()) {
                return p;
            }
        }
        return null;
    }

    // 通过通用 getId() 反射从数据包中获取实体ID（若无则返回 -1）
    private int getPacketEntityId(Packet<?> packet) {
        try {
            Method m = packet.getClass().getMethod("getId");
            if (m.getReturnType() == int.class) {
                return (int) m.invoke(packet);
            }
        } catch (NoSuchMethodException ignored) {
        } catch (Exception e) {
            if (debugFilter.getCurrentValue()) log("getPacketEntityId failed: " + e.getClass().getSimpleName());
        }
        return -1;
    }
    @EventTarget
    public void onTick(EventRunTicks event) {
        if (mc.player == null) return;
        btwork = isInterceptingAirKB || shouldCheckGround;
        if (isInterceptingAirKB && releaseWhenTP.getCurrentValue()) {
            double curX = mc.player.getX();
            double curZ = mc.player.getZ();
            if (!Double.isNaN(lastPosX) && !Double.isNaN(lastPosZ)) {
                double dx = curX - lastPosX;
                double dz = curZ - lastPosZ;
                double horizDist = Math.sqrt(dx * dx + dz * dz);
                double bps = horizDist * 20.0;
                if (bps > bpsThreshold.getCurrentValue()) {
                    log("BPS Error! (" + String.format("%.2f", bps) + ")，Release All Packets");
                    isInterceptingAirKB = false;
                    shouldCheckGround = false;
                    releaseAirKBQueue();
                    resetAfterRelease();
                }
            }
            lastPosX = curX;
            lastPosZ = curZ;
        } else {
            if (mc.player != null) {
                lastPosX = mc.player.getX();
                lastPosZ = mc.player.getZ();
            }
        }
        if (delayTicks > 0) {
            delayTicks--;
            return;
        }
        // Start only when an attack on a player has been performed
        boolean shouldStartByAttack = attackRequested;
        if (!isInterceptingAirKB && shouldStartByAttack) {
            isInterceptingAirKB = true;
            shouldCheckGround = false;
            interceptedPacketCount = 0;
            airKBQueue.clear();
            knockbackPositions.clear();
            attackRequested = false;
            log("Start intercepting (on attack)");
        }
        if (isInterceptingAirKB && interceptedPacketCount >= maxpacket.getCurrentValue()) {
            if (OnGroundStop.getCurrentValue()) {
                shouldCheckGround = true;
                log("Wait Player OnGround");
            } else {
                log("Release All Packets");
                releaseAirKBQueue();
                resetAfterRelease();
            }
        }
    }
    @EventTarget
    public void onRender2D(EventRender2D event) {
        if (this.isEnabled()) {
            this.render(event.getGuiGraphics());
        }
    }
    private void resetAfterRelease() {
        isInterceptingAirKB = false;
        shouldCheckGround = false;
        delayTicks = (int) delay.getCurrentValue();
        log("BackTrack Delay: " + delayTicks + " ticks");
    }
    @EventTarget
    public void onPacket(EventPacket event) {
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        if (event.getType() != EventType.RECEIVE) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (packet instanceof ClientboundPlayerPositionPacket) {
            if (releaseWhenTP.getCurrentValue()) {
                isInterceptingAirKB = false;
                shouldCheckGround = false;
                log("Checked TP, Release All Packets");
                releaseAirKBQueue();
                resetAfterRelease();
            }
        }
        else if (packet instanceof ClientboundSetEntityMotionPacket motionPacket) {
            if (motionPacket.getId() == mc.player.getId()) {
                if (isInterceptingAirKB) {
                    event.setCancelled(true);
                    airKBQueue.add(packet);
                    interceptedPacketCount++;
                    knockbackPositions.add(airKBQueue.size() - 1);
                    log("Intercepting KnockBack Packets #" + interceptedPacketCount);
                }
            }
        }
        else if (isInterceptingAirKB) {
            // 模式：AllExceptSelf -> 跳过与自身相关的普通包
            if (interceptMode.isCurrentMode("AllExceptSelf")) {
                boolean skipSelf = isSelfRelatedPacket(packet);
                if (skipSelf) {
                    if (debugFilter.getCurrentValue()) log("[AllExceptSelf] Skip Packet Of Myself: " + packet.getClass().getSimpleName());
                    return;
                }
            }

            // 模式：OnlyTarget -> 仅拦截与当前瞄准玩家相关的普通包
            if (interceptMode.isCurrentMode("OnlyTarget")) {
                Player aimed = getAimedPlayer();
                if (aimed == null) {
                    if (debugFilter.getCurrentValue()) log("[OnlyTarget] No aimed player, skip packet: " + packet.getClass().getSimpleName());
                    return;
                }
                int entId = getPacketEntityId(packet);
                if (entId != aimed.getId()) {
                    if (debugFilter.getCurrentValue()) log("[OnlyTarget] Packet not for target (need=" + aimed.getId() + ", got=" + entId + "): " + packet.getClass().getSimpleName());
                    return;
                }
            }

            // 默认/Original -> 直接拦截
            event.setCancelled(true);
            airKBQueue.add(packet);
            interceptedPacketCount++;
            if (debugFilter.getCurrentValue()) log("[" + interceptMode.getCurrentMode() + "] Intercepting Normal Packets #" + interceptedPacketCount + ": " + packet.getClass().getSimpleName());
        }
    }
    public void render(GuiGraphics guiGraphics) {
        if (!isInterceptingAirKB && !shouldCheckGround) return;
        trackingText = "Tracking...";
        if (!btrendermode.isCurrentMode("Normal")){
            return;
        }
        if (!btrender.getCurrentValue()){
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        float x = (screenWidth - PROGRESS_BAR_WIDTH) / 2.0f;
        float y = screenHeight / 2.0f + PROGRESS_BAR_Y_OFFSET;
        PoseStack poseStack = guiGraphics.pose();
        poseStack.pushPose();
        float maxPacketValue = Math.max(1.0f, maxpacket.getCurrentValue());
        float progress = Math.min(1.0f, interceptedPacketCount / maxPacketValue);
        float progressWidth = PROGRESS_BAR_WIDTH * progress;
        RenderUtils.drawRoundedRect(poseStack, x, y, PROGRESS_BAR_WIDTH, PROGRESS_BAR_HEIGHT, CORNER_RADIUS, BACKGROUND_COLOR);
        if (progressWidth > 0) {
            RenderUtils.drawRoundedRect(poseStack, x, y, progressWidth, PROGRESS_BAR_HEIGHT, CORNER_RADIUS, PROGRESS_COLOR);
        }
        if (OnGroundStop.getCurrentValue() && interceptedPacketCount > maxpacket.getCurrentValue()) {
            float overflowProgress = (interceptedPacketCount - maxpacket.getCurrentValue()) / maxPacketValue;
            float overflowWidth = Math.min(PROGRESS_BAR_WIDTH * overflowProgress, PROGRESS_BAR_WIDTH);
            RenderUtils.drawRoundedRect(poseStack,
                    x + PROGRESS_BAR_WIDTH - overflowWidth,
                    y,
                    overflowWidth,
                    PROGRESS_BAR_HEIGHT,
                    CORNER_RADIUS,
                    OVERFLOW_COLOR);
        }
        float textScale = 0.35f;
        float textWidth = Fonts.harmony.getWidth(trackingText, textScale);
        float textX = (screenWidth - textWidth) / 2.0f;
        float textY = y - 25f;
        Fonts.harmony.render(
                poseStack,
                trackingText,
                (double) textX,
                (double) textY,
                Color.WHITE,
                false,
                textScale
        );
        poseStack.popPose();
    }
}