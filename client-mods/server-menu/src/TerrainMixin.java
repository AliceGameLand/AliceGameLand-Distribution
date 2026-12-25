package kr.dreamcraft.menu.connection;

import kr.dreamcraft.menu.Lobby;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class TerrainMixin extends Screen {
    @Shadow private LevelLoadTracker loadTracker;
    @Shadow private LevelLoadingScreen.Reason reason;

    protected TerrainMixin(Component title) { super(title); }

    @Unique private boolean aliceServerTerrain() {
        return reason == LevelLoadingScreen.Reason.OTHER && !minecraft.hasSingleplayerServer();
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void aliceBackdrop(GuiGraphicsExtractor g, int mx, int my, float dt, CallbackInfo ci) {
        if (!aliceServerTerrain()) return;
        ci.cancel();
        extractPanorama(g, dt);
        g.nextStratum();
        extractBlurredBackground(g);
        extractMenuBackground(g);
    }

    // Preserve vanilla narration, readiness checks, timeouts and the screen close event.
    @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/LevelLoadTracker;statusView()Lnet/minecraft/server/level/progress/ChunkLoadStatusView;"),
        cancellable = true)
    private void aliceTerrain(GuiGraphicsExtractor g, int mx, int my, float dt, CallbackInfo ci) {
        if (!aliceServerTerrain()) return;
        ci.cancel();
        g.nextStratum();
        Lobby.drawTerrain(g, loadTracker.hasProgress() ? loadTracker.serverProgress() : -1);
    }
}
