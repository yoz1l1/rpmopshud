package ru.rpmops.hud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.rpmops.hud.ads.AdBoardPanel;
import ru.rpmops.hud.ads.AdSender;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.core.CallAcceptor;
import ru.rpmops.hud.core.CardManager;
import ru.rpmops.hud.core.ChatInterceptor;
import ru.rpmops.hud.core.Cooldowns;
import ru.rpmops.hud.model.CallCard;
import ru.rpmops.hud.ui.HudLayer;
import ru.rpmops.hud.ui.MainMenuScreen;

import java.util.List;

public final class RpmOpsHudClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("RPM Ops HUD");

    public static HudConfig config;
    public static final CardManager CARDS = new CardManager();
    public static final CallAcceptor ACCEPTOR = new CallAcceptor();
    public static final Cooldowns COOLDOWNS = new Cooldowns();

    public static KeyBinding KEY_MENU;
    public static KeyBinding KEY_ACCEPT_FIRST;
    public static KeyBinding KEY_DND;
    public static KeyBinding KEY_PROFILE;

    @Override
    public void onInitializeClient() {
        config = HudConfig.load();

        KEY_MENU = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.rpmopshud.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F8, "category.rpmopshud"));
        KEY_ACCEPT_FIRST = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.rpmopshud.accept_first", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.rpmopshud"));
        KEY_DND = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.rpmopshud.dnd", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.rpmopshud"));
        KEY_PROFILE = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.rpmopshud.profile", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.rpmopshud"));

        ChatInterceptor.register();
        HudLayer.register();
        AdBoardPanel.register();
        ClientTickEvents.END_CLIENT_TICK.register(RpmOpsHudClient::tick);
        LOG.info("RPM Ops HUD загружен");
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null) return;
        CARDS.tick();
        ACCEPTOR.tick(mc);
        AdSender.tick(mc);

        while (KEY_MENU.wasPressed()) {
            if (mc.currentScreen == null) mc.setScreen(new MainMenuScreen());
        }
        while (KEY_DND.wasPressed()) toggleDnd();
        while (KEY_PROFILE.wasPressed()) cycleProfile();
        while (KEY_ACCEPT_FIRST.wasPressed()) {
            CallCard c = CARDS.firstActive();
            if (c != null) ACCEPTOR.start(c);
        }
    }

    public static void toggleDnd() {
        config.dnd = !config.dnd;
        config.save();
        toast(config.dnd ? "Не беспокоить: включено" : "Не беспокоить: выключено");
    }

    public static void setProfile(String name) {
        config.activeProfile = name;
        config.save();
        toast("Профиль: " + name);
    }

    public static void cycleProfile() {
        List<HudConfig.Profile> ps = config.profiles;
        if (ps == null || ps.isEmpty()) return;
        int idx = 0;
        for (int i = 0; i < ps.size(); i++) {
            if (ps.get(i).name.equals(config.activeProfile)) idx = i;
        }
        setProfile(ps.get((idx + 1) % ps.size()).name);
    }

    public static void toast(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.inGameHud != null) mc.inGameHud.setOverlayMessage(Text.literal(text), false);
    }
}
