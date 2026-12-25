package kr.dreamcraft.mimesis;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.world.entity.player.PlayerSkin;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("alicemenu")
public final class MimesisMenu {
    private static final String NAME = "혜안져스 미메시스";
    private static final String ADDRESS = "alicehiyam-oracle.dreamcraft.kr:25566";

    public MimesisMenu() {
        NeoForge.EVENT_BUS.addListener(MimesisMenu::opening);
    }

    private static void opening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof TitleScreen) event.setNewScreen(new Lobby());
    }

    private static final class Lobby extends Screen {
        private static final Identifier ICON = Identifier.fromNamespaceAndPath("alicemenu", "textures/mimesis.png");
        private final Supplier<PlayerSkin> skin = minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false);
        private ServerStatusPinger pinger;
        private ServerData status;
        private int ticks;
        private static final FontDescription FACE = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath("alicemenu", "menu"));
        private int x, y;

        Lobby() { super(Component.literal(NAME)); }

        @Override public boolean shouldCloseOnEsc() { return false; }

        @Override protected void init() {
            x = (width - 148) / 2;
            y = (height - 151) / 2;
            addRenderableWidget(new Action(x, y + 83, 148, "서버 접속", true, b -> connect()))
                .active = minecraft.allowsMultiplayer();
            addRenderableWidget(new Action(x, y + 119, 71, "설정", false,
                b -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options, false))));
            addRenderableWidget(new Action(x + 77, y + 119, 71, "게임 종료", false, b -> minecraft.stop()));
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
            g.fillGradient(0, 0, width, height, 0x44081321, 0x82081321);
            int center = width / 2;
            int brand = center - (28 + (int)(font.width(styled("혜안져스")) * 1.25f)) / 2;
            g.blit(RenderPipelines.GUI_TEXTURED, ICON, brand, y, 0, 0, 23, 23, 23, 23);
            label(g, "혜안져스", brand + 28, y + 6, 1.25f, 0xFFFFD359);
            label(g, "미메시스", center - (int)(font.width(styled("미메시스")) * 1.65f), y + 25, 3.3f, 0xFFFFFFFF);
            boolean online = status != null && status.players != null;
            boolean failed = ticks > 160 || (status != null && status.state() == ServerData.State.UNREACHABLE);
            String state = online ? status.players.online() + "명 접속 중" : failed ? "서버 상태 확인 불가" : "서버 확인 중…";
            if (!minecraft.allowsMultiplayer()) state = "멀티플레이 권한을 확인해 주세요";
            int dot = center - (font.width(styled(state)) + 10) / 2;
            g.fill(dot, y + 63, dot + 5, y + 68, online ? 0xFF51E5AB : failed ? 0xFF98A4B2 : 0xFFEEAB28);
            label(g, state, dot + 10, y + 60, 1, 0xFFE6EEF7);
            Component user = styled(minecraft.getUser().getName());
            int left = width - 50 - font.width(user);
            panel(g, left, 12, width - left - 14, 24, 0x9905121F);
            PlayerFaceExtractor.extractRenderState(g, skin.get(), left + 6, 17, 14);
            g.text(font, user, left + 25, 19, 0xFFFFFFFF, false);
            super.extractRenderState(g, mx, my, dt);
        }

        private static Component styled(String text) {
            return Component.literal(text).withStyle(style -> style.withFont(FACE));
        }

        private void label(GuiGraphicsExtractor g, String text, int x, int y, float scale, int color) {
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(scale, scale);
            g.text(font, styled(text), 0, 0, color, scale >= 1 && color != 0xFF201C15);
            g.pose().popMatrix();
        }
        private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
            int[] inset = {3, 1, 1};
            for (int i = 0; i < inset.length; i++) {
                int left = x + inset[i], right = x + w - inset[i];
                g.fill(left, y + i, right, y + i + 1, color);
                g.fill(left, y + h - i - 1, right, y + h - i, color);
            }
            g.fill(x, y + 3, x + w, y + h - 3, color);
        }

        private final class Action extends Button {
            private final boolean primary;
            Action(int x, int y, int width, String name, boolean primary, OnPress press) {
                super(x, y, width, primary ? 30 : 26, styled(name), press, DEFAULT_NARRATION);
                this.primary = primary;
            }

            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float dt) {
                boolean hover = isHoveredOrFocused();
                int color = !active ? 0xFF94A3B8 : primary ? (hover ? 0xFFFFE391 : 0xFFFFC83E)
                    : (hover ? 0xE4425467 : 0xB2223346);
                panel(g, getX(), getY() + 2, getWidth(), getHeight(), primary ? 0xFFB77614 : 0x85040D17);
                panel(g, getX(), getY(), getWidth(), getHeight(), color);
                float scale = primary ? 1.25f : 1;
                int center = getX() + (int)((getWidth() - font.width(getMessage()) * scale) / 2);
                label(g, getMessage().getString(), center, getY() + (primary ? 9 : 8), scale,
                    primary ? 0xFF201C15 : 0xFFFFFFFF);
                if (primary) {
                    int arrow = getX() + getWidth() - (hover ? 14 : 16);
                    for (int i = -3; i <= 3; i++) {
                        int edge = arrow - Math.abs(i);
                        g.fill(edge, getY() + 15 + i, edge + 2, getY() + 16 + i, 0xFF352817);
                    }
                }
            }
        }
    }
}