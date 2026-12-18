---
name: code
description: Code skill
---

# /code — Execution Gate

Run independent agents with the following scopes:

1. Code Agent - codes the planned change and updates the implementation notes. This is the only agent that modifies code.
2. Professor Agent - when the plan changes a Goal, an axiom, an Observation or a Conclusion, or spec text or code a theory statement cites: after the spec and code edits exist, updates the theory files (axioms whose spec origins changed, Observations of new code, re-derivation of impacted Conclusions) until `scripts/check_theory.py --since HEAD` passes. This is the only agent that modifies theory files.

If any FAIL → work is NOT done.

## MANDATORY: Delegation handshake
Every agent here is delegated per CLAUDE.md "Negotiation", Delegation: it gets the goal and the
agreed Fixed and Firm items verbatim, answers them before work, reports each Flex variation, and
stops without choosing when it would touch a Firm or Fixed item. The top-level session checks the
result against the positions table and the files before `/verify`.

## MANDATORY: 
The coding agent follows its instructions in code.md exactly. The professor agent follows its instructions in professor.md exactly.
