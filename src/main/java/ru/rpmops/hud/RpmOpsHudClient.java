package ru.rpmops.hud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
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
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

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

    private static Object lastCallsScreen;
    private static int callsScreenTicks;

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
        // These state machines must also tick while disconnected: otherwise a pending
        // accept/editor send can remain stuck forever after leaving a server.
        ACCEPTOR.tick(mc);
        scanCallsMenu(mc);
        AdSender.tick(mc);
        AdBoardPanel.tick(mc);
        if (mc.player == null) {
            CARDS.clear(); // Calls belong to the server session that produced them.
            return;
        }
        CARDS.tick();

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

    /**
     * When /calls opens, wait for the server inventory to finish synchronizing,
     * then compare tracked callers with the actual menu contents.
     */
    private static void scanCallsMenu(MinecraftClient mc) {
        if (!(mc.currentScreen instanceof HandledScreen<?> screen)
                || !screen.getTitle().getString().contains(config.callsMenuTitle)) {
            lastCallsScreen = null;
            callsScreenTicks = 0;
            return;
        }
        if (lastCallsScreen != mc.currentScreen) {
            lastCallsScreen = mc.currentScreen;
            callsScreenTicks = 0;
            return;
        }
        if (++callsScreenTicks != 10) return;

        Set<String> menuText = new HashSet<>();
        for (Slot slot : screen.getScreenHandler().slots) {
            if (slot.inventory instanceof PlayerInventory) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;
            String text = ru.rpmops.hud.core.ItemText.joined(mc, stack)
                    .toLowerCase(Locale.ROOT)
                    .replaceAll("\\s+", " ")
                    .trim();
            if (!text.isEmpty()) menuText.add(text);
        }
        CARDS.reconcileWithServerMenu(menuText);
    }

    public static void toggleDnd() {
        config.dnd = !config.dnd;
        config.save();
        toast(config.dnd ? "Не беспокоить: включено" : "Не беспокоить: выключено");
    }

    public static void setProfile(String name) {
        if (config == null || name == null) return;
        HudConfig.Profile selected = null;
        for (HudConfig.Profile profile : config.profiles) {
            if (profile != null && name.equals(profile.name)) {
                selected = profile;
                break;
            }
        }
        if (selected == null) return;
        selected.applyPresetDefaults();
        config.activeProfile = selected.name;
        config.maxCards = selected.maxCards;
        config.callLifetimeSec = selected.callLifetimeSec;
        // Appearance and sound preferences are global: changing the work profile must not reset personalization.
        config.hideChatDuplicates = Boolean.TRUE.equals(selected.hideChatDuplicates);
        config.save();
        toast("Профиль «" + selected.name + "» установлен");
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
