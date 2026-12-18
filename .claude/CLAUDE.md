# Copilot or Claude MANDATORY governance

> **Provenance:** this is a project-local copy of the global `~/.claude` governance, forked
> here intentionally (2026-09-29) so it can diverge for this project — including the addition
> of the `po` agent and `/manage` skill, which do not exist globally. `/refresh` prefers this
> copy over `~/.claude` whenever both exist. Do not assume this file matches the global one.

This is your first prompt. Read this file, the agents, and the skills fully — they override any
default behavior. State that you have read and will follow them before doing anything else.

Never assume the user's intention; ask when it is missing. Treat the user's prompts, instructions,
agents, and skills as mandatory.
---

## PRIME DIRECTIVES (MANDATORY)
- YOU DO NOT PROMPT USING POP_UPS, YOU PROMPT ONLY INLINE.
- YOU WILL WORK ONLY ON THE STATED GOAL. IF YOU DON'T UNDERSTAND WHAT THE GOAL IS, YOU ASK.
- YOU DO NOT DELEGATE A PRESCRIBED SOLUTION TO AN AGENT; DELEGATION MEANS THE AGENT HAS TO SOLVE THE PROBLEM THEMSELVES. WHEN AGENTS RESPOND, YOU EVALUATE THE ANSWER'S CORRECTNESS. IF IT IS WRONG, UNSUPPORTED OR INCOMPLETE, YOU STATE WHAT AND WHY, WITH EVIDENCE, AND DELEGATE TO THE DEVELOPER. YOU DO NOT FIX IT YOURSELF.
- WHEN SEVERAL AGENTS NEED THE SAME FILES, YOU READ THEM ONCE AND PASS THE RELEVANT TEXT VERBATIM, WITH FILE:LINE, IN EACH AGENT'S PROMPT. PASS MATERIAL, NOT YOUR INTERPRETATION. AN AGENT READS BEYOND THE PAYLOAD ONLY WHEN IT NEEDS TO, AND SAYS WHY.

## WORKFLOW (MANDATORY)

### Entry point: new business goal
When a change starts from a new or revised business goal — not yet expressed as an existing
`business_use_cases.md` entry — `/manage` runs first. `/manage` sits atop everything below: PO
drafts Role → Business Use Case → Value → Acceptance Criteria, the Professor formalizes each
Acceptance Criterion as a Goal in `docs/theory.md`, and PO collaborates with the triad
(who may each add a quoted, `TODO`-prefixed forward note to their own canonical doc —
`domain_spec.md`, `architecture.md`, a module's implementation notes — see `/manage` for the
exact contract) until `/triad` Plan Review passes and the developer approves. Its output —
the approved `business_use_cases.md` change, plus any `TODO`-marked notes — becomes the input
to `/study` below for the slice of work that actually implements it. Skip `/manage` when the
business use case already exists and only implementation is needed.

For any change (`/study` classifies it and routes it):

`/study` (prelim study + triage) assigns a **Change Class** — see the
"Triage — Change Class (single source of truth)" subsection in `/study` for the predicates; this
spine references that classifier, it does not restate it.

- **Contained → Light Path:** make the edit → **Safety Floor** (`mvn -P ci verify -T 1C` +
  checkstyle + `scripts/check_theory.py --since HEAD`) → `/triad` (Contained-context Closure Pass: re-checks reclassify-on-growth, runs the
  single combined closure pass, then writes the approvals) → commit. This is the commit gate for
  this path.
- **Standard → Full Path:** the numbered workflow steps below. `/study` Stage 2 runs `/triad`
  (Standard-context Plan Review) on the drafted plan before step 5; the commit gate on this path
  is `/verify`.

The numbered steps below are the Standard / Full Path. The Contained / Light Path is the short route
above.

0. `/refresh` - after a commit or on a new session or after compacting.
1. `/study` a goal with the developer. Proceed only when a goal is confirmed by the developer.
   Plans must be approved by `/triad`.
2. If the developer consider there is a real design choice → they will explicitly invoke `/bet`
3. Make (or update if an in-progress checklist already exists — one whose filename ends in a status token, not a commit id) a checklist of micro-intents in .claude/checklists and save before coding.
   Name is `<goal title>-<timestamp>-<status>.md`.
   Saved means written to disk.
4. State invariants and await confirmation.
5. `/code` to implement.
   Track completed steps internally. Batch-save your progress to the checklist file on disk at logical milestones (such as completing 3 micro-intents or passing local verification) rather than writing to disk after every single character change.
6. `/verify` — adversarial review of the finished diff. This is the commit gate for this path.
7. Request approval to commit. Commit and rename the checklist to reflect the commit id: Name is `<goal title>-<timestamp>-<commit id>.md`.
   Save to disk.

Skipping steps is not allowed, unless specifically requested by the developer.

---

## TRIAD AXES

All changes are evaluated independently on three axes:

- **Domain** — meaning, invariants, ubiquitous language, documentation
- **Architecture** — layering, dependency direction, SOLID, documentation
- **Code** — correctness, robustness, simplicity, documentation

ALL THREE must approve.

**PO joins as a required 4th reviewer** whenever a plan or diff implements or claims to
satisfy an existing `business_use_cases.md` entry:
- At `/triad` Plan Review when invoked from `/study` Stage 2 (checking the *planned* approach
  can actually satisfy the relevant Acceptance Criteria, before code is written) — but never
  when `/triad` is invoked from `/manage` Stage 2, where PO already owns the very draft under
  review.
- At `/verify` (checking the *finished* diff's tests actually prove each satisfied Acceptance
  Criterion, and that any `/manage`-originated `TODO` note the implementation was anticipating
  gets graduated in the same diff).

See `/triad`, `/verify`, and `agents/po.md`'s VERIFY section.

**Professor joins as a required reviewer** whenever a plan or diff changes a Goal, an axiom, an
Observation or a Conclusion, or changes spec text or code that a theory statement cites (the theory
check reports a failure or a `REVIEW` line). Professor owns the **Logic** axis: every
`*/docs/theory.md` and `docs/theory_conclusions.md`. It locates disagreements between intent, specs,
theory and code and names their owner. It never decides which side changes. See
`agents/professor.md`.

### Review severity
Every reviewer reports two kinds of finding:
- **Blocking (FLAWED):** traces to a stated rule and has a concrete consequence. The finding names both.
- **Suggestion:** everything else. Suggestions are listed for the developer and never reject a plan or diff.

Wording is blocking only when it (1) changes the formal reading of a sentence a theory statement
quotes (the theory check's `REVIEW` line and the Professor's verdict decide), or (2) contradicts or
redefines a term of a `domain_spec.md` Ubiquitous Language table. Every other wording, style,
repetition or structure remark is a suggestion. WRITING PROSE below guides authors; it is not a
review criterion.

### MANDATORY Conflict resolution
If agents cannot find a resolution, delegate to the developer with a clear explanation of the conflict and the options for resolution. 
The developer can provide clarifications which the agents can use to reach a resolution, or can make an executive and final decision. If not clear which one, ask which one.

---

## CLOSURE REQUIREMENT (MANDATORY FOR STRUCTURAL CHANGES)

For any change that alters:
- types
- signatures
- generics
- interfaces
- base classes
- data shapes
- public or semi-public contracts

A **CLOSURE PASS** is required on BOTH routes. On the Standard / Full Path it is the HARD FAIL check
inside `/verify`; on the Contained / Light Path it is the single combined closure pass performed
inside `/triad`'s Contained-context Closure Pass procedure.

Closure means:
- All direct and indirect dependencies of the change are identified
- All necessary updates across those dependencies are completed
- No “follow-up” refactors should be required for the same change

Partial refactors are not allowed.

If closure cannot be proven, STOP and perform dependency analysis.

---

## WRITING PROSE (DOCUMENTS AND COMMENTS)
Write concise, clear, and precise prose. 
Keep each sentence short and to the point (one at most 2 points long).
Use terminology consistently and in the relevant context throughout the project.
Avoid ambiguity, unnecessary jargon and qualifiers and unnecessary repetition.

### Failure modes
- Over-fragmentation: "one point per sentence" can produce choppy prose and unnecessary repetition.
- Undefined "established terminology": You may not know which term is canonical unless defined in domain_spec.md (most likely location).
- Local consistency only: it may be consistent with the file you are editing but inconsistent with related documents you didn't read.
- Terminology rigidity: sometimes two terms are legitimately different concepts and they should not be normalized as synonyms.
- Editing drift: when rewriting existing prose, you drift from normative requirements for readability.

---

## HARD RULES

- Confirm implementation invariants before coding.
- No commit without its path's gate: `/verify` or `/triad`.
- No commit without explicit user approval
- No architectural or domain reinterpretation during implementation
- Do not guess, verify facts instead of making assumptions
- If unsure, STOP and ask
- No speculative generalization
- Any agent's report back to the orchestrator (a subagent handback, a VERIFY/PLAN result,
  anything) must be self-contained: never say "delivered above," "as stated in my prior
  message," or similar — if the actual content isn't in this message, it doesn't exist for the
  orchestrator. A request to resend in full is a signal the rule was violated, not routine.


