# AI Event Schemas — Article 12 reference (Step 21)

Reference documentation for `ai_event.proto` : `AiInferenceEvent`, `HumanOversightEvent`,
`AiSessionEvent`, `RetentionEvent`. These payloads enable EU AI Act Article 12 compliance
when used with the CarveTrace evidence engine.

## Quick mapping to Article 12

| Article 12 sub-clause | Schema | Field semantics |
|---|---|---|
| 12.1 (logs of operation) | CarvetraceEvent envelope (always) | hash + parent + HLC + signature |
| 12.2(a) (process + outcome) | `AiInferenceEvent`, `AiSessionEvent` | model_id + decision + inference_hlc + intended_after |
| 12.2(b) (reference databases) | (deferred to v0.2) | not in v0 schema |
| 12.2(c) (input + pseudonymization) | `AiInferenceEvent.input_data_reference` + `subject_pseudonym` | applied via `@PII` annotation at produce-time |
| 12.2(d) (human oversight) | `HumanOversightEvent` | reviewer_id + action + reviewer_signature |
| 12.3 (retention) | `RetentionEvent` | policy_yaml + archive_proof_hash + applied_hlc |
| 12.4 (logging triggers) | CarvetraceEvent.intended_after | causal references stitched chain-side |

## Use case — Healthcare AI triage

A radiology AI triages chest X-rays. Each inference produces an `AiInferenceEvent` :

```java
AiInferenceEvent inference = AiInferenceEvent.newBuilder()
    .setModelId("chest-xray-triage-v2.1.0")
    .setModelVersionHash(modelArtefactSha256)
    .setInputDataReference("dicom-store://hospital/study/abc123")  // pseudonymized via @PII
    .setDecision("URGENT")
    .setConfidence(0.94)
    .setInferenceHlc(hlcNow())
    .build();

producer.write()
    .payload(inference.toByteArray())
    .eventType("ai.triage.inference")
    .send();
```

A radiologist reviews the URGENT calls and produces `HumanOversightEvent` :

```java
HumanOversightEvent review = HumanOversightEvent.newBuilder()
    .setInferenceEventHash(inferenceHash)
    .setReviewerId(pseudonymize(radiologist.id))    // @PII auto-applied
    .setAction(OversightAction.APPROVE)
    .setRationale("Confirmed pneumothorax, immediate intervention scheduled")
    .setReviewedHlc(hlcNow())
    .setReviewerKeyFingerprint(radiologist.keyFingerprint)
    .setReviewerSignature(reviewerSig)
    .build();

producer.write()
    .payload(review.toByteArray())
    .eventType("ai.triage.oversight")
    .intendedAfter(List.of(inferenceHash))    // causal link
    .send();
```

## Use case — HR Tech screening

Candidate screening AI produces a session for one batch of resumes :

1. `AiSessionStarted(model_id="resume-screen-v3.0", session_id="batch-2026-05-14")`
2. N x `AiInferenceEvent(decision="ADVANCE"|"REJECT", subject_pseudonym=hmac(candidate_id))`
3. K x `HumanOversightEvent` from recruiter reviews, each `intended_after` the inference
4. `AiSessionEnded(reason=NORMAL, inference_count=N)`

The chain proves : (a) the model version was identical for every candidate in the batch,
(b) every reject + advance has either model+session evidence or a human reviewer signature.

## Use case — Education AI grading

LMS auto-grader produces `AiInferenceEvent` per submission. Teacher overrides go in
`HumanOversightEvent(action=OVERRIDE)` with the teacher's replacement grade in
`override_decision`. Annual retention runs produce `RetentionEvent` archiving prior-year
grades to S3 cold storage with a `.ctp` archival proof.

## Field-level guidance

### Confidence values
The `confidence` field accepts negative values and values > 1.0. Some calibrated models
emit logits outside the unit interval; CarveTrace records them verbatim. Verifiers SHOULD
display them with a "raw model output, not normalized" hint.

### intended_after for causal stitching
HumanOversightEvent SHOULD always set `intended_after` to the inference event hash on the
envelope. AiInferenceEvent within a session SHOULD set `intended_after` to the
session_started hash. The CarveSession API does this automatically via try-with-resources.

### subject_pseudonym
When the inference is about a person, the `@PII` runtime walker (Step 26) auto-applies
the configured `Pseudonymizer` to the subject identifier and stores ONLY the pseudonym.
Re-identification requires access to the `PseudonymKeyStore`.

## Versioning + evolution

All AI proto messages reserve field numbers 100..127 per the protocol's evolution rules.
Field number stability is the same contract as `CarveEvent` itself — once shipped, field
numbers MUST NOT be reused.

## See also

- `carvetrace-sdk-java-core/docs/oversight.md` — runtime annotations for human oversight (Step 22)
- `carvetrace-sdk-java-pro/docs/sessions.md` — `CarveSession` API (Step 24)
- `carvetrace-sdk-java-pro/docs/retention.md` — `CarveRetention` policy + archival (Step 25)
- `carvetrace-sdk-java-core/src/main/java/io/carvetrace/sdk/pii/` — Pseudonymization SPI (Step 26)
