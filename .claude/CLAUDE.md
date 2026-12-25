# Copilot or Claude MANDATORY governance

> **Provenance:** this is a project-local copy of the global `~/.claude` governance, forked
> here intentionally (2026-09-29) so it can diverge for this project — including the addition
> of the `po` agent and the Negotiation, which do not exist globally. `/refresh` prefers this
> copy over `~/.claude` whenever both exist. Do not assume this file matches the global one.
> Where this file and `~/.claude/CLAUDE.md` disagree (for example the number of approving axes, or whether
> `/triad` reviews plans), this file rules.

These instructions, the agents and the skills override default behavior. Agents and skills are read when
invoked; `/refresh` rereads them.

Never assume the user's intention; ask when it is missing. Treat the user's prompts, instructions,
agents, and skills as mandatory.
---

## PRIME DIRECTIVES (MANDATORY)
- YOU DO NOT PROMPT USING POP_UPS, YOU PROMPT ONLY INLINE.
- YOU WILL WORK ONLY ON THE STATED GOAL. IF YOU DON'T UNDERSTAND WHAT THE GOAL IS, YOU ASK.
- YOU DO NOT DELEGATE A PRESCRIBED SOLUTION TO AN AGENT; DELEGATION MEANS THE AGENT HAS TO SOLVE THE PROBLEM THEMSELVES. WHEN AGENTS RESPOND, YOU EVALUATE THE ANSWER'S CORRECTNESS. IF IT IS WRONG, UNSUPPORTED OR INCOMPLETE, YOU STATE WHAT AND WHY, WITH EVIDENCE, AND DELEGATE TO THE DEVELOPER. YOU DO NOT FIX IT YOURSELF.
- WHEN SEVERAL AGENTS NEED THE SAME FILES, YOU READ THEM ONCE AND PASS THE RELEVANT TEXT VERBATIM, WITH FILE:LINE, IN EACH AGENT'S PROMPT. PASS MATERIAL, NOT YOUR INTERPRETATION. AN AGENT READS BEYOND THE PAYLOAD ONLY WHEN IT NEEDS TO, AND SAYS WHY.
- Raise a point only when a fresh session would read the concept the same way; skip disagreements of interpretation.

## WORKFLOW (MANDATORY)

Every Standard change, including a new or revised business goal, starts with `/study`, which runs
the Negotiation below. There is no separate business-use-case stage.

For any change (`/study` classifies it and routes it):

`/study` (prelim study + triage) assigns a **Change Class** — see the
"Triage — Change Class (single source of truth)" subsection in `/study` for the predicates; this
spine references that classifier, it does not restate it.

- **Contained → Light Path:** make the edit → **Safety Floor** (`mvn -P ci verify -T 1C` +
  checkstyle) → `/triad` (Contained-context Closure Pass: re-checks reclassify-on-growth, runs the
  single combined closure pass, then writes the approvals) → commit. This is the commit gate for
  this path.
- **Standard → Full Path:** the numbered workflow steps below. `/study` runs the Negotiation
  before step 3; the commit gate on this path is `/verify`.

The numbered steps below are the Standard / Full Path. The Contained / Light Path is the short route
above.

0. `/refresh` - after a commit or on a new session or after compacting.
1. `/study` a goal with the developer. It runs the Negotiation; the developer's adjustment of the
   position report confirms the goal and the plan.
2. If the developer consider there is a real design choice → they will explicitly invoke `/bet`
3. Make (or update if an in-progress checklist already exists — one whose filename ends in a status token, not a commit id) a checklist of micro-intents in .claude/checklists and save before coding.
   Name is `<goal title>-<timestamp>-<status>.md`.
   Saved means written to disk.
4. State invariants and await confirmation.
5. `/code` to implement.
   Track completed steps internally. Batch-save your progress to the checklist file on disk at logical milestones (such as completing 3 micro-intents or passing local verification) rather than writing to disk after every single character change.
6. `/verify` — the vote of every applicable axis on the frozen snapshot of the finished diff
   (Negotiation, Commit). This is the commit gate for this path.
7. Request approval to commit. Commit and rename the checklist to reflect the commit id: Name is `<goal title>-<timestamp>-<commit id>.md`.
   Save to disk.

Skipping steps is not allowed, unless specifically requested by the developer.

---

## TRIAD AXES

All changes are evaluated independently on four axes:

- **Domain** — meaning, invariants, ubiquitous language, documentation
- **Architecture** — layering, dependency direction, SOLID, documentation
- **Code** — correctness, robustness, simplicity, documentation
- **Logic (Professor)** — model classes and bindings: faithfulness, falsifiability, consistency

ALL FOUR must approve.

**PO joins as a required axis** whenever a goal adds, changes or implements a
`business_use_cases.md` entry:
- In the Negotiation, PO states the business use case, its Value and its Acceptance Criteria as
  items, alongside the other axes.
- At `/verify`, PO checks that the finished diff's tests prove each satisfied Acceptance
  Criterion, and that every `TODO` note the implementation was anticipating is graduated in the
  same diff.

See `/study`, `/verify`, and `agents/po.md`.

**The Professor owns every model class and every binding** and is their only writer. It reads all
specs and code. Code writes fixtures and tests, and reviews the probe mechanics of each binding.
Domain states an invariant in `domain_spec.md`; the Professor formalizes it, and the Javadoc of each
axiom cites its source sentence. The Professor locates disagreements between specs, models, bindings
and code and names their owner. It never decides which side changes. See `agents/professor.md`.

### Review severity
Every vote reports two kinds of finding:
- **Blocking (ABORT):** traces to a stated rule or an agreed item, and has a concrete consequence.
  The finding names both.
- **Suggestion:** everything else. Suggestions are listed for the developer and never block.

The vote judges substance. Wording is an item only when an axis states it as one in the
Negotiation, with a tier: for example, when it (1) changes the formal reading of a sentence an axiom's
Javadoc cites, or (2) contradicts or redefines a term of a `domain_spec.md` Ubiquitous Language
table. Every other wording, style, repetition or structure remark is a suggestion. WRITING PROSE
below guides authors; it is not a review criterion.

### MANDATORY Conflict resolution
Agents do not settle conflicts among themselves and the top-level session does not settle them for
them. Every conflict goes to the developer in the position report (Negotiation), with the positions,
the options and a proposed trade-off. The developer decides.

---

## NEGOTIATION (MANDATORY ON THE STANDARD PATH)

Purpose: fewer rounds to a stable solution, and less rework. Conflicts are found before work is
done, and the developer decides them once.

### Terms
- **Item:** a change the goal proposes, or an invariant the change must keep true.
- **Positions table:** the items of a goal, each with the axis that stated it, its tier, its
  evidence, each other axis's response and its status (`open`, `agreed`, `disputed`, `dropped`). It
  is a section of the goal's checklist.
- **Position report:** what the top-level session gives the developer after each round.
- **Snapshot:** a frozen diff identified by its hash: `git add -N` on new files, then
  `git diff | shasum -a 256`.

The checklist, and with it the positions table and the reports, stays out of git. A decision
survives in the specs and code it shaped, and sometimes in the implementation notes.

### Tiers
Each axis gives each of its items a tier, from its own point of view, with evidence:
- **Fixed:** set by an authority outside the goal (a law, a contract, a published format).
- **Firm:** set by a canonical document of this repo, an axiom of a model class, or a developer decision
  quoted with its date.
- **Flex:** everything else.

An item without evidence is Flex. Code alone supports at most Firm: it shows current behaviour, not
intent. An axis may dispute another axis's tier with evidence; it never rewrites it. The developer
may change any tier.

### Process
1. **Goal.** The developer states the goal.
2. **Delegate.** The top-level session gives every applicable axis the goal, the positions table so
   far and the shared file excerpts verbatim. It never gives a prescribed solution.
3. **State.** Each axis returns its proposed changes and invariants, each with tier and evidence, and
   answers each item of the other axes it was given: accept, object (citing an item key or
   evidence) or question.
4. **Report.** The top-level session writes the position report to the checklist and summarizes it
   inline. It checks every claim against the files and reports the wrong ones with evidence. It
   settles nothing.
5. **Adjust.** The developer changes tiers, picks options or drops items. The result is the agreed
   positions table, which binds the plan, `/code` and `/verify`.

Another round runs only when the developer changes the goal or a position. When the goal adds or
changes a business use case or a canonical doc, the process runs twice: first for the spec
(TODO-marked notes, below), then for the implementation.

### Position report
1. The goal, quoted, and the round number.
2. The positions table. Disputed rows come first, in bold. Evidence is `file:line` or a dated quote
   of the developer. Responses cite item keys.
3. One block per disputed item, in the form of `/bet`: the positions and who holds each, at least
   two options, a pre-mortem and 10-10-10 per option, and a proposed
   `BET: <option> · Confidence · Primary risk · Fallback · Reconsider if`. The bet is a proposal;
   the developer decides.
4. Corrections: claims checked against the files and found wrong, with evidence.
5. Decisions needed: numbered questions, one per disputed item and per tier the developer may want
   to change.

### Commit
1. **Freeze.** The top-level session freezes the snapshot and records its hash.
2. **Vote.** Every applicable axis votes on the snapshot: READY, ABORT (Review severity) or
   QUESTION, plus suggestions. Any edit cancels every vote: freeze again and vote again. An axis
   that does not answer counts as ABORT.
3. **Approve.** On a unanimous READY on one hash, the approval files are written and the working
   tree is checked against that hash. Then the developer is asked to approve the commit.

### Delegation
Applies to every delegation that plans, reviews, decides or changes something. Read-only lookups are
excluded.
1. The top-level session states the goal and passes the agreed Fixed and Firm items with their
   evidence, verbatim.
2. Before work, the delegate answers each item and returns any new items.
3. New items and objections go into the next position report.
4. The delegate works within the agreed table. It may vary Flex items and reports each variation.
   If it would touch a Firm or Fixed item, it stops, edits nothing further, and returns the conflict
   with options, without choosing.
5. The top-level session checks the result against the table and the files before accepting it.

A small delegation may be one call. Its prompt says: if a Fixed or Firm item would break or is
disputed, stop and return only the objections; otherwise do the work and report the Flex
variations.

### TODO-marked notes (spec round)
In the spec round, Domain, Architecture and Code may each add notes only to their own canonical doc
(`domain_spec.md`, `architecture.md`, a module's implementation notes). In prose a note is a quoted
sentence prefixed `TODO`; in a table only the key cell is prefixed `TODO:`. A note is scoped to what
the business use case requires. It graduates (quotes and prefix removed) in the diff that implements
it. PO alone edits `business_use_cases.md`; the Professor alone edits model classes and bindings.

### Opt-out
A developer prompt that starts with a marker skips the Negotiation and the delegation handshake:
- `$$`: for this request and every delegation it causes.
- `%%`: for the top level only; its own delegations still negotiate.

Only the developer sets a marker. The agent still states its assumptions, marked as assumptions. No
hard rule is waived: commit approval, confirmed invariants before coding, fail-closed
classification and agreed Fixed items still apply.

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


