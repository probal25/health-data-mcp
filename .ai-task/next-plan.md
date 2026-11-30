# Next Plan: Milestone 6, Synthetic Data

**Status: draft summary. Not approved.** First confirm that the owner has accepted milestone 5. Then refine this, show it to the owner and wait for approval.

## Objective

A repeatable, realistic and clearly synthetic dataset.

## Done when

It loads cleanly, covers pending, ongoing, empty and boundary cases, and contains no real data.

## Scope

| Include | Exclude |
|---|---|
| Data generator or seed set, run as `healthdata_loader` | MCP (milestone 7) |
| Reference data first, then clinical data (OQ-20) | Real patient data in any form |
| Checks for rules the database does not enforce | Schema changes, unless a need is shown |

## Design points to watch

- Admission writes need `READ COMMITTED`; a stay and its admission belong in one transaction.
- Explicit IDs do not advance identity sequences.
- The loader cannot delete or truncate (OQ-35), so decide how a reload works.
- Validate ICD-10-CM and LOINC codes against official sources. Do not invent RxNorm codes.
- Check clinical event times are plausible for their encounter, and flags agree with reference ranges (sections 5.3 and 6.3).
- Control `dose_unit`, `route` and `frequency` values.
- No `ACTIVE` order should be past its end date.
- MRNs match `^SYN-[0-9]{6}$` (OQ-33); names are obviously fake.
- Include awkward cases: more than 100 records for one patient, a patient with none, textual and corrected results, a discharge as `DECEASED`.

## Questions to settle in the plan

| Question | Suggestion |
|---|---|
| Fixed SQL seed or generator? | Generator with a fixed random seed |
| Where does it live and how is it run? | A separate profile or script, never in the default application run |
| How large? | Small by default, with a larger option for query plan checks |
| OQ-35: reload | Recreate the local database volume; grant the loader no `DELETE` |
