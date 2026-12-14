# spock-issues — Project instructions

## Mission

Develop a small, reliable, zero-configuration Spock extension for issue-based test selection and reporting, suitable for publication on Maven Central.

## Functional requirements

- Use the existing `spock.lang.Issue` annotation.
- Support multiple issues per specification and feature.
- Inherit specification-level issues into individual features.
- Convert issues into native JUnit Platform tags.
- Support issue-based execution filtering.
- Generate `issues.html` alongside existing Spock Reports output.
- Link issues to corresponding specification and feature reports.
- Automatically register extensions through META-INF/services.

## Architectural constraints

- Java 17 minimum runtime.
- Java implementation preferred for the library itself.
- Groovy and Spock for integration tests.
- No dependency on Spring Boot.
- Preserve existing Spock Reports functionality.
- Avoid internal framework APIs where possible.
- Keep the implementation small and maintainable.
- Distribute as a single JAR until there is a demonstrated need to split it.
- Do not introduce unnecessary dependencies or abstractions.

## Engineering practices

- Verify framework APIs against actual dependency versions.
- Never assume that generated code compiles.
- Run automated tests after every meaningful change.
- Prefer integration tests against the packaged JAR.
- Test both successful and failing specifications.
- Test filtering, inheritance, data-driven tests and parallel execution.
- Test HTML escaping and deterministic report generation.
- Maintain a documented compatibility matrix.
- Make small, reviewable changes.
- Explain architectural changes before implementing them.

## Release requirements

- Gradle wrapper.
- Reproducible builds.
- GitHub Actions CI.
- Source and Javadoc JARs.
- Maven Central publication configuration.
- Apache 2.0 licence.
- Clear installation and usage documentation.
- No credentials committed to the repository.

## Restrictions

- Do not publish artifacts without explicit approval.
- Do not push commits without explicit approval.
- Do not increase the minimum Java version without justification.
- Do not expand project scope without discussion.
- Do not weaken tests merely to obtain a successful build.

## Definition of done

A fresh consumer project can install the published JAR, annotate its Spock tests with issues, selectively execute those tests and generate an issue-indexed HTML report without registering extensions manually.

## IntelliJ IDEA integration

When IntelliJ MCP is available, prefer it for:

- Resolving Java symbols and dependency APIs.
- Inspecting compiled library classes.
- Semantic refactoring.
- Code inspections and diagnostics.

Prefer ordinary filesystem and shell tools for simple operations.

Avoid redundant investigations using both toolsets.

Gradle remains the authoritative build and test mechanism. The project must remain fully buildable without IntelliJ or MCP.

## Git operations

- Never stage files, create commits, push branches, create tags or publish releases without explicit user authorization for that specific operation.
- Authorization to implement changes does not imply authorization to commit or push them.
- Authorization to commit does not imply authorization to push.
- After completing an implementation task, summarize the changes and test results, then stop.
- The user retains control over the Git lifecycle.
- If a tool operation is rejected, do not retry it through another mechanism.