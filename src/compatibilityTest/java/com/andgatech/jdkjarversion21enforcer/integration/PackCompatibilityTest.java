package com.andgatech.jdkjarversion21enforcer.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.Launch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.andgatech.jdkjarversion21enforcer.JarVersionPropertyEnforcer;
import com.andgatech.jdkjarversion21enforcer.relaunch.JvmRelauncher;
import com.andgatech.jdkjarversion21enforcer.relaunch.LaunchArgsCapture;
import com.andgatech.jdkjarversion21enforcer.relaunch.RelaunchService;
import com.andgatech.jdkjarversion21enforcer.tweaker.JdkJarVersion21Tweaker;
import com.google.gson.Gson;

/** Tests load the actual pack libraries, not copied config DTOs or LaunchWrapper stubs. */
class PackCompatibilityTest {

    @Test
    void rfbFlowHonorsTheActualJavaRuntime(@TempDir Path gameDir) {
        Map<String, Object> previous = Launch.blackboard;
        String property = System.getProperty(JarVersionPropertyEnforcer.PROPERTY_NAME);
        String guard = System.getProperty(JvmRelauncher.RELAUNCH_GUARD_PROPERTY);
        try {
            Launch.blackboard = new HashMap<>();
            Launch.blackboard.put("lwjgl3ify:rfb-booted", Boolean.TRUE);
            System.clearProperty(JarVersionPropertyEnforcer.PROPERTY_NAME);
            System.clearProperty(JvmRelauncher.RELAUNCH_GUARD_PROPERTY);
            boolean active = JarVersionPropertyEnforcer.shouldActivate();
            RelaunchService.Outcome outcome = RelaunchService
                .runClientFlow(gameDir, gameDir.resolve("config"), RelaunchService.Phase.TWEAKER, null);
            assertEquals(
                active ? RelaunchService.Outcome.DIALOG_HEADLESS : RelaunchService.Outcome.SKIPPED_JAVA_LE_21,
                outcome);
            assertEquals(active, Files.exists(gameDir.resolve(Lwjgl3ifyConfigPatcher.CONFIG_RELATIVE_PATH)));
        } finally {
            Launch.blackboard = previous;
            if (property == null) System.clearProperty(JarVersionPropertyEnforcer.PROPERTY_NAME);
            else System.setProperty(JarVersionPropertyEnforcer.PROPERTY_NAME, property);
            if (guard == null) System.clearProperty(JvmRelauncher.RELAUNCH_GUARD_PROPERTY);
            else System.setProperty(JvmRelauncher.RELAUNCH_GUARD_PROPERTY, guard);
        }
    }

    @Test
    void loadsTheSelectedPackLibraries() throws Exception {
        assertLibrary(Class.forName("me.eigenraven.lwjgl3ify.relauncher.RelauncherConfig"), "lwjgl3ify");
        assertLibrary(Launch.class, "rfb");
        assertLibrary(Gson.class, "gson");
    }

    @Test
    void tweakerAndSystemLoaderDiscoveryUseTheRealRfbInterfaces() throws Exception {
        assertTrue(ITweaker.class.isAssignableFrom(JdkJarVersion21Tweaker.class));
        String loaderName = "com.gtnewhorizons.retrofuturabootstrap.RfbSystemClassLoader";
        Class<?> loader = Class.forName(loaderName);
        String expectedJar = Paths.get(
            loader.getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI())
            .toString();
        List<String> discovered = JvmRelauncher
            .discoverExtraClasspathEntries(Collections.singletonList("-Djava.system.class.loader=" + loaderName), null);
        assertEquals(Collections.singletonList(expectedJar), discovered);
    }

    private void assertLibrary(Class<?> type, String library) {
        String location = type.getProtectionDomain()
            .getCodeSource()
            .getLocation()
            .toString();
        assertTrue(location.contains(System.getProperty("enforcer.compatibility." + library)), location);
    }

    @Test
    void existingConfigIsReadAndForwardedByTheRealRelauncher(@TempDir Path gameDir) throws Exception {
        Path config = gameDir.resolve(Lwjgl3ifyConfigPatcher.CONFIG_RELATIVE_PATH);
        Files.createDirectories(config.getParent());
        Files.write(
            config,
            ("{\"maxMemoryMB\":6144,\"hideSettingsOnLaunch\":true," + "\"customOptions\":[\"-Dexisting=keep me\"]}")
                .getBytes(StandardCharsets.UTF_8));
        assertEquals(Lwjgl3ifyConfigPatcher.Result.APPLIED, Lwjgl3ifyConfigPatcher.patchOrCreate(gameDir));
        Object loaded = loadConfig(gameDir);
        assertEquals(
            6144,
            loaded.getClass()
                .getField("maxMemoryMB")
                .getInt(loaded));
        assertTrue(
            loaded.getClass()
                .getField("hideSettingsOnLaunch")
                .getBoolean(loaded));
        List<?> args = (List<?>) loaded.getClass()
            .getMethod("toJvmArgs")
            .invoke(loaded);
        assertTrue(args.contains("-Dexisting=keep me"), args.toString());
        assertTrue(args.contains(Lwjgl3ifyConfigPatcher.DESIRED_OPTION), args.toString());
        assertEquals(Lwjgl3ifyConfigPatcher.Result.ALREADY_PRESENT, Lwjgl3ifyConfigPatcher.patchOrCreate(gameDir));
    }

    @Test
    void minimalConfigRetainsRealRelauncherDefaults(@TempDir Path gameDir) throws Exception {
        assertEquals(Lwjgl3ifyConfigPatcher.Result.CREATED, Lwjgl3ifyConfigPatcher.patchOrCreate(gameDir));
        Object loaded = loadConfig(gameDir);
        List<?> args = (List<?>) loaded.getClass()
            .getMethod("toJvmArgs")
            .invoke(loaded);
        assertTrue(args.contains("-Xmx4096M"), args.toString());
        assertTrue(args.contains("-XX:+UseG1GC"), args.toString());
        assertTrue(args.contains(Lwjgl3ifyConfigPatcher.DESIRED_OPTION), args.toString());
    }

    private Object loadConfig(Path gameDir) throws Exception {
        File previous = Launch.minecraftHome;
        Class<?> config = Class.forName("me.eigenraven.lwjgl3ify.relauncher.RelauncherConfig");
        Object previousConfig = config.getField("config")
            .get(null);
        try {
            Launch.minecraftHome = gameDir.toFile();
            config.getMethod("load")
                .invoke(null);
            return config.getField("config")
                .get(null);
        } finally {
            Launch.minecraftHome = previous;
            config.getField("config")
                .set(null, previousConfig);
        }
    }

    @Test
    void rfbBlackboardAndCapturedArgumentsRemainCompatible(@TempDir Path gameDir) {
        Map<String, Object> previous = Launch.blackboard;
        try {
            Launch.blackboard = new HashMap<>();
            assertFalse(RelaunchService.isRfbBooted());
            Launch.blackboard.put("lwjgl3ify:rfb-booted", Boolean.TRUE);
            assertTrue(RelaunchService.isRfbBooted());
            String profile = "GT New Horizons " + System.getProperty("enforcer.compatibility.pack");
            LaunchArgsCapture
                .capture(Arrays.asList("--username", "Test Player"), gameDir.toFile(), null, profile, null);
            List<String> rebuilt = LaunchArgsCapture.rebuildMainArgs();
            assertEquals(profile, rebuilt.get(rebuilt.indexOf("--version") + 1));
            assertEquals("Test Player", rebuilt.get(rebuilt.indexOf("--username") + 1));
            assertTrue(rebuilt.contains("cpw.mods.fml.common.launcher.FMLTweaker"));
        } finally {
            Launch.blackboard = previous;
        }
    }
}
