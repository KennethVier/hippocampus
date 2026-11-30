---
ADR: ADR-0012
Title: Binary Student-Answer Evaluation
Status: ACCEPTED
Date: 2026-11-03
Accepted: 2026-11-03
Decision Owners: Project Hippocampus Team
Categories: EDUCATION, DOMAIN, AI, BACKEND, TESTING, OPERATIONS
Affected Documents: 06, 10, 11, 12, 15, 19, 25, 27, ADR-0010, ADR-0011, IMPLEMENTATION-TRACKER
---

# Context

P7-09's previous partial-credit policy complicates grading and qualification.
The product owner has approved binary educational outcomes and authorized this
documentation stage against PR #228, commit
`b751a684f5a5b5c4609f2b940f0c2c90cfd1a717`. This ADR records that direction
and its accepted compatibility and release protections. The product owner
accepted the updated authority after independent documentation review reported
no blocking findings. This documentation task does not implement application code.

The existing Provider Router's `evaluationApprovedTasks` eligibility check is
task-specific, not prompt-specific. A prior `RESPONSE_EVALUATION` approval for
V6 cannot establish that V9 is qualified. Historical attempts also participate
in Learning Engine reconstruction, so removing the active `PARTIAL` outcome
must not silently change their meaning.

# Decision

## Binary grading and essential meaning

New student-answer evaluations have exactly two graded outcomes:

- `CORRECT`: all essential answer requirements are demonstrated through
  medically valid meaning, including valid equivalent expressions.
- `INCORRECT`: at least one essential requirement is missing or materially
  wrong, even when other knowledge is demonstrated.

Assess the requirements of the authorized activity contract, not exact wording
or every phrase of a model answer. Accept valid equivalents and relationships
actually established by the response. Do not overlook incorrect anatomy,
mechanisms, causal direction, or other material errors, or infer learner
knowledge from the question, source, or corrective feedback.

Application-owned aggregation derives the grade from validated judgments of
the essential requirements. Concept judgments may use a binary
`fullySupported` flag while retaining indexed student claims, supported
components, missing components, and demonstrated misconceptions. Active grading
and concept-judgment contracts must not emit `PARTIAL`. This is structured
evidence, not an intermediate grade. Complete and unique index coverage,
judgment/field consistency, source-reference validity, and existing
grounding, safety, authorization, and prompt-injection controls remain required.
Structural validation alone cannot prove medical or semantic correctness.

Do not introduce fractional scores, replacement intermediate grades, or
speculative mastery-credit rules. The Learning Engine retains sole sequencing,
evidence interpretation, and progression authority. AI actions are advisory.

## Feedback and unassessability

Preserve `correctConcepts`, `missingConcepts`, and actual learner-demonstrated
`misconceptions`. Missing knowledge is not by itself a misconception. Incorrect
answers may contain defensible demonstrated knowledge: acknowledge it, explain
the specific omissions/errors, and teach the medically correct concept in
student-friendly language. Recognition in feedback does not award partial
credit, mastery credit, or permission to progress.

Unassessability is an operational evaluation failure, not a third grade or a
fabricated `INCORRECT`. Preserve explicit reasons such as ambiguous response or
insufficient expected evidence. A valid unassessability result must not trigger
schema repair merely to force a grade. Malformed output retains bounded
one-shot repair and revalidation against the original request/contract.

Evaluation failure must not insert a `StudentAttempt`, finish an activity,
update learning evidence, or advance the mission. Existing safe errors and
transaction/concurrency boundaries remain in force. A hesitant but complete
answer can be correct; a clearly incomplete answer can be incorrect. Learner
confidence alone is not evaluator unassessability. Empty submission retains
input rejection without an attempt.

## Historical compatibility and evidence interpretation

New attempts and active grading contracts permit only the binary outcomes.
Read stored `PARTIAL` explicitly through a history-only compatibility value
such as `LEGACY_PARTIAL`. Preserve its original `WEAK` evidence and
unsuccessful-attempt behavior without re-evaluating the answer. It cannot be
emitted by new grading or accepted by a new-attempt write boundary.

Unknown historical values raise an explicit failure; they must never fall
through to `INCORRECT`. Preserve original rows, responses, timestamps,
artifact references, and evaluation statuses. Do not bulk rewrite, regrade,
delete, or reset historical learning state to achieve binary compatibility.

For newly graded Understanding Checks, `CORRECT` maps to `DEVELOPING` and
`INCORRECT` to `INSUFFICIENT`. This replaces only ADR-0010's new-attempt
`PARTIAL -> WEAK` branch when the accepted policy is implemented. Historical
`PARTIAL -> WEAK`, presentation-only completion without competence evidence,
understanding/recall separation, and existing policy thresholds remain intact.
Unrelated material-processing states, including `PARTIALLY_READY`, are unchanged.

## V9 / Golden v7 qualification

Implement one new prompt, `RESPONSE_EVALUATION_V9`, and one self-contained
Golden v7 response-evaluation case resource. Resolve its rubric explicitly
rather than extending the historical override stack. Preserve frozen V1-V8
prompts, Golden v1-v6 resources, original human semantic decisions (including
7 PASS / 2 FAIL), retained reports, and prior qualification fingerprints.
Historical inputs/results remain evidence under their original identities;
do not reinterpret them through the changed active contract.

ADR-0011 remains ACCEPTED with all four layers: production-contract checks,
curated semantic regressions, explicit quota-aware live-provider evidence,
and independent human semantic review/adjudication of actual output. V9/v7
is the new qualification target, not an approval granted by this document.
Retain complete case evidence and the prompt, rubric/resources, schema,
aggregation/repair, provider/model, grounding, route/fallback, effective
configuration, and repository identities required by ADR-0011. Earlier
approvals cannot transfer to the changed identity. Do not invent sampling
thresholds or treat successful evidence collection as Golden qualification.

## Version-specific production release protection

Use one narrow server-side configuration pin at the existing production
response-evaluation application/adapter entry point:
`hippocampus.ai.response-evaluation.release-approved-prompt`.
Its default is absent/unset: V9 production invocation is disabled. Before any
production response-evaluation provider invocation, require an exact match
between this explicit pin and the intended prompt ID/version
(`RESPONSE_EVALUATION_V9`). Missing, unknown, or mismatched approval fails
closed before provider execution and before educational writes. Do not
silently fall back to V6 or another historical prompt.

Only the release owner may authorize setting the pin, after accepted authority,
fresh complete V9/Golden v7 qualification, required user/CI validation, external
implementation review, independent security review, and applicable release
acceptance. The release record binds this setting to the retained qualification
fingerprint and exact intended deployment configuration. The pin is an explicit
release attestation, not a replacement for those evidence gates. Clear/withhold
it for material identity/configuration changes requiring requalification;
an approval for one immutable prompt version does not authorize another.

Preserve ADR-0008 and the existing Provider Router unchanged. The pin does not
select a provider/model, mark any candidate evaluation-approved, or bypass task,
availability, quota, or fallback eligibility. A V6 task-level approval alone
must fail the V9 activation check. No second router, agent, generalized approval
subsystem, new persistence, or infrastructure is introduced.

After authority approval, deterministic implementation tests and explicitly
authorized isolated qualification runs may exercise V9 before release approval
through existing test seams/runner. They do not enable production invocation.
Production activation, deployment of the binary reset, and task completion
remain gated by fresh V9/v7 evidence and all existing release requirements.

# Alternatives Considered

- Retain partial/fractional credit: conflicts with the approved binary policy.
- Discard structured concept evidence: loses useful learner-grounded feedback.
- Convert old `PARTIAL` to `INCORRECT`: silently regrades real learner activity.
- Reuse task-level V6 approval for V9: fails to protect the changed prompt identity.
- Add a router or general approval service: unnecessary for one bounded release pin.

# Compatibility, Deployment, and Rollback

The baseline `student_attempts.evaluation_status` is text; this decision requires
no schema migration. Keep historical reads compatible while restricting new
writes. Coordinate backend/frontend binary response contracts and stop old
writers at cutover; mixed-version writers must not create new `PARTIAL` records.
Keep AI/network calls outside the existing short persistence transaction and
preserve ownership, snapshot revalidation, and duplicate-submission protection.

Do not deploy the binary reset before the release gates pass. A cleared pin is
an immediate fail-closed activation control, not authorization to deploy early.
For rollback, disable invocation first and retain all recorded history. Do not
automatically resume V6 grading or restore an old writer that can create
`PARTIAL`; any such release requires separate explicit policy/release approval.
No rollback rewrites new binary attempts into historical partial outcomes.

# Testing Impact

Require focused regression coverage for complete/equivalent answers, incomplete
knowledge with preserved correct evidence, wrong mechanisms/anatomy/causality,
unsupported claims, off-topic and injection inputs, hesitant answers,
unassessability, empty input, malformed output/repair, and Learning Engine
progression. Test history-only `PARTIAL` reads/WEAK/corrective behavior, unknown
history rejection, binary-only new writes, ownership and concurrency.

Test the release pin absent, unknown, mismatched, and explicitly V9-approved;
task-level V6 approval alone must make zero production provider calls and zero
educational writes. Pin success must still enforce ordinary router eligibility.
Preserve frozen historical resources and evidence identities in regression
checks. Required broad validation belongs to the user/CI, followed by external
implementation review and independent security review. Neither deterministic
tests nor live evidence-collection success alone completes P7-09.

# Security & Privacy Impact

Existing source authorization before ranking, cross-user isolation, session and
request validation, prompt-injection defenses, output validation, secret
handling, and protected/minimized qualification evidence remain mandatory.
The independent security gate remains separate, using OWASP ASVS 5.0.0 and the
existing OWASP Top 10:2025 / API Security threat lenses. Blocking findings and
manual-review/risk-acceptance rules remain unchanged. This document is not a
security review or release approval.

# Educational/Product and Cost/Infrastructure Impact

Binary grading simplifies educational outcomes while preserving actionable
feedback and the Learning Engine's authority. No Phase 8 work, new agents,
providers/model-selection strategy, dependencies, services, storage, or
unrelated UI/material-processing behavior is authorized.

# Documentation Changes Required

Align Documents 06, 10, 11, 12, 15, 19, 25, and 27; add dated scoped clarifications
to accepted ADR-0010 and ADR-0011; update both ADR indexes and P7-09 requirements
without changing tracker status or rewriting historical records.

[Document 12](../12-prompt-engineering-strategy.md) distinguishes the historical
V1 response-evaluation contract from V9 policy and applies binary grading with
natural corrective feedback in Sections 25-26, without changing frozen prompts.

# Approval

**Status:** ACCEPTED

**Approved educational direction:** Product-owner binary policy supplied in the
2026-11-03 documentation-stage instruction.

**Accepted By:** Product owner, through the explicit 2026-11-03 instruction to
accept ADR-0012 and the updated authority, including binary grading, history-only
compatibility, V9 release protection, and qualification requirements.

**Acceptance Date:** 2026-11-03

**Independent documentation review:** Reported by the product owner as passed
with no blocking findings before acceptance.

Acceptance establishes policy authority only. It does not grant V9 production
activation, deployment, provider qualification, implementation/security review
approval, or P7-09 completion. Fresh V9/Golden v7 evidence and all existing
validation, review, security, and release gates remain required. This acceptance
update changes documentation only and does not begin application implementation.


## Accepted amendment — 2026-11-30 — Initial private MVP deferral

The product owner deferred automated AI free-text grading from the initial
private MVP. Keep production V9 disabled and exclude automated free-text
grading through any evaluator version from the pilot. Preserve the existing
implementation, qualification artifacts, and unresolved failures. ADR-0011
and the existing activation and qualification gates apply when the feature
returns to scope.

The final Golden v7 run collected nine contract-valid results. Case 03
(PARTIAL) is recorded as a semantic failure on missing-concept and feedback
coverage despite passing the output contract. Full Golden qualification has not passed, and P7-09 remains
unfinished.

Phase 8 may proceed using authentic, deterministically graded P7-05 attempts
through supported Study Mission paths. The Learning Engine continues to own
progression and educational state. Unsupported grading paths must fail before
writing an attempt or changing progression, evidence, mastery, or review.


## Accepted amendment — 2026-11-30 — Deterministic private MVP path

The owner approved deterministically graded MCQs for Retrieve, Understanding
Check, Connect, and Apply in the initial private MVP. The Learning Engine keeps
control of all stages, transitions, difficulty, and progression. AI may generate
content and options through validated contracts. Keep the answer key server-side.
Reject unsupported submissions before writing attempts or educational state.
Automated free-text grading remains deferred and production V9 remains disabled.

The owner approved DEVELOPING application evidence as sufficient to advance
to Feedback in this pilot after prerequisites and a correct application
attempt. Keep the recorded evidence strength. Completion of Feedback and
Reflection records lifecycle progress and does not establish mastery.

The owner authorized reconciliation of P8-01 through P8-03 from PRs #223–225.
The historical Phase 8 branch decisions are now ADR-0014 through ADR-0016.
Their restrictions requiring P7-09 qualification or forbidding the reconciliation
are superseded for these three tasks. The reduced Phase 7 mission path must be
demonstrated before Phase 8 implementation reconciliation. Any eventual merge
requires final validation, external implementation review and independent
security review. This amendment grants no merge authorization.
