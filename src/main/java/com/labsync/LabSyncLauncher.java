package com.labsync;

import javafx.application.Application;

/**
 * Main class for IDEs that launch with the standard Maven exec plugin.
 * It deliberately does NOT extend javafx.application.Application. This avoids
 * the JDK launcher expecting JavaFX modules on the --module-path when it is
 * instead running with the JavaFX Maven dependencies on the classpath.
 */
public final class LabSyncLauncher {
    private LabSyncLauncher() {}

    public static void main(String[] args) {
        Application.launch(LabSyncApp.class, args);
    }
}
