# Contributing

- Java 25, `./gradlew build` must pass.
- Open a pull request against `main`; only the maintainer merges.
- Releases are automatic: bump `version=` in `gradle.properties` in your PR. When it is merged, CI tags `vX.Y.Z`, creates the GitHub release with the jar and publishes to Modrinth.
