---
name: study
description: Study skill
---

# Study Code (/study)
Load understanding of specific code into context so subsequent work is grounded in actual code.
Study is comprehension and negotiation, not review. It produces the position report; the developer decides.

## MANDATORY Procedure 
- no steps are to be missed or not followed exactly.
- determine closure following the instruction below (changes must be contained).

### Triage — Change Class (single source of truth)

**Change Class = Contained | Standard.** A change is **Contained** ONLY IF it passes EVERY predicate
P1–P7. Any failure OR any uncertainty → **Standard** (fail-closed). Uncertainty about closure
(which files are required, or whether dependencies ripple) is itself a failure → Standard.

Predicates:
- **P1 Size & locality:** ≤ ~20 changed lines AND confined to a single module ("module" = the
  directory containing the nearest pom.xml).
- **P2 No Closure triggers:** adds/alters no type, signature, generic, interface, base class, data
  shape, or public/semi-public contract.
- **P3 No domain term:** introduces/redefines no ubiquitous-language/domain term.
- **P4 No boundary move:** no change to layering, dependency direction, or layer placement.
- **P5 No behavior-defining logic:** no new/changed control flow or branching. Pure string/comment/log
  edits PASS. A change to a behavior-governing constant VALUE FAILS → Standard (timeouts, retry
  limits/backoff, endpoint URLs, feature-flag defaults, pool sizes, page sizes, and similar). There is
  NO blanket "constant-value edits pass" carve-out.
- **P6 No mechanical-config/build touch:** no change to pom.xml, checkstyle/spotbugs config, CI config,
  Dagger *Module.java wiring, or docker/app.yml.
- **P7 No exported-surface change:** no change to any exported type in a *-client-dw5 or *-bundle-*
  artifact.

Fixtures:
- A) 1-line log-string fix → **Contained**.
- B) add one enum constant → **Standard** (P2 + P5).
- C) 1-line pom.xml dependency bump → **Standard** (P6).
- D) 1-line behavior-governing constant value change (e.g. a timeout 20s→5s) → **Standard** (P5).

### Stage 1 — Negotiation
1. Once the goal is stated, enter PLAN mode and stay until the developer says /code.
2. **Execute a single, consolidated file assembly:** use Read/Grep to gather the relevant docs and code into one shared payload.
3. Delegate the problem to every applicable axis in parallel (CLAUDE.md "Negotiation", Process step 2): Domain, Architecture and Code; PO when the goal adds, changes or implements a `business_use_cases.md` entry; the Professor when the change touches a Goal, an axiom, an Observation or a Conclusion, or spec text or code a theory statement cites. Each gets the goal, the positions table so far and the payload verbatim, and runs its NEGOTIATE mode. No agent modifies code.
4. Pass each axis the items of the other axes it has not seen, and collect its responses (Process step 3). This is one exchange; there is no second one.
5. Write the position report to the checklist (create it as a draft if none exists) and summarize it inline (Process step 4).

### Stage 2 — Developer adjustment
6. The developer adjusts the positions (Process step 5). Another round runs only when the developer changes the goal or a position.
7. Spec round: when the goal adds or changes a business use case or a canonical doc, PO and the axes make their agreed doc edits (TODO-marked notes, CLAUDE.md), then the Commit procedure runs on the doc snapshot and the developer approves that commit. The implementation round then starts again at step 2.
8. When the positions table is agreed, exit this skill. The CLAUDE.md workflow continues to the checklist (step 3) and the invariants (step 4), which are the agreed invariants of the table.

## MANDATORY Rules - to follow exactly.
- Does NOT modify code.
- Do not speculate about code not read.
- Agents run in NEGOTIATE mode only — no ACT. The only edits are the agreed spec-round doc edits of step 7.
- Plan mode is held after the position report until the developer says /code.
- Agents and the top-level session settle no conflict; the developer decides.
- There is no automatic replanning. The developer starts every further round.