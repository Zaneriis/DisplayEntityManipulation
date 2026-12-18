# Contributing

- Java 25, `./gradlew build` must pass.
- Open a pull request against `main`; only the maintainer merges.
- Releases are automatic: on every merge into `main`, CI computes the next version from the latest `vX.Y.Z` tag (patch +1 by default), tags it, creates the GitHub release with the jar and publishes to Modrinth. Put the label `minor` or `major` on the PR to bump those instead, or `no-release` to skip the release. `version=` in `gradle.properties` is only the starting version.
