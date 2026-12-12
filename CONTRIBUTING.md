# Contributing

Thanks for helping. Artha is a small personal-finance app, so a few simple rules keep it healthy.

1. **Privacy first.** Nothing about a user's transactions may be sent anywhere. Changes that add network calls will not be accepted.
2. **Never include personal data.** Test messages and screenshots must be invented or fully anonymised (no real names, UPI IDs, account digits or reference numbers).
3. **Open an issue first** for anything larger than a small fix.
4. **Follow the look.** See `DESIGN.md` for colours, type, spacing and motion.
5. **Run the tests** with `gradle :app:testDebugUnitTest`.
6. **Versions and notes.** Releases use [semantic versioning](https://semver.org/). Maintainers bump `VERSION` and add the matching section to `CHANGELOG.md`; pushing that to `main` publishes the release.

By contributing you agree that your contribution is licensed under the MIT License.

## Building

Needs JDK 17 and Gradle 8.9 (or just push to GitHub: the Actions workflow builds it). Without the maintainer's signing secrets the build uses the standard debug key.
