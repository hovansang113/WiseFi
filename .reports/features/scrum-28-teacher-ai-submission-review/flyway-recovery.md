# Flyway recovery for databases that ran the first Scrum-28 build

The first Scrum-28 build used migration versions V21–V23. `origin/main` later used the same versions for student AI conversations and notifications. The feature migrations now use V24–V26.

For a database that has the old Scrum-28 checksums (`V21 -766446721`, `V22 -537223398`, `V23 72402222`), do not run `flyway repair` directly. Repair would relabel the old migration records as the new upstream migrations without executing their SQL.

## Recovery

1. Take a database backup and stop app instances that may start Flyway concurrently.
2. Confirm the three history rows match the old Scrum-28 checksums:

   ```sql
   SELECT version, description, checksum, success
   FROM flyway_schema_history
   WHERE version IN ('21', '22', '23')
   ORDER BY installed_rank;
   ```

3. If and only if those rows match the checksums above, remove those history rows so Flyway can execute the current upstream V21–V23 and then Scrum-28 V24–V26:

   ```sql
   DELETE FROM flyway_schema_history
   WHERE success = 1
     AND ((version = '21' AND checksum = -766446721)
       OR (version = '22' AND checksum = -537223398)
       OR (version = '23' AND checksum = 72402222));
   ```

   Confirm exactly three rows were deleted. If fewer or more rows were affected, stop and inspect the history before starting the app.
4. Start one app instance with the rebuilt artifact. V24 uses `CREATE TABLE IF NOT EXISTS` because the old V21 may already have created the workspace tables. V25 is guarded against adding an existing writing snapshot; V26 replaces the answer-validation procedure.
5. Confirm Flyway history has one successful row each for versions 21 through 26 and verify the conversation, notification, workspace, and audit tables exist.

This procedure is only for databases carrying the listed old checksums. Databases that never ran the old Scrum-28 migrations should deploy the new artifact normally. No database repair was executed as part of this code change.
