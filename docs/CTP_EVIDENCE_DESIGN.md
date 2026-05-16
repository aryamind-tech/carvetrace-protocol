# CTP Evidence Design — `format_version = 2`

**Status**: design-locked for CARVETRACE.EVIDENCE.UPGRADE Slice A.
Implementation lands in Slices B (Java) → C (Python) → D (WASM).

This document is the **byte-identity contract** between the three verifiers
(Java, Python, Rust→WASM). Anything not specified here is a defect; anything
specified here is non-negotiable across implementations.

---

## 1. Envelope structure

The `.ctp` file frame is unchanged:

```
[4 bytes magic "CTP1"] [CBOR header] [Protobuf payload]
```

The Protobuf payload is now a `CtpEnvelope` message
(`carvetrace-protocol/src/main/proto/ctp_envelope.proto`,
package `com.carvetrace.proto.envelope`, Java
`com.carvetrace.protocol.envelope.proto.CtpEnvelope`).

`format_version = 2` envelopes wrap the existing `CtpWitnessProof` as
opaque bytes in the `chain` field. The legacy `CtpWitnessProof.proof_signature`
field is **deprecated** for `format_version = 2`: signatures move up to the
envelope level via `repeated Signature signatures = 4`.

### Migration semantics

| Producer emits | Verifier reads `chain` field as | Notes |
|---|---|---|
| format 1 (legacy `CtpWitnessProof` directly) | the entire Protobuf payload IS the witness proof | Backwards-compat path; verifiers detect by absence of the envelope frame markers. |
| format 2 (`CtpEnvelope`) | `CtpWitnessProof` deserialised from `envelope.chain` bytes | New canonical path. Producers using Slice B+ producer flow emit only format 2. |

Slice A does **not** ship producer/verifier code. The above is a contract,
implemented in B–D.

---

## 2. Canonical preimage rules

These are the load-bearing definitions for cross-impl byte-identity.

### 2.1 Chain hashing (UNCHANGED from format 1)

The canonical preimage covered by `CtpWitnessProof.proof_signature` (format 1)
and by every `Signature.signature_value` in `CtpEnvelope.signatures`
(format 2) is the **byte-identical** preimage defined in §3.3 of the
CarveTrace technical specification. Format 2 does NOT introduce a new
canonical preimage; it adds an outer signature scope over the same bytes.

Specifically, for format 2:

```
preimage_for_signature = envelope.chain
```

i.e. the raw, opaque `chain` bytes the envelope carries. No re-serialisation,
no field re-ordering. Verifiers SHA-256 these bytes directly and verify
each `Signature.signature_value` against the corresponding signer's public
key over the SHA-256 digest.

### 2.2 TSA messageImprint

```
tsa_messageImprint = sha256(serialise(
  envelope_without_tsa_token_and_trust_model
))
```

where `envelope_without_tsa_token_and_trust_model` is a `CtpEnvelope`
identical to the actual envelope except `tsa_token = ""` (empty bytes)
and `trust_model = TrustModel()` (default-constructed, all-empty strings).

This rule lets the producer:
1. Sign `chain` to populate `signatures`
2. Serialise the partial envelope (without TSA, without trust model)
3. Submit the hash to the TSA
4. Receive the token and populate `tsa_token`
5. Optionally populate `trust_model`
6. Finalise the envelope serialisation

…without re-signing. Verifiers reverse this: clear `tsa_token` and
`trust_model`, re-serialise, hash, compare to the token's `messageImprint`.

**Protobuf serialisation determinism**: implementations MUST use the
proto3 canonical serialisation (fields in tag-number order, no unknown
fields, no extensions). Java: `CodedOutputStream.useDeterministicSerialization()`.
Python: `SerializeToString(deterministic=True)`. Rust prost: `Message::encode_to_vec()`
is deterministic by tag order; verify with the cross-impl fixture in Slice C.

---

## 3. Verdict JSON schema

The verdict JSON is the cross-impl byte-identity surface. Every implementation
emits **byte-identical JSON** for the same input fixture. This is enforced
by the Slice C+ cross-impl harness.

### 3.1 Schema (cible)

```json
{
  "verdict": "VERIFIED" | "FAILED" | "WARNINGS",
  "checks": {
    "chain_integrity": "PASS" | "FAIL" | "SKIP",
    "merkle_inclusion": "PASS" | "FAIL" | "SKIP",
    "schema_references": "PASS" | "FAIL" | "SKIP",
    "signatures_valid": "PASS" | "FAIL" | "SKIP",
    "x509_chain_valid": "PASS" | "FAIL" | "SKIP",
    "tsa_valid": "PASS" | "FAIL" | "SKIP"
  },
  "tsa": {
    "present": true | false,
    "verified": true | false,
    "timestamp_utc": "2026-05-12T14:32:18Z",
    "authority_subject": "CN=DigiCert Timestamp 2024,O=DigiCert Inc,C=US",
    "qualified_eidas": true | false
  },
  "signer": {
    "leaf_subject_dn": "CN=Aryamind SARL,O=Aryamind,L=Casablanca,C=MA",
    "chain_valid": true | false,
    "chain_trust_anchor": "CN=GlobalSign Root CA,O=GlobalSign nv-sa,C=BE",
    "eidas_qualified": true | false
  },
  "multi_party": {
    "signers_present": ["producer", "auditor"],
    "signers_count": 2,
    "threshold_required": 2,
    "threshold_met": true,
    "required_roles_present": true
  },
  "ai_evidence": {
    "model_registrations_count": 1,
    "inference_events_count": 142,
    "models": [
      {
        "model_id": "hr-scorer-v1.2",
        "model_hash_hex": "918d0cd187a48848…",
        "framework": "huggingface",
        "registered_at_utc": "2026-04-01T09:00:00Z"
      }
    ]
  },
  "failure": {
    "check": "x509_chain_valid",
    "reason": "leaf certificate expired (notAfter < now)",
    "attribution": "CtpEnvelope.signer_chain.certs_der[0]"
  }
}
```

**Note on `ai_evidence` for `.ctp`-envelope-only verification**: the `.ctp`
envelope carries chain anchor hashes + Merkle paths but **not event
payloads** (by design — the chain commits to events via hashes, not by
storing their content). AI evidence (model registrations, inference
events) can therefore only be surfaced when the verifier has access to a
separate channel of event payloads (e.g. a CarveReport wrapper, an
operator-supplied event store, or a producer-side decoded archive that
the verifier reads alongside the `.ctp`). For witness-proof-only
verification — the only mode supported by the canonical Java / Python /
Rust verifiers in CARVETRACE.EVIDENCE.UPGRADE — the `ai_evidence` block
is **omitted** entirely from the verdict JSON. Implementations MUST emit
no `"ai_evidence"` key (not even `"ai_evidence": {…all-zeros…}`) in this
mode. Operators that need the AI surfacing should compose the verifier
with a payload-source-aware wrapper that populates the block separately
and pretty-prints the merged JSON for the UI.

### 3.2 Field semantics

| Field | Type | Notes |
|---|---|---|
| `verdict` | string | `VERIFIED` iff every check is PASS or SKIP, no WARNINGS. `WARNINGS` iff PASS-with-degraded (e.g. TSA absent when trust_model required `rfc3161-only`). `FAILED` iff any check is FAIL. |
| `checks.*` | string | `PASS` / `FAIL` / `SKIP` only. `SKIP` is reserved for checks that are not applicable (e.g. `tsa_valid: SKIP` when no `tsa_token` is present and no trust_model requires one). |
| `tsa.present` | bool | true iff `envelope.tsa_token` is non-empty. |
| `tsa.verified` | bool | true iff the token cryptographically validates AND its messageImprint matches the computed envelope hash AND the TSA cert chain validates to a trust anchor in the bundled TSA roots. |
| `tsa.timestamp_utc` | string \| omitted | RFC 3339 / ISO 8601 in UTC. See §3.3 for formatting rules. Omitted when `tsa.present == false`. |
| `tsa.authority_subject` | string \| omitted | RFC 4514 DN of the TSA signing cert's Subject. See §3.4 for DN formatting rules. Omitted when `tsa.present == false`. |
| `tsa.qualified_eidas` | bool | true iff `tsa.authority_subject` is in the bundled eIDAS QTSP set with service type `QC-for-eSeal/QC-for-eSig` AND the cert is currently active in the eIDAS Trusted List snapshot bundled with this verifier. |
| `signer.leaf_subject_dn` | string | RFC 4514 DN of `envelope.signer_chain.certs_der[0]`'s Subject. |
| `signer.chain_valid` | bool | true iff `signer_chain` chains to a trust anchor in the bundled Mozilla CA or eIDAS QTSP store, AND every cert is currently valid (notBefore <= now <= notAfter) AND every EKU/KU is consistent with signing use. |
| `signer.chain_trust_anchor` | string | RFC 4514 DN of the trust anchor matched. Omitted when `signer.chain_valid == false`. |
| `signer.eidas_qualified` | bool | true iff the trust anchor matched is an eIDAS-qualified CA (per the bundled LOTL snapshot). |
| `multi_party.signers_present` | array<string> | The `Signature.signer_role` values, in envelope order (= producer first). |
| `multi_party.signers_count` | int | `len(envelope.signatures)`. |
| `multi_party.threshold_required` | int | `envelope.threshold_policy.min_signers` if present, else `1`. |
| `multi_party.threshold_met` | bool | true iff `signers_count >= threshold_required`. |
| `multi_party.required_roles_present` | bool | true iff every entry in `envelope.threshold_policy.required_roles` (default empty) appears in `signers_present`. |
| `ai_evidence.*` | (see schema) \| **omitted for .ctp-only verification** | Counts and per-model summary. `models[].model_hash_hex` is lowercase hex of `ModelRegistrationEvent.model_hash`. **Omitted entirely** from the verdict JSON when the verifier sees only a `.ctp` envelope (no event payload channel) — see the note at the end of §3.1. Populated only by composed verifiers with access to event payloads. |
| `failure` | object \| omitted | Present only when `verdict == FAILED`. Carries the FIRST failing check (defined by check evaluation order, §4). |

### 3.3 Timestamp formatting (CROSS-IMPL CRITICAL)

All `*_utc` fields format as:

```
YYYY-MM-DDTHH:MM:SSZ
```

i.e. ISO 8601 / RFC 3339, UTC zone designator `Z`, **no fractional seconds**,
**no timezone offset other than `Z`**. Source instants are floored to the
second (no rounding) — fractional-second components are truncated.

Per-implementation incantation:

| Language | Code |
|---|---|
| Java | `DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC).format(instant.truncatedTo(ChronoUnit.SECONDS))` |
| Python | `instant.replace(microsecond=0).astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")` |
| Rust   | `chrono::DateTime::<Utc>::from_timestamp(secs, 0).unwrap().format("%Y-%m-%dT%H:%M:%SZ").to_string()` |

### 3.4 DN string formatting (CROSS-IMPL CRITICAL)

All `*_subject` / `*_subject_dn` / `*_trust_anchor` fields use **RFC 4514
strict** with these normalisation rules:

1. **AttributeType in short form** when defined in RFC 4519 (CN, O, OU, L, ST, C, etc.). Long-form (e.g. `serialNumber`) when no short form is defined.
2. **AttributeType in lowercase letters** matching RFC 4519 canonical short names — `cn`, `o`, `ou`, `l`, `st`, `c`. *Implementation note*: Java's `X500Principal.getName(RFC2253)` uppercases; we normalise to lowercase post-hoc.
3. **No space around `=`** between attribute and value.
4. **No space around `,`** between RDNs.
5. **RDN ordering**: as encoded in the certificate (no reordering). This means a cert encoded as `C=MA, L=Casablanca, O=Aryamind, CN=Aryamind SARL` renders as `c=MA,l=Casablanca,o=Aryamind,cn=Aryamind SARL`.
6. **Multi-valued RDNs** joined with `+` (no spaces).
7. **Escaping**: characters `,`, `+`, `"`, `\`, `<`, `>`, `;` are backslash-escaped. Leading/trailing space and leading `#` are backslash-escaped.
8. **UTF-8**: non-ASCII characters are emitted directly UTF-8-encoded; no `\\xx` hex escaping.

Per-implementation incantation:

| Language | Approach |
|---|---|
| Java | `new X500Name(cert.getSubjectX500Principal().getEncoded()).toString(BCStyle.INSTANCE)` then apply attr-type lowercase post-pass. Alternative: implement directly from `ASN.1` parse of the Subject. |
| Python | `cert.subject.rfc4514_string()` from `cryptography`, then apply attr-type lowercase post-pass. |
| Rust   | `x509-parser` returns a `X509Name`; iterate `iter_rdn()` and emit manually following these rules. **Do not use `x509_parser::x509::X509Name::to_string`** — it doesn't match RFC 4514 strict. |

The Slice C fixture corpus includes 6 cert subjects covering each normalisation
edge case; the cross-impl harness compares verbatim.

### 3.5 JSON serialisation (CROSS-IMPL CRITICAL)

- Field order: **alphabetical at every nesting level**. Java: `Jackson` with `SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS`. Python: `json.dumps(..., sort_keys=True)`. Rust: `serde_json` with `BTreeMap` (sorts by key).
- No trailing newline.
- 2-space indentation **only when the verdict is rendered for UI** (`pretty=true`). The cross-impl harness compares the **compact** form (no whitespace).
- UTF-8 encoding. No BOM.
- `null` is **never emitted** for omitted fields; the field is absent from the JSON object.
- Booleans emit as `true` / `false`.
- Integers emit as JSON numbers; arbitrary precision not used (all relevant counts fit in i32).

---

## 4. Check evaluation order

Checks are evaluated **in this fixed order**. The first FAIL terminates
evaluation; subsequent checks are reported as `SKIP`. The `failure` block
captures the first failure.

1. `chain_integrity` — Merkle chain walks cleanly from `from_hash` to `to_hash`.
2. `merkle_inclusion` — every claimed event is included in the chain via its sibling path.
3. `schema_references` — every schema reference resolves to a hash present in `CtpWitnessProof.schemas`.
4. `signatures_valid` — every `Signature.signature_value` validates against its signer's public key over `sha256(chain)`. The producer signer's public key is `signer_chain.certs_der[0]`'s SubjectPublicKeyInfo; co-signers' keys are looked up in a (Slice B+ defined) co-signer key registry.
5. `x509_chain_valid` — `signer_chain` chains to a bundled trust anchor; every cert is in its validity window; EKU includes `digitalSignature` (id-kp-emailProtection or codeSigning are NOT acceptable for chain-signing use).
6. `tsa_valid` — `tsa_token`, when present, validates against bundled TSA roots; its messageImprint matches the computed envelope hash per §2.2. When `tsa_token` is absent AND `trust_model.tsa_authority_required` is empty or `"none"`, this check is `SKIP`.

The verdict is `FAILED` iff any check is FAIL.
The verdict is `WARNINGS` iff all checks are PASS/SKIP **and** any of:
  - `trust_model.tsa_authority_required == "qualified-eidas"` and `tsa.qualified_eidas == false`
  - `trust_model.tsa_authority_required == "rfc3161-only"` and `tsa.present == false`
  - `trust_model.x509_trust_level == "eidas-qualified"` and `signer.eidas_qualified == false`
The verdict is `VERIFIED` otherwise.

**Threshold-unmet semantics (Slice B decision)**: when `multi_party.threshold_met == false`
(i.e. `signers_count < threshold_required`) OR when a required role from
`threshold_policy.required_roles` is missing from `multi_party.signers_present`, the verifier
treats this as a `signatures_valid` **FAIL** with attribution
`CtpEnvelope.threshold_policy.min_signers` or
`CtpEnvelope.threshold_policy.required_roles` respectively. This is a hard FAILED verdict, not
a WARNINGS — a proof that does not satisfy its declared signer policy is not "verified with
caveats", it is materially incomplete. The `multi_party` block remains populated in the verdict
so callers can see the gap explicitly.

---

## 5. Per-implementation library choices

These are **locked** for Slices B–D. Substitution requires re-running the
cross-impl harness and updating this document.

### 5.1 Java verifier

- **BouncyCastle**: `org.bouncycastle:bcprov-jdk18on:1.78.1`, `bcpkix-jdk18on:1.78.1`, `bctls-jdk18on:1.78.1`. Used for: RFC 3161 TimeStampToken parsing/validation, X.509 ASN.1 parsing, DN formatting.
- **java.security.cert.CertPathValidator**: built-in JCA, used for X.509 chain validation against the bundled trust store loaded as a `KeyStore`.
- **com.fasterxml.jackson.core:jackson-databind:2.17.x**: verdict JSON serialisation. `ObjectMapper` configured with `SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS` and `SerializationFeature.WRITE_ENUMS_USING_TO_STRING`.

### 5.2 Python verifier

- **asn1crypto 1.5+**: RFC 3161 token parsing (`asn1crypto.tsp.TimeStampResp`) and X.509 ASN.1 parsing.
- **oscrypto 1.3+**: cryptographic verification primitives wrapped around the OS's TLS library (avoids pulling all of `cryptography` for primitive ops). RFC 3161 token signature verification.
- **cryptography 42+**: X.509 path validation (`cryptography.x509.verification`, available since 42.0). DN formatting via `x509.Name.rfc4514_string()`.
- **stdlib `json`** with `sort_keys=True` and `separators=(",", ":")` for compact mode.

### 5.3 Rust → WASM verifier

- **rasn 0.18+** + **rasn-cms 0.18+**: RFC 3161 token parsing (TSTInfo + CMS SignedData).
- **x509-parser 0.16+**: X.509 cert parsing. **Not** for path validation — we use this for field extraction only.
- **rustls-webpki 0.102+**: X.509 path validation. Configured with a `TrustAnchor` slice loaded from the bundled CA bundle at build time via `include_bytes!`. WASM-compatible (no networking, no filesystem).
- **serde_json 1.0+**: verdict JSON serialisation. `BTreeMap<String, Value>` for deterministic key ordering.
- **chrono 0.4+ with `wasmbind` feature**: timestamp formatting.

**Bundle budget**: 800 KB hard cap (raised from 500 KB). Rough breakdown:
- existing crate code + p256/sha2/prost/ciborium: ~250 KB
- rasn + rasn-cms: ~150 KB
- x509-parser: ~80 KB
- rustls-webpki: ~100 KB
- bundled trust roots (Mozilla CA + eIDAS QTSP + TSA roots): ~150 KB
- serde_json + chrono: ~50 KB
- safety margin: ~20 KB

If the actual measured bundle exceeds 800 KB after Slice D's optimisation
pass (`wasm-opt -Oz`, dead-code elim, trust-root pruning), the operator
decides between (a) shrinking the trust store or (b) raising the cap.

---

## 6. Fixture generation strategy

**Producer-side authority**: Java is canonical. The Slice B Java producer
generates every fixture. Python and Rust consume the byte stream and
produce a verdict; the cross-impl harness compares verdicts string-for-string.

This makes the Java implementation the **reference** for any
serialisation ambiguity (e.g. `repeated Signature signatures` order; the
Java producer's emission order is the spec). Python and Rust verifiers
MUST handle that order without mutation.

### 6.1 Fixture corpus (24 total)

**Valid (6)**:
| ID | Description |
|---|---|
| V01-single-no-tsa | 1 producer signer, no TSA. trust_model empty. |
| V02-single-with-tsa | 1 producer signer, RFC 3161 token from DigiCert TSA. trust_model: `rfc3161-only`. |
| V03-multi-2-of-2 | producer + auditor (both required), threshold met. |
| V04-multi-2-of-3-met | producer + auditor + customer required, only producer + auditor present, threshold met (min_signers=2 of 3 listed roles). |
| V05-multi-2-of-3-roles-met | producer + auditor present, required_roles=[producer, auditor]. |
| V06-eidas-qualified | 1 signer, eIDAS-qualified TSA, eIDAS-qualified leaf cert. trust_model: `qualified-eidas`. |

**Tampered (18)**:
| Axis | IDs | Tampering |
|---|---|---|
| chain | T01–T03 | byte-flip in `chain` bytes; truncated chain; wrong from_hash |
| signature | T04–T06 | producer signature byte-flip; signature DER malformed; signature over wrong preimage |
| TSA | T07–T10 | missing tsa_token when trust_model requires it; tampered token bytes; expired TSA cert; messageImprint mismatch |
| cert | T11–T14 | expired leaf cert; missing intermediate; untrusted root; EKU=clientAuth (not signing-compatible) |
| threshold | T15–T17 | min_signers=3 but only 2 signers; required_roles=[regulator] absent; co-signer sig invalid |
| AI | T18 | InferenceEvent.model_id_ref doesn't match any ModelRegistrationEvent |

Each fixture is a single `.ctp` file. Each is paired with a `.expected.json`
containing the byte-identical verdict JSON. The cross-impl harness diffs
each verifier's output against `.expected.json`.

### 6.2 Harness location

`carvetrace-verify/cross-impl/harness.py` (new), run by all three verifiers'
CI jobs. The harness is Python — pure orchestration; it invokes:
- `java -jar verify.jar fixture.ctp --json` for Java
- `python -m carvetrace_verify fixture.ctp --json` for Python
- `node tests/conformance/wasm-harness.js fixture.ctp` for Rust/WASM

…and compares each stdout to `fixture.expected.json`. Any byte mismatch
fails the harness.

---

## 7. Trust roots — repository `carvetrace-trust-roots`

A separate GitHub repo at `aryamind-tech/carvetrace-trust-roots`, structured:

```
carvetrace-trust-roots/
├── README.md
├── VERSION                                  # ISO date of this snapshot
├── mozilla-ca-bundle.pem                    # populated in Slice B+
├── eidas-qtsps.pem                          # populated in Slice B+
└── tsa-roots/
    ├── digicert.pem
    ├── sectigo.pem
    ├── globalsign.pem
    ├── universign.pem                       # eIDAS qualified (FR)
    ├── infocert.pem                         # eIDAS qualified (IT)
    └── swisssign.pem
```

### 7.1 Consumption model

Each verifier pins a specific commit / release of the trust-roots repo and
consumes it at **build time**:

| Verifier | Mechanism |
|---|---|
| Java   | Git submodule under `carvetrace-verify/trust-roots/`, copied to `src/main/resources/trust/` at `process-resources` phase. Loaded at runtime via `ClassLoader.getResourceAsStream`. |
| Python | Released as a `.tar.gz` attached to a `carvetrace-trust-roots` GitHub release. Python verifier downloads at build-time via its `pyproject.toml`'s build-script or, in the simplest case, vendored under `src/carvetrace_verify/_trust/` and loaded with `importlib.resources`. |
| Rust   | Git submodule under `carvetrace-verify-wasm/trust-roots/`. Each PEM bundle is `include_bytes!`'d into the binary at compile time. WASM-friendly: no runtime FS, no network. |

### 7.2 Refresh policy

- The trust-roots repo cuts a new release **whenever any bundle changes**.
- Verifiers do **not** auto-bump. Each verifier's release pins the commit hash.
- Customers may fork the repo and substitute their own bundles for private CA scenarios.
- The verifier release notes include a "Trust roots: vX.Y.Z" line so downstream auditors can reproduce.

### 7.3 Slice A deliverable

Slice A creates the **repo + README only**. No PEM content. The bundles
are populated in Slice B when the Java producer + verifier need them for
the first concrete fixture.

---

## 8. Divergence registry (cross-impl gotchas)

Things that have bitten previous cross-impl efforts. Every implementation
MUST address each item; the cross-impl harness in Slice C tests for them.

1. **ECDSA signature DER encoding**: BouncyCastle emits canonical DER (no
   leading-zero padding beyond minimal); some Python paths emit non-minimal.
   Rule: all signatures stored in `signature_value` MUST be canonical DER.
   Verifiers reject non-canonical.
2. **X.509 Subject DN attribute ordering**: as encoded in the certificate
   (per §3.4). No re-sorting.
3. **TSA token genTime resolution**: RFC 3161 allows fractional seconds.
   We floor to whole seconds in the verdict per §3.3. The on-token
   precision is not normative.
4. **eIDAS LOTL "qualified" semantics**: a TSA is `qualified_eidas == true`
   iff the bundled LOTL snapshot lists its CA with service-type
   `http://uri.etsi.org/TrstSvc/Svctype/TSA/QTST` AND a currently-active
   service status. The LOTL refresh date is in `carvetrace-trust-roots/VERSION`.
5. **Empty repeated fields**: an absent `threshold_policy` vs. one with
   `min_signers=0` and `required_roles=[]` MUST be treated differently.
   Absent => exactly 1 signer required. Present with min_signers=0 =>
   defect (verifier rejects with FAIL on signatures_valid attribution
   `CtpEnvelope.threshold_policy.min_signers must be >= 1`).
6. **UTF-8 in DN strings**: don't normalise via NFKC. Bytes-as-encoded.
7. **`map<string,string>` JSON ordering**: `InferenceEvent.context` is a
   `map<string,string>` in Protobuf. When emitted in the verdict (not part
   of Slice A's verdict schema but may surface in verbose modes later),
   map entries serialise sorted by key.

---

## 9. Slice ownership

| Slice | Scope | Owner artefacts |
|---|---|---|
| **A (this slice)** | Proto + design doc + trust-roots repo init | this doc; `ctp_envelope.proto`; `evidence_ai.proto`; `carvetrace-trust-roots/README.md` |
| B | Java producer + Java verifier + 8 fixtures | `carvetrace-sdk-java-pro`'s `MultiPartyProducerInvoker`; `carvetrace-verify`'s `EnvelopeVerifier`; trust-roots populated |
| C | Python verifier | `carvetrace-verify-python`; cross-impl harness; 24 fixtures |
| D | Rust/WASM verifier | `carvetrace-verify-wasm`'s `EnvelopeVerifier`; UI rewire; bundle budget |
| E | Docs + samples + ship | `what-carvetrace-proves.md`; `evidence-format.md`; `ai-events-guide.md`; samples; ship report |

---

## 10. Anti-patterns (re-stated from work order)

- Do **not** implement RFC 3161 / X.509 from scratch. Use the libraries in §5.
- Do **not** hardcode trust roots in source — always under `resources/` or `include_bytes!`.
- Do **not** issue network calls from the WASM verifier. The CSP forbids it, and the test in `tests/web/no-network.test.js` asserts it.
- Do **not** change the canonical preimage of chain hashing — see §2.1.
- Do **not** silently scope-creep. Slice boundaries are contractual.
