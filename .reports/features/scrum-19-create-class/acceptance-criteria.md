# SCRUM-19 — Acceptance Criteria

## Scope

Full-stack teacher class management: create classes, save class settings with Hibernate/JPA, list the signed-in teacher's classes with student counts, enforce teacher role, and show/copy a class code with its QR code.

## Acceptance criteria

### AC-1 — Create a class

**Given** an authenticated teacher and valid class settings  
**When** the teacher submits a nonblank class name of at most 100 characters  
**Then** the API creates the class owned by that teacher and returns a unique, easy-to-type join code of 6–8 characters.

Blank or overlong names are rejected with `400 Bad Request`.

### AC-2 — List teacher-owned classes

**Given** a teacher with one or more classes  
**When** the teacher opens the class list  
**Then** only classes owned by that teacher are returned, each with its student count; classes with no members have count zero.

### AC-3 — Enforce teacher role

**Given** an authenticated student account  
**When** the student calls `POST /api/classes`  
**Then** the API rejects the request with `403 Forbidden`.

### AC-4 — Show and copy share details

**Given** a class was created successfully  
**When** the success dialog is shown  
**Then** the teacher sees the class code and QR code and can copy the class code with one click.

## Non-goals

- Student join/redemption flow.
- CSV or email invitations.
- One-click copy of the invite link (copying the code satisfies AC-4).

## Edge cases and risks

- Blank or overlong class names.
- Unique code collision and retry behavior.
- Empty classes must report a student count of zero.
- Missing or invalid class settings.
- Unauthenticated and non-teacher requests.
- QR currently points to `/join?code=...`; the student route is a follow-up feature.

## Implementation order

1. Map the API contract and validate class settings.
2. Persist classes and settings through Hibernate/JPA and generate unique codes.
3. Query classes by teacher with member counts.
4. Build the teacher page, create dialog and success dialog with code/QR.
5. Verify create, list/count, and role behavior with tests.
6. Complete review and report.
