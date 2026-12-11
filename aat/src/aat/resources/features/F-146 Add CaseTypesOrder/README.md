# F-146: CaseTypesOrder

This suite uses F-146 / S-146.* because F-145 is assigned to StateCategory tests
on master. Workbook identifiers and descriptions are unchanged; they are fixture
data, separate from BEFTA test GUIDs.

These scenarios test CCD-7772 using the clarified requirement: `caseTypeOrder` selects
case types with that exact value, with matches sorted by case-type name. With no
query parameter, no case-type sequence is required. The optional query parameter
accepts values from 1 to 99 inclusive; out-of-range values return HTTP 400.
This differs from the original AC01 wording about ascending numeric sorting.

| Scenario | Evidence |
| --- | --- |
| S-146.1 | HTTP 200; filter 63 returns exactly eight matches in ascending name order, each with numeric `caseTypesOrder: 63`. |
| S-146.2 | HTTP 200; legacy definition without the column returns all 10 case types, omits `caseTypesOrder`, and allows any sequence (AC02). |
| S-146.3 | HTTP 200; absent filter returns all 18 configured and unconfigured case types in any sequence. |
| S-146.4 | HTTP 200; filter 1 returns both case types with order 1, sorted by name. |
| S-146.5 | HTTP 200; filter 99 returns both case types with order 99, sorted by name. |
| S-146.6 | HTTP 200; no matching order returns the jurisdiction with an empty case-type list. |
| S-146.8 | HTTP 400; an explicitly empty filter is rejected, while an omitted filter keeps the full list. |
| S-146.9 | Smoke: import BEFTA_MASTER from the pinned shared dependency, then filter 63 and verify both matching case types in name order. |
| S-146.7 | HTTP 400; filter 100 is rejected with `caseTypeOrder must be between 1 and 99`. |

The mixed fixture contains 18 case types: eight with order 63, three with order 7,
two each with orders 1 and 99, and three with blank order values. The legacy fixture
contains 10 case types and has no CaseTypesOrder heading. Every case type includes
a state, event, field and the required layouts.

Import order, ID order and display-name order deliberately differ. S-146.1 checks
the exact eight-case sequence in name order, excluding the other 10 case types. S-146.2 and S-146.3
use EQUIVALENT/UNORDERED comparisons by ID, checking complete membership, numeric
values and omission for blank values without requiring random or unsorted output.
Their expected lists deliberately differ from fixture import order.

Scenarios S-146.1 to S-146.6 import their dedicated definition as a prerequisite.
S-146.7 and S-146.8 require no import because range validation rejects the request before
jurisdiction retrieval. The existing BEFTA loader generates `BEFTA_F145_ORDERED.xlsx` and `BEFTA_F145_LEGACY.xlsx` from the JSON
fixtures under `uk/gov/hmcts/ccd/test_definitions/valid`. Blank template rows provide
headings for required empty sheets. The fixtures do not change user profiles or ACLs.

Run against the configured Definition Store environment with the usual BEFTA
credentials and service dependencies available:

```sh
./gradlew :aat:functional -Ptags=@F-146
```

The existing Gradle task generates the functional Cucumber report. A Cucumber dry
run checks step bindings only; it does not provide evidence of HTTP execution.

S-146.9 deliberately uses the shared `ccd-test-definitions` dependency, rather than an API-local
definition. Its BEFTA_MASTER workbook is generated from that dependency's JSON. The candidate
`7.26.19_CCD-7762` retains the configured values and uses released BEFTA `9.2.12`.
The candidate dependency must be available before a clean CI agent can resolve it.

Definition Store validates optional whole-number values from 1 to 99 at the import endpoint.
BEFTA supplies test workbooks; it does not own these business rules. The fixtures keep
`CaseTypesOrder` last and present in the first record, with consistent field order, so the
released positional converter can generate them without a shared converter rewrite.

Invalid-input tests import XLSX bytes directly into Definition Store. BEFTA `9.2.12` can
truncate numeric fractions during conversion, so converting an invalid workbook first
would not test rejection of the original value. Converter precision improvements remain
separate work; Definition Store cannot recover information lost before import.
