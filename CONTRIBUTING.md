# Contributing

1. Branch from `main`.
2. Make your change, following [CLAUDE.md](CLAUDE.md) for architecture and code style.
3. Add a unit test for every new or changed validation rule.
4. Check it builds and passes tests: `./gradlew assembleDebug testDebugUnitTest`
5. Commit with [Conventional Commits](https://www.conventionalcommits.org), e.g. `feat(form): add owner address`.
6. Open a pull request and fill in the template.

Declare new dependencies and versions in `gradle/libs.versions.toml`.
