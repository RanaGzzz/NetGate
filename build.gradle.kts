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
 *  - org.apache.httpcomponents:httpclient 4.5.14
 *
 * Dependencies that live only on Gradle's plugin classpath (AGP's sdklib brings Bouncy Castle,
 * jdom2, jose4j and Guava into Gradle itself) cannot be overridden from a build script; those need
 * a plugin release that bumps them.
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

        group == "com.google.guava" && name == "guava" && current != null && current.startsWith("33.") ->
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
