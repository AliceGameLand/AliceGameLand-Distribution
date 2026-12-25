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
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;

public final class Lobby extends Screen {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath("alicemenu", "textures/server.png");
    private static final FontDescription FACE = new FontDescription.Resource(
        Identifier.fromNamespaceAndPath("alicemenu", "menu"));
    private static final String[] SERVER = readServer();
    private static final String NAME = SERVER[0];
    private static final String ADDRESS = SERVER[1];
    private static final int INK = 0xFF203450;
    private static final int BLUE = 0xFF285FB2;
    private final Component group;
    private final Component titleText;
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
        int split = NAME.indexOf(' ');
        group = styled(split < 0 ? "" : NAME.substring(0, split));
        titleText = styled(NAME.substring(split + 1));
    }

    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override protected void init() {
        x = (width - 176) / 2;
        y = (height - 138) / 2 + 12;
        addRenderableWidget(new Action(14, 85, 148, "서버 접속", 0, b -> connect()))
            .active = minecraft.allowsMultiplayer();
        addRenderableWidget(new Action(14, 114, 71, "설정", 1,
            b -> minecraft.gui.setScreen(Platform.settings(this, minecraft.options))));
        addRenderableWidget(new Action(91, 114, 71, "게임 종료", 2, b -> minecraft.stop()));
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
        panel(g, x, y + 4, 176, 143, 0x55132338);
        panel(g, x, y, 176, 143, 0xFAFFFCF2);
        g.blit(RenderPipelines.GUI_TEXTURED, ICON, x + 61, y - 33, 0, 0, 54, 54, 54, 54);
        if (!group.getString().isEmpty()) center(g, group, x + 88, y + 26, 1, BLUE);
        float scale = Math.min(2.0f, 153f / Math.max(1, font.width(titleText)));
        center(g, titleText, x + 88, y + (group.getString().isEmpty() ? 33 : 39), scale, INK);
        boolean online = status != null && status.players != null;
        boolean failed = ticks > 160 || (status != null && status.state() == ServerData.State.UNREACHABLE);
        String state = online ? status.players.online() + "명 접속 중" : failed ? "서버 상태 확인 불가" : "서버 확인 중…";
        if (!minecraft.allowsMultiplayer()) state = "멀티플레이 권한 확인 필요";
        Component info = styled(state);
        int dot = x + 88 - (font.width(info) + 9) / 2;
        g.fill(dot, y + 67, dot + 5, y + 72, online ? 0xFF22AA72 : failed ? 0xFF8994A5 : 0xFFEEAB28);
        g.text(font, info, dot + 9, y + 64, 0xFF536882, false);
        super.extractRenderState(g, mx, my, dt);
    }

    private static Component styled(String text) {
        return Component.literal(text).withStyle(style -> style.withFont(FACE));
    }

    private void center(GuiGraphicsExtractor g, Component text, int cx, int top, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(Math.round(cx - font.width(text) * scale / 2), top);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        for (int i = 0; i < 3; i++) {
            int inset = i == 0 ? 3 : 1;
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + 3, x + w, y + h - 3, color);
    }

    private final class Action extends Button {
        private final int icon;
        Action(int dx, int dy, int w, String text, int icon, OnPress press) {
            super(Lobby.this.x + dx, Lobby.this.y + dy, w, icon == 0 ? 22 : 18, styled(text), press, DEFAULT_NARRATION);
            this.icon = icon;
        }

        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float dt) {
            boolean join = icon == 0;
            boolean hover = isHoveredOrFocused();
            int bg = !active ? 0xFF94A3B8 : join ? (hover ? 0xFF174581 : BLUE)
                : (hover ? 0xFFD2E1F6 : 0xFFE8EDF3);
            int left = getX(), top = getY(), mid = left + getWidth() / 2;
            if (join) panel(g, left, top + 2, getWidth(), getHeight(), 0xFF153B72);
            panel(g, left, top, getWidth(), getHeight(), bg);
            int color = join ? 0xFFFFFFFF : INK;
            float scale = join ? 1.18f : 1;
            center(g, getMessage(), mid + (join ? -6 : 6), top + (join ? 5 : 4), scale, color);
            int ix = mid + (join ? Math.round(font.width(getMessage()) * scale / 2) : -font.width(getMessage()) / 2 - 6);
            int iy = top + getHeight() / 2;
            if (join) {
                g.fill(ix, iy, ix + 8, iy + 1, color);
                for (int i = -3; i <= 3; i++) {
                    int edge = ix + 7 - Math.abs(i);
                    g.fill(edge, iy + i, edge + 1, iy + i + 1, color);
                }
            } else if (icon == 1) {
                for (int i : new int[]{-2, 2}) {
                    g.fill(ix, iy + i, ix + 8, iy + i + 1, color);
                    int knob = ix + (i < 0 ? 5 : 1);
                    g.fill(knob, iy + i - 1, knob + 2, iy + i + 2, color);
                }
            } else {
                g.fill(ix + 3, iy - 4, ix + 4, iy + 1, color);
                g.fill(ix, iy - 2, ix + 1, iy + 3, color);
                g.fill(ix + 6, iy - 2, ix + 7, iy + 3, color);
                g.fill(ix + 1, iy + 3, ix + 6, iy + 4, color);
            }
        }
    }
}
