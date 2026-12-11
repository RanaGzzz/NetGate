/**
 * Plugin-classpath security pins for AGP 9.1.1.
 *
 * AGP brings:
 *  - Bouncy Castle 1.79 through com.android.tools:sdk-common:32.1.1
 *  - Guava 33.3.1-jre through sdk-common:32.1.1
 *  - Guava 32.0.1-jre through AGP's unified-test-platform dependencies
 *  - commons-lang3 3.16.0 through sdklib:32.1.1 -> repository
 *  - jose4j 0.9.5 through com.android.tools.build:bundletool:1.18.3
 *  - jdom2 2.0.6 through jetifier-processor:1.0.0-beta10
 *
 * The subproject Guava rule upgrades both the observed 32.x and 33.x requests to 33.7.2-jre.
 *
 * force() changes an already-requested module only. It does not add a dependency.
 * This block affects the root buildscript classpath only, not the app runtime.
 * Recheck these pins when AGP changes.
 */
buildscript {
  configurations.all {
    resolutionStrategy {
      force(
        "org.bouncycastle:bcprov-jdk18on:1.85",
        "org.bouncycastle:bcpkix-jdk18on:1.85",
        "org.bouncycastle:bcutil-jdk18on:1.85",
        "com.google.guava:guava:33.7.2-jre",
        "org.apache.commons:commons-lang3:3.18.0",
        "org.bitbucket.b_c:jose4j:0.9.6",
        "org.jdom:jdom2:2.0.6.1",
      )
    }
  }
}

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.test) apply false
  alias(libs.plugins.androidx.baselineprofile) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

/**
 * Patched versions for transitive dependencies that carry security advisories.
 *
 * These arrive through build and benchmark tooling (gRPC's Netty for the baseline-profile runner,
 * the crypto and HTTP stacks behind Android's command-line tools, Guava and commons helpers) rather
 * than from a library this project declares, so pinning the version is the only lever available.
 * Each rule rewrites a version only when that module is already being requested — it never adds a
 * dependency — and it is scoped to the line already in use, so an unrelated major version is never
 * dragged in. The app's own runtime classpath does not contain any of these modules.
 *
 * The pins are the first patched releases reported by GitHub's advisories:
 *  - io.netty 4.1.137.Final (4.1.x modules only; 4.2 is a separate line and is not used here)
 *  - org.bouncycastle 1.85 for the jdk18on artifacts, which must move together
 *  - com.google.guava:guava 33.7.2-jre
 *  - org.apache.commons:commons-lang3 3.18.0
 *  - org.bitbucket.b_c:jose4j 0.9.6
 *  - org.jdom:jdom2 2.0.6.1
 *  - org.apache.httpcomponents:httpclient 4.5.14
 *
 * Dependencies that live only on Gradle's plugin classpath (AGP's sdklib brings Bouncy Castle,
 * jdom2, jose4j and Guava into Gradle itself) are pinned by the root buildscript block above.
 * That block changes only the plugin classpath, not the app runtime classpath.
 */
subprojects {
  configurations.configureEach {
    resolutionStrategy.eachDependency {
      val group = requested.group
      val name = requested.name
      val current = requested.version
      when {
        group == "io.netty" && current != null && current.startsWith("4.1.") ->
          useVersion("4.1.137.Final")

        group == "org.bouncycastle" &&
          name in setOf("bcprov-jdk18on", "bcpkix-jdk18on", "bcutil-jdk18on") ->
          useVersion("1.85")

        group == "com.google.guava" && name == "guava" &&
          current != null && (current.startsWith("32.") || current.startsWith("33.")) ->
          useVersion("33.7.2-jre")

        group == "org.apache.commons" && name == "commons-lang3" ->
          useVersion("3.18.0")

        group == "org.apache.httpcomponents" && name == "httpclient" ->
          useVersion("4.5.14")

        group == "com.squareup.wire" && name == "wire-runtime" ->
          useVersion("6.4.5")
      }
    }
  }
}
