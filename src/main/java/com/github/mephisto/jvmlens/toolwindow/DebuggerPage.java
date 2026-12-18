package com.github.mephisto.jvmlens.toolwindow;

import com.github.mephisto.jvmlens.debugger.DebuggerSnapshot;
import com.google.gson.Gson;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.keymap.KeymapUtil;
import com.intellij.ui.ColorUtil;
import com.intellij.ui.jcef.JBCefBrowserBase;
import com.intellij.ui.jcef.JBCefJSQuery;
import com.intellij.util.ui.UIUtil;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

final class DebuggerPage {
    private static final Logger LOG = Logger.getInstance(DebuggerPage.class);
    private static final Gson GSON = new Gson();

    private final JBCefBrowserBase browser;
    private DebuggerSnapshot snapshot;
    private boolean ready;

    DebuggerPage(JBCefBrowserBase browser) {
        this.browser = browser;
    }

    void setSnapshot(DebuggerSnapshot snapshot) {
        if (snapshot.equals(this.snapshot)) {
            return;
        }
        if (this.snapshot == null || this.snapshot.state() != snapshot.state()) {
            LOG.info("JVM Lens debugger state: " + snapshot.state());
        }
        this.snapshot = snapshot;
        if (ready) {
            renderSnapshot();
        }
    }

    private void renderSnapshot() {
        if (snapshot != null && !browser.isDisposed()) {
            browser.getCefBrowser().executeJavaScript(
                    "window.showSnapshot(" + GSON.toJson(snapshot) + ")", "about:blank", 0);
        }
    }

    private static String resource(String name) throws IOException {
        try (InputStream stream = DebuggerPage.class.getResourceAsStream("/web/" + name)) {
            if (stream == null) {
                throw new IOException("Missing web resource " + name);
            }

            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    void load() throws IOException {
        String html = resource("index.html")
                .replace("/* collectionStyles */", resource("collections.css"))
                .replace("/* collectionScript */", resource("collections.js"))
                .replace("/* listScript */", resource("lists.js"));

        Map<String, String> shortcuts = Map.of(
                "ToggleLineBreakpoint", KeymapUtil.getFirstKeyboardShortcutText("ToggleLineBreakpoint"),
                "Debug", KeymapUtil.getFirstKeyboardShortcutText("Debug"),
                "StepOver", KeymapUtil.getFirstKeyboardShortcutText("StepOver"),
                "Resume", KeymapUtil.getFirstKeyboardShortcutText("Resume")
        );
        JBCefJSQuery query = JBCefJSQuery.create(browser);
        query.addHandler(action -> {
            if ("ready".equals(action)) {
                ApplicationManager.getApplication().invokeLater(() -> {
                    ready = true;
                    renderSnapshot();
                });
            }

            return new JBCefJSQuery.Response(shortcuts.getOrDefault(action, ""));
        });

        Color background = UIUtil.getPanelBackground();
        browser.loadHTML(html
                .replace("{{theme}}", ColorUtil.isDark(background) ? "dark" : "light")
                .replace("{{background}}", "#" + ColorUtil.toHex(background))
                .replace("/* pageReady */", query.inject("'ready'"))
                .replace("/* requestShortcut */", query.inject("action", "showShortcut", "showFallback")));
    }
}
