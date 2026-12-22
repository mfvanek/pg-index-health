# Javadoc

Applies to: `src/main/java/`

## JAVADOC_SINCE_MUST_MATCH_PROJECT_VERSION

Every new public class and every new public method of an existing class gets `@since <version>`, where `<version>` is `version`
in the `allprojects` block of the root `build.gradle.kts`. Read it each time, never from memory.

## JAVADOC_DO_NOT_BACKFILL_EXISTING_TYPES

Do not add `@author`/`@since` to existing types and do not propose a backfill: the right values cannot be derived from git history.
