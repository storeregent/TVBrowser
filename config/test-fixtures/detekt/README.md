# detekt fail-first fixture

`DetektViolations.kt` contains on purpose: a wildcard import (`WildcardImport`, ktlint `NoWildcardImports`),
an unnecessary semicolon (ktlint `NoSemicolons`), a magic number (`MagicNumber`) and an empty function
(`EmptyFunctionBlock`). `detektFailFirstProof` passes only if detekt reports all of these rule ids, so it
also proves that the `formatting` (ktlint) rule set is loaded.
