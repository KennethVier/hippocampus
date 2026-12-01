# Hippocampus Architecture Decision Records

Architecture Decision Records (ADRs) capture significant decisions made
after the Hippocampus v1 Source-of-Truth baseline.

Before creating an ADR, check README and Documents 00--27 to determine
whether the decision has already been made.

Accepted ADRs that change the Source of Truth require corresponding
documentation patches.

## Naming

`ADR-XXXX-short-decision-title.md`

## Status

-   PROPOSED
-   ACCEPTED
-   SUPERSEDED
-   REJECTED
-   DEPRECATED

## Index

| ADR | Title | Status | Date |
| --- | --- | --- | --- |
| [ADR-0001](ADR-0001-mobile-client-architecture-and-authentication-boundary.md) | Mobile Client Architecture and Authentication Boundary | ACCEPTED | 2026-08-27 |
| [ADR-0002](ADR-0002-v1-student-credential-mechanism.md) | V1 Student Credential Mechanism | ACCEPTED | 2026-08-28 |
| [ADR-0003](ADR-0003-learning-organization-archive-lifecycle.md) | Learning Organization Archive Lifecycle | ACCEPTED | 2026-08-30 |
| [ADR-0004](ADR-0004-durable-text-normalization-contract.md) | Durable Text Normalization Contract | ACCEPTED | 2026-09-08 |
| [ADR-0005](ADR-0005-exact-chunk-source-provenance-and-initial-replay-identity.md) | Exact Chunk Source Provenance and Initial Replay Identity | ACCEPTED | 2026-09-09 |
| [ADR-0006](ADR-0006-explicit-reusable-learning-activity-identity.md) | Explicit Reusable Learning Activity Identity | ACCEPTED | 2026-09-29 |
| [ADR-0007](ADR-0007-explicit-retrieval-activity-type-selection.md) | Explicit Retrieval Activity Type Selection | ACCEPTED | 2026-09-30 |
| [ADR-0008](ADR-0008-evaluation-gated-configured-ai-task-routing.md) | Evaluation-Gated Configured AI Task Routing | ACCEPTED | 2026-09-30 |
| [ADR-0009](ADR-0009-explicit-application-level-selection.md) | Explicit Application Level Selection | ACCEPTED | 2026-10-01 |
| [ADR-0010](ADR-0010-presentation-only-understand-progression.md) | Presentation-Only UNDERSTAND Progression and Evidence | ACCEPTED | 2026-10-02 |
| [ADR-0011](ADR-0011-layered-p7-09-response-evaluation-qualification.md) | Layered P7-09 Response-Evaluation Qualification | ACCEPTED | 2026-10-08 |
| [ADR-0012](ADR-0012-binary-student-answer-evaluation.md) | Binary Student-Answer Evaluation | ACCEPTED | 2026-11-03 |
| [ADR-0017](ADR-0017-review-mission-stop-lifecycle.md) | Review Mission Stop Lifecycle | ACCEPTED | 2026-12-01 |

ADR-0012 records the accepted binary product direction and compatibility
and version-specific release protections, including
[Document 12](../12-prompt-engineering-strategy.md)'s historical V1 contract and
active binary feedback guidance. The product owner accepted ADR-0012 and updated
authority on 2026-11-03 after independent documentation review passed without
blocking findings. V9 production activation and P7-09 completion remain gated by
fresh qualification and existing validation/review/security/release requirements.
ADR-0010 and ADR-0011 remain
ACCEPTED with dated scoped clarifications; their historical evidence is retained.


## Private MVP decision — 2026-11-30

ADR-0014, ADR-0015, and ADR-0016 retain the historical Phase 8 branch decisions. See ADR-0012 for the current private MVP reconciliation authority.
