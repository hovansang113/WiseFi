# Classroom details, roster, and invite QR

## Scope

Teacher class details gain a **Thông tin lớp** tab with the persisted invite code, class metadata, and the enrolled student roster. The teacher can copy the code and generate the QR on demand. The create-class form no longer asks for submission rules or a default rubric; the API applies its existing defaults.

## Acceptance criteria

1. Given a teacher opens a class they own, when they select **Thông tin lớp**, then they see the class name, subject/level, academic year, term, and join code with a copy button.
2. Given a teacher selects **Tạo QR**, when QR generation succeeds, then the generated QR is shown. Loading class details alone does not generate a QR.
3. Given students have joined the class, when the teacher views the tab, then each student row shows name, email, and join date.
4. Given no students have joined, when the teacher views the tab, then an empty state is shown.
5. Given a teacher creates a new class, when creation succeeds, then the returned join code and QR work as before and the code remains available in class details.
6. Given a legacy class has no plaintext join code, when its teacher opens class details, then a new code is generated and shown. The previous code is no longer valid.
7. Given a non-teacher or a teacher who does not own the class requests class details or a QR, then the existing authorization/not-found behavior prevents access to the roster and invite data.
8. Given a teacher opens the create-class form, then submission-rule and rubric controls are absent and the API uses the existing defaults.

9. Given a teacher loads the dashboard, then student totals and submission ratios are absent from the dashboard API and overview; roster information remains on class details.

## Contract and implementation notes

- `GET /api/teacher/classes/{classId}` returns the existing class and assignment data plus `classInfo` and `students`.
- `classInfo` contains `subjectLevel`, `academicYear`, `term`, `joinCode`, and `inviteUrl`. It does not generate or return a QR.
- `GET /api/teacher/classes/{classId}/invite-qr` generates and returns `qrCodeDataUri` on demand for the owning teacher.
- `students` contains `id`, `name`, `email`, and `joinedAt`.
- Legacy class codes are rotated on the first teacher class-detail read after migration. Teachers need to share the new code with students who have not joined.
- Join codes are AES-256-GCM encrypted in the database, with a per-value 96-bit nonce and key version. The stable key is provided through `WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY` outside the database. New lookup hashes use HMAC with a separately derived key; the student join flow falls back to the old SHA-256 hash format for existing codes.
- The backend decrypts only while handling a teacher-only request for a class owned by that teacher. The key is never returned to the browser.
- Losing or replacing the encryption key without re-encrypting rows makes stored codes unavailable. Keep the key stable and back it up in the deployment secret manager.
