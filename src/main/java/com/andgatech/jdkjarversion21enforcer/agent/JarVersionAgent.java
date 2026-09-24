package com.andgatech.jdkjarversion21enforcer.agent;

import java.lang.instrument.Instrumentation;

import com.andgatech.jdkjarversion21enforcer.JarVersionPropertyEnforcer;

/**
 * Java Agent entry point for {@code -javaagent:<this-jar>}.
 *
 * <p>
 * The JVM may initialize JarFile before premain. This agent makes a best-effort property
 * update and verifies the result; only a JVM startup -D option reliably sets the version.
 *
 * <p>
 * Both single-arg and two-arg overloads of {@code premain} / {@code agentmain} are provided so
 * the JVM agent loader can pick whichever signature it prefers (the Java Instrumentation spec
 * allows either).
 *
 * <p>
 * Verification happens after setting the property. If it is too late, the client mod can
 * still offer a relaunch; a standalone agent cannot repair the already initialized JarFile.
 */
public final class JarVersionAgent {

    private JarVersionAgent() {}

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        enforceAndVerify();
    }

    public static void premain(String agentArgs) {
        enforceAndVerify();
    }

    public static void agentmain(String agentArgs, Instrumentation instrumentation) {
        enforceAndVerify();
    }

    public static void agentmain(String agentArgs) {
        enforceAndVerify();
    }

    private static void enforceAndVerify() {
        if (!JarVersionPropertyEnforcer.shouldActivate()) return;
        JarVersionPropertyEnforcer.enforce();
        java.util.OptionalInt effective = JarVersionPropertyEnforcer.detectEffectiveJarRuntimeFeatureVersion();
        if (!effective.isPresent() || effective.getAsInt() != JarVersionPropertyEnforcer.REQUIRED_FEATURE_VERSION) {
            System.err.println(
                "[JDK Jar Version 21 Enforcer] 警告 / WARNING: Java Agent 未能确认 JarFile 版本为 21。"
                    + "请在启动器 JVM 参数中添加 -Djdk.util.jar.version=21 并重启。\n"
                    + "The agent could not verify JarFile runtime version 21. Add -Djdk.util.jar.version=21 "
                    + "to the launcher JVM arguments and restart. Observed version: "
                    + (effective.isPresent() ? effective.getAsInt() : "unknown"));
        }
    }
}
