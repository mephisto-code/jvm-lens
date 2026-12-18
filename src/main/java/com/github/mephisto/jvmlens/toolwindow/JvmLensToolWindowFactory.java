package com.github.mephisto.jvmlens.toolwindow;

import com.github.mephisto.jvmlens.debugger.DebuggerManagerListener;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentManager;
import com.intellij.ui.jcef.JBCefApp;
import com.intellij.ui.jcef.JBCefBrowser;
import org.jspecify.annotations.NonNull;

import javax.swing.JLabel;
import javax.swing.SwingConstants;
import java.io.IOException;

public class JvmLensToolWindowFactory implements ToolWindowFactory {
    private static final Logger LOG = Logger.getInstance(JvmLensToolWindowFactory.class);

    @Override
    public void createToolWindowContent(@NonNull Project project, @NonNull ToolWindow toolWindow) {
        ContentManager contentManager = toolWindow.getContentManager();
        if (!JBCefApp.isSupported()) {
            showMessage(contentManager, "JVM Lens requires a JetBrains Runtime with JCEF.");
            return;
        }

        JBCefBrowser browser = new JBCefBrowser();
        try {
            DebuggerPage page = new DebuggerPage(browser);
            page.load();
            Content content = contentManager.getFactory().createContent(browser.getComponent(), "", false);
            content.setDisposer(browser);
            DebuggerManagerListener.subscribe(project, content, page::setSnapshot);

            contentManager.addContent(content);
        } catch (IOException e) {
            Disposer.dispose(browser);
            LOG.warn("Cannot load the JVM Lens debugger page", e);
            showMessage(contentManager, "Could not load JVM Lens. See the IDE log for details.");
        }
    }

    private static void showMessage(ContentManager manager, String message) {
        JLabel label = new JLabel(message, SwingConstants.CENTER);
        manager.addContent(manager.getFactory().createContent(label, "", false));
    }
}
