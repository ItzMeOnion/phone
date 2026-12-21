package com.phonebrowser;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * A phone drawn in the middle of the screen. The top bar has back / forward /
 * reload and an address bar. The body shows the live Chromium page.
 */
public class PhoneScreen extends Screen {

    private static final int PHONE_W = 260;
    private static final int PHONE_H = 480;
    private static final int BEZEL = 10;
    private static final int STATUS_H = 14;
    private static final int TOOLBAR_H = 22;
    private static final int VIEW_PAD = 4;

    private static final Identifier TEXTURE_ID = Identifier.of("phonebrowser", "page");

    private PhoneBrowser browser;
    private NativeImageBackedTexture texture;
    private int texW;
    private int texH;
    private TextFieldWidget addressBar;

    public PhoneScreen() {
        super(Text.literal("Phone"));
    }

    private int phoneX() { return (width - PHONE_W) / 2; }
    private int phoneY() { return (height - PHONE_H) / 2; }
    private int viewX() { return phoneX() + BEZEL + VIEW_PAD; }
    private int viewY() { return phoneY() + BEZEL + STATUS_H + TOOLBAR_H; }
    private int viewW() { return PHONE_W - 2 * (BEZEL + VIEW_PAD); }
    private int viewH() { return PHONE_H - 2 * BEZEL - STATUS_H - TOOLBAR_H - VIEW_PAD; }

    @Override
    protected void init() {
        int bx = phoneX() + BEZEL;
        int by = phoneY() + BEZEL + STATUS_H + 2;

        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> {
            if (browser != null) browser.goBack();
        }).dimensions(bx, by, 18, 16).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
            if (browser != null) browser.goForward();
        }).dimensions(bx + 20, by, 18, 16).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("R"), b -> {
            if (browser != null) browser.reload();
        }).dimensions(bx + 40, by, 18, 16).build());

        addressBar = new TextFieldWidget(textRenderer, bx + 62, by, viewW() - 62, 16,
                Text.literal("Search or enter address"));
        addressBar.setMaxLength(2048);
        addressBar.setPlaceholder(Text.literal("Search or enter address"));
        addressBar.setText(PhoneBrowser.HOME_PAGE);
        addDrawableChild(addressBar);
        setInitialFocus(addressBar);

        if (browser == null && PhoneBrowser.isReady()) {
            createBrowser();
        }
    }

    private void createBrowser() {
        texW = viewW();
        texH = viewH();
        browser = PhoneBrowser.tryCreate(texW, texH);
        texture = new NativeImageBackedTexture(() -> "phonebrowser_page", texW, texH, true);
        PhoneBrowserMod.mc().getTextureManager().registerTexture(TEXTURE_ID, texture);
        if (browser != null) browser.load(PhoneBrowser.HOME_PAGE);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        drawPhoneFrame(ctx);

        if (browser == null) {
            if (PhoneBrowser.getInitError() != null) {
                ctx.drawCenteredTextWithShadow(textRenderer,
                        Text.literal("Browser failed to start"), width / 2, viewY() + 20, 0xFFFF5555);
            } else if (!PhoneBrowser.isReady()) {
                ctx.drawCenteredTextWithShadow(textRenderer,
                        Text.literal("Starting Chromium..."), width / 2, viewY() + 20, 0xFFFFFFFF);
            } else {
                createBrowser();
            }
        } else {
            if (browser.consumeDirty()) uploadFrame();
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE_ID,
                    viewX(), viewY(), 0f, 0f, texW, texH, texW, texH);
        }

        super.render(ctx, mouseX, mouseY, delta);
    }

    private void drawPhoneFrame(DrawContext ctx) {
        int x = phoneX();
        int y = phoneY();

        // Body (dark metal) and screen glass.
        ctx.fill(x, y, x + PHONE_W, y + PHONE_H, 0xFF1A1A1F);
        ctx.fill(x + 3, y + 3, x + PHONE_W - 3, y + PHONE_H - 3, 0xFF2B2B33);
        ctx.fill(x + BEZEL - 2, y + BEZEL - 2, x + PHONE_W - BEZEL + 2, y + PHONE_H - BEZEL + 2, 0xFF000000);

        // Status bar with clock and a battery icon.
        int sx = x + BEZEL;
        int sy = y + BEZEL;
        ctx.fill(sx, sy, x + PHONE_W - BEZEL, sy + STATUS_H, 0xFF0F0F12);
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm"));
        ctx.drawTextWithShadow(textRenderer, time, sx + 6, sy + 3, 0xFFFFFFFF);
        ctx.fill(x + PHONE_W - BEZEL - 22, sy + 4, x + PHONE_W - BEZEL - 4, sy + 10, 0xFF9CE37D);
        ctx.fill(x + PHONE_W - BEZEL - 4, sy + 6, x + PHONE_W - BEZEL - 2, sy + 8, 0xFF9CE37D);

        // Toolbar background.
        ctx.fill(sx, sy + STATUS_H, x + PHONE_W - BEZEL, sy + STATUS_H + TOOLBAR_H, 0xFF202028);

        // Page area border.
        ctx.fill(viewX() - 1, viewY() - 1, viewX() + texW + 1, viewY() + texH + 1, 0xFF000000);

        // Home bar at the bottom.
        int hbX = x + PHONE_W / 2 - 30;
        int hbY = y + PHONE_H - BEZEL - 4;
        ctx.fill(hbX, hbY, hbX + 60, hbY + 3, 0xFFDDDDDD);
    }

    private void uploadFrame() {
        int[] src = browser.getFrame();
        NativeImage img = texture.getImage();
        if (img == null) return;
        for (int yy = 0; yy < texH; yy++) {
            for (int xx = 0; xx < texW; xx++) {
                img.setColorArgb(xx, yy, src[yy * texW + xx]);
            }
        }
        texture.upload();
    }

    private boolean inView(double mx, double my) {
        return mx >= viewX() && mx < viewX() + texW && my >= viewY() && my < viewY() + texH;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        if (browser != null && inView(click.x(), click.y())) {
            browser.click((int) click.x() - viewX(), (int) click.y() - viewY(), true, click.button());
            browser.click((int) click.x() - viewX(), (int) click.y() - viewY(), false, click.button());
            setFocused(null);
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmount, double vAmount) {
        if (browser != null && inView(mx, my)) {
            browser.scroll((int) mx - viewX(), (int) my - viewY(), vAmount);
            return true;
        }
        return super.mouseScrolled(mx, my, hAmount, vAmount);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        if (getFocused() == addressBar) {
            if (input.key() == 257 || input.key() == 335) { // Enter / keypad Enter
                if (browser != null) browser.load(addressBar.getText());
                setFocused(null);
                return true;
            }
            return super.keyPressed(input);
        }
        if (browser != null) {
            if (input.key() == 259) browser.pressKey(java.awt.event.KeyEvent.VK_BACK_SPACE);
            if (input.key() == 257) browser.pressKey(java.awt.event.KeyEvent.VK_ENTER);
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharInput input) {
        if (getFocused() == addressBar) return super.charTyped(input);
        if (browser != null) {
            browser.typeChar((char) input.codepoint());
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void removed() {
        if (browser != null) browser.close();
        if (texture != null) {
            PhoneBrowserMod.mc().getTextureManager().destroyTexture(TEXTURE_ID);
            texture = null;
        }
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
