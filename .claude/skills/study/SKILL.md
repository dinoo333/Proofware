---
name: study
description: Study skill
---

# Study Code (/study)
Load understanding of specific code into context so subsequent work is grounded in actual code.
Study is comprehension, not review. It produces understanding, not approval.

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

### Stage 1
1. Once goal is confirmed, enter PLAN mode and stay until the developer says /code.
2. **Execute a single, consolidated file assembly:** Use the appropriate tools (Read/Grep) to gather the target code snippets into a single shared payload.
3. Run three axis summaries in parallel by delegating to the domain, architecture, and code agents. Pass the assembled shared code payload directly to each agent to eliminate redundant, triplicated file-read operations. Each agent reads the payload independently and produces its PLAN output per its agent definition. No agent modifies code.
   When the change touches a Goal, an axiom, an Observation or a Conclusion, or spec text or code a theory statement cites, also run the professor agent on the same payload. Its PLAN output is the proof-gap analysis: Goal verdicts, candidate assumption sets with their owning spec doc, and the Conclusions to re-derive.
4. Aggregate the agent outputs into a single briefing with open questions.

### Stage 2
5. When the plan is drafted, execute `/triad` to validate it. If `/triad` rejects the plan, state the multi-axis conflicts clearly and request developer resolution. If `/triad` accepts and clears the plan, proceed directly to Step 6 to satisfy the Governance Step 1 validation gate.
6. When correct and verified by `/triad`, return the plan to the developer for final structural review and explicit approval before any execution.
7. When the plan is approved, exit this skill. The CLAUDE.md workflow continues sequentially to the checklist phase in Governance Step 3.



## MANDATORY Rules - to follow exactly.
- Does NOT modify code.
- Do not speculate about code not read.
- Agents run in PLAN mode only — no ACT.
- Plan mode is held after the briefing until the developer confirms state /code
- There is no automatic replaning. Developer must replan if necessary.