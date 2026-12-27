package kr.dreamcraft.menu.connection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastManager.class)
abstract class ChatNoticeMixin {
    @Unique private boolean aliceHideChatNotice;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void aliceReadNoticeOption(Minecraft client, Options options, CallbackInfo ci) {
        Path file = client.gameDirectory.toPath().resolve("config/alice-menu.properties");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "# Set to true to show the unverified chat warning on login.\nshowUnverifiedChatWarning=false\n",
                    StandardOpenOption.CREATE_NEW);
            }
            Properties settings = new Properties();
            try (var reader = Files.newBufferedReader(file)) {
                settings.load(reader);
            }
            aliceHideChatNotice = "false".equalsIgnoreCase(settings.getProperty("showUnverifiedChatWarning", "false").trim());
        } catch (IOException | IllegalArgumentException ignored) {
            // Keep vanilla warnings visible when the player's file cannot be read.
            aliceHideChatNotice = false;
        }
    }

    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void aliceFilterChatNotice(Toast toast, CallbackInfo ci) {
        if (aliceHideChatNotice && toast instanceof SystemToast system
                && system.getToken() == SystemToast.SystemToastId.UNSECURE_SERVER_WARNING) {
            ci.cancel();
        }
    }
}
