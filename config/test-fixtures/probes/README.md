# Fail-first probes

Two tiny modules that must FAIL to build. They are included only with `-Ptvbrowse.failFirstProbes=true`
(see `settings.gradle.kts`) and run by `config/ci/fail_first_probes.sh` in the fast CI job.

| Probe | Task | Must fail because |
|---|---|---|
| `lint` | `:probe-lint:lintDebug` | a layout with a hardcoded string: `HardcodedText` (FR-53) with the shared `config/lint/lint.xml` |
| `kotlin-warning` | `:probe-kotlin-warning:compileKotlin` | a call of a `@Deprecated` function (and an unused variable): compiler warnings, which `allWarningsAsErrors` turns into errors (P-1) |

They use the same convention plugins as the real modules, so they test the real configuration.
