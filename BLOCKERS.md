# BLOCKERS.md — manutSosi V2

## B-001 — Exact frozen RC1 oracle identity unavailable

Status: ACTIVE / HARD BLOCKER for `OracleParityState.VERIFIED`.

Symptom:
- repository contains expected hashes and verification scaffolding;
- original frozen archive / four original decision source files are not present in the repository;
- existing issue #2 records the same blocker.

Known authoritative identity:
- archive: `manutSosi-RC1-FC2-FINAL-FROZEN.zip`
- SHA-256: `2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438`
- expected decision source hashes are documented in the repository.

What has been tried:
- repository/branch/history search;
- account-visible repository search;
- prior project artifact search;
- user later supplied an old packaged HTML project with executable RC1 browser-bundle behavior.

Evidence:
- existing P2E verifier and issue #2;
- recovered HTML is useful behavioral evidence but is not the original source identity expected by P2C/P2E.

Impact:
- existing P2B contract requires parity VERIFIED before canonical snapshot authoring;
- therefore canonical READY must remain blocked under the current gate semantics;
- the repository-owned Kotlin parity runner remains intentionally unavailable because an exact evaluator cannot be ported/claimed without authoritative oracle evidence.

Needed to unlock:
- exact frozen archive/source matching recorded hashes, or another authoritative artifact accepted by a formally versioned parity specification without weakening the existing gate.

## B-002 — No local working-tree status from available repository connector

Status: ACTIVE / PROCESS LIMITATION.

Symptom:
- private-repo tools expose files, branches, commits, PRs and CI but no local clone working-tree `git status`.

Mitigation:
- all new work is isolated on `delivery/v0.10-completion` created from exact main commit `60e5de747b141895a11549e698a2cc77894b9228`;
- no force push, branch rewrite, or destructive action.

Impact:
- cannot truthfully claim inspection of uncommitted local files outside GitHub.

Needed to unlock:
- a local workspace/clone connector exposing working-tree state, if such state must be audited.


## B-003 — Level B FINAL cannot be reached in this branch without the frozen artifact

Status: ACTIVE / EXPECTED RC1 BLOCKER.

Symptom:
- the delivery branch can complete all non-RC1 safety, integration, UI, build and documentation work;
- `scripts/verify-rc1-parity.py` correctly reports UNVERIFIED when the exact artifact is absent;
- no caller option can force VERIFIED.

Impact:
- Level A COMPLETE-EXCEPT-BLOCKED may be reached once all non-blocked CI gates pass;
- Level B FINAL is prohibited until B-001 is resolved and exact semantic parity passes.

Needed to unlock:
1. provide the exact frozen ZIP (or exact source set where archive provenance is not required by the chosen verification mode);
2. run identity verification;
3. execute a non-empty parity input corpus against the verified JS oracle;
4. port/enable the exact Kotlin evaluator;
5. run the fixed parity harness and obtain computed VERIFIED.


## Delivery verification evidence

Non-RC1 implementation candidate `d74879aa5808fb3391a3961cf5ffea3a673e2015` passed GitHub Actions run #116 (35560653769), including authority/static gates, full tests, Android lint, APK build and artifact upload.

This evidence does not resolve B-001 or B-003 and does not change `OracleParityState`. The exact RC1 parity path remains UNVERIFIED and fail-closed.
