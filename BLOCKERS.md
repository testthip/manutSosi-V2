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
- therefore canonical READY must remain blocked under the current gate semantics.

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
