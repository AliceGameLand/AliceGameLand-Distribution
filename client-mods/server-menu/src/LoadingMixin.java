package kr.dreamcraft.menu.connection;

import kr.dreamcraft.menu.Lobby;
import kr.dreamcraft.menu.PackProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class LoadingMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private ReloadInstance reload;
    @Shadow @Final private boolean fadeIn;
    @Shadow private long fadeInStart;
    @Shadow private long fadeOutStart;
    @Unique private boolean alicePack;

    // Capture ownership once. The vanilla finish callback clears pendingReload before the last frame.
    @Inject(method = "<init>", at = @At("RETURN"))
    private void aliceCapture(CallbackInfo ci) {
        alicePack = fadeIn && minecraft.getDownloadedPackSource() instanceof PackProgress.Source source
            && source.aliceApplyingServerPack();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void aliceRender(GuiGraphicsExtractor g, int mx, int my, float dt, CallbackInfo ci) {
        if (!alicePack) return;
        ci.cancel();
        // tick() still owns completion, error reporting and screen resizing.
        if (fadeInStart < 0) fadeInStart = Util.getMillis();
        boolean done = fadeOutStart >= 0;
        Lobby.drawPack(g, mx, my, dt, 2, done ? 1 : reload.getActualProgress());
        if (done && minecraft.gui.overlay() == (Object) this) minecraft.gui.setOverlay(null);
    }
}
