package tech.naven;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.ScreenEvent;

import com.heypixel.heypixelmod.obsoverlay.NavenUser;
import net.minecraft.client.gui.screens.TitleScreen;
import tech.naven.security.HwidChecker;
import tech.naven.security.HwidScreen;

@Mod(NavenModLoader.MODID)
public class NavenModLoader {
    public static final String MODID = "naven";
    private static boolean hwidChecked = false;
    private static boolean hwidOk = false;
    private static String cachedHwid = null;

    public NavenModLoader() {
        // 仅在客户端环境注册客户端事件
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onClientSetup);

        // Forge 全局事件总线：拦截主菜单打开
        MinecraftForge.EVENT_BUS.addListener(this::onScreenOpening);
    }

    private void onClientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // 确保用户名流程
            NavenUser.ensureUserLoaded();
        });
    }

    private void onScreenOpening(final ScreenEvent.Opening event) {
        // 当即将打开主菜单时，若用户名未设置，则替换为我们的输入界面
        if (event.getScreen() instanceof TitleScreen) {
            // 先进行一次 HWID 白名单校验
            if (!hwidChecked) {
                cachedHwid = HwidChecker.computeHWID();
                hwidOk = HwidChecker.isWhitelisted(cachedHwid);
                hwidChecked = true;
            }

            if (!hwidOk) {
                // 未在白名单，弹出 HWID 界面并引导退出
                event.setNewScreen(new HwidScreen(cachedHwid != null ? cachedHwid : "UNKNOWN"));
                return;
            }

            String name = NavenUser.getUsername();
            if (name == null || name.isBlank()) {
                event.setNewScreen(new NavenUser.UsernameScreen());
            }
        }
    }
}
