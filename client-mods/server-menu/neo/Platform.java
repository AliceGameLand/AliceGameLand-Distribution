package kr.dreamcraft.menu;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("alicemenu")
public final class Platform {
    public Platform() {
        NeoForge.EVENT_BUS.addListener(Platform::opening);
    }

    private static void opening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof TitleScreen || event.getNewScreen() instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen) event.setNewScreen(new Lobby());
    }

    static Screen settings(Screen parent, net.minecraft.client.Options options) {
        return new OptionsScreen(parent, options, false);
    }
}
