# R8 rules for releaseLike and release.

# P-10 guard: the -keep rules for every debug-only package are generated from DEBUG_ONLY_PREFIXES in
# build-logic (DebugOnlyKeepRules) and added to every variant, so the list and the rules cannot drift apart.
# CI checks the merged R8 configuration of each releaseLike variant for them (check*DebugOnlyKeepRules).
