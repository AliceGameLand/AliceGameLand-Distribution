package kr.dreamcraft.menu;

import java.util.OptionalLong;
import net.minecraft.util.HttpUtil;

// Download callbacks run on the IO worker. Publish only the active request to the GUI.
public final class PackProgress implements HttpUtil.DownloadProgressListener {
    public interface Source {
        boolean aliceApplyingServerPack();
    }

    private static volatile PackProgress active;
    private final HttpUtil.DownloadProgressListener fallback;
    private long size;
    private volatile float fraction = -1;

    public PackProgress(HttpUtil.DownloadProgressListener fallback) {
        this.fallback = fallback;
    }

    public static boolean downloading() { return active != null; }

    static int requestId() { return System.identityHashCode(active); }

    public static float progress() {
        PackProgress current = active;
        return current == null ? -1 : current.fraction;
    }

    @Override public void requestStart() {}

    @Override public void downloadStart(OptionalLong bytes) {
        size = bytes.orElse(-1);
        fraction = size > 0 ? 0 : -1;
        active = this;
    }

    @Override public void downloadedBytes(long bytes) {
        if (size > 0) fraction = Math.clamp((float) bytes / size, 0, 1);
    }

    @Override public void requestFinished(boolean success) {
        if (active == this) active = null;
        if (!success) {
            fallback.requestStart();
            fallback.requestFinished(false);
        }
    }
}
