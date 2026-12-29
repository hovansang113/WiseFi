# Scrum-28 design review

Source: user-provided PNG of Figma frame `84:774`, TC-09b. Image dimensions: 1440 × 960. This is visual evidence; Figma MCP design context remains unavailable due its call limit.

Reference image: [split-view-reference.png](evidence/split-view-reference.png).

## Observed layout

- A 240px sidebar contains teaching navigation; grading/review is selected. The content area has breadcrumbs, class selector, notifications, and teacher profile.
- Question tabs sit above the student navigation bar. The bar contains a return-to-list action, student identity, submission time, and previous/next navigation.
- The left card contains task information, pending status and a separate proctoring badge, prompt, original writing, highlighted feedback anchor, topic analysis badges, and general feedback.
- The right card contains criterion scores, total score, suggestions with excerpts and correction text, pending/resolved badges, and accept/edit/reject actions.
- Sample criteria: content/focus 3.5/4, grammar/tense 2.5/3, vocabulary/expression 2.5/3. Their sum is 8.5/10. These are design examples, not configured production rubric values.
- Footer actions are Save draft and Review & publish.

## Reconciliation with acceptance criteria

- AC3 requires sentence numbers for the original submission. The PNG shows an annotation marker #1 on only the highlighted sentence; implementation must number every sentence, keeping annotation identity separate.
- AC5 requires sentence comments. The PNG shows general feedback but no sentence-comment editor. Add a sentence selection/editor interaction; general feedback cannot satisfy AC5.
- AC7 specifies reviewed and ready for release. Keep review completion separate from release, despite the combined Review & publish button in the PNG. The written AC governs this behavior.
- AC9 requires >=1024px support. Only the 1440px layout is supplied. Use flexible columns and adapt sidebar space at narrower desktop widths; verify both panels and controls remain usable at 1024px.
- AC2's flagged-list semantics cannot be determined from this image. Proctoring and pending AI suggestions have separate indicators.
- The PNG demonstrates score maxima and a simple sum, but does not establish rubric storage, IDs, precision, or rules for multi-question totals.
- Question navigation, previous/next submission navigation, general feedback, and Save draft are visible design controls whose persistence and scope must be defined before implementation.

## Proposed contract choices for review

- Map Reviewed to existing `approved`; preserve the separate existing release transition to `sent`.
- Treat Flagged for Review as a filter for unresolved AI suggestions, with proctoring alerts shown independently. This is a proposal pending product agreement.
- Obtain criterion maxima from a versioned assignment rubric; do not hardcode 4/3/3 from this example.
- Preserve original submission text and use stable sentence anchors for comments and annotations.

No application code or tests were changed for this visual review.
