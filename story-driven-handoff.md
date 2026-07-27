# Handoff: story-driven → bdd-java-planner

## Status
BLOCKED — POM ownership boundary

## Task
Fix `CompiledPolicyPersistenceFieldsTest.java` compilation error.

## Issue
The test file at `repository-governance-reactive-application/src/test/java/works/magrathea/git/governance/application/CompiledPolicyPersistenceFieldsTest.java` has two compilation errors:

### Error 1: Missing javaspec test dependency
The module `repository-governance-reactive-application/pom.xml` has NO test dependencies. The file uses `org.junit.jupiter.api.*` imports but JUnit 5 is not available. The parent POM provides javaspec in dependency management.

**Required fix to pom.xml**: Add javaspec and javaspec-junit-platform-engine test dependencies, plus javaspec-maven-plugin build plugin. This is owned by `bdd-java-scaffolder`.

### Error 2: Domain record constructor mismatch
The test uses a 6-argument `LifecycleReintegrationDeclaration(...)` constructor that does not exist. The domain record (`CompiledPolicy.LifecycleReintegrationDeclaration` and `lifecycle.LifecycleReintegrationDeclaration`) has only 4 parameters. The test expects:
- A "new" format with `interaction` (LifecycleCompletionInteraction) and `noReleaseTargetRef` (String) fields
- A "legacy" format with 4 args

The `CompiledPolicyPersistenceFields.encode()` method also does not serialize these new fields, and `decode()` uses the 4-arg constructor.

**This test was written for a planned feature** (adding interaction/noReleaseTargetRef to the reintegration record). The domain record, encode, and decode all need updating.

## Required Actions

### Action 1 (bdd-java-scaffolder): Update pom.xml
Add to `repository-governance-reactive-application/pom.xml`:
```xml
<dependency>
    <groupId>io.github.jvmspec</groupId>
    <artifactId>javaspec</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>io.github.jvmspec</groupId>
    <artifactId>javaspec-junit-platform-engine</artifactId>
    <scope>test</scope>
</dependency>
```
And in `<build><plugins>`:
```xml
<plugin>
    <groupId>io.github.jvmspec</groupId>
    <artifactId>javaspec-maven-plugin</artifactId>
</plugin>
```

### Action 2 (spec-driven): Add fields to LifecycleReintegrationDeclaration
Add `interaction` (LifecycleCompletionInteraction) and `noReleaseTargetRef` (String) fields to both:
- `CompiledPolicy.LifecycleReintegrationDeclaration` (inner record)
- `lifecycle.LifecycleReintegrationDeclaration` (package record)

### Action 3 (story-driven): Update encode/decode and rewrite test
After domain record is updated:
1. Update `CompiledPolicyPersistenceFields.encode()` to serialize `interaction` and `noReleaseTargetRef`
2. Update `CompiledPolicyPersistenceFields.decode()` to use 6-arg constructor for new format and 4-arg for legacy (backward compatible)
3. Rewrite test file as javaspec spec (`CompiledPolicyPersistenceFieldsSpec.java` extending `CompiledPolicyPersistenceFieldsSpecSupport`)
4. Delete old `CompiledPolicyPersistenceFieldsTest.java`

### Action 4 (story-driven): Verify
Run `mvn test -pl repository-governance-reactive-application -am` after all changes.

## Delegation Request
Please delegate:
1. `bdd-java-planner` → `bdd-java-scaffolder`: pom.xml update (Action 1)
2. `bdd-java-planner` → `spec-driven`: domain record extension (Action 2)
3. Back to `story-driven`: encode/decode update + test rewrite + verification (Action 3-4)

## Provenance
- implementationPromptVersion: bdd-java-story-driven-v6
- workflowName: bdd-java
- toolRegistryStatus: TOOL_REGISTRY_UNAVAILABLE
- captureMode: UNAVAILABLE
- datasetRecordingRequested: false
- datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN
