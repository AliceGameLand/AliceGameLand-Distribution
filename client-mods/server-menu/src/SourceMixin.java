package kr.dreamcraft.menu.connection;

import java.net.URL;
import java.util.UUID;
import kr.dreamcraft.menu.PackSession;
import kr.dreamcraft.menu.PackProgress;
import net.minecraft.client.resources.server.PackReloadConfig;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.util.HttpUtil;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackLoadFeedback;
import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DownloadedPackSource.class)
abstract class SourceMixin implements PackProgress.Source {
    @Shadow private PackReloadConfig.Callbacks pendingReload;
    @Shadow private PackSource packType;

    @Override public boolean aliceApplyingServerPack() {
        return packType == PackSource.SERVER && pendingReload != null && !pendingReload.packsToLoad().isEmpty();
    }

    @Inject(method = "createDownloadNotifier", at = @At("RETURN"), cancellable = true)
    private void aliceNotifier(int count, CallbackInfoReturnable<HttpUtil.DownloadProgressListener> cir) {
        if (packType == PackSource.SERVER) cir.setReturnValue(new PackProgress(cir.getReturnValue()));
    }

    @Shadow @Final private ServerPackManager manager;
    @Shadow private PackLoadFeedback packFeedback;

    // Keep the disconnect cleanup of network callbacks and permissions intact.
    @Redirect(method = "cleanupAfterDisconnect", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/resources/server/ServerPackManager;popAll()V"))
    private void aliceDisconnect(ServerPackManager manager) {
        if (!PackSession.keep()) {
            PackSession.clear();
            manager.popAll();
        }
    }

    @Inject(method = "pushPack", at = @At("HEAD"), cancellable = true)
    private void alicePush(UUID id, URL url, String hash, CallbackInfo ci) {
        UUID old = PackSession.replacement(id);
        if (old != null) manager.popPack(old);
        if (!PackSession.reuse(id, hash)) return;
        packFeedback.reportUpdate(id, PackLoadFeedback.Update.ACCEPTED);
        packFeedback.reportUpdate(id, PackLoadFeedback.Update.DOWNLOADED);
        packFeedback.reportFinalResult(id, PackLoadFeedback.FinalResult.APPLIED);
        ci.cancel();
    }

    @Inject(method = {"configureForLocalWorld", "rejectServerPacks", "onRecovery", "onRecoveryFailure"}, at = @At("HEAD"))
    private void aliceClear(CallbackInfo ci) { PackSession.clear(); }

    @Inject(method = "popAll", at = @At("HEAD"))
    private void alicePopAll(CallbackInfo ci) { PackSession.forget(); }

    @Inject(method = "popPack", at = @At("HEAD"))
    private void alicePop(UUID id, CallbackInfo ci) { PackSession.forget(); }
}
