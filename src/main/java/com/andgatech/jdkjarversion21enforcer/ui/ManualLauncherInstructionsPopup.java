package com.andgatech.jdkjarversion21enforcer.ui;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Non-blocking informational popup shown as a <b>fallback</b> when the auto-fix flow could not
 * configure the JVM property for the current launch. Examples of when this is shown:
 *
 * <ul>
 * <li>The user picked &quot;Skip this time&quot; in {@link RelaunchPromptDialog} \u2014 the game will
 * continue running without {@code -Djdk.util.jar.version=21}, so we still want to remind the
 * user how to add it manually next time.</li>
 * <li>The user picked &quot;Don't ask again&quot;.</li>
 * <li>The JVM fork attempt failed (rare).</li>
 * </ul>
 *
 * <p>
 * The popup is launched on the EDT via {@link SwingUtilities#invokeLater} and never blocks the
 * caller. Headless environments simply skip the dialog.
 */
public final class ManualLauncherInstructionsPopup {

    private ManualLauncherInstructionsPopup() {}

    /**
     * Asynchronously shows the manual-configuration reminder. Safe to call from any thread; safe
     * to call in headless environments (no-op).
     *
     * @param modName       title prefix
     * @param desiredOption e.g. {@code -Djdk.util.jar.version=21}
     */
    public static void show(String modName, String desiredOption) {
        if (!RestartPopup.canShow()) return;
        final String title = modName + " — 手动配置提醒 / Manual configuration reminder";
        final String message = buildMessage(desiredOption);
        SwingUtilities.invokeLater(() -> {
            try {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Throwable ignored) {}
                JOptionPane.showOptionDialog(
                    null,
                    message,
                    title,
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null,
                    new String[] { "知道了 / OK" },
                    "知道了 / OK");
            } catch (Throwable ignored) {
                // never propagate UI failure
            }
        });
    }

    static String buildMessage(String desiredOption) {
        return "当前启动尚未确认以下参数生效：\n" + "This launch has not verified the following option as effective:\n\n    "
            + desiredOption
            + "\n\nJava 22+ 下可能出现模组兼容性问题。\n"
            + "Mods may have compatibility issues on Java 22+.\n\n"
            + "请将此参数添加到启动器的 JVM 参数中，然后重新启动游戏。\n"
            + "Add this option to your launcher's JVM arguments, then restart the game.\n\n"
            + "常见启动器 / Common launchers:\n"
            + "PrismLauncher / MultiMC：实例 → 设置 → Java → JVM 参数\n"
            + "    Edit Instance → Settings → Java → JVM arguments\n"
            + "HMCL / PCL2 / BakaXL：游戏设置 → JVM 参数\n"
            + "    Game settings → JVM arguments\n"
            + "原版启动器 / Vanilla launcher：安装配置 → 更多选项 → JVM 参数\n"
            + "    Installations → More Options → JVM arguments";
    }
}
