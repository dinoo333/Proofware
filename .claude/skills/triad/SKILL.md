---
name: triad
description: Triad skill
---

# /triad — Plan Review (Standard) / Closure Pass (Contained)

Adversarial triple-axis review, gating either a plan or a diff depending on invocation context.

## MANDATORY: Delete Approval Files Before Verification

Before starting a /triad, you MUST delete any existing approval files. Use the
absolute project root from `git rev-parse --show-toplevel` — do NOT use relative
paths, which silently no-op if the shell CWD differs from the project root.

```bash
ROOT=$(git rev-parse --show-toplevel)
rm -f "$ROOT/.claude/.domain-approved" \
      "$ROOT/.claude/.architecture-approved" \
      "$ROOT/.claude/.code-approved" \
      "$ROOT/.claude/.professor-approved"
```

This invalidates any stale approval from a previous run, ensuring the gate cannot
be opened by old files if this run FAILs or is abandoned. This step applies in
both contexts below.

## Which procedure runs

`/triad` has two invocation contexts, distinguished by whether code has been written yet.
There is no separate "mode" to select — the invoking context determines which procedure applies.

- **Standard context** — invoked from `/study` Stage 2, or from `/manage` Stage 2, before any
  code exists. Runs **Plan Review** below. This is a plan-approval gate, not a commit gate —
  `/verify` is the Standard path's commit gate; `/manage` has no separate commit gate (the
  orchestrating session commits the approved docs directly on developer approval, per
  `/manage`).
- **Contained context** — invoked from the Light Path, after the edit has already been made.
  Runs **Closure Pass** below, against the actual diff. This IS the Contained path's commit gate.

---

## Plan Review (Standard context)

Adversarially reviews the drafted PLAN, invoked from `/study` Stage 2 or `/manage` Stage 2.

Run each agent's VERIFY behavior against the drafted plan (not a diff — nothing has been coded yet):

1. Domain Agent (selected model)
2. Architecture Agent (selected model)
3. Code Agent (selected model)
4. PO Agent — **only when invoked from `/study` Stage 2** (never from `/manage` Stage 2, where
   PO already owns the very draft under review — Domain/Architecture/Code reviewing PO's own
   draft is the whole point of that gate, PO reviewing itself is not), and **only when** the
   implementation plan is meant to satisfy one or more existing `business_use_cases.md`
   entries. Per PO's own VERIFY section: does this planned approach actually have a path to
   satisfying the relevant Acceptance Criteria, or does the plan implicitly narrow/redefine
   the business intent to fit an easier implementation? Catching this at plan time is strictly
   better than catching it at `/verify` time, after code and tests already exist built around
   the mismatch.
5. Professor Agent — **only when invoked from `/study` Stage 2** (never from `/manage` Stage 2,
   where the Professor drafted the Goals under review; PO judges their faithfulness there), and
   **only when** the plan changes a Goal, an axiom, an Observation or a Conclusion, or spec text
   or code a theory statement cites. Per its own VERIFY section, applied to the plan's proof-gap
   analysis: is each candidate assumption carried by an owning spec doc, does the theory stay
   consistent, does no axiom assume its own Goal, and are all impacted Conclusions listed?

Each returns VERIFIED | FLAWED | UNCERTAIN, per the VERIFY section of its agent definition, plus
non-blocking suggestions. Suggestions are reported to the developer and never reject the plan
(CLAUDE.md "Review severity").

ALL agents in this round (three, plus PO and Professor when they participated) must return VERIFIED for the
plan to be accepted. If any agent returns FLAWED or UNCERTAIN, the plan is rejected: state the
conflicts and request developer resolution (`/study` Stage 2 step 5, or `/manage` Stage 2 step
6, as applicable). There is no automatic replanning. Do not proceed to `/code`.

### MANDATORY: Escalation cap on repeated re-planning

Track the *theme* of each FLAWED/UNCERTAIN finding across consecutive re-plan rounds on the
same plan (not just the round count) — e.g. "no observable channel defined," "citation doesn't
support the claim." If the same theme recurs across 2 consecutive rounds (round N flags it,
you patch, round N+1 flags a variant of the same underlying gap), STOP patching.
Do not attempt a third rewrite on your own judgment. Instead, present the developer with: the
specific unresolved tension (not just "it's still flawed"), at least two concrete resolution
paths, and a recommendation if you have one — then wait for their direction. Every re-plan
round is developer-directed, from `/study` or `/manage`; this cap still applies to them.

Plan Review does not write approval files — a plan is not a commit.

---

## Closure Pass (Contained context)

Runs after the edit is made on the Light Path, against the actual diff. This is the Light Path's
commit gate: no commit happens without this procedure completing with unanimous VERIFIED.

1. **Reclassify-on-growth.** Re-run the `/study` Change Class predicates (P1–P7, see
   `study/SKILL.md`) against the real diff, not the pre-edit estimate — a change can grow past
   Contained while being written. If any predicate now fails, STOP: do not write approvals, do
   not commit. Report to the developer that the change has grown past the Light Path and must be
   routed through the Standard / Full Path (`/study` → `/triad` Plan Review → `/code` → `/verify`)
   instead.
2. **Combined closure pass.** If reclassification still passes, run one merged adversarial check
   across the agents below against the diff:
   - Domain Agent (selected model)
   - Architecture Agent (selected model)
   - Code Agent (selected model)
   - Professor Agent (selected model) — only when the Safety Floor's theory check reported a
     failure or a `REVIEW` line, or the diff touches a theory file

   Each agent applies its own VERIFY behavior (per its agent definition) plus the same HARD FAIL
   check `/verify` applies: return FLAWED if a structural change was made (type, signature,
   contract) and evidence suggests not all dependents were updated, even if the code compiles or
   tests pass. Passing P2 (No Closure triggers) during reclassification makes this check
   vacuously satisfied for a true Contained change — it is still run, not assumed, since
   reclassify-on-growth and the closure check examine different things (declared change shape vs.
   actual dependency completeness).

   Each agent returns VERIFIED | FLAWED | UNCERTAIN, plus non-blocking suggestions that never
   block the pass (CLAUDE.md "Review severity").
3. **Write approval files on unanimous VERIFIED.** If ALL agents in this pass (three, or four
   when Professor participated) return VERIFIED:

   ```bash
   ROOT=$(git rev-parse --show-toplevel)
   echo "approved" > "$ROOT/.claude/.domain-approved"
   echo "approved" > "$ROOT/.claude/.architecture-approved"
   echo "approved" > "$ROOT/.claude/.code-approved"
   # Only when Professor participated this pass:
   echo "approved" > "$ROOT/.claude/.professor-approved"
   ```

   If any agent returns FLAWED or UNCERTAIN, do NOT write approval files. Per the CLAUDE.md
   conflict-resolution rule, report the conflict and options to the developer rather than
   resolving it unilaterally.
