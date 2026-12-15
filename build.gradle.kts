plugins {
    id("com.android.application") version "9.0.1" apply false
    id("com.google.devtools.ksp") version "2.3.4" apply false
}

tasks.named<org.gradle.buildconfiguration.tasks.UpdateDaemonJvm>("updateDaemonJvm") {
    // Resolve the daemon JDK from local installations.
    toolchainPlatforms.set(emptySet())
}
