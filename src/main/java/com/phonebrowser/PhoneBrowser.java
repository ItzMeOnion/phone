package com.phonebrowser;

import me.friwi.jcefmaven.CefAppBuilder;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.handler.CefRenderHandler;
import org.cef.handler.CefLoadHandlerAdapter;
import org.cef.misc.CefScreenInfo;

import java.awt.Canvas;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.nio.ByteBuffer;

/**
 * Wraps one off-screen Chromium browser (JCEF). It renders into an int[] frame
 * buffer that PhoneScreen copies into a Minecraft texture every frame.
 */
public final class PhoneBrowser {

    public static final String HOME_PAGE = "https://www.bing.com";

    private static volatile CefApp cefApp;
    private static volatile String initError;
    private static Thread initThread;

    private final CefBrowser browser;
    private final Canvas eventSource = new Canvas();
    private final int width;
    private final int height;

    private volatile int[] frame;
    private volatile boolean dirty;
    private volatile String currentUrl = HOME_PAGE;

    private PhoneBrowser(int width, int height) {
        this.width = width;
        this.height = height;
        this.frame = new int[width * height];

        CefClient client = cefApp.createClient();
        client.addLoadHandler(new CefLoadHandlerAdapter() {
            @Override
            public void onLoadEnd(CefBrowser b, CefFrame f, int httpStatusCode) {
                if (f.isMain()) {
                    currentUrl = b.getURL();
                }
            }
        });
        client.setRenderHandler(new RenderHandler());
        // Off-screen rendering, transparent = false.
        this.browser = client.createBrowser(HOME_PAGE, true, false);
    }

    /** Starts Chromium in a background thread. Safe to call more than once. */
    public static synchronized void preloadAsync() {
        if (cefApp != null || initThread != null) return;
        initThread = new Thread(() -> {
            try {
                CefAppBuilder builder = new CefAppBuilder();
                builder.getCefSettings().windowless_rendering_enabled = true;
                builder.setProgressHandler((state, percent) -> { /* could draw a loading bar */ });
                cefApp = builder.build();
            } catch (Exception e) {
                initError = e.toString();
            }
        }, "phonebrowser-jcef-init");
        initThread.setDaemon(true);
        initThread.start();
    }

    public static boolean isReady() {
        return cefApp != null;
    }

    public static String getInitError() {
        return initError;
    }

    /** Creates a new browser instance once JCEF is ready. Returns null if not ready yet. */
    public static PhoneBrowser tryCreate(int width, int height) {
        if (cefApp == null) return null;
        return new PhoneBrowser(width, height);
    }

    public int[] getFrame() { return frame; }
    public boolean consumeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }
    public String getCurrentUrl() { return currentUrl; }

    public void load(String input) {
        String url = input.trim();
        if (url.isEmpty()) return;
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            // Looks like a search query rather than a URL.
            if (url.contains(".") && !url.contains(" ")) {
                url = "https://" + url;
            } else {
                url = "https://www.bing.com/search?q=" + java.net.URLEncoder.encode(url, java.nio.charset.StandardCharsets.UTF_8);
            }
        }
        browser.loadURL(url);
    }

    public void goBack() { browser.goBack(); }
    public void goForward() { browser.goForward(); }
    public void reload() { browser.reload(); }

    public void click(int x, int y, boolean pressed, int button) {
        int awtButton = button == 1 ? MouseEvent.BUTTON3 : MouseEvent.BUTTON1;
        int id = pressed ? MouseEvent.MOUSE_PRESSED : MouseEvent.MOUSE_RELEASED;
        browser.sendMouseEvent(new MouseEvent(eventSource, id, System.currentTimeMillis(),
                0, x, y, 1, false, awtButton));
    }

    public void moveMouse(int x, int y) {
        browser.sendMouseEvent(new MouseEvent(eventSource, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, x, y, 0, false));
    }

    public void scroll(int x, int y, double amount) {
        browser.sendMouseWheelEvent(new MouseWheelEvent(eventSource, MouseEvent.MOUSE_WHEEL,
                System.currentTimeMillis(), 0, x, y, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, (int) -amount));
    }

    public void typeChar(char c) {
        browser.sendKeyEvent(new KeyEvent(eventSource, KeyEvent.KEY_TYPED,
                System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, c));
    }

    public void pressKey(int awtKeyCode) {
        browser.sendKeyEvent(new KeyEvent(eventSource, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, awtKeyCode, KeyEvent.CHAR_UNDEFINED));
        browser.sendKeyEvent(new KeyEvent(eventSource, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, awtKeyCode, KeyEvent.CHAR_UNDEFINED));
    }

    public void close() {
        browser.close(true);
    }

    /** Receives painted pixels from Chromium and keeps them in {@link #frame}. */
    private final class RenderHandler implements CefRenderHandler {

        @Override
        public Rectangle getRootScreenRect(CefBrowser b) {
            return new Rectangle(0, 0, width, height);
        }

        @Override
        public Rectangle getViewRect(CefBrowser b) {
            return new Rectangle(0, 0, width, height);
        }

        @Override
        public Point getScreenPoint(CefBrowser b, Point viewPoint) {
            return viewPoint;
        }

        @Override
        public boolean getScreenInfo(CefBrowser b, CefScreenInfo screenInfo) {
            return false;
        }

        @Override
        public void onPopupShow(CefBrowser b, boolean show) { }

        @Override
        public void onPopupSize(CefBrowser b, Rectangle size) { }

        @Override
        public void onPaint(CefBrowser b, boolean popup, Rectangle[] dirtyRects,
                            ByteBuffer buffer, int w, int h) {
            if (popup) return;
            // Chromium gives BGRA bytes. Convert to ARGB ints for the texture.
            int[] target = frame;
            int count = Math.min(w * h, target.length);
            for (int i = 0, p = 0; i < count; i++, p += 4) {
                int bb = buffer.get(p) & 0xFF;
                int gg = buffer.get(p + 1) & 0xFF;
                int rr = buffer.get(p + 2) & 0xFF;
                target[i] = (0xFF << 24) | (rr << 16) | (gg << 8) | bb;
            }
            dirty = true;
        }

        @Override
        public boolean onCursorChange(CefBrowser b, int cursorType) {
            return false;
        }

        @Override
        public boolean startDragging(CefBrowser b, org.cef.browser.CefDragData data,
                                     int mask, int x, int y) {
            return false;
        }

        @Override
        public void updateDragCursor(CefBrowser b, int operation) { }
    }
}
