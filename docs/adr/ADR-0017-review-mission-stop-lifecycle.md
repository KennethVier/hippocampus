---
ADR: ADR-0017
Title: Review Mission Stop Lifecycle
Status: ACCEPTED
Date: 2026-12-01
Decision Owners: Project Hippocampus Team
Categories: PRODUCT, EDUCATION, ARCHITECTURE, BACKEND, DATA
Affected Documents: 18, 27, IMPLEMENTATION-TRACKER
Supersedes:
Superseded By:
---

# Context

P8-08 starts a normal StudyMission linked to a ReviewRecord using the one-to-one relation introduced by V28. Document 18 permits an ACTIVE or PAUSED mission to become terminal STOPPED, but its review state machine originally did not specify what happens to the linked IN_PROGRESS review. Leaving it IN_PROGRESS would prevent the existing deterministic ReviewPolicy from scheduling another review for that target.

# Decision

The product owner accepted the following narrow lifecycle clarification on 2026-12-01:

| Linked StudyMission operation | ReviewRecord result |
| --- | --- |
| Start an eligible review | IN_PROGRESS |
| Pause | IN_PROGRESS |
| Resume | IN_PROGRESS |
| Genuine completion | COMPLETED |
| Stop | CANCELLED |

When a linked mission becomes STOPPED, its IN_PROGRESS review must become CANCELLED atomically in the same short, owner-scoped database transaction. Genuine mission completion similarly completes its linked review atomically. A pause or resume must not change review status or create another mission. Idempotent/replayed requests must not revive terminal records, duplicate a mission, or manufacture completion.

Cancellation leaves completed_at unset, preserves the mission association, attempts, evidence events, projections, and existing review evidence links, and creates no competence evidence. Review completion alone also creates no competence evidence. Any evidence changes must originate in real validated activity under the existing attempt-to-evidence transaction.

Do not change P8-07's scheduling algorithm. For the cancelled review's linked dimension, the existing ReviewPolicy requires an observation strictly later than the latest linked observation before scheduling again; cancellation is not itself an observation and does not reset that threshold. No automatic restart or reuse of a terminal linked mission is introduced. Other eligible dimensions remain subject to the existing policy. The existing normal (non-review) Study Mission lifecycle is unchanged.

# Alternatives considered

- Keep the review IN_PROGRESS after stop: rejected because a terminal mission cannot resume and the policy defers scheduling while a review is in progress.
- Treat stop as completion: rejected because it misrepresents learning behavior and review history.
- Automatically reset the review or create a replacement mission: rejected for this private MVP because it would change the approved cancellation semantics or one-to-one mission relation.

# Consequences and validation

Document 18 is updated alongside this decision. P8-08 must verify owner-scoped lifecycle transitions, atomic rollback, repeated stop/completion, pause/resume, and absence of synthetic evidence. Existing P8-07 policy and V28 schema are reused. The decision does not approve implementation or completion, change MCQ grading, activate V9, reopen P7-09 qualification, or introduce later frontend work.
