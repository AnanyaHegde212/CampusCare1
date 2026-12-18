# CampusCare change log — department filtering and sign-in building image

Date: 17 December 2026

## Super Admin dashboard

- Department filter choices are derived from department values on the grievance rows rendered by Thymeleaf. An `Unassigned` choice appears only when an unassigned record exists.
- Department selection, search by grievance ID/title/student information, and All Tickets / Escalated Only are applied together as client-side filters.
- Department sorting cycles through A–Z, Z–A, and original row order. Rows within the same department preserve their original relative order; unassigned rows remain at the end for alphabetical sorting.
- Clear Filters resets search, department, ticket mode and sorting without modifying or deleting records.
- Added a visible sort-state indicator beside the Department heading and treated whitespace-only department values as unassigned.
- Existing analytics, Admin Action History, attachments, priority/status/SLA information, and escalated-row highlighting are preserved.

## Sign-in photograph

- `login.html` already points to `/images/campus/gsss-main-building.jpg`, contains meaningful alternative text, and retains its branded fallback. The existing image frame uses `object-fit: contain` to avoid excessive cropping.
- The provided Collegedunia photograph was visually inspected and matches the GSSS main academic entrance; the curved white building and GSSS institute signage are visible.
- Source and attribution details are recorded in `src/main/resources/static/images/campus/README.md`.
- Reuse permission remains unverified. The external image binary could not be downloaded into the project because network access to the host failed from this environment. The local `.jpg` asset is therefore **not included**, and the branded fallback remains until an authorized local copy is supplied.

## Validation

- Passed: Node.js syntax checks for the Super Admin inline JavaScript and `campuscare-admin.js`.
- Passed: focused client-side test harness for dynamic department population, combined filtering, search, no-results state, Clear Filters and the three-step sort cycle (9 checks).
- Not run: Maven `clean test`; Maven Wrapper download of Maven 3.9.16 failed because Maven Central was unreachable from the environment.
- Not verified: live browser rendering or login flow.
