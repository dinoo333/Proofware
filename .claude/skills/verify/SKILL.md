---
name: verify
description: Verify skill
---

# /verify — Vote on the Frozen Snapshot of the Finished Diff

Run after `/code` completes. It is the Commit procedure of CLAUDE.md "Negotiation" on the
implementation snapshot.

## MANDATORY: Freeze the snapshot

Before any agent starts:

```bash
ROOT=$(git rev-parse --show-toplevel)
git -C "$ROOT" add -N .    # new files enter the diff
mkdir -p "$ROOT/target"
git -C "$ROOT" diff > "$ROOT/target/snapshot.diff"
shasum -a 256 "$ROOT/target/snapshot.diff"
```

Record the hash in the checklist. Every agent votes on this file and this hash. Any edit after the
freeze cancels every vote: freeze again and run the vote again.

## MANDATORY: Delete Approval Files Before Review Starts

Before invoking any agent, you MUST delete any existing approval files:

```bash
ROOT=$(git rev-parse --show-toplevel)
rm -f "$ROOT/.claude/.domain-approved" \
      "$ROOT/.claude/.architecture-approved" \
      "$ROOT/.claude/.code-approved" \
      "$ROOT/.claude/.po-approved" \
      "$ROOT/.claude/.professor-approved"
```

## MANDATORY: Theory check

Run on every `/verify`, before any reviewer starts:

```bash
ROOT=$(git rev-parse --show-toplevel)
python3 "$ROOT/scripts/check_theory.py" "$ROOT" --since HEAD && python3 "$ROOT/scripts/check_theory.py" "$ROOT" --self-test
```

- Exit 1 → `/verify` returns FLAWED. The Professor fixes each failing statement ID against its current source.
  Then it re-derives every Conclusion whose `.premises`, `.delta`, `.delta_m`, `.evidence` or `.core` cites it.
- Each `REVIEW <ID>` line → the Professor re-checks the statement against its changed sentence. If its meaning
  changed, treat it as a failing ID.
- Exit 2 → usage error (git or REV unavailable); fix the invocation and rerun.
- Record the outcomes in the Professor verdict. A failure or a `REVIEW` line makes the Professor a required reviewer.

## Vote

First decide whether PO joins this round: check the diff's own commit intent, checklist, or
citations for whether it implements or claims to satisfy one or more `business_use_cases.md`
entries. If yes, PO is a required 4th reviewer, not optional.

Run all applicable independent adversarial reviews in parallel:

1. Domain Agent (selected model)
2. Architecture Agent (selected model)
3. Code Agent (selected model)
4. PO Agent — only when the diff touches an existing business use case, per its own VERIFY
   section (Adversarial Business-Intent Traceability): confirms every satisfied AC is cited by
   a real, accurate test, and that any anticipating `TODO` note is graduated in this diff.
5. Professor Agent (selected model) — when the diff touches a theory file, or changes spec text
   or code a theory statement cites, or the theory check reported a failure or a `REVIEW` line.
   Per its own VERIFY section: every touched Goal has a verdict and a conformance, no REFUTED
   conformance, no axiom without a spec origin, the theory stays consistent, impacted Conclusions
   are re-derived, and the cache follows the caching rule.

Each agent gets the snapshot path, its hash and the agreed positions table verbatim, and tries to
break the change:
- Assume invariants are violated
- Look for edge cases
- Look for silent failure paths
- Look for a departure from an agreed Firm or Fixed item

Each agent votes READY (VERIFIED) | ABORT (FLAWED) | QUESTION (UNCERTAIN), plus non-blocking
suggestions. Suggestions are reported to the developer and never block (CLAUDE.md "Review
severity"). An agent that does not answer counts as ABORT.

## HARD FAIL: Incomplete Structural Change

`/verify` MUST return FLAWED if:
- A structural change (type, signature, contract) was made
- And evidence suggests not all dependencies were updated
- Even if the code compiles or tests pass

Signals include:
- Remaining usage of old types or shapes
- Asymmetric signatures
- Follow-up fixes required after review

This is a closure failure, not a correctness issue.

## HARD FAIL: Ungraduated TODO Note

`/verify` MUST return FLAWED if the diff implements something a spec-round `TODO`-
marked note (in `architecture.md`, `domain_spec.md`, or a module doc) was anticipating, and
that note is still quoted and `TODO`-prefixed rather than graduated (quotes and prefix
stripped) as part of this same diff. A settled implementation documented by a still-provisional
note is a closure failure, same category as the structural-change check above.

## MANDATORY: Write Approval Files on Unanimous READY

After ALL agents in this round (three, plus PO and Professor when they participated) vote READY
on the same hash, re-hash the working tree's diff. If it differs from the voted hash, the votes
are cancelled. Otherwise you MUST write approval files:

```bash
ROOT=$(git rev-parse --show-toplevel)
echo "approved" > "$ROOT/.claude/.domain-approved"
echo "approved" > "$ROOT/.claude/.architecture-approved"
echo "approved" > "$ROOT/.claude/.code-approved"
# Only when PO participated this round:
echo "approved" > "$ROOT/.claude/.po-approved"
# Only when Professor participated this round:
echo "approved" > "$ROOT/.claude/.professor-approved"
```

If any agent votes ABORT or QUESTION, do NOT write approval files. Report each finding in a position
report (CLAUDE.md "Negotiation") for the developer to decide.
