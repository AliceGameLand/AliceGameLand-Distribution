package kr.dreamcraft.menu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;

public final class Lobby extends Screen {
    private static final Identifier CARD = texture("card");
    private static final Identifier STATUS = texture("status");
    private static final String[] SERVER = readServer();
    private static final String NAME = SERVER[0];
    public static final String ADDRESS = SERVER[1];
    private ServerStatusPinger pinger;
    private ServerData status;
    private int ticks;
    private int x, y;

    private static String[] readServer() {
        try (var input = Lobby.class.getResourceAsStream("/alice-server.txt")) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().toArray(String[]::new);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public Lobby() {
        super(Component.literal(NAME));
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("alicemenu", "textures/" + name + ".png");
    }

    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override protected void init() {
        x = (width - 184) / 2;
        y = (height - 184) / 2;
        addRenderableWidget(new Action(18, 120, 148, 24, "서버 접속", "join", b -> connect()))
            .active = minecraft.allowsMultiplayer();
        addRenderableWidget(new Action(18, 149, 71, 18, "설정", "settings",
            b -> minecraft.gui.setScreen(Platform.settings(this, minecraft.options))));
        addRenderableWidget(new Action(95, 149, 71, 18, "게임 종료", "quit", b -> minecraft.stop()));
    }

    private void connect() {
        if (!minecraft.allowsMultiplayer()) return;
        ServerList list = new ServerList(minecraft);
        list.load();
        ServerData target = list.get(ADDRESS);
        if (target == null) target = new ServerData(NAME, ADDRESS, ServerData.Type.OTHER);
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(ADDRESS), target, false, null);
    }

    @Override public void added() {
        super.added();
        refresh();
    }

    private void refresh() {
        if (pinger != null) pinger.removeAll();
        ticks = 0;
        var probe = new ServerStatusPinger();
        var data = new ServerData(NAME, ADDRESS, ServerData.Type.OTHER);
        pinger = probe;
        status = data;
        var group = EventLoopGroupHolder.remote(minecraft.options.useNativeTransport());
        // DNS must not stall rendering. Discard late answers after leaving this screen.
        Thread.startVirtualThread(() -> {
            try {
                probe.pingServer(data, () -> {}, () -> {}, group);
            } catch (Exception unavailable) {
                minecraft.execute(() -> data.setState(ServerData.State.UNREACHABLE));
            } finally {
                minecraft.execute(() -> { if (probe != pinger) probe.removeAll(); });
            }
        });
    }

    @Override public void tick() {
        if (pinger != null) pinger.tick();
        if (++ticks >= 600) refresh();
    }

    @Override public void removed() {
        if (pinger != null) pinger.removeAll();
        pinger = null;
        super.removed();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        extractPanorama(g, dt);
        g.nextStratum();
        extractBlurredBackground(g);
        g.fillGradient(0, 0, width, height, 0x10152945, 0x460D2035);
        g.blit(RenderPipelines.GUI_TEXTURED, CARD, x, y, 0, 0, 184, 184, 184, 184);
        drawStatus(g);
        super.extractRenderState(g, mx, my, dt);
    }

    // The status atlas uses logical GUI units, with four texture pixels per unit.
    private void drawStatus(GuiGraphicsExtractor g) {
        int top = y + 99;
        if (!minecraft.allowsMultiplayer() || status == null || status.players == null) {
            boolean failed = ticks > 160 || (status != null && status.state() == ServerData.State.UNREACHABLE);
            int row = !minecraft.allowsMultiplayer() ? 2 : failed ? 1 : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, STATUS, x + 18, top, 0, row * 12, 148, 12, 148, 60);
            return;
        }
        String players = Integer.toString(Math.max(0, status.players.online()));
        int left = x + 92 - (51 + 7 * players.length()) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, STATUS, left, top, 45, 48, 5, 12, 148, 60);
        left += 9;
        for (int i = 0; i < players.length(); i++, left += 7) {
            int digit = players.charAt(i) - '0';
            g.blit(RenderPipelines.GUI_TEXTURED, STATUS, left, top, digit * 7, 36, 7, 12, 148, 60);
        }
        g.blit(RenderPipelines.GUI_TEXTURED, STATUS, left, top, 0, 48, 42, 12, 148, 60);
    }

    private static final Identifier LOADING = texture("loading");
    private static final Identifier CANCEL = texture("cancel");
    private static final Identifier CANCEL_HOVER = texture("cancel_hover");

    private static final Identifier PROGRESS = texture("progress");
    private static final Identifier PERCENT = texture("percent");

    public static void drawLoading(GuiGraphicsExtractor g, boolean hover) {
        drawProgress(g, PackProgress.downloading() ? 3 : PackSession.stage, PackProgress.progress(), true, hover);
    }

    public static void drawPack(GuiGraphicsExtractor g, int mx, int my, float dt, int stage, float progress) {
        var screen = Minecraft.getInstance().gui.screen();
        if (screen instanceof ConnectScreen || screen instanceof LevelLoadingScreen) screen.extractBackground(g, mx, my, dt);
        else g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), 0xFF152339, 0xFF09111D);
        g.nextStratum();
        drawProgress(g, stage, progress, false, false);
    }

    public static void drawTerrain(GuiGraphicsExtractor g, float progress) {
        // A late resource pack takes priority without drawing a second card over terrain.
        if (PackProgress.downloading()) drawProgress(g, 3, PackProgress.progress(), false, false);
        else if (PackSession.stage == 2) drawProgress(g, 2, -1, false, false);
        else drawProgress(g, 4, progress, false, false);
    }

    private static int previousStage = -1;
    private static long lastFrame;
    private static float displayed = -1;

    // Frame-rate independent smoothing. Do not carry progress across requests or stages.
    private static float interpolate(int stage, float target, long now) {
        long elapsed = now - lastFrame;
        if (stage != previousStage || elapsed > 500 || target < 0 || displayed < 0 || target < displayed || target >= 1) {
            displayed = target;
        } else {
            displayed = Math.max(target - 0.05f, displayed + (target - displayed) * (float) -Math.expm1(-elapsed / 95.0));
        }
        previousStage = stage;
        lastFrame = now;
        return displayed;
    }

    private static void drawProgress(GuiGraphicsExtractor g, int stage, float fraction, boolean cancel, boolean hover) {
        int x = (g.guiWidth() - 184) / 2, y = (g.guiHeight() - 184) / 2;
        long now = Util.getMillis();
        boolean known = Float.isFinite(fraction) && fraction >= 0;
        float value = interpolate(stage, known ? Math.min(fraction, 1) : -1, now);
        int top = y + (cancel ? 101 : 109);
        if (cancel) {
            g.blit(RenderPipelines.GUI_TEXTURED, CARD, x, y, 0, 0, 184, 184, 184, 184);
        } else {
            // Trim the unused button row without shifting the server icon or title.
            g.blit(RenderPipelines.GUI_TEXTURED, CARD, x, y, 0, 0, 184, 144, 184, 184);
            g.blit(RenderPipelines.GUI_TEXTURED, CARD, x, y + 144, 0, 166, 184, 18, 184, 184);
        }
        g.blit(RenderPipelines.GUI_TEXTURED, LOADING, x + 18, top, known ? 0 : 148, stage * 16, 148, 16, 296, 80);
        if (known) {
            int percent = (int) (value * 100);
            g.blit(RenderPipelines.GUI_TEXTURED, PERCENT, x + 126, top + 1,
                (percent % 10) * 40, (percent / 10) * 14, 40, 14, 400, 154);
        }
        drawBar(g, x + 18, top + 21, value, now);
        if (cancel) g.blit(RenderPipelines.GUI_TEXTURED, hover ? CANCEL_HOVER : CANCEL,
            x + 18, y + 143, 0, 0, 148, 22, 148, 22);
    }

    private static void drawBar(GuiGraphicsExtractor g, int x, int y, float fraction, long now) {
        g.blit(RenderPipelines.GUI_TEXTURED, PROGRESS, x, y, 0, 1, 148, 8, 148, 40);
        if (fraction == 0) return;
        // Work in quarter GUI units for smooth motion even at high GUI scale.
        boolean waiting = fraction < 0;
        float cycle = now % 1750L / 1750f;
        int width = waiting ? 592 : Math.clamp(Math.round(592 * fraction), 1, 592);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.25f, 0.25f);
        if (!waiting) {
            int cap = Math.min(16, width / 2);
            g.blit(RenderPipelines.GUI_TEXTURED, PROGRESS, 0, 0, 0, 44, width - cap, 32, 592, 160);
            if (cap > 0) g.blit(RenderPipelines.GUI_TEXTURED, PROGRESS, width - cap, 0, 592 - cap, 44, cap, 32, 592, 160);
        }
        // Ease the reflection in and out at each end instead of clipping it at the cap.
        int span = waiting ? 316 : 196;
        float shine = Math.min(span, width - 18) * (float) Math.sin(Math.PI * cycle);
        if (shine > 1) {
            g.pose().translate(9 + (width - 18 - shine) * cycle, 3);
            g.pose().scale(shine / span, 1);
            g.blit(RenderPipelines.GUI_TEXTURED, PROGRESS, 0, 0, 0, waiting ? 87 : 127, span, 26, 592, 160);
        }
        g.pose().popMatrix();
    }

    private final class Action extends Button {
        private final Identifier normal;
        private final Identifier hover;
        private final Identifier disabled;

        Action(int dx, int dy, int w, int h, String text, String key, OnPress press) {
            super(Lobby.this.x + dx, Lobby.this.y + dy, w, h, Component.literal(text), press, DEFAULT_NARRATION);
            normal = texture(key);
            hover = texture(key + "_hover");
            disabled = key.equals("join") ? texture("join_disabled") : normal;
        }

        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float dt) {
            Identifier image = !active ? disabled : isHoveredOrFocused() ? hover : normal;
            g.blit(RenderPipelines.GUI_TEXTURED, image, getX(), getY(), 0, 0,
                getWidth(), getHeight(), getWidth(), getHeight());
        }
    }
}
