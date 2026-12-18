---
name: triad
description: Triad skill
---

# /triad — Closure Pass (Contained)

Adversarial review of a Contained diff by the triad, before its commit.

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

## When it runs

`/triad` runs only on the Contained / Light Path, after the edit is made, against the actual diff.
It is that path's commit gate. The Light Path does not negotiate. On the Standard path, plans are
settled by the Negotiation (CLAUDE.md) and the commit gate is `/verify`.

---

## Closure Pass (Contained context)

Runs after the edit is made on the Light Path, against the actual diff. This is the Light Path's
commit gate: no commit happens without this procedure completing with unanimous VERIFIED.

1. **Reclassify-on-growth.** Re-run the `/study` Change Class predicates (P1–P7, see
   `study/SKILL.md`) against the real diff, not the pre-edit estimate — a change can grow past
   Contained while being written. If any predicate now fails, STOP: do not write approvals, do
   not commit. Report to the developer that the change has grown past the Light Path and must be
   routed through the Standard / Full Path (`/study` → `/code` → `/verify`)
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

   If any agent returns FLAWED or UNCERTAIN, do NOT write approval files. Report the conflict and
   the options to the developer (CLAUDE.md "MANDATORY Conflict resolution").
