# v0.9 P2F Acceptance Tests — Canonical Contract Containment

- V09-P2F-001: authority scanner rejects direct construction of both legacy MarketDecision and CanonicalDecisionSnapshot outside :engine:market.
- V09-P2F-002: MarketDecisionAuthor and CanonicalSnapshotAuthor remain inaccessible from non-Market production paths.
- V09-P2F-003: legacy MarketDecision production consumers are frozen to the explicit pre-parity allowlist.
- V09-P2F-004: MarketDecision is explicitly deprecated as a legacy bridge and must not gain new consumers.
- V09-P2F-005: CanonicalDecisionSnapshot constructor and CanonicalSnapshotAuthor remain internal to :engine:market.
- V09-P2F-006: no new production MarketDecision consumers exist outside the frozen allowlist.

## Scope note

P2F is containment, not migration. Alert and Portfolio continue using the existing legacy bridge until exact RC1 parity and canonical runtime wiring are verified. This phase does not alter Market scoring, setup status, execution eligibility, Portfolio policy or Alert semantics.
