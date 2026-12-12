# Phase 10 evidence record

Status **Pending**. Record the exact published SHA, run URL, reviewer, date, environment and result for each item. Attach only redacted evidence from synthetic accounts. Record failures and retest against the corrected SHA.

## Automated checks

- [ ] GitHub quality workflow on the implementation head includes backend verification, frontend lint, typecheck, tests, build and audit, authenticated E2E, security checks and existing phase gates.
- [ ] The Phase 10 step after the visual gate reports both Phase10BrowserGate tests without failures, errors or skips. Each starts an independent PostgreSQL/Flyway and Spring session fixture with deterministic generation. Confirm the desktop and 320px runs include a tablet resize, no page overflow, named controls, first login, account switch, review eligibility, material limitation, resume, lost request, persisted evidence and review completion.
- [ ] Inspect the frontend test output for the 600-section rendering smoke test, scope selection, interrupted responses, unknown error privacy, visual answer concealment and partial evidence.

## Independent accessibility checks

- [ ] Traverse sign-in, Home, Subjects, Topic, upload, source selection, Study Mission, feedback, summary, Progress and Review with keyboard alone. Check skip link, meaningful page and heading changes, logical focus order, visible unobscured focus, reachable retry actions and no keyboard traps.
- [ ] With NVDA and Firefox or Chrome, then VoiceOver and Safari on touch hardware, record announcements for validation errors, connection loss and recovery, processing transitions, feedback and completion. Check that updates announce once per meaningful change. If streaming is present, verify token updates are silent.
- [ ] Exercise archive/delete dialogs, source drawer and figure zoom with Tab, Shift+Tab, Escape and touch. Verify accessible names, focus containment and return, image pan and zoom, reset and retry. Inspect the DOM and accessibility tree for premature identification cues before submitting and confirm authorized captions only after feedback.
- [ ] Check 320, 390, 768, 1024 and 1366 CSS pixels, landscape rotation, 200% text, 400% zoom, reduced motion, forced colors, keyboard and touch. Measure normal text contrast of at least 4.5 to 1, large text and control contrast of at least 3 to 1, and WCAG 2.2 target size and spacing. Check long filenames, medical terms and validation text.

## Performance and reliability

- [ ] Record OS, browser, RAM, viewport, network throttling, cache state and device model for a student laptop, midrange phone and tablet. Compare build chunks, initial transferred JS, navigation and interaction timings with the Phase 9 base. Confirm no image viewer or original PDF request on Home.
- [ ] Use an approved synthetic 600-page medical document with deep and wide sections and multiple figures. Record processing time separately from browser timings. Capture DOM node counts, long tasks, heap and request counts while expanding, paging, selecting, opening cited pages, zooming and navigating away. Verify selection stability, bounded rows and release of private resources.
- [ ] Simulate backend sleep, persistent 503, offline answer, lost acknowledgement after commit, concurrent tabs, stale scope, logout and session expiry. Verify no automatic replay, duplicate evidence, false completion or private data after switching accounts. Confirm revoked figures, wrong versions, unrelated sections and foreign originals fail closed.
- [ ] Record independent implementation and security decisions separately before merge. Leave tracker completion pending until acceptance and authorized merge evidence exist.

### Refinement checks for independent review

- At 320px, 390px, tablet and desktop, compare Home on consecutive local dates. Check a long message, a sleeping tab, midnight, reconnection and reduced motion. The message should remain secondary and should never request data or capture focus.
- With keyboard and screen reader, expand topic observations and explanation points. Confirm limitations remain visible, the source drawer restores focus and each choice is announced once.
- Submit a correct and incorrect answer. Confirm the evaluated result receives focus, Continue leads to a single new activity and the summary reflects the recorded outcomes. Check clinical case and task reading order and pre-feedback visual answer privacy.

## Independent review remediation

- [ ] Verify both authenticated widths on the remediation SHA. Exercise ordinary topic association, source selection, objective and time entry, preparation, assessment, feedback and completion in addition to review resumption.
- [ ] Verify that a lost acknowledgement after a committed response restores the recorded option and evaluation on reload, with one attempt and evidence event per assessed activity. Confirm the unselected choice boundary contrast check runs.
- [ ] Confirm the student-initiated review check reconciles the server queue. Pending dates come from the workspace and availability comes from Review.
- [ ] Record independent re-review and security decisions. Quality #719 applies only to the pre-remediation baseline.

## Direction B manual review (pending)

Record the implementation SHA, device, browser, assistive technology and findings for each check.

- [ ] Compare Home, Topic, each activity, both feedback outcomes, completion, Progress and Review to the approved Direction B references. Exercise long titles and missing data.
- [ ] At 320, 390, 768 and desktop widths, check reflow, zoom, focus visibility above the bottom navigation and access to the source drawer. Resize with an answer selected and a draft in progress.
- [ ] Use keyboard and screen reader to select an answer. Confirm one option name, no decorative narration or answer hints, and focus on confirmed feedback. Check the figure dialog and drawer for dismissal and focus return.
- [ ] Measure foreground, control and focus contrast on each accent and midnight surface. Check selected, error and disabled states in forced colors. Confirm reduced motion removes decorative transitions.
- [ ] Record load, interaction and scrolling behavior on representative devices with a large authorized document. Capture real authenticated gate evidence separately from synthetic visual previews.
