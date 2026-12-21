---
name: refresh
description: Refresh skill
---

# /refresh

## MANDATORY refresh process
Reload and restate, preferring the project's own `.claude/` copy over `~/.claude/` when both
exist for the current working directory (the project copy is the one actually in effect and
may have diverged intentionally — never silently fall back to the global copy without saying
so):
- `.claude/CLAUDE.md` (project) if present, else `~/.claude/CLAUDE.md` or
  `~/.copilot/copilot-instructions.md` - read fully and ensure all mandatory processes and
  rules are followed.
- Agents (`.claude/agents/*.md` project, else `~/.claude/agents/*.md`) - read fully and
  ensure all mandatory processes and structures are followed.
- Skills (`.claude/skills/*/SKILL.md` project, else `~/.claude/skills/*/SKILL.md`) - read
  fully and ensure all mandatory processes and rules are followed.

### MANDATORY Closure
- Did you read the entire file set above? If not STOP and read fully.
- Are all mandatory processes, rules and structures confirmed? If not STOP and confirm.

### Failure modes
- after refresh, you are tempted to write your own prompts instead of delegating to agents and skills → STOP and ensure closure.

### End with:
“Refresh complete; governance loaded.”
Then list the invariants that bind the next step: the workflow path, the commit gates and who owns what.

