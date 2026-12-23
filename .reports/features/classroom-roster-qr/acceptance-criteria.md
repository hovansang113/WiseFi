# Acceptance criteria

1. Given a teacher opens a class they own, when they select **Thông tin lớp**, then they see class metadata and join code with a copy button.
2. Given a teacher selects **Tạo QR**, then the API generates the QR and the page displays it. Loading class details does not generate QR data.
2. Given students have joined, when the teacher opens the tab, then each student shows name, email, and join date.
3. Given a class has no students, when the teacher opens the tab, then an empty state appears.
4. Given a new class is created, when creation succeeds, then its join code and QR are available in class details.
5. Given a legacy class has no recoverable plaintext code, when its teacher opens class details, then a new code is generated and the old code is invalidated. Its QR is generated only after selecting **Tạo QR**.
6. Given a non-teacher or non-owning teacher requests class details, then roster and invite information remain inaccessible.
7. Given a teacher opens the create-class form, then rubric and submission-rule fields are absent and server defaults are applied.
8. Given a teacher loads the dashboard, then student totals and submission ratios are absent from the dashboard API and overview; roster information remains on class details.
