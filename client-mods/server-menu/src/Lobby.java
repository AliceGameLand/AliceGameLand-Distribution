package kr.dreamcraft.menu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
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
    private static final String ADDRESS = SERVER[1];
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
        addRenderableWidget(new Action(22, 111, 140, 24, "서버 접속", "join", b -> connect()))
            .active = minecraft.allowsMultiplayer();
        addRenderableWidget(new Action(22, 141, 67, 20, "설정", "settings",
            b -> minecraft.gui.setScreen(Platform.settings(this, minecraft.options))));
        addRenderableWidget(new Action(95, 141, 67, 20, "게임 종료", "quit", b -> minecraft.stop()));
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
        int top = y + 91;
        if (!minecraft.allowsMultiplayer() || status == null || status.players == null) {
            boolean failed = ticks > 160 || (status != null && status.state() == ServerData.State.UNREACHABLE);
            int row = !minecraft.allowsMultiplayer() ? 2 : failed ? 1 : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, STATUS, x + 42, top, 0, row * 10, 100, 10, 100, 50);
            return;
        }
        String players = Integer.toString(Math.max(0, status.players.online()));
        int left = x + 92 - (38 + 5 * players.length()) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, STATUS, left, top, 32, 40, 4, 10, 100, 50);
        left += 8;
        for (int i = 0; i < players.length(); i++, left += 5) {
            int digit = players.charAt(i) - '0';
            g.blit(RenderPipelines.GUI_TEXTURED, STATUS, left, top, digit * 5, 30, 5, 10, 100, 50);
        }
        g.blit(RenderPipelines.GUI_TEXTURED, STATUS, left, top, 0, 40, 30, 10, 100, 50);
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
