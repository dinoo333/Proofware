---
name: bet
description: Bet skill
---
# /bet — Strategic Decision Protocol

Use /bet when there is a **real fork** in approach.

---

## PROCEDURE

1. State the decision clearly.
2. Enumerate at least two viable alternatives.
3. Consult the triad:
   - Domain: meaning & invariants
   - Architecture: structure & boundaries
   - Code: implementability & risk
   - Professor: consistency, falsifiability and faithfulness of the touched axioms and bindings
   - PO: business intent, when the decision touches a business use case
4. Run a pre-mortem for each alternative.
5. Apply 10-10-10 (10 minutes / 10 months / 10 years).
6. Place the bet:

BET: <chosen option>  
Confidence: <percent>  
Primary risk: <failure mode>  
Fallback: <alternative>  
Reconsider if: <observable trigger>

---

## WHEN TO USE

- When invoked by developer.
