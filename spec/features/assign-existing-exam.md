# Mock Assign an Existing Exam

## Goal

Show and prototype the assignment flow for an approved saved exam from `/exams` without persisting assignments.

## Acceptance criteria

1. The saved exam list shows a `Giao bài` action beside each approved exam.
2. The dialog lets the teacher select multiple classes for one exam and records that selection in temporary page state.
3. The teacher can configure Exam or Practice mode, an optional due date, and one rubric choice in the dialog.
4. Exam mode requires a positive duration and offers optional tab monitoring and camera controls. Practice hides those controls and does not require duration.
5. After mock assignment, the saved exam row shows the number of classes selected and allows assignment to additional classes.
6. The UI clearly says the action is a mock and does not save to the server or make the exam visible to students. Reloading the page clears mock assignment state.

## Scope notes

- No assignment API or database migration is included.
- The rubric choices use the existing UI labels only. Rubric persistence and criteria are deferred until the backend rubric ticket.
- Mode, duration, monitoring, and deadline values are held in temporary frontend state only.
