# Feedback 1

From @nickkmm after the job escalated.

PRs #39 (issue #17) and #40 (issue #18) have been merged into develop. Bring this branch up to date with origin/develop and resolve the merge conflicts: in AGENTS.md keep every bullet (Cases, Kafka and Session events); in src/main/java/com/monedasegura/decision/customer/SessionEventResponse.java, which develop already added for the case detail, keep a single class that serves both the case detail and POST /session-events without changing the JSON either endpoint returns. Make no other changes. Run the checks, push, and update build.md.
