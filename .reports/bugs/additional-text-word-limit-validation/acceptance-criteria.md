# Acceptance criteria

1. When an exam contains one or more Essay questions, additional text uploads are checked against configured Essay word limits, including limits inferred from each Essay prompt.
2. Assignment instructions contribute task-wide limits. When multiple constraints apply, the accepted range satisfies all configured minimums and maximums.
3. If the combined minimum exceeds the combined maximum, validation rejects each otherwise valid submission with a clear configuration error instead of accepting it without checks.
4. Exams without Essay questions continue to use limits from assignment instructions when available.
