package kr.dreamcraft.menu.connection;

import kr.dreamcraft.menu.Lobby;
import kr.dreamcraft.menu.PackSession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
abstract class ConnectMixin extends Screen {
    @Shadow private volatile boolean aborted;
    @Shadow private void connect(Minecraft client, ServerAddress address, ServerData data, TransferState transfer) {
        throw new AssertionError();
    }
    @Unique private boolean aliceStarted;
    @Unique private Button aliceCancel;

    protected ConnectMixin(Component title) { super(title); }

    // Both Quick Play and the manual button enter here after vanilla installs this screen.
    @Inject(method = "connect", at = @At("HEAD"), cancellable = true)
    private void alicePrepare(Minecraft client, ServerAddress address, ServerData data, TransferState transfer, CallbackInfo ci) {
        if (aliceStarted) return;
        aliceStarted = true;
        boolean own = transfer == null && address.equals(ServerAddress.parseString(Lobby.ADDRESS));
        var ready = PackSession.prepare(client.getDownloadedPackSource(), own, data,
            () -> aborted || client.gui.screen() != this);
        if (ready == null) return;
        ci.cancel();
        ready.whenCompleteAsync((unused, error) -> {
            if (aborted || client.gui.screen() != this) return;
            if (error != null) {
                System.getLogger("alicemenu").log(System.Logger.Level.WARNING,
                    "Pack preparation failed, using the server request", error);
            }
            connect(client, address, data, transfer);
        }, client);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void aliceButton(CallbackInfo ci) {
        for (var child : children()) {
            if (child instanceof Button button) {
                aliceCancel = button;
                button.setWidth(148);
                button.setHeight(22);
                button.setPosition((width - 148) / 2, (height - 138) / 2 + 120);
                break;
            }
        }
    }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
        cancellable = true)
    private void aliceLoading(GuiGraphicsExtractor g, int mx, int my, float dt, CallbackInfo ci) {
        if (aliceCancel == null) return;
        ci.cancel();
        g.nextStratum();
        int step = (int)(Util.getMillis() / 70 % 28);
        Lobby.drawLoading(g, (width - 184) / 2, (height - 184) / 2,
            aliceCancel.isHoveredOrFocused(), 14 - Math.abs(step - 14));
    }
}
