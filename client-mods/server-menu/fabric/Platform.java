package kr.dreamcraft.menu;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

final class Platform {
    static Screen settings(Screen parent, net.minecraft.client.Options options) {
        return new OptionsScreen(parent, options);
    }
}
