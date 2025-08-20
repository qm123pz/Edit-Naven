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
    }
}
