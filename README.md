# Spock Issues (starter, 0.1.0-SNAPSHOT)

A plain Java library for Spock 2.4 / Groovy 4, with a Groovy Spock example. No Spring dependency. Java 17+, Gradle 8.14+ recommended. Dependency versions are pinned in gradle.properties as a starting point, not a tested compatibility matrix.

## Build

Install Gradle locally (no wrapper binaries included). From this directory:

```sh
gradle clean build :example:verifyIssueReport
gradle publishToMavenLocal
gradle wrapper --gradle-version 8.14.3
```

The library JAR is under build/libs. Both META-INF/services files are included by the standard Java plugin. The example uses a project dependency; to verify published packaging, replace it with the Maven coordinate below and add mavenLocal() to repositories.

## Use in a Spring Boot Spock project

```groovy
repositories { mavenLocal(); mavenCentral() }
dependencies {
    testImplementation 'dev.spockissues:spock-issues:0.1.0-SNAPSHOT'
    // Keep your existing compatible spock-core and spock-spring dependencies.
}
test { useJUnitPlatform() }
```

Use native `spock.lang.Issue` on classes and features. Class issues are inherited from the concrete specification and its superclasses, and combined with method issues. Issue values must be valid JUnit tag components; use keys such as PAY-123, not arbitrary URLs containing reserved punctuation. The `issue-` tag prefix is reserved by this library.

```groovy
@Issue('PAY-100')
class PaymentSpec extends Specification {
    @Issue(['PAY-123', 'PAY-124'])
    def 'payment accepted'() { expect: true }
}
```

## Run the examples

```sh
gradle :example:test --rerun-tasks
gradle :example:test -PissueTags=issue-PAY-123 --rerun-tasks
gradle :example:test '-PissueTags=issue-PAY-123 & issue-PAY-100' --rerun-tasks
SPOCK_ISSUES=PAY-123,PAY-124 gradle :example:test --rerun-tasks
```

The environment variable selects any listed issue; native tag expressions support AND, OR and NOT. For Gradle caching, declare the environment variable as a test task input (see example/build.gradle). The native tag path is preferred for IDE and Gradle integration. Maven Surefire can use `-Dgroups=issue-PAY-123` with JUnit Platform.

## Reports

Open `example/build/spock-reports/issues.html` and `index.html`. Spock Reports generates its normal files; the JUnit listener independently groups observed features under all issue tags and links to specification HTML pages. It collects reported iteration failures, distinguishes skipped/aborted results, and escapes HTML. The report reflects only the current test plan, not unexecuted requirements. A feature that never receives an execution or skip event (e.g. failed spec setup) may be absent. The listener writes once per test plan; run a single JVM and one plan per output directory. Multiple worker JVMs/parallel tasks need a future merge mechanism. The example deletes stale reports before test execution.

Both reporters default to build/spock-reports. For custom directories set the system property `com.athaydes.spockframework.report.outputDir` in the test JVM; custom Spock Reports configuration files are not read by the companion listener. The links assume the standard fully qualified spec filename convention. Direct feature anchors are not implemented. Report write errors may be logged by JUnit rather than failing the build; the example verification task checks report existence.

## Before publishing

Replace the placeholder group dev.spockissues with a namespace you own. Choose a license, add Maven Central metadata, signing and publication configuration. No artifact has been published. Add integration tests for tag discovery, inherited specifications, failures, filtered runs, and multi-fork aggregation before calling this production-ready.

## Verification status

Source assembled and service entries checked in the ZIP. Gradle and dependency resolution were unavailable in the creation environment, so compilation, example execution and API compatibility are not verified. The included verification task is a smoke test, not a comprehensive test suite. No Gradle wrapper JAR is bundled.
