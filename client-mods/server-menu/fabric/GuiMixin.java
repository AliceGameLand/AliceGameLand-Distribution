package kr.dreamcraft.menu.mixin;

import kr.dreamcraft.menu.Lobby;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class GuiMixin {
    // With no world, vanilla also turns a null screen into the title screen.
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, index = 1)
    private Screen aliceMenu(Screen next) {
        if (next instanceof TitleScreen || next instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
                || (next == null && Minecraft.getInstance().level == null)) {
            return new Lobby();
        }
        return next;
    }
}
