# Feedback 2

From @nickkmm after the job escalated.

PR #37 (POST /transactions) was merged into develop. PR #36 now conflicts with develop in src/main/java/com/monedasegura/decision/model/ModelVersionRepository.java (both branches added methods). Merge origin/develop into this branch (do not rebase or force-push), keep the methods from both sides, make sure everything still compiles and ./mvnw -B verify passes with the tests from both PRs, push, and update build.md.
