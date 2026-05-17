# Security Policy

## Supported versions

| Version | Status |
|---|---|
| 0.3.x | Full security support |
| 0.2.x | Security-only patches until v0.4 release |
| < 0.2 | End-of-life |

## Reporting a vulnerability

Email : `security@aryamind.com`

PGP key : https://aryamind.com/security (fingerprint published there)

We acknowledge reports within 48 hours. Triage + severity assignment +
fix-by date within 7 days. Public disclosure (CVE if applicable) 30
days after the fix release.

## Scope

`carvetrace-protocol` carries the cryptographic proto schemas (signed
attestations, Merkle proofs, retention proofs, Annex IV supplements).
Schema-level vulnerabilities (e.g. a proto field semantic that breaks
the security model) are in scope ; consuming-side wiring is in scope
of the respective consumer repo.

## What we audit

See the canonical security overview at
https://github.com/aryamind-tech/carvetrace/blob/main/docs/security-overview.md
for the 5-axis internal audit methodology and current findings list.
