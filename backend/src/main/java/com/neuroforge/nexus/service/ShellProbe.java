package com.neuroforge.nexus.service;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Runs a short CLI command and returns its output, or null when it fails. Used only with fixed commands. */
final class ShellProbe {

    private ShellProbe() {}

    static String run(int timeoutSeconds, File dir, String... command) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command).redirectErrorStream(true);
            if (dir != null && dir.isDirectory()) pb.directory(dir);
            Process p = pb.start();
            boolean finished = p.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return null;
            }
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            return p.exitValue() == 0 ? out : null;
        } catch (Exception e) {
            return null;
        }
    }

    static String run(int timeoutSeconds, String... command) {
        return run(timeoutSeconds, null, command);
    }
}
