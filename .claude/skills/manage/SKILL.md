---
name: manage
description: Manage skill
---

# /manage — Business Use Case Authoring (Business-Level)

Use `/manage` when a new business goal needs its business use case(s) and acceptance
criteria written or revised, before any system/architecture/domain/implementation work
begins. It sits **atop** the existing CLAUDE.md workflow: its output — an approved
`business_use_cases.md` change, plus any `TODO`-marked forward notes the triad inserted into
their own canonical docs — becomes the *input* to `/study` for the change that actually
implements it.

`/manage` is to `business_use_cases.md` what `/study` + `/code` are to production code: PLAN,
adversarial review, ACT — except ACT here is scoped to one document (PO's) plus narrow,
explicitly-marked forward notes in the triad's own docs. No code is ever touched.

---

## MANDATORY Procedure
- No steps are to be missed or not followed exactly.
- PO owns `business_use_cases.md` and is the only one who edits it, per `agents/po.md`.
- Domain, Architecture, and Code may each edit **only their own** canonical doc
  (`domain_spec.md`, `architecture.md`, a module's implementation-notes doc respectively) —
  never `business_use_cases.md`, never another axis's doc, never code — and only as a quoted,
  `TODO`-prefixed insertion (see TODO-MARKED CROSS-DOC EDITS below). This is the sanctioned
  exception to "does NOT modify code" from `/study`: it is documentation, still not code, and
  still fenced to exactly one doc per agent.
- The Professor edits only `docs/theory.md`, and under `/manage` only its Goals section and the
  business-signature symbols those Goals need (per `agents/professor.md` MANAGE). Goals are not
  `TODO`-marked: each quotes an Acceptance Criterion of the same draft.
- Classify the change first (see Triage below) — determine this yourself, inline, no agent
  dispatch needed. **Trivial → Light Path.** **Substantive, or any uncertainty → the numbered
  Stage 1/Stage 2 procedure below** (fail-closed, same philosophy as `/study`'s Change Class).

---

## Triage — Change Class (Trivial | Substantive)

A change is **Trivial** ONLY IF it passes EVERY predicate below. Any failure OR any
uncertainty → **Substantive** (fail-closed).

- **T1 No structural change:** no Business Use Case, Role, or Acceptance Criterion is added or
  removed — wording/clarity edits to *existing* text only.
- **T2 No scope change:** no Value statement's promised scope broadens or narrows.
- **T3 No new citation:** no new "System use cases:" link is added (verifying a *new*
  citation's accuracy against `architecture.md` is exactly the kind of check that needs a full
  round — this project has already found two real citation-accuracy defects that a Trivial
  pass would have missed).
- **T4 No cross-doc need:** achieving the edit requires no TODO-marked insertion into
  `domain_spec.md`, `architecture.md`, or any module doc. If any triad member would need to
  touch their own doc, that's Substantive by construction.
- **T5 No cross-file terminology change:** no rename or wording change that alters meaning
  across more than one file, or that changes what an existing cross-reference points to.

Fixtures:
- A) Fixing a typo in a Value statement → **Trivial**.
- B) Rewording an AC bullet's phrasing with its Given/When/Then substance provably unchanged
  → **Trivial**.
- C) Adding a new Acceptance Criterion bullet → **Substantive** (T1).
- D) Renaming a term that's cross-referenced in more than one file (e.g. this project's
  "entry" → "aspect" rename, which touched `business_use_cases.md`, `architecture.md`, and
  `domain_spec.md`) → **Substantive** (T5).
- E) Reordering existing bullets where order is precedence-sensitive (e.g. this project's
  merge-all/declaration-order composition rule) → **Substantive** (uncertainty about T2 —
  order can be scope-bearing; fail closed).

---

## Light Path (Trivial changes)

1. PO makes the edit directly in `business_use_cases.md` — no Stage 1 draft-and-circulate
   cycle, no triad shaping rounds.
2. Run a single combined closure pass: dispatch Domain, Architecture, and Code together
   against the actual diff (not the pre-edit plan) to (a) reclassify-on-growth — re-check the
   Trivial predicates against what was *actually* written, since an edit can grow past Trivial
   while being made — and (b) confirm no citation, meaning, or cross-file consistency issue
   was introduced. This is narrower and cheaper than a full COLLABORATE/VERIFY round: it is
   not shaping the content, only confirming the edit is what it claims to be. When the edited
   text is quoted by a Goal `.origin`, the Professor updates the anchor and joins this pass to
   confirm the Goal's meaning is unchanged.
3. If reclassification fails (the edit grew past Trivial), STOP — do not commit. Report to the
   developer that this must route through the full Stage 1/Stage 2 procedure instead, and
   restart there with the current draft.
4. If still Trivial and all agents in the pass (three, or four when the Professor joined) return VERIFIED,
   the orchestrating session commits directly.
   No separate Stage 2 gate, no separate developer re-approval beyond the original request —
   same discipline as `/study`'s Contained → Light Path.

---

### Stage 1 — Draft (Substantive changes)
1. Confirm the business goal with the developer (PO's Context Maturity Verification, per
   `agents/po.md`). Proceed only once confirmed.
2. PO drafts the Role -> Business Use Case -> Value -> Acceptance Criteria, business-level
   only, per its own PLAN rules. The Professor then formalizes each Acceptance Criterion as a
   Goal and each Value clause as a claim (or marks it INEXPRESSIBLE / UNSOURCED), per its MANAGE
   section.
3. Assemble a single shared payload (the draft and its Goals, plus relevant excerpts of
   `business_use_cases.md`, `architecture.md`, `domain_spec.md`, and any module doc that
   looks relevant) and pass it to Domain, Architecture, and Code in parallel for their
   COLLABORATE-mode input (their own agent definitions, PLAN mode) — concerns, AC wording
   fixes, or a proposed TODO-marked insertion into their own doc.
4. PO reconciles the round: adopts fixes, pushes back on scope creep or implementation
   leakage, approves each Goal's faithfulness to its Acceptance Criterion (the Professor
   revises the Goals to match), and for any real Domain/Architecture/Code vs. PO-intent conflict, escalates to
   the developer per CLAUDE.md's MANDATORY Conflict Resolution rule rather than resolving it
   unilaterally.
5. Do not repeat steps 3-4 on your own. If any triad concern is still unresolved after the
   round, state each one with its resolution options and ask the developer. Run another round
   only on the developer's direction. Proceed to Stage 2 once every concern is resolved or
   recorded as a named, non-silent open dependency, and PO's own Closure Responsibility check
   passes.

### Stage 2 — Gate
6. Run `/triad` Plan Review (Standard context) against the drafted business use case(s) —
   same procedure as when `/study` invokes it: Domain, Architecture, and Code each run their
   own VERIFY behavior against the draft text. ALL THREE must return VERIFIED. If any returns
   FLAWED or UNCERTAIN, do not proceed: state the conflicts and request developer
   resolution. Return to Stage 1 step 3 only on the developer's direction.
7. When `/triad` returns unanimous VERIFIED, return the plan to the developer for final
   review and explicit approval.
8. On approval, the orchestrating session (not any individual agent — agents edit files, they
   do not run git themselves) commits `business_use_cases.md` together with its Goals in
   `docs/theory.md` and any TODO-marked doc edits approved as part of this same round
   (`domain_spec.md`, `architecture.md`, module implementation-notes docs), in one commit. The
   theory check (`scripts/check_theory.py --since HEAD`) must pass first. Exit `/manage`. The CLAUDE.md workflow continues
   normally from its own step 1 (`/study`) for whatever slice of implementation comes next —
   `/study` will `/refresh`-load these updated docs as current ground truth, TODO markers
   included.

---

## TODO-MARKED CROSS-DOC EDITS (mandatory shape)

When Domain, Architecture, or Code determines that achieving a business use case requires
something new in their own canonical doc — a Ubiquitous Language term, a new alternate
system-use-case scenario, an implementation note flagging a needed extension point — they
may insert it directly into their own doc, under these constraints:

- In running prose, the insertion is a direct quote, wrapped in quotation marks, prefixed
  literally with `TODO`. Example: `"TODO: alternate scenario — configured behavior is invoked
  as part of making the call, in addition to the call's own forwarding logic."` This is not
  decorative: it marks the sentence as moved ahead of the acceptance tests and implementation
  that would normally justify writing it as settled fact.
- In a table row (e.g. a Ubiquitous Language table), quoting every cell is illegible —
  instead, prefix only the first/key cell (e.g. the Term) with `TODO:` and leave the other
  cells as plain text; the row-level `TODO:` marks the whole row provisional without breaking
  the table's readability.
- Scoped narrowly to what the business use case actually requires — no speculative
  over-authoring beyond that. PO (Closure Responsibility) checks this before the round
  closes.
- Never touches another axis's doc, `business_use_cases.md`, or any code.
- Survives `/triad` Plan Review like the rest of the draft — if Domain/Architecture/Code
  finds the TODO insertion itself flawed (wrong term, wrong scenario, wrong invariant),
  that's a normal VERIFY finding, handled the same as any other.
- **Graduation**: once the acceptance tests these TODOs anticipated actually exist and the
  real implementation lands (through the normal `/study` -> `/code` -> `/verify` flow for
  that slice), the owning axis removes the `TODO` prefix and quote marks as part of that
  change's own diff — the sentence becomes ordinary, settled documentation. `/verify`'s HARD
  FAIL closure check should treat a still-quoted `TODO` sentence whose corresponding code has
  landed as a closure gap: the doc note was never graduated.

---

## MANDATORY Rules — to follow exactly
- PO is the only agent that edits `business_use_cases.md`, ever, under `/manage`, on either
  path.
- Domain/Architecture/Code edit only their own single canonical doc, only via a quoted,
  `TODO`-prefixed insertion, never code, on either path.
- The Professor edits only the Goals section of `docs/theory.md` and the business-signature
  symbols those Goals need, on either path.
- No code is modified under `/manage`, by any agent, under any circumstance, on either path.
- Triage (Trivial vs. Substantive) happens first and is fail-closed — any predicate failure or
  uncertainty routes to the Substantive path, never the Light Path.
- **Substantive path:** Plan mode is held after Stage 1 completes until `/triad` (Stage 2)
  returns unanimous VERIFIED and the developer explicitly approves — same discipline as
  `/study`. There is no automatic replanning. If `/triad` rejects, state the conflicts and request
  developer resolution; return to Stage 1 step 3 only on their direction. If the developer
  redirects mid-flight, PO restates assumptions and Stage 1 resumes from there.
- **Light Path:** the combined closure pass (Domain + Architecture + Code together) is this
  path's own gate — no separate Stage 2, no separate developer re-approval beyond the request
  that triggered the edit. If reclassify-on-growth fails, stop and re-route to the Substantive
  path; do not commit a change that grew past Trivial through the Light Path's cheaper gate.
- Skipping steps is not allowed, unless specifically requested by the developer.
