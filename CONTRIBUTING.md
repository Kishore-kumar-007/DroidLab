# Contributing

Start a feature branch from `develop`. Keep the scope to one milestone and submit verified changes back to `develop`. Reserve `main` for release checkpoints. Follow [AGENTS.md](AGENTS.md) and the [architecture guide](docs/ARCHITECTURE.md).

Use the tooling versions in the [README](README.md). Run `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` and report the actual results. Export Room schemas for schema changes and test migrations with representative data. Document access requirements and device behavior separately from automated tests.

Keep local caches, signing material, APKs, user data, diagnostic dumps and device identifiers out of Git. Use synthetic content for examples and device checks. Review upstream licensing before copying code or adding dependencies. Coordinate contribution and redistribution terms with the maintainer while the project license is pending.
