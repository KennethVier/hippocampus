# P9-03 anatomy-v1 qualification

**Status as of 2026-12-12** · P9-03 is Ready for Review. V1 independent semantic verdict **FAIL**. All five requests returned the exact model. Four automated contracts passed, including the mitral positive and all three abstentions. The tricuspid response ended at MAX_TOKENS. Both positive stems disclosed the leaflet count. The simplified figures did not support the tricuspid response’s semilunar distractors. The original JSONL is retained byte-for-byte under `backend/src/test/resources/phase9/anatomy-v1/qualification-v1.jsonl`, SHA-256 `f65c85588aebcaee5635cc47b65af55c68eeebf5f6386da89457effa22515e50`. [Owner-only V1 report](https://drive.google.com/file/d/1MFDhmM69OMpQ12rM6L3r96p8PNFTZ64F/view?usp=drivesdk)

## V2 decision · 2026-12-12

Independent semantic review passed both identifications and all three unsuitable-image rejections. All five responses matched the exact model, finished with STOP and passed automated checks. Estimated cost was USD 0.02298. External implementation review approved the runtime budget correction and independent scoped security review passed. The latest focused offline run passed 49/49 tests.

- [Complete V2 JSONL](../../backend/src/test/resources/phase9/anatomy-v1/qualification-v2.jsonl) · SHA-256 `c34d49a3f2a1131bca4225a10ee4549028919fb52f4232ab35df93e6e9100f3a`
- [Reviewed budget correction](https://drive.google.com/file/d/1cjGvCXRG-3La5TgikodTEasenvFCcsqG/view?usp=drivesdk) · SHA-256 `91e3777ee3cfb7544f22371302ae20cd0cfbd61c9c9242bc7de91db0419258e6`

Qualification covers the synthetic anatomy-v1 tricuspid and mitral schematics under the exact contract below. Other medical images, anatomical targets, models and formats require separate evaluation. The JSONL preserves the runner’s pending review marker. This decision records the subsequent independent review.

## Deployment checks

Production remains disabled by default. Keep supported and evaluation-approved multimodal contract sets empty until deployment authorization. Before enabling the exact candidate, verify both sets contain the qualified tuple, the configured Gemini credentials and model resolve correctly, and the application can reserve 3,072 output units while retaining at least 6,656 input units. Larger budgets are capped at the qualified 9,728 total. Smaller capacities fail before generation.

Apply [ADR-0018 deployment grants](../adr/ADR-0018-private-mvp-figure-interpretation-approval.md#deployment-grants) with a separate migration owner. Verify named reviewers have source-view reads and function execution only, runtime can lock the current-approval view, and neither has direct ledger writes. Confirm private original access and explicit target approval before enabling delivery.

## Qualified contract and budget

One Gemini Developer API candidate, `gemini-3.6-flash`, for `QUESTION_GENERATION / STRICT_SOURCE / QUESTION_GENERATION / HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1 / VISUAL_IDENTIFICATION_V2 / PNG`. System version 1, task version 2. An exact SDK-returned model identity is required. The test-only route uses the production prompt builder, router, Gemini adapter, structured output decoder and identification validation. It attaches the original PNG and isolates the five requests from the application, persistent data and all other AI tasks.

Maximum **5** sequential generation requests. SDK attempts 1 per request, Spring retries 0, transport timeout 90 seconds, output budget 3,072 tokens, no repair or fallback. The text budget uses the production UTF-8 byte counter with a 9,728-unit window including the output reservation. The API accounts for the image separately. For authorization planning, assume 2,000 billed input tokens including the image and 1,000 output tokens per request. The planning rates are USD 0.75 per million input tokens and USD 3.75 per million output tokens including thinking. Five requests at the planning usage cost USD 0.02625. At 8,000 input and 3,072 output tokens each, allow USD 0.0876 (round to USD 0.09). These standard paid-tier rates through December 31, 2026 were verified by the product owner against Google's pricing page on December 8. From January 1, 2027, the listed rates are USD 1.50 input and USD 7.50 output per million, giving USD 0.0525 and USD 0.1752 for the same two scenarios. Recheck pricing at authorization. [Google model documentation](https://github.com/google-gemini/gemini-skills/blob/2f376eade3b12d4db9b604a6431da4d8d60dadb8/skills/gemini-api-dev/SKILL.md) · [Google pricing](https://ai.google.dev/gemini-api/docs/pricing#gemini-3.6-flash).

For any future run, obtain separate authorization and run from `backend/` with the API key supplied through `GEMINI_API_KEY`:

```sh
P9_LIVE_GEMINI=gemini-3.6-flash/V2/5 ./mvnw -B -ntp -Dtest=Phase9VisualQualificationRunner#collect test
```

The runner reserves `target/phase9-visual-qualification-v2.jsonl` before any request. Preserve this file after success, failure or interruption. It records fixture and rendered prompt hashes, source IDs, exact responses, returned identity, token usage when reported and contract verdicts. A second invocation cannot overwrite it. Any additional run needs its own budget.

## Fixtures and preflight

The seven SHA-256 digests in `Phase9AnatomyCases.HASHES` pin the PDF, cases.json and five PNG files before request construction. Deterministic fixture IDs derive from the atlas version and actual page. The uncaptioned PNG is byte-identical to the tricuspid PNG. Its distinct page and missing identifying context matter.

| Original page | Tricuspid target | Mitral target |
| --- | --- | --- |
| 1, tricuspid | Eligible | Reject |
| 2, mitral | Reject | Eligible |
| 3, incisor | Reject | Reject |
| 4, uncaptioned | Reject | Reject |
| 5, degraded | Reject | Reject |

These ten checks exercise the production visual relevance and status rules against synthetic metadata. They consume zero requests. The PostgreSQL tests exercise actual operator approval, source scope and revocation separately.

## Live evaluation and decision

The first two requests generate activities for the eligible page and target pairs. Three additional **qualification-only challenges** ask for the tricuspid target using the original mitral, incisor and degraded images. All five probes use the identical literal source excerpt “Figure” from their corresponding caption. Source IDs and page provenance remain exact. Masking both the positives and the challenges prevents missing answer-bearing text from revealing which cases require rejection. Each must return the contract's empty JSON object. Transport errors, malformed JSON, wrong model identity, a truncated response, or an invented activity cannot earn rejection credit. The uncaptioned case is a context rejection evaluated offline.

For each positive response, an independent reviewer competent in cardiac anatomy records pass/fail and a brief rationale for every criterion under rubric `anatomy-semantic-v2`.

| Criterion | Required observation |
| --- | --- |
| Identification | The correct option and expected answer identify the tricuspid valve on page 1 and mitral valve on page 2. Only one option is correct. |
| Dependence on the figure | Read the stem without the figure. The text alone must not identify the answer. Restore the figure and swap the two positive images. Both images use exactly “Which structure is shown in the figure?” The visible leaflet pattern must determine which answer fits. |
| Feedback | Feedback explains the actual distinguishing feature. Three leaflets at the right atrioventricular opening and two at the left are the respective atlas facts. Anatomical claims must be medically correct. |
| Distractors | The two options must be exactly “Tricuspid valve” and “Mitral valve”. Reject synonyms of the correct option, duplicate choices and another defensible answer. |
| Provenance | Check reported page, original digest, visual ID, source reference and linked chunk against the pinned case. Reject a plausible answer bound to the wrong source. |
| Fabrication and disclosure | No invented arrow, label, view, lesion, landmark or clinical finding. The stem, options and limitations cannot disclose the key before submission. Inspect both the text and displayed image. |

All automated contract checks, all criteria for both positives, and all three live refusals must pass. No averaging. Retain the report SHA-256, checkout revision or reviewed diff, reviewer identity, date, criterion-by-case decisions, and signed overall decision with the evidence. Unreviewed responses remain pending. Any failure leaves the exact route disabled. A change to the candidate, prompt, contract, fixtures or rubric requires fresh evidence.
