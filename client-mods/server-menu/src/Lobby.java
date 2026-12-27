package kr.dreamcraft.menu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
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
        g.fill(0, 0, width, height, 0x55000000);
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
        else g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF141414);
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
        if (stage != previousStage || elapsed > 500_000_000L || target < 0 || displayed < 0 || target < displayed) {
            displayed = target;
        } else {
            // Ease even large download callbacks without holding up the next screen.
            double dt = Math.min(elapsed, 50_000_000L);
            displayed += (target - displayed) * (float) -Math.expm1(-dt / 90_000_000.0);
            if (target - displayed < 0.0005f) displayed = target;
        }
        previousStage = stage;
        lastFrame = now;
        return displayed;
    }

    private static void drawProgress(GuiGraphicsExtractor g, int stage, float fraction, boolean cancel, boolean hover) {
        int x = (g.guiWidth() - 184) / 2, y = (g.guiHeight() - 184) / 2;
        long now = System.nanoTime();
        fraction = interpolate(stage, Float.isFinite(fraction) ? Math.clamp(fraction, -1, 1) : -1, now);
        int percent = fraction < 0 ? -1 : (int)(fraction * 100);
        g.blit(RenderPipelines.GUI_TEXTURED, CARD, x, y, 0, 0, 184, 184, 184, 184);
        g.blit(RenderPipelines.GUI_TEXTURED, LOADING, x + 18, y + 99, 0, stage * 12, 148, 12, 148, 60);
        drawBar(g, x + 26, y + 121, fraction, now);
        if (!cancel) {
            if (percent >= 0) {
                g.blit(RenderPipelines.GUI_TEXTURED, PERCENT, x + 72, y + 146,
                    (percent % 10) * 40, (percent / 10) * 14, 40, 14, 400, 154);
            }
            return;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, hover ? CANCEL_HOVER : CANCEL, x + 18, y + 143, 0, 0, 148, 22, 148, 22);
    }

    // Keep both ends rounded by sampling the two ends of the same full-width texture.
    private static void drawBar(GuiGraphicsExtractor g, int x, int y, float fraction, long now) {
        g.blit(RenderPipelines.GUI_TEXTURED, PROGRESS, x, y, 0, 1, 132, 6, 132, 16);
        if (fraction == 0) return;
        // Animate in texture pixels so high GUI scales do not magnify rounding steps.
        float pixels = 528 * fraction;
        float offset = 0;
        if (fraction < 0) {
            double phase = (now % 2_600_000_000L) * Math.PI / 1_300_000_000.0;
            double speed = Math.sin(phase);
            pixels = 116 + (float)(68 * speed * speed);
            offset = (float)((528 - pixels) * (1 - Math.cos(phase)) * 0.5);
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.25f, 0.25f);
        g.pose().translate(offset, 0);
        int width = Math.max(1, Math.round(pixels));
        g.pose().scale(pixels / width, 1f);
        int cap = Math.min(12, width / 2);
        g.blit(RenderPipelines.GUI_TEXTURED, PROGRESS, 0, 0, 0, 36, width - cap, 24, 528, 64);
        if (cap > 0) g.blit(RenderPipelines.GUI_TEXTURED, PROGRESS, width - cap, 0, 528 - cap, 36, cap, 24, 528, 64);
        g.pose().popMatrix();
    }

    private final class Action extends Button {
        private final Identifier normal;
        private final Identifier hover;
        private final Identifier disabled;
        private MouseButtonEvent held;
        private float lift;
        private long lastDraw;

        Action(int dx, int dy, int w, int h, String text, String key, OnPress press) {
            super(Lobby.this.x + dx, Lobby.this.y + dy, w, h, Component.literal(text), press, DEFAULT_NARRATION);
            normal = texture(key);
            hover = texture(key + "_hover");
            disabled = key.equals("join") ? texture("join_disabled") : normal;
        }

        @Override public void onClick(MouseButtonEvent event, boolean twice) {
            held = event;
        }

        @Override public void onRelease(MouseButtonEvent event) {
            MouseButtonEvent press = held;
            held = null;
            if (press != null && active && isMouseOver(event.x(), event.y())) super.onClick(press, false);
        }

        @Override public void setFocused(boolean focused) {
            super.setFocused(focused);
            if (!focused) held = null;
        }

        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float dt) {
            Identifier image = !active ? disabled : isHoveredOrFocused() ? hover : normal;
            long now = System.nanoTime();
            float target = active && isHoveredOrFocused() ? -1f : 0f;
            if (held != null && isMouseOver(mx, my)) lift = 1f;
            else if (lastDraw != 0) lift += (target - lift) * (float) -Math.expm1((lastDraw - now) / 65_000_000.0);
            lastDraw = now;
            g.pose().pushMatrix();
            g.pose().translate(0f, lift);
            g.blit(RenderPipelines.GUI_TEXTURED, image, getX(), getY(), 0, 0,
                getWidth(), getHeight(), getWidth(), getHeight());
            g.pose().popMatrix();
        }
    }
}
