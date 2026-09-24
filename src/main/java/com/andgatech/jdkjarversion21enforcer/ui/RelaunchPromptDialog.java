package com.andgatech.jdkjarversion21enforcer.ui;

import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Modal three-button dialog presented to the user once we know the property
 * {@code jdk.util.jar.version=21} is not yet effective in this JVM.
 *
 * <p>
 * The wording is intentionally action-oriented: it tells the user what we are about to do (write
 * a config file for the next launch + fork a child JVM for the current launch) and asks for a
 * single "Apply" confirmation. We never ask the user to manually edit their launcher's JVM args
 * here — that fallback message is delivered later by
 * {@code ManualLauncherInstructionsPopup}, only when the user opts out / the auto-fix fails.
 *
 * <p>
 * Headless environments and AWT/EDT failures default to {@link Outcome#SKIP_ONCE} so server /
 * CI loads never hang.
 */
public final class RelaunchPromptDialog {

    public enum Outcome {
        RESTART_NOW,
        SKIP_ONCE,
        SUPPRESS_FOREVER
    }

    /**
     * What the lwjgl3ify config patcher did just before we built this dialog. Used to tailor the
     * dialog message so the user knows whether the next launch will already pick up the option
     * automatically (CREATED / APPLIED) or whether the option was found pre-existing
     * (ALREADY_PRESENT) or whether persistence failed (NO_CONFIG_OR_ERROR).
     */
    public enum PatcherStatus {
        CREATED,
        APPLIED,
        ALREADY_PRESENT,
        NO_CONFIG_OR_ERROR
    }

    private RelaunchPromptDialog() {}

    public static Outcome askUserModally(String javaSpecificationVersion, String modName, String desiredOption,
        String configFileName, String suppressKey, PatcherStatus patcherStatus) {
        if (!RestartPopup.canShow()) return Outcome.SKIP_ONCE;
        AtomicReference<Outcome> outcome = new AtomicReference<>(Outcome.SKIP_ONCE);
        try {
            SwingUtilities.invokeAndWait(
                () -> outcome.set(
                    showDialog(
                        javaSpecificationVersion,
                        modName,
                        desiredOption,
                        configFileName,
                        suppressKey,
                        patcherStatus)));
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
            return Outcome.SKIP_ONCE;
        } catch (InvocationTargetException e) {
            return Outcome.SKIP_ONCE;
        } catch (Throwable t) {
            return Outcome.SKIP_ONCE;
        }
        return outcome.get();
    }

    private static Outcome showDialog(String javaSpecificationVersion, String modName, String desiredOption,
        String configFileName, String suppressKey, PatcherStatus patcherStatus) {
        try {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Throwable ignored) {}

            String[] options = { "应用并重启 / Restart Now", "本次跳过 / Skip", "不再询问 / Don't ask again" };
            String message = buildMessage(
                javaSpecificationVersion,
                desiredOption,
                configFileName,
                suppressKey,
                patcherStatus);
            int choice = JOptionPane.showOptionDialog(
                null,
                message,
                modName + " — 配置启动参数 / Configure JVM startup arguments",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[0]);
            switch (choice) {
                case 0:
                    return Outcome.RESTART_NOW;
                case 1:
                    return Outcome.SKIP_ONCE;
                case 2:
                    return Outcome.SUPPRESS_FOREVER;
                default:
                    return Outcome.SKIP_ONCE;
            }
        } catch (Throwable t) {
            return Outcome.SKIP_ONCE;
        }
    }

    static String buildMessage(String javaSpecificationVersion, String desiredOption, String configFileName,
        String suppressKey, PatcherStatus patcherStatus) {
        StringBuilder sb = new StringBuilder();
        sb.append("Java ")
            .append(javaSpecificationVersion)
            .append("：以下启动参数尚未确认生效。\n")
            .append("The following JVM startup option is not yet verified as effective:\n\n    ")
            .append(desiredOption)
            .append("\n\n缺少此参数时，Java 22+ 可能出现模组兼容性问题。\n")
            .append("Without it, mods may have compatibility issues on Java 22+.\n\n")
            .append("后续启动配置 / Persistent configuration:\n");
        switch (patcherStatus) {
            case CREATED:
                sb.append("已创建 lwjgl3ify 配置并写入参数。\n")
                    .append("lwjgl3ify config was created with the option.\n");
                break;
            case APPLIED:
                sb.append("已将参数追加到 lwjgl3ify 配置。\n")
                    .append("The option was appended to lwjgl3ify config.\n");
                break;
            case ALREADY_PRESENT:
                sb.append("lwjgl3ify 配置已包含参数，但当前进程尚未生效。\n")
                    .append("lwjgl3ify config already contains the option; this JVM is not verified.\n");
                break;
            case NO_CONFIG_OR_ERROR:
            default:
                sb.append("lwjgl3ify 配置未写入（已禁用或写入失败）。\n")
                    .append("lwjgl3ify config could not be written or patching is disabled.\n");
                break;
        }
        sb.append("该配置仅在 lwjgl3ify 的非 RFB 重启流程中使用。\n")
            .append("This config is used only by the non-RFB lwjgl3ify relauncher.\n\n")
            .append("应用并重启（推荐）：用新进程使本次启动生效。\n")
            .append("Apply & Restart Now (recommended): restart with the required option.\n")
            .append("本次跳过：继续启动，并显示手动配置说明。\n")
            .append("Skip this time: continue and show manual setup instructions.\n")
            .append("不再询问：关闭重启询问；仍会显示手动配置提醒。\n")
            .append("Don't ask again: disable this prompt; manual reminders will still appear.\n\n")
            .append("恢复询问 / To re-enable: config/")
            .append(configFileName)
            .append("\n    ")
            .append(suppressKey)
            .append("=false");
        return sb.toString();
    }
}
