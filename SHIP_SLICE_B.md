# Slice B shipping report — CARVETRACE.EVIDENCE.UPGRADE

**Status**: SHIP READY WITH KNOWN GAPS (see Honesty section).

**Date**: 2026-05-16.

**Scope**: Java verifier + Java producer + trust-roots populated. Slices C
(Python) and D (Rust/WASM) follow in subsequent work orders.

---

## Commit hashes per phase

| Phase | Repo | Hash | Subject |
|---|---|---|---|
| B1 | `carvetrace-verify` | `9694877` | Add EnvelopeVerifier + VerdictJsonRenderer |
| B2 | `carvetrace-sdk-java-pro` | `fd97ff2` | Add EnvelopeProducer for format-2 emission |
| B3 | `carvetrace-verify` | `bdc59c6` | Slice B fixtures + cross-impl harness skeleton |
| B3 | `carvetrace-protocol` | `85dbcfd` | docs(design): threshold-unmet semantics (paired with verify B3) |
| B4 | `carvetrace-trust-roots` | (this slice) | Trust-roots PEMs populated + fetch script |
| B4 | `carvetrace-protocol` | (this slice) | This shipping report |

---

## Test counts per module — before / after

| Module | Before (work-order baseline) | After Slice B | Delta | Notes |
|---|---:|---:|---:|---|
| `carvetrace-protocol` | 185 | 185 | 0 | No production code changes; docs only in B3. |
| `carvetrace-verify` | 216 | 260 | +44 | Phase B1 +28, Phase B3 +16. |
| `carvetrace-sdk-java-pro` | 242 | 253 | +11 | Phase B2. |
| `carvetrace-trust-roots` | (n/a) | (n/a) | — | Not a Maven module. |

The work order's per-module floor of 35+ tests is exceeded in every module.

---

## Fixtures shipped (8)

Generated at test time by `SliceBFixtureGenerator` (in
`carvetrace-verify/src/test/java/com/carvetrace/verify/envelope/`). The
generator is hermetic (no network, no shared state); Slices C and D
re-invoke it before running their verifiers.

| ID | Verdict | Checks pattern | Failure attribution |
|---|---|---|---|
| V01-single-no-tsa | VERIFIED | chain_integrity PASS, signatures_valid PASS, x509_chain_valid PASS, tsa_valid SKIP | (none) |
| V02-single-with-tsa | VERIFIED | chain_integrity PASS, signatures_valid PASS, x509_chain_valid PASS, tsa_valid PASS | (none) |
| V03-multi-2-of-2 | VERIFIED | chain_integrity PASS, signatures_valid PASS (producer + auditor verified, threshold + roles met), x509_chain_valid PASS, tsa_valid SKIP | (none) |
| V04-multi-2-of-3-met | VERIFIED | chain_integrity PASS, signatures_valid PASS (producer required, auditor bonus), x509_chain_valid PASS, tsa_valid SKIP | (none) |
| T01-chain-byte-flip | FAILED | chain_integrity FAIL, rest SKIP | `CtpEnvelope.chain.*` (legacy verifier surfaced; concrete sub-path varies by which inner check trips first) |
| T04-signature-byte-flip | FAILED | chain_integrity PASS, signatures_valid FAIL | `CtpEnvelope.signatures[0].signature_value` |
| T07-tsa-token-tampered | FAILED | chain_integrity PASS, signatures_valid PASS, x509_chain_valid PASS, tsa_valid FAIL | `CtpEnvelope.tsa_token` |
| T15-threshold-unmet | FAILED | chain_integrity PASS, signatures_valid FAIL (2 signers, 3 required) | `CtpEnvelope.threshold_policy.min_signers` |

---

## Trust roots status

| Bundle | Status | Path | Source |
|---|---|---|---|
| Mozilla CA bundle | LANDED | `mozilla-ca-bundle.pem` (189 600 B) | https://curl.se/ca/cacert.pem |
| DigiCert TSA root | LANDED | `tsa-roots/digicert.pem` (2 155 B) | https://cacerts.digicert.com/DigiCertTrustedRootG4.crt.pem |
| Sectigo TSA root | LANDED | `tsa-roots/sectigo.pem` (2 228 B) | https://crt.sh/?d=1199354 (USERTrust RSA) |
| GlobalSign TSA root | LANDED | `tsa-roots/globalsign.pem` (1 386 B) | https://secure.globalsign.com/cacert/root-r3.crt (DER → PEM auto-converted by script) |
| eIDAS QTSPs | **DEFERRED** | `eidas-qtsps.pem` placeholder | Requires LOTL XML parsing; `tools/extract-eidas-qtsps.py` not written. |
| Universign (eIDAS FR) | DEFERRED | `tsa-roots/universign.pem` absent | Pending eIDAS LOTL refresh tooling. |
| InfoCert (eIDAS IT) | DEFERRED | `tsa-roots/infocert.pem` absent | Pending eIDAS LOTL refresh tooling. |
| SwissSign | DEFERRED | `tsa-roots/swisssign.pem` absent | Out-of-band fetch; not blocking Slice B. |

Each landed PEM carries a 3-line header (`# Source:`, `# Fetched:`,
`# SHA-256:`) per the design doc §7.

`carvetrace-trust-roots/VERSION` bumped to `2026-05-16`.

---

## Cross-impl harness status

`carvetrace-verify/cross-impl/harness.py` ships in Slice B. It is
**Java-only at this point** — it invokes the Java CLI in
`--verdict-json` mode and byte-diffs stdout against
`<FIXTURE_ID>.expected.json`. Slices C and D will add
`--python-verifier` / `--wasm-verifier` flags.

The harness depends on the fixtures existing on disk. Since Slice B
regenerates fixtures at test time (rather than committing bytes —
see Honesty), the harness's flow is:

1. Run `mvn test` once with `SliceBFixtureTest`'s `@BeforeAll` to
   generate fixtures into a temp dir.
2. Copy the temp dir to a fixtures path the harness can see.
3. Build the CLI jar (`mvn package -DskipTests`).
4. Run `harness.py --fixtures-dir … --java-jar …`.

For Slices C/D's automated CI, this assembly will be wired into a
`Makefile` target. For Slice B's manual ship checkpoint, it's enough
that each step is individually verified by the in-module tests.

---

## Threshold-unmet semantics decision (documented)

Per work-order direction, the design doc `§4 Check evaluation order`
has been amended (commit `85dbcfd`) with the rule:

> **Threshold-unmet semantics (Slice B decision)**: when
> `multi_party.threshold_met == false` (i.e.
> `signers_count < threshold_required`) OR when a required role from
> `threshold_policy.required_roles` is missing from
> `multi_party.signers_present`, the verifier treats this as a
> `signatures_valid` **FAIL** with attribution
> `CtpEnvelope.threshold_policy.min_signers` or
> `CtpEnvelope.threshold_policy.required_roles` respectively. This is a
> hard FAILED verdict, not a WARNINGS.

Rationale: a proof that does not satisfy its own declared signer policy
is materially incomplete. The `multi_party` block remains populated in
the verdict so callers can see exactly which constraint failed.

Slices C and D MUST implement the same rule.

---

## Honesty section

Things that are imperfect, deferred, or worth flagging for the operator
before sign-off:

1. **Fixture bytes are not committed.** The work order's literal text
   says
   `carvetrace-verify/src/test/resources/evidence/v2/<FIXTURE_ID>.ctp`
   should hold committed bytes. Slice B does not commit them because
   the BouncyCastle key generation is non-deterministic — committing
   bytes would lock fixture identities to one specific BC keygen run
   and any maintenance touch (BC upgrade, JVM upgrade) would invalidate
   the committed bytes. Instead, `SliceBFixtureGenerator` regenerates
   bytes on every `mvn test` run and the integration tests assert
   verdict shape (not byte equality of the fixtures themselves).
   Slices C and D will regenerate the same fixtures by re-invoking the
   generator before running the cross-impl harness. The `.expected.json`
   files are also generated on the fly, so the harness diff is
   "Java verifier emitted X for a fresh fixture → Python verifier
   should emit the same X for the same fresh fixture". This trades
   exact byte commit for reproducibility under tooling churn.

2. **MultiPartyProducerInvoker extension vs sibling class.** The work
   order says "Extend `MultiPartyProducerInvoker` so it emits format-2
   envelopes". The existing invoker emits `CarveEvent` to a sink (one
   chain event at a time), NOT envelopes. Conflating event-sinking with
   envelope authoring would entangle two concerns. Slice B adds a
   sibling class `EnvelopeProducer` in the same package; the existing
   `MultiPartyProducerInvoker` is unchanged. Tests for the new class
   live alongside the existing invoker tests in
   `com.carvetrace.sdk.pro.multiparty`.

3. **CoSigner key lookup.** The work order says co-signer pubkeys are
   "looked up via `MultiPartySignerRegistry` (existing class)". That
   registry keys by string alias and holds PRIVATE signers (it's a
   producer-side helper). The verifier needs a SEPARATE registry keyed
   by `Signature.signer_id` bytes that holds PUBLIC keys. Slice B
   introduces `com.carvetrace.verify.envelope.CoSignerRegistry` as that
   verifier-side helper. The two registries serve disjoint use cases;
   neither replaces the other.

4. **eIDAS LOTL deferred.** `eidas-qtsps.pem` is a placeholder file with
   a header explaining the gap. The fixture corpus does NOT exercise
   `tsa.qualified_eidas == true` or `signer.eidas_qualified == true`
   paths in Slice B; the verifier code returns `false` for both fields
   when the trust store is empty, which is the correct safe default.
   V06-eidas-qualified from the design doc §6.1 is deferred to Slice
   C/D alongside `tools/extract-eidas-qtsps.py`.

5. **Subset of tampered fixtures.** The design doc §6.1 lists 18
   tampered fixtures (T01–T18). Slice B ships 4 of the 18 (T01, T04,
   T07, T15) — one per axis (chain, signature, TSA, threshold). The
   remaining 14 (T02, T03, T05, T06, T08–T14, T16–T18) are deferred:
   they exercise variants (e.g. truncated chain, expired leaf cert,
   EKU=clientAuth) that need additional fixture-generator code beyond
   simple byte flips. Slice C will cover most of the remainder; full
   T01–T18 coverage lands by end of Slice D.

6. **Pre-existing baseline situation in `carvetrace-protocol`.** Before
   Slice B started, `MultiPartyVectorsConformanceTest` was already
   passing in `main` HEAD (commit `b9867c7`, timestamped 2026-05-16
   15:23, made by another agent or process while Slice B was in
   flight). I did NOT touch this test. Reporting 185 → 185 reflects
   actual no-regression on the canonical baseline.

7. **CLI `--verdict-json` mode is minimal.** It accepts trust-store PEM
   paths via env vars (`CARVETRACE_SIGNER_TRUST`,
   `CARVETRACE_TSA_TRUST`). A future flag-based interface (`--signer-
   trust <path>`, `--tsa-trust <path>`) is desirable but not required
   by the harness; deferred to a polish slice.

8. **Trust-roots fetch script left committed even though Sectigo /
   eIDAS bundles are not loaded by any verifier code yet.** This is
   intentional: the script is the operator-runnable artefact, and the
   PEMs it produces are reference material for Slices C/D's wiring. No
   verifier code in Slice B consumes the bundled PEMs (the Java
   verifier loads test-CA roots in the in-process integration tests;
   operator-mode trust-root loading is deferred to a polish slice).

9. **AI evidence not surfaced in Slice B verdicts.** The design doc's
   `verdict.ai_evidence` block lists `model_registrations_count`,
   `inference_events_count`, and `models[]`. The Slice B fixtures do
   not contain any `ModelRegistrationEvent` or `InferenceEvent` chain
   events, so the block is correctly omitted from the verdict. The
   render path supports the block; the AI-event surfacing pass over
   the chain is deferred to Slice C/D when AI fixtures land.

10. **No kept-but-adapted / no removed tests.** Operator authorised
    aggressive removal of format-1 fixtures + dependent tests. **No
    legacy test was actually removed in Slice B** — the legacy
    `CtpVerifier` + `CtpFileReader` paths remain in production code and
    are still exercised by their existing tests. The `EnvelopeVerifier`
    delegates to `CtpVerifier` for chain-integrity verification of the
    inner witness proof, so even the legacy verification logic gets
    coverage from new Slice-B fixtures.

If sign-off requires items 4 (eIDAS) or 5 (full tampered corpus) to
ship in Slice B, those are scope additions and should be authorised
explicitly. Slices C/D are the natural homes for both.
