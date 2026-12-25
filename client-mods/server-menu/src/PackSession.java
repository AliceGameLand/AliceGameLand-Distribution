package kr.dreamcraft.menu;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.function.BooleanSupplier;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackLoadFeedback;

// One server per game instance. Multiple or unverifiable packs stay under vanilla control.
public final class PackSession {
    private record Pack(UUID id, String hash, URL url) {}
    private static Pack active, pending;
    private static boolean eligible, awaitingServer;
    public static int stage;
    private static final System.Logger LOG = System.getLogger("alicemenu");

    private static Path cache() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("downloads/alice-pack.txt");
    }

    private static Pack bundled() throws IOException {
        try (var stream = PackSession.class.getResourceAsStream("/alice-pack.txt")) {
            if (stream == null) return null;
            var lines = new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
            return new Pack(UUID.fromString(lines.get(0)), lines.get(1), URI.create(lines.get(2)).toURL());
        }
    }

    public static CompletableFuture<Void> prepare(DownloadedPackSource source, boolean own, ServerData data, BooleanSupplier cancelled) {
        boolean enabled = own && data.getResourcePackStatus() == ServerData.ServerPackStatus.ENABLED;
        if (!enabled || pending != null) {
            if (active != null || pending != null) source.popAll();
            eligible = false;
            return null;
        }
        eligible = true;
        stage = 0;
        awaitingServer = active != null;
        if (active != null) return null;
        try {
            Pack pack = bundled();
            Path file = cache();
            if (Files.isRegularFile(file)) {
                var lines = Files.readAllLines(file);
                if (lines.size() != 3 || !lines.get(0).equals(Lobby.ADDRESS)) return null;
                UUID id = UUID.fromString(lines.get(1));
                String hash = lines.get(2);
                if (!hash.matches("[0-9a-f]{40}")) return null;
                if (pack == null || !pack.id.equals(id) || !pack.hash.equals(hash)) {
                    // Never replay an arbitrary URL learned from an earlier server.
                    Path local = file.resolveSibling(id.toString()).resolve(hash);
                    if (!Files.isRegularFile(local)) return null;
                    pack = new Pack(id, hash, null);
                }
            }
            if (pack == null) return null;
            if (pack.url == null) {
                Pack cached = pack;
                Path local = file.resolveSibling(cached.id.toString()).resolve(cached.hash);
                stage = 1;
                return CompletableFuture.supplyAsync(() -> matches(local, cached.hash))
                    .thenComposeAsync(valid -> {
                        if (cancelled.getAsBoolean()) return CompletableFuture.completedFuture(null);
                        if (!valid) {
                            stage = 0;
                            return CompletableFuture.completedFuture(null);
                        }
                        source.allowServerPacks();
                        awaitingServer = true;
                        pending = cached;
                        stage = 2;
                        var applied = source.waitForPackFeedback(cached.id);
                        source.pushLocalPack(cached.id, local);
                        return applied;
                    }, Minecraft.getInstance());
            }
            source.allowServerPacks();
            stage = 1;
            var applied = source.waitForPackFeedback(pack.id);
            source.pushPack(pack.id, pack.url, pack.hash);
            awaitingServer = true;
            return applied;
        } catch (IOException | IllegalArgumentException ex) {
            LOG.log(System.Logger.Level.WARNING, "Cannot prepare cached server pack", ex);
            return null;
        }
    }

    private static boolean matches(Path local, String expected) {
        try (var stream = Files.newInputStream(local)) {
            var digest = MessageDigest.getInstance("SHA-1");
            byte[] buffer = new byte[65536];
            for (int n; (n = stream.read(buffer)) != -1;) digest.update(buffer, 0, n);
            return HexFormat.of().formatHex(digest.digest()).equals(expected);
        } catch (IOException | NoSuchAlgorithmException ex) {
            return false;
        }
    }

    // If the first server request replaces the preloaded UUID, retire the old pack.
    // Later additional packs are a real multi-pack stack handled by vanilla.
    public static UUID replacement(UUID id) {
        if (!awaitingServer) return null;
        awaitingServer = false;
        if (active == null || active.id.equals(id)) return null;
        UUID old = active.id;
        active = null;
        return old;
    }

    public static boolean reuse(UUID id, String hash) {
        if (!eligible) return false;
        if (hash == null || !hash.matches("(?i)[0-9a-f]{40}") || pending != null) {
            forget();
            return false;
        }
        if (active != null) {
            if (!active.id.equals(id)) {
                forget();
                return false;
            }
            if (active.hash.equalsIgnoreCase(hash)) return true;
            active = null;
        }
        pending = new Pack(id, hash.toLowerCase(java.util.Locale.ROOT), null);
        stage = 1;
        return false;
    }

    public static void result(UUID id, PackLoadFeedback.FinalResult result) {
        if (pending == null || !pending.id.equals(id)) return;
        stage = 0;
        active = result == PackLoadFeedback.FinalResult.APPLIED ? pending : null;
        pending = null;
        try {
            if (active != null) Files.writeString(cache(), Lobby.ADDRESS + "\n" + id + "\n" + active.hash);
            else Files.deleteIfExists(cache());
        } catch (IOException ex) {
            LOG.log(System.Logger.Level.WARNING, "Cannot update server pack cache", ex);
        }
    }

    public static boolean keep() { return eligible && active != null && pending == null; }

    public static void forget() {
        if (eligible) {
            try {
                Files.createDirectories(cache().getParent());
                Files.writeString(cache(), "disabled");
            } catch (IOException ex) {
                LOG.log(System.Logger.Level.WARNING, "Cannot invalidate pack cache", ex);
            }
        }
        clear();
    }

    public static void clear() {
        eligible = awaitingServer = false;
        active = pending = null;
        stage = 0;
    }
}
