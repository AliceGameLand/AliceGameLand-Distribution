package kr.dreamcraft.menu.connection;

import java.util.UUID;
import kr.dreamcraft.menu.PackSession;
import net.minecraft.client.resources.server.PackLoadFeedback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Vanilla forwards manager feedback through this listener even before login.
@Mixin(targets = "net.minecraft.client.resources.server.DownloadedPackSource$2")
abstract class FeedbackMixin {
    @Inject(method = "reportFinalResult", at = @At("HEAD"))
    private void aliceResult(UUID id, PackLoadFeedback.FinalResult result, CallbackInfo ci) {
        PackSession.result(id, result);
    }

    @Inject(method = "reportUpdate", at = @At("HEAD"))
    private void aliceProgress(UUID id, PackLoadFeedback.Update update, CallbackInfo ci) {
        if (PackSession.stage == 1 && update == PackLoadFeedback.Update.DOWNLOADED) PackSession.stage = 2;
    }
}
