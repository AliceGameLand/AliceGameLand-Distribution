package kr.dreamcraft.menu.connection;

import kr.dreamcraft.menu.Lobby;
import kr.dreamcraft.menu.PackProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastManager.class)
abstract class DownloadMixin {
    // Some servers only send the pack after login, when ConnectScreen has already closed.
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void aliceLateDownload(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (!PackProgress.downloading()) return;
        var gui = Minecraft.getInstance().gui;
        if (gui.overlay() != null || gui.screen() instanceof ConnectScreen) return;
        if (gui.screen() == null || gui.screen() instanceof LevelLoadingScreen) {
            Lobby.drawPack(g, 0, 0, 0, 3, PackProgress.progress());
        }
    }
}
