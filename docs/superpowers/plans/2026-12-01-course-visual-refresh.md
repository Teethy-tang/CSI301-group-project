# FogMap native visual refresh

Approved direction: warm light background, soft blue and apricot course accents, rounded cards and clear primary actions. Apply shared visual language throughout the native app; preserve four-tab navigation, privacy boundaries and functional behavior.

Base: fetched origin/main at a7e66f1 on 2026-12-01. Original local edits including the user-owned Wrapper change are retained in a Git stash backup and restored to the working branch. Resolve StudyFragment against the upstream graph implementation, not the old local version.

Implementation: shared Material theme, ScreenFragment typography/cards/inputs/actions, row layouts, toolbar and bottom navigation, fullscreen graph and graph palette, login gates, schedule filters, course discovery and course primary action. Shared helpers propagate to personal editor, community, feedback, settings, review and PDF controls. Actual PDF contents and course data remain unchanged.

Validation: Gradle 8.13 and JDK17 assembleDebug, testDebugUnitTest, lintDebug; install preserving data; inspect native entry screens. Avoid automatic publishing, sign-out, private-data changes or creating test posts on the user's session.
