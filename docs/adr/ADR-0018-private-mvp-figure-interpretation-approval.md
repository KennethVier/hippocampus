# ADR-0018 — Trusted operator approval for figure identification

**Status** · Accepted, 2026-12-08. Decision owner is the product owner. Applies to P9-07 and the private MVP.

## Context

A matching caption can select a plausible image while the image itself is unreadable or shows a different valve. An extracted object and an active material version establish availability. An identification activity also needs an authorized original that a qualified person has inspected for this particular target. Documents 07, 10, 11, 12, 15, 18 and 21 govern these distinctions. Documents 26 and 27 govern activation and acceptance. ADR-0005 supplies exact chunk provenance and ADR-0008 governs exact-contract provider qualification.

## Decision

Designate named, medically competent operators for the private MVP. A trusted operator compares the original figure with its source page, linked text, caption, nearby context and stated anatomical target. They confirm that the student can distinguish the target from plausible alternatives, that the actual pixels support it and that the figure is suitable for display before an answer. Ambiguity, absent support, illegible detail or an answer printed on the figure precludes approval. The operator records the distinguishing visual observation and exact reviewed tuple through a local maintenance command. Student sessions have no approval capability.

Use an individually authenticated database login with membership in the deployment-managed PostgreSQL group `hippocampus_figure_operator`. The authenticated session supplies the audit identity. The operator workstation also needs read access to the private originals. Limit ledger insertion and revocation to the maintenance account, keep the runtime login outside this group and grant the runtime only the reads and row locks it needs. Database administrators and the host controlling these credentials are trusted. The migration creates no operator login, membership or approval. The local tool uses the existing filesystem object-store adapter. A production store or deployment with different access controls needs its own deployment review.

## Deployment grants

Provision three independent identities. On a fresh database, run the following once as the database administrator, then run Flyway from its first migration using the migration-owner login. On an existing database, use the existing dedicated owner of the application objects for Flyway. Supply login credentials through the deployment secret store.

```sql
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE ROLE hippocampus_migration_owner LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
CREATE ROLE hippocampus_runtime LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
CREATE ROLE named_reviewer LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO hippocampus_migration_owner;
```

Apply V31 as the dedicated migration owner. Keep its credentials outside both processes. For an existing installation retain the runtime's ordinary application grants. After activation is authorized, have the provisioning administrator create the operator group and assign membership. Have the migration owner grant the listed object privileges. Use separate provisioned logins with NOSUPERUSER, NOCREATEROLE, NOCREATEDB and NOBYPASSRLS. Neither service login may own the schema, inherit the migration owner, or create objects in the schema. The migration owner owns the ledger, views and functions.

```sql
CREATE ROLE hippocampus_figure_operator NOLOGIN;
GRANT hippocampus_figure_operator TO named_reviewer;
GRANT USAGE ON SCHEMA public TO hippocampus_runtime, hippocampus_figure_operator;
REVOKE ALL ON figure_interpretation_approvals FROM PUBLIC, hippocampus_runtime, hippocampus_figure_operator;
GRANT SELECT ON figure_review_sources TO hippocampus_figure_operator;
GRANT EXECUTE ON FUNCTION record_figure_approval(uuid,uuid,uuid,uuid,uuid,text,text,text,text),
    revoke_figure_approval(uuid,uuid) TO hippocampus_figure_operator;
GRANT SELECT, UPDATE (id) ON current_figure_approvals TO hippocampus_runtime;
```

PostgreSQL requires an update privilege for a locking read. The runtime receives it on one column of the non-updatable join view. PostgreSQL locks the backing approval row until the application transaction ends. The operator functions execute with the migration owner's privileges, pin their search path and record the authenticated session login. V31 revokes default PUBLIC execution. The operator cannot issue arbitrary ledger writes. Use these grants on clean roles and exclude the ledger from blanket grants and default table privileges.

## Review and revocation

Use the following read-only selection for one owned figure, substituting the reviewed owner, version, figure and linked chunk identifiers as bound parameters. Inspect the private original and the corresponding page before signing. Compare its SHA-256 with the returned content hash. Keep the context hash from that same review.

```sql
SELECT s.* FROM figure_review_sources s
WHERE s.owner_id=:owner AND s.version_id=:version AND s.visual_id=:figure AND s.chunk_id=:chunk;
```

From `backend/`, use the packaged backend on JDK 25. The `figure-review` entry point exits without starting the web application. The maintenance host supplies `FIGURE_REVIEW_JDBC_URL`, `FIGURE_REVIEW_DB_USER`, `FIGURE_REVIEW_DB_PASSWORD` and `HIPPOCAMPUS_STORAGE_ROOT` through its protected environment.

```sh
java -jar target/hippocampus-backend-0.0.1-SNAPSHOT.jar figure-review approve "$owner" "$material" "$version" "$figure" "$chunk" "$sha256" "$context_sha256" "$target" "$observation"
java -jar target/hippocampus-backend-0.0.1-SNAPSHOT.jar figure-review revoke "$owner" "$approval_id"
```

Approval verifies current ownership, the active ready version, figure and chunk linkage, page overlap, context fingerprint, bounded original bytes, media type and SHA-256. The final insert repeats the database predicates after the storage read. One open decision per figure and target prevents concurrent double approval. A failed or repeated command cannot broaden the decision. Inspect the ledger after an uncertain outcome. Revoke a superseded decision before approving corrected evidence. Revocation identifies the owner and decision, works even after source removal and retains the observation, page, node, both actors and timestamps.

## Runtime consequences

Retrieval intersects the exact target and reviewed chunk with existing owner, topic, version and node scope. Image loading verifies current authorization and the original digest before provider use. The server attaches the approval ID to the validated artifact. Materialization and submission lock and recheck that same decision and all cited source links. Reads and image requests resolve the current approval again. Revocation or replacement leaves the mission readable through the existing unavailable-figure flow. A new approval cannot revive an activity created under an earlier decision.

New uploads start unassessed. Legacy statuses carry no identification attestations. A new version, new figure, different digest, changed source context or different target requires explicit review. A caption, extraction success or a model confidence score cannot write an approval. This adds a manual review cost and restricts this first workflow to one page-linked supporting chunk per decision.

## Activation and evidence

Keep the deployed operator group unprovisioned and the exact multimodal route disabled. The product owner accepted this decision on 2026-12-08 after external implementation approval, an independent scoped security pass and 59 passing offline tests. The owner authorized one bounded P9-03 qualification run. Production activation still requires independent semantic review of the live evidence. The test fixture provisions its own authority in an isolated PostgreSQL container. No part of that fixture authorizes a deployment.
