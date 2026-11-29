# Feedback 1

From @nickkmm after the job escalated.

PRs #37 (POST /transactions) and #36 (model registry) were merged into develop. PR #35 now conflicts with develop in two files:
- src/main/java/com/monedasegura/decision/rbac/UserRef.java (add/add): keep this branch's null-safe version of UserRef.of, and check that develop's callers of UserRef still compile and behave the same.
- AGENTS.md: keep every bullet from both sides (develop's Models and Decisions bullets, and this branch's Endpoints and Rules changes).
Merge origin/develop into this branch (do not rebase or force-push), make sure ./mvnw -B verify passes with the tests from all three PRs, push, and update build.md.
Now that POST /transactions exists on develop, also add the end-to-end test intake deferred: a newly approved rule version is applied by POST /transactions without a restart.
