# CampusCare implementation notes

## Changes in this revision

- Replaced the generic building mark beside the CampusCare sign-in wordmark with the GSSS Institute of Engineering and Technology for Women emblem. The image is loaded from the verified AWS-hosted GSSSIETW logo asset; the original logo colours and aspect ratio are preserved.
- Added optional Block / Building and Room / Lab Number inputs to the Administrative grievance section. These are submitted under separate request parameter names and copied into the existing `collegeBlock` and `roomNo` fields to avoid duplicate form-binding names with the Hostel and College sections.
- Added server-side length validation for existing block, room and classroom/lab fields. Existing database fields are reused; no duplicate location columns or data-destructive migrations are needed.
- Updated Department Admin and Hostel Admin complaint cards to show a stored classroom/lab value when a room number is not present. The Super Admin institution queue now shows available student location data and USN while keeping anonymous personal/location details withheld in that overview.
- Added persistent administrator activity records in `grievance_admin_actions`, including the authenticated administrator's name, role, department, event type, timestamp, old/new values and remarks. Priority changes, status/remarks updates, verification hand-offs, reviewer changes/notes and evidence uploads are logged after the relevant grievance save succeeds.
- Added a Super Admin `Admin Actions Taken` column and a newest-first activity-history dialog. Existing status and priority audit records are included as legacy history where the actor can be identified as an administrator. Student-originated status changes are not presented as administrator actions.

## Database

The application defaults to `spring.jpa.hibernate.ddl-auto=update`, which creates the new audit table on startup. The additive SQL definition is also provided at:

`src/main/resources/db/migrations/20261215_add_grievance_admin_actions.sql`

If the deployment overrides `JPA_DDL_AUTO` to `none` or `validate`, apply this SQL migration before starting the updated application. It creates only the new audit table and does not delete or rewrite grievances.

## Branding image status

The verified GSSS emblem is referenced from:

`https://d1.awsstatic.com/GSSSIETW-LOGO.b93adca713f1e1c08522b0a2086ac38ac84683b4.png`

A clean, verified photograph of the main academic building was not present in the supplied archive and could not be verified in the public GSSS image assets inspected for this change. The existing neutral placeholder is intentionally retained instead of substituting a hostel image, unrelated campus photograph, or generated building. When the institution supplies an approved photo, place it at:

`src/main/resources/static/images/campus/gsss-main-building.jpg`

## Existing workflow boundary

This project has no individual Department Admin assignment/reassignment workflow for ordinary grievances. The activity history records the administrator operations that the current application actually supports; it does not invent assignment events. The existing rule that keeps Administrative grievances out of the Super Admin ordinary institution queue is unchanged.

## Verification performed

- Parsed the updated HTML templates and checked all inline JavaScript with Node.js syntax checking.
- Parsed `pom.xml` as XML.
- Ran a JDK parser pass over the changed Java sources; no Java syntax-pattern diagnostics were reported. A complete compile was not possible because external project dependencies were not available in the container.
- Maven tests could not be run: the project Maven wrapper attempted to download Maven 3.9.16 from Maven Central, but the download failed in this environment. No live MySQL database was available for end-to-end persistence testing.
