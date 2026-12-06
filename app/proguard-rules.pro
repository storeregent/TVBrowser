# R8 rules for releaseLike and release.

# P-10 guard: keep every class of the debug-only package under its real name. Classes from app/src/debug
# must never reach releaseLike; if one ever leaks, this rule makes sure the dex check
# (checkXxxReleaseLikeNoDebugClasses) still sees it instead of R8 renaming or removing it.
-keep class dev.tvbrowse.browser.debug.** { *; }
