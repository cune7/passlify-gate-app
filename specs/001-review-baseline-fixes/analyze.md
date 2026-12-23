# Analysis (speckit-analyze) — 001-review-baseline-fixes

Cross-artifact check of spec.md / plan.md / tasks.md against the constitution. **No CRITICAL issue.**

| ID | Category | Severity | Finding | Resolution |
|----|----------|----------|---------|------------|
| A1 | Coverage | — | Every fixed CR maps to ≥1 task with a named failing-first test, except CR-72/81 (camera) and CR-84 (CI), which say why. | ok |
| A2 | Constitution VI | MEDIUM | CR-74 (manifest write holds SQLite's writer while scans write on the main thread) stays open. | Owner decision, recorded in the product spec with the options. |
| A3 | Constitution V-a / V | MEDIUM | CR-82, CR-83 are rule-vs-code conflicts. | Exception wording proposed in the product spec; not applied (owner amends the constitution). |
| A4 | Constitution VII | MEDIUM | CR-73: round 1 wrongly claimed the code matched `DESIGN_SYSTEM.md`. | Corrected in round 2 (RV2-F13): distinct triple haptic implemented; colour is owner question Q-036. |
| A8 | Constitution III/V | HIGH (round 2) | CR-13's "throw instead of wipe" left callers unready: cold start fell to the code screen and stores could clear or lose unsynced admissions. | RV2-F01–F05/F12: blocking storage-unavailable state, explicit start clean, load-before-clear rules (plan.md *Round 2*). |
| A5 | Scope | LOW | CR-79's `ScanGate.reset()` half has no observable effect. | Not reproduced; no change (plan.md *Clarifications*). |
| A6 | Contract | — | No DTO, endpoint or schema change; Room schema stays v2. | ok |
| A7 | Premise | LOW | CR-84 assumes the contract test self-skips; it fails loudly instead. | Fix adds an explicit exclusion switch. |
