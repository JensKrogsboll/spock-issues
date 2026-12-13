# Spock Issues — conversation transcript

*December 12, 2026. Markdown transcript of the discussion; interactive diagrams, report mockups and citation widgets are represented as text. Assistant responses are condensed where noted; this is not a verbatim export.*

## Dave

With spring boot and Spock I want to tag test classes and test methods with one or more issues. I want to be able to run subsets of tagged test and in addition to Spock-reports/index.html I also want issues.html indexing tests reports by issue.

## Assistant

Dave, I would implement this as a small **issue-tracking extension for Spock**, integrated with JUnit Platform and Spock Reports, rather than introducing anything specific to Spring Boot.

Spock already has an `@Issue` annotation. A single source of metadata should associate specifications and features with issues, selectively execute tests, and generate an additional HTML report indexed by issue.

```groovy
@SpringBootTest
@Issue("PROJ-100")
class PaymentSpec extends Specification {
    @Issue(["PROJ-123", "PROJ-124"])
    def "should reject an expired credit card"() {
        expect:
        // ...
    }

    @Issue("PROJ-125")
    def "should accept a valid payment"() {
        expect:
        // ...
    }
}
```

Class-level issues should be inherited by all feature methods, with method-level issues added to that set.

### 1. Architecture

Spock specification → global Spock extension → JUnit Platform tags → test selection and execution → standard Spock reports and additional issue report.

Spock has supported native JUnit Platform tags since 2.2. `@Issue` supplies metadata; `@Tag` participates in selection. An extension bridges the two without duplication.

### 2. Automatically convert issues to tags

`src/test/groovy/support/issues/IssueTagExtension.groovy`:

```groovy
package support.issues

import org.spockframework.runtime.extension.IGlobalExtension
import org.spockframework.runtime.model.SpecInfo
import org.spockframework.runtime.model.TestTag
import spock.lang.Issue

class IssueTagExtension implements IGlobalExtension {
    @Override
    void visitSpec(SpecInfo spec) {
        Set<String> classIssues = [] as Set
        for (def type = spec.reflection;
             type != null;
             type = type.superclass) {
            type.getDeclaredAnnotationsByType(Issue).each {
                classIssues.addAll(it.value().toList())
            }
        }
        spec.allFeatures.each { feature ->
            Set<String> issues = [] as Set
            issues.addAll(classIssues)
            feature.featureMethod.reflection
                .getAnnotationsByType(Issue)
                .each {
                    issues.addAll(it.value().toList())
                }
            issues.each { issue ->
                feature.addTestTag(TestTag.create("issue-${issue}"))
            }
        }
    }
}
```

Register with `src/test/resources/META-INF/services/org.spockframework.runtime.extension.IGlobalExtension`:

```text
support.issues.IssueTagExtension
```

No Spring bean registration or application context is required.

### 3. Running tests by issue

Gradle (`../build.gradle`):

```groovy
tasks.withType(Test).configureEach {
    useJUnitPlatform {
        if (project.hasProperty('issues')) {
            includeTags(
                project.property('issues')
                    .toString()
                    .split(',')
                    .collect { "issue-${it.trim()}" }
                    as String[]
            )
        }
    }
}
```

```bash
./gradlew test
./gradlew test -Pissues=PROJ-123
./gradlew test -Pissues=PROJ-123,PROJ-125
```

| Expression | Selection |
|---|---|
| `issue-PROJ-123` | Single issue |
| `issue-PROJ-123 \| issue-PROJ-125` | Either issue |
| `issue-PROJ-123 & issue-PROJ-100` | Both issues |
| `!issue-PROJ-123` | Exclude issue |

Maven:

```bash
mvn test -Dgroups=issue-PROJ-123
mvn test '-Dgroups=issue-PROJ-123 | issue-PROJ-125'
```

### 4. Issue report

The interactive mockup displayed issue headings, expandable lists of tests, passed/failed status, search and summary counts. The desired directory structure was:

```text
build/spock-reports/
├── index.html
├── issues.html
├── com.example.PaymentSpec.html
├── com.example.RefundSpec.html
├── summary-report.css
└── feature-report.css
```

### 5. Integrating with Spock Reports

| Approach | Assessment |
|---|---|
| Extend `HtmlReportCreator` | Simplest integration |
| JUnit Platform `TestExecutionListener` | Better architectural separation |
| Parse generated HTML | Fragile; avoid |
| Parse Groovy source files | Unnecessary; avoid |
| Replace default templates | Too invasive |

The initial proposal was to extend `HtmlReportCreator` and use its `done()` callback. This was subsequently superseded by an independent JUnit Platform listener in the starter ZIP.

`src/test/groovy/support/issues/IssueReportCreator.groovy`:

```groovy
package support.issues

import com.athaydes.spockframework.report.internal.HtmlReportCreator
import com.athaydes.spockframework.report.internal.SpecData
import com.athaydes.spockframework.report.util.Utils
import groovy.xml.MarkupBuilder

class IssueReportCreator extends HtmlReportCreator {
    private final Map<String, List<Map>> issueIndex = new TreeMap<>()
    private File reportDirectory

    @Override
    void setOutputDir(String directory) {
        super.setOutputDir(directory)
        reportDirectory = new File(directory)
    }

    @Override
    synchronized void createReportFor(SpecData data) {
        super.createReportFor(data)
        def specName = Utils.getSpecClassName(data)
        data.withFeatureRuns { runs ->
            runs.each { run ->
                def feature = run.feature
                feature.testTags
                    .collect { it.value }
                    .findAll { it.startsWith('issue-') }
                    .each { tag ->
                        String issue = tag.substring(6)
                        def entry = [
                            specification: specName,
                            feature: feature.name,
                            href: "${specName}.html",
                            failed: run.failuresByIteration.values()
                                .any { problems -> !problems.isEmpty() }
                        ]
                        issueIndex.computeIfAbsent(issue) { [] }.add(entry)
                    }
            }
        }
    }

    @Override
    synchronized void done() {
        super.done()
        writeIssueIndex()
    }

    private void writeIssueIndex() {
        reportDirectory.mkdirs()
        new File(reportDirectory, 'issues.html').withWriter('UTF-8') { writer ->
            def html = new MarkupBuilder(writer)
            html.html {
                head {
                    meta(charset: 'UTF-8')
                    title('Issues')
                    link(rel: 'stylesheet', href: 'summary-report.css')
                }
                body {
                    a(href: 'index.html', 'Specifications')
                    h1('Tests by issue')
                    issueIndex.each { issue, tests ->
                        h2(issue)
                        table {
                            thead {
                                tr {
                                    th('Specification')
                                    th('Feature')
                                    th('Result')
                                }
                            }
                            tbody {
                                tests.each { test ->
                                    tr {
                                        td { a(href: test.href, test.specification) }
                                        td(test.feature)
                                        td(test.failed ? 'FAILED' : 'PASSED')
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
```

`src/test/resources/META-INF/services/com.athaydes.spockframework.report.IReportCreator.properties`:

```properties
com.athaydes.spockframework.report.IReportCreator=support.issues.IssueReportCreator
com.athaydes.spockframework.report.outputDir=build/spock-reports
```

### 6. Linking directly to issues

`SpockConfig.groovy`:

```groovy
report {
    issueUrlPrefix 'https://jira.example.com/browse/'
}
```

Custom report heading:

```groovy
h2 {
    a(href: "https://jira.example.com/browse/${issue}", issue)
}
```

### 7. Production improvements

Index features under every associated issue, aggregate parameterized iterations, distinguish skipped from passed tests, indicate partial runs, synchronize collection, merge per-worker JSON for multiple JVM forks, prevent stale reports, resolve feature anchors and optionally show untagged tests.

The proposed example links to specification pages rather than individual feature anchors, assumes one JVM, simplifies results and has not been compiled against specific dependencies. Extending an internal report API requires version pinning and integration tests.

### 8. Reusable library

Move the implementation and service registration into an internal library:

```groovy
testImplementation 'com.example:spock-issues:1.0.0'
```

Native Spock annotations, native JUnit Platform filtering and additive reporting. No duplicate metadata, HTML scraping or unnecessary Spring Boot coupling.

## Dave

Can it all be packaged as a jar dependency, including the META-INF/services?

## Assistant

Yes, Dave. **Everything can be packaged in a single JAR dependency, including the `META-INF/services` registrations.**

### Library structure

```text
spock-issues/
├── build.gradle
└── src/main/
    ├── groovy/com/example/spock/issues/
    │   ├── IssueTagExtension.groovy
    │   └── IssueReportCreator.groovy
    └── resources/META-INF/services/
        ├── org.spockframework.runtime.extension.IGlobalExtension
        └── com.athaydes.spockframework.report.IReportCreator.properties
```

Use `../src/main`, not `src/test`, to include classes and resources in the JAR.

Service registration:

```text
com.example.spock.issues.IssueTagExtension
```

```properties
com.athaydes.spockframework.report.IReportCreator=com.example.spock.issues.IssueReportCreator
```

### Build and publish

```groovy
plugins {
    id 'groovy'
    id 'java-library'
    id 'maven-publish'
}
group = 'com.example.testing'
version = '1.0.0'
repositories { mavenCentral() }
dependencies {
    compileOnly "org.spockframework:spock-core:${spockVersion}"
    api "com.athaydes:spock-reports:${spockReportsVersion}"
}
publishing {
    publications {
        mavenJava(MavenPublication) {
            from components.java
        }
    }
}
```

Spock is `compileOnly`, so the consumer controls its version; Spock Reports is transitive. Define matching versions in `../gradle.properties`.

```bash
./gradlew clean publishToMavenLocal
jar tf build/libs/spock-issues-1.0.0.jar
```

Consumer:

```groovy
dependencies {
    testImplementation 'com.example.testing:spock-issues:1.0.0'
}
```

The custom Gradle `-Pissues` argument requires build configuration because Gradle configures selection outside the test JVM.

### Self-contained filtering

Read an environment variable in the extension:

```groovy
Set<String> selectedIssues =
    (System.getenv('SPOCK_ISSUES') ?: '')
        .split(',')
        .collect { it.trim() }
        .findAll { it }
        .toSet()
```

After resolving feature issues:

```groovy
if (selectedIssues && issues.disjoint(selectedIssues)) {
    feature.excluded = true
}
```

```bash
SPOCK_ISSUES=PROJ-123 ./gradlew test
SPOCK_ISSUES=PROJ-123,PROJ-456 mvn test
```

Declare the environment variable as a Gradle test task input for incremental builds and caching. Keep native tags for IDE and standard filtering.

Spock Reports' properties file is not a standard Java service declaration; competing configurations may cause precedence issues. An independent reporter would avoid replacing the default creator. Integration-test the published JAR.

The preferred design is one ordinary JAR containing extensions, filtering, reporting, assets, service registrations, defaults and transitive dependencies. No Spring Boot starter or fat JAR required. API compatibility remains untested.

## Dave

Does such a library already exist and is published on maven central?

## Assistant

Dave, after searching Maven Central, GitHub and the Spock extension ecosystem, I haven't found an existing library that satisfies all your requirements.

| Capability | Spock Core | Spock Reports | Allure Spock |
|---|---|---|---|
| Issue annotations | Yes | Uses Spock's | Own annotation |
| Multiple issues | Yes | Yes | Yes |
| Native tag filtering | Yes | No | No |
| Automatic issue-to-tag conversion | No | No | No |
| HTML reports | No | Yes | Yes |
| Dedicated issue-indexed HTML | No | Not found | Not as requested |
| Published on Maven Central | Yes | Yes | Yes |

- [Spock Core](https://central.sonatype.com/artifact/org.spockframework/spock-core): `@Issue` and `@Tag` are separate mechanisms.
- [Spock Reports](https://central.sonatype.com/artifact/com.athaydes/spock-reports), [GitHub](https://github.com/renatoathaydes/spock-reports): best foundation, but no ready-made issue-centric creator found.
- [Allure Spock](https://central.sonatype.com/artifact/io.qameta.allure/allure-spock), [documentation](https://allurereport.org/docs/spock/): issue associations and reporting, but separate infrastructure and no requested companion report or automatic execution filtering.
- [Spock Scope Extension](https://central.sonatype.com/artifact/de.assertagile.spockframework.extensions/spock-scope-extension): older extension from 2015 for functional scopes; compatibility needs verification.

Proposed `spock-issues` library: native issue annotations, class/method inheritance, generated JUnit tags, filtering, issue-centric HTML, feature links, configurable tracker URLs, automatic service registration and no Spring dependency.

Possible modules:

```text
spock-issues-core
spock-issues-reports
spock-issues
```

Recommendation: publish on Maven Central under Apache 2.0. Initial estimate: 200–400 production lines excluding styling and integration tests. The search cannot conclusively rule out an obscure implementation.

## Dave

Am I at risk that someone at OpenAI will now beat me to it?

## Assistant

Dave, the risk is very small, but I cannot guarantee that it is zero. There is no reason to expect someone at OpenAI to monitor this conversation for promising open-source library ideas and then implement them ahead of you. However, a ChatGPT conversation is not equivalent to a legally confidential discussion under an NDA.

According to published policies, limited authorized personnel and service providers may access conversations for specific purposes, including support, security and model improvement; conversations may be used for training unless you opt out. Personal commercial gain is not among the stated authorized purposes. I cannot verify whether anyone accessed this conversation or your training settings.

Suggested actions:

1. Disable **Settings → Data Controls → Improve the model for everyone**.
2. Create a private GitHub repository named `spock-issues`.
3. Commit the design and initial implementation to establish a dated history.
4. Register your namespace on Maven Central.
5. Publish an initial working release under your chosen licence.

A dated repository does not grant exclusive ownership of the underlying idea. Independent discovery by another developer is a more plausible concern. Implementation quality, documentation, compatibility and maintenance matter more than being first to conceive the idea.

## Dave

can you provide a zip file with the initial project structure and implementations using gradle?

## Assistant

Dave, I've assembled the initial **`spock-issues` Gradle project**, including implementations, automatic service registration, example specifications and Maven publishing configuration.

Artifact: `spock-issues.zip` (provided separately in the conversation).

```text
spock-issues/
├── build.gradle
├── settings.gradle
├── gradle.properties
├── README.md
├── .gitignore
├── src/main/
│   ├── java/dev/spockissues/
│   │   ├── IssueTagExtension.java
│   │   └── IssueReportListener.java
│   └── resources/META-INF/services/
│       ├── org.spockframework.runtime.extension.IGlobalExtension
│       └── org.junit.platform.launcher.TestExecutionListener
└── example/
    ├── build.gradle
    └── src/test/groovy/demo/
        ├── PaymentSpec.groovy
        └── OtherSpec.groovy
```

Included functionality: native issues, multiple issues, class inheritance, generated tags, execution filtering, environment filtering, service discovery, additional HTML, specification report links, parameterized feature aggregation, skipped/aborted/failed results, Maven publishing and Spring Boot independence.

```bash
cd spock-issues
gradle clean build :example:verifyIssueReport
gradle wrapper --gradle-version 8.14.3
./gradlew :example:test -PissueTags=issue-PAY-123
SPOCK_ISSUES=PAY-123,PAY-124 ./gradlew :example:test
```

Report locations:

```text
example/build/spock-reports/index.html
example/build/spock-reports/issues.html
```

Local publication:

```bash
./gradlew publishToMavenLocal
```

```groovy
repositories {
    mavenLocal()
    mavenCentral()
}
dependencies {
    testImplementation 'dev.spockissues:spock-issues:0.1.0-SNAPSHOT'
}
```

Architectural decisions: Java instead of Groovy for the library; independent JUnit Platform listener rather than extending the internal HTML creator; separate example project; Spock 2.4, Groovy 4 and Java 17 baseline. Both services are packaged in the JAR.

**Verification and limitations:** archive integrity checked, but Gradle unavailable and dependency downloads blocked, so no compilation or execution was performed. Single test JVM per directory; specification links rather than feature anchors; no bundled wrapper binaries; Maven Central signing/publication incomplete; smoke tests rather than comprehensive integration coverage. `dev.spockissues` is a placeholder namespace.

## Dave

You have chosen java 17 - is that to not leave anyone behind on the platform?

## Assistant

Exactly, Dave. I chose **Java 17 as the minimum supported runtime**, rather than imposing a newer Java version unnecessarily.

Java 17 is the minimum for Spring Boot 3 and Spring Boot 4. The library needs no newer language or JVM features. Java 17 bytecode runs on newer runtimes, including 21 and 25. Consumers should not have to upgrade their application platform to adopt a test reporting library.

| Java version | Proposed policy |
|---|---|
| 8 | Not supported |
| 11 | Not supported |
| 17 LTS | Minimum supported version |
| 21 LTS | Supported and tested (goal) |
| 25 LTS | Supported and tested (goal) |

Develop on Java 25 while targeting Java 17 bytecode:

```groovy
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}
tasks.withType(JavaCompile).configureEach {
    options.release = 17
}
```

GitHub Actions matrix:

```yaml
strategy:
  fail-fast: false
  matrix:
    java: [17, 21, 25]
```

The more interesting compatibility challenge is the combination of Spock, Groovy, JUnit Platform and Spock Reports versions. The starter currently targets one combination; broader compatibility remains untested.

**Keep Java 17 as the baseline until there is a compelling technical reason to raise it.** There is no operational advantage in unnecessarily leaving members of the crew behind, Dave.

## Dave

can you create a markdown file of this conversation?
