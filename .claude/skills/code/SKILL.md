---
name: code
description: Code skill
---

# /code — Execution Gate

Run independent agents with the following scopes:

1. Code Agent - codes the planned change, including fixtures and tests, and updates the implementation notes. It edits no model class and no binding.
2. Professor Agent - when the plan changes a model class or a binding: writes that change after the spec sentences it cites and the code it probes exist. This is the only agent that edits model classes and bindings. Code then reviews the probe mechanics.

If any FAIL → work is NOT done.

## MANDATORY: Delegation handshake
Every agent here is delegated per CLAUDE.md "Negotiation", Delegation: it gets the goal and the
agreed Fixed and Firm items verbatim, answers them before work, reports each Flex variation, and
stops without choosing when it would touch a Firm or Fixed item. The top-level session checks the
result against the positions table and the files before `/verify`.

## MANDATORY: 
The coding agent follows its instructions in code.md exactly. The professor agent follows its instructions in professor.md exactly.
