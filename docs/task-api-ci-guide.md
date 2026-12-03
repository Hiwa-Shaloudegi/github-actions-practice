# Task API --- Continuous Integration (CI) Guide

> A practical guide to the CI pipeline for the `task-api` Spring Boot
> project.\
> This document records the setup, workflow design, SonarQube Cloud
> integration, GitHub configuration, troubleshooting, and lessons
> learned so far.

------------------------------------------------------------------------

## 1. Project Context

The project is a small Spring Boot REST API used to learn CI/CD with
GitHub Actions.

  Item                                  Value
  ------------------------------------- ---------------------------
  Project                               `task-api`
  Group ID                              `dev.hiwa`
  Java                                  21
  Build tool                            Maven Wrapper
  Framework                             Spring Boot 4.2.0
  Database during current development   H2 in-memory
  CI platform                           GitHub Actions
  Code analysis                         SonarQube Cloud
  Coverage                              JaCoCo
  Repository workflow                   Build, test, then analyze

The API currently exposes endpoints under:

``` text
/api/v1/tasks
```

Useful endpoints include:

-   `GET /api/v1/tasks`
-   `GET /api/v1/tasks/{id}`
-   `POST /api/v1/tasks`
-   `PUT /api/v1/tasks/{id}`
-   `DELETE /api/v1/tasks/{id}`
-   `GET /actuator/health`
-   `/swagger-ui/index.html`
-   `/v3/api-docs`

The exact application endpoints are project implementation details and
may evolve.

## 2. What CI Means

**Continuous Integration (CI)** is the practice of automatically
validating code changes when they are pushed or proposed for merging.

For this project, CI should answer questions such as:

1.  Can the source code compile?
2.  Do the automated tests pass?
3.  Is test coverage being measured?
4.  Does static analysis identify code-quality or security concerns?
5.  Does the SonarQube Quality Gate pass?

A successful CI run does not automatically mean that the application has
been deployed. Deployment belongs to the Continuous Delivery/Deployment
(CD) part of the pipeline.

### Current pipeline

``` text
Developer pushes code / opens a pull request
                    |
                    v
             GitHub Actions
                    |
                    v
          Checkout repository
                    |
                    v
             Set up Java 21
                    |
                    v
             Maven clean verify
              /           \
        Compile            Tests
              \           /
                    |
                    v
           JaCoCo coverage report
                    |
                    v
          SonarQube Cloud analysis
                    |
                    v
              Quality Gate
```

The current workflow has one job. Its steps run in order on the same
GitHub-hosted runner. If a step fails, later steps normally do not run.

------------------------------------------------------------------------

## 3. Repository Preparation

### 3.1 Workflow file location

GitHub Actions workflow files must be stored in:

``` text
.github/workflows/
```

For this project, the intended path is:

``` text
.github/workflows/ci.yml
```

A file named `ci.yml` at the repository root is not automatically
recognized as a workflow.

A repository can contain multiple workflow files in this directory, for
example:

``` text
.github/
└── workflows/
    ├── ci.yml
    └── release.yml
```

### 3.2 Maven Wrapper

The project uses the Maven Wrapper:

``` text
mvnw
mvnw.cmd
.mvn/wrapper/
```

Use `mvnw` in Linux-based GitHub Actions and `mvnw.cmd` in Windows
PowerShell.

PowerShell:

``` powershell
.\mvnw.cmd --version
.\mvnw.cmd clean verify
```

GitHub Actions on Ubuntu:

``` bash
./mvnw --batch-mode clean verify
```

The Wrapper is useful because contributors and CI can use the Maven
version declared by the project rather than depending on a separately
installed Maven version.

### 3.3 Make the Linux wrapper executable

On Linux, `mvnw` must have the executable bit set. Windows does not use
this permission in the same way, so a repository created or edited on
Windows may contain the wrapper with mode `100644` instead of `100755`.

From PowerShell, run:

``` powershell
git update-index --chmod=+x mvnw
git ls-files --stage mvnw
```

The expected mode is:

``` text
100755
```

Then commit and push the change:

``` powershell
git commit -m "Fix Maven wrapper executable permission"
git push
```

`git update-index --chmod=+x` updates the executable mode recorded by
Git. It is not necessary to add a recurring `chmod` step to the workflow
if the executable mode is correctly committed.

To inspect the working tree and index:

``` powershell
git status
git diff --summary
git ls-files --stage mvnw
```

If `git diff --summary` shows nothing, inspect the index mode with
`git ls-files --stage`; do not infer the mode from `git status` alone.

------------------------------------------------------------------------

## 4. Current GitHub Actions Workflow

The workflow below is the CI design used during this stage of the
project.

File: `.github/workflows/ci.yml`

``` yaml
name: Task API CI

on:
  push:
    branches: [main]
  pull_request:
    branches: [main]
  workflow_dispatch:

permissions:
  contents: read

jobs:
  build:
    name: Build, Test & SonarQube
    runs-on: ubuntu-latest

    steps:
      - name: Checkout
        uses: actions/checkout@v4
        with:
          fetch-depth: 0

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: temurin
          cache: maven

      - name: Build and Test
        run: ./mvnw --batch-mode clean verify

      - name: SonarQube Analysis
        env:
          SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
        run: >
          ./mvnw --batch-mode
          org.sonarsource.scanner.maven:sonar-maven-plugin:sonar
          -Dsonar.qualitygate.wait=true
```

> This is the workflow structure discussed and used in the learning
> project. Action versions should be reviewed and updated deliberately
> over time. For production workflows, pin third-party Actions to full
> commit SHAs and review updates.

### 4.1 `name`

``` yaml
name: Task API CI
```

The workflow's display name in the GitHub Actions tab. It does not
affect the build itself.

### 4.2 `on`: workflow triggers

``` yaml
on:
  push:
    branches: [main]
  pull_request:
    branches: [main]
  workflow_dispatch:
```

`on` defines the events that start the workflow.

  -----------------------------------------------------------------------
  Trigger                 Meaning                 Example
  ----------------------- ----------------------- -----------------------
  `push`                  A commit is pushed to a Push to `main`
                          matching branch         

  `pull_request`          A pull request          PR targeting `main`
                          targeting a matching    
                          branch is opened or     
                          updated                 

  `workflow_dispatch`     A user manually starts  Run workflow from the
                          the workflow            Actions tab
  -----------------------------------------------------------------------

The branch filter applies to the target branch for `pull_request`, and
to the pushed branch for `push`.

Because this workflow only lists `main` under `push.branches`, pushing
directly to another branch will not trigger the `push` run. A pull
request targeting `main` can still trigger the `pull_request` event.

Other useful trigger patterns for later learning:

``` yaml
on:
  push:
    tags:
      - 'v*'
```

Run when a version tag such as `v1.0.0` is pushed.

``` yaml
on:
  push:
    paths:
      - 'src/**'
      - 'pom.xml'
      - '.github/workflows/**'
```

Run only when matching paths change.

``` yaml
on:
  schedule:
    - cron: '0 2 * * 1'
```

Run on a schedule (in this example, every Monday at 02:00 UTC).

### 4.3 `permissions`: `GITHUB_TOKEN` permissions

``` yaml
permissions:
  contents: read
```

GitHub creates a `GITHUB_TOKEN` for workflow jobs. The `permissions`
section limits what that token can do in the repository.

The principle is **least privilege**: grant only the permissions
required for the task.

Common permission names:

  Permission          Typical purpose
  ------------------- ---------------------------------------------------------
  `contents`          Read or modify repository contents
  `actions`           Manage workflow runs and artifacts
  `checks`            Create or update check runs
  `pull-requests`     Read or modify pull requests
  `issues`            Read or modify issues
  `packages`          Read or publish packages, including container packages
  `security-events`   Upload security analysis results
  `deployments`       Manage deployment records
  `statuses`          Set commit statuses
  `pages`             Publish GitHub Pages
  `id-token`          Request an OIDC token for supported identity federation
  `attestations`      Create or manage artifact attestations

Permission levels are:

-   `read`: read-only access.
-   `write`: read and write access.
-   `none`: no access.

When specific permissions are declared, permissions not listed are set
to `none`. A workflow can set permissions globally, and an individual
job can further define its own permissions.

Examples:

CI that only checks source code:

``` yaml
permissions:
  contents: read
```

Publishing a package to GHCR (for a future publishing job):

``` yaml
permissions:
  contents: read
  packages: write
```

Uploading code-scanning results:

``` yaml
permissions:
  contents: read
  security-events: write
```

Do not grant `contents: write` or `packages: write` to the current
build-and-test job unless it actually needs those capabilities. A later
publishing job should receive only the additional permissions it needs.

### 4.4 `jobs`

``` yaml
jobs:
  build:
```

A workflow contains one or more jobs. The current workflow has one job
named `build`.

Jobs can run in parallel by default. Dependencies between jobs can be
expressed with `needs`, which will be useful when the workflow is split
into separate test, security, build, and publish jobs.

### 4.5 `runs-on`

``` yaml
runs-on: ubuntu-latest
```

This selects the runner environment. GitHub-hosted Ubuntu runners
provide a Linux environment with common development tools.

The project uses Ubuntu because it is a common CI environment and
because the Linux Maven Wrapper command is `./mvnw`.

### 4.6 `steps`

Steps are the individual actions or shell commands executed by a job.
They run sequentially in the order written.

A step commonly uses one of two forms:

-   `uses`: run a reusable GitHub Action.
-   `run`: execute shell commands directly on the runner.

### 4.7 Checkout

``` yaml
- name: Checkout
  uses: actions/checkout@v4
  with:
    fetch-depth: 0
```

`actions/checkout` checks out the repository source code onto the
runner. Without it, the runner would not have the project files needed
to build.

`fetch-depth: 0` fetches the full Git history rather than only a shallow
checkout. This is useful for SonarQube analysis, which can use Git
history and blame information.

### 4.8 Set up Java

``` yaml
- name: Set up JDK 21
  uses: actions/setup-java@v4
  with:
    java-version: '21'
    distribution: temurin
    cache: maven
```

This step:

-   Installs/selects Java 21.
-   Uses the Eclipse Temurin distribution.
-   Configures Maven dependency caching.

The Maven cache can reduce repeated downloads of dependencies between
workflow runs. It does not replace the Maven Wrapper or change the
project's declared dependencies.

### 4.9 Build and Test

``` yaml
- name: Build and Test
  run: ./mvnw --batch-mode clean verify
```

This runs Maven's lifecycle through the `verify` phase.

Important parts:

  Part             Meaning
  ---------------- -------------------------------------------------------
  `./mvnw`         Run the Maven Wrapper
  `--batch-mode`   Use non-interactive output suitable for CI
  `clean`          Remove previous build output
  `verify`         Run lifecycle phases up to and including verification

For a typical Maven project, `verify` includes validation, compilation,
test compilation, tests, packaging, and verification steps configured in
the project.

The project uses:

-   JUnit 5 for automated tests.
-   Mockito for isolating dependencies in unit tests.
-   Spring MVC Test / MockMvc for controller tests without starting a
    real HTTP server.
-   JaCoCo for code coverage reporting.

The tests currently include service-level and controller-level tests.
The test command should be run locally before pushing:

PowerShell:

``` powershell
.\mvnw.cmd clean verify
```

### 4.10 SonarQube Analysis

``` yaml
- name: SonarQube Analysis
  env:
    SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
  run: >
    ./mvnw --batch-mode
    org.sonarsource.scanner.maven:sonar-maven-plugin:sonar
    -Dsonar.qualitygate.wait=true
```

This step runs the SonarScanner for Maven and submits the analysis to
SonarQube Cloud.

The token is exposed to the scanner as an environment variable for this
step only. It is not written into the YAML file.

The Maven project properties identify the SonarQube organization and
project:

``` xml
<properties>
    <sonar.organization>YOUR_ORGANIZATION_KEY</sonar.organization>
    <sonar.projectKey>YOUR_PROJECT_KEY</sonar.projectKey>
</properties>
```

Use the exact keys shown in the SonarQube Cloud project configuration.
These identifiers are not secrets. The token is secret and must not be
committed.

`-Dsonar.qualitygate.wait=true` tells the scanner to wait for the
Quality Gate result. If the Quality Gate fails, the scanner step can
fail and therefore the workflow fails.

### 4.11 Why the Sonar step follows `clean verify`

The test and coverage lifecycle should run before analysis so the
analysis can use the generated test and coverage information.

The JaCoCo Maven configuration generates reports during the Maven test
lifecycle. The XML report is especially useful for external analysis
tools.

Expected report path:

``` text
target/site/jacoco/jacoco.xml
```

The HTML report can be opened locally:

``` powershell
start .\target\site\jacoco\index.html
```

The generated `target/` directory is build output. It should not
normally be committed to Git.

------------------------------------------------------------------------

## 5. JaCoCo Configuration

JaCoCo measures which parts of the code are exercised by tests. Coverage
is a useful signal, but high coverage does not prove that tests are
meaningful or that the software is correct.

A Maven plugin configuration used in this project:

``` xml
<plugin>
    <groupId>org.jacoco</groupId>
    <artifactId>jacoco-maven-plugin</artifactId>
    <version>0.8.14</version>
    <executions>
        <execution>
            <goals>
                <goal>prepare-agent</goal>
            </goals>
        </execution>
        <execution>
            <id>report</id>
            <phase>test</phase>
            <goals>
                <goal>report</goal>
            </goals>
            <configuration>
                <formats>
                    <format>XML</format>
                    <format>HTML</format>
                </formats>
            </configuration>
        </execution>
    </executions>
</plugin>
```

The `prepare-agent` goal configures the test JVM so JaCoCo can collect
execution data. The `report` goal creates the reports.

Useful local commands:

``` powershell
.\mvnw.cmd clean test
Test-Path .\target\site\jacoco\jacoco.xml
start .\target\site\jacoco\index.html
```

If the XML file is not generated, inspect the Maven output and confirm
that the JaCoCo report execution is bound to the intended lifecycle
phase.

------------------------------------------------------------------------

## 6. SonarQube Cloud Setup

### 6.1 Create or select a project

1.  Sign in to SonarQube Cloud.
2.  Create or import the GitHub repository as a SonarQube Cloud project.
3.  Select the correct GitHub organization/account and repository.
4.  Record the **Organization Key** and **Project Key** shown by
    SonarQube Cloud.
5.  Add those identifiers to the Maven project properties.

The organization key and project key identify the analysis destination.
They are not authentication credentials.

### 6.2 Create a Sonar token

1.  Open your SonarQube Cloud account.
2.  Navigate to the account/security section where tokens are managed.
3.  Generate a token with the minimum permissions required for analysis.
4.  Copy it when it is displayed. Treat it as a password.
5.  Do not paste it into source code, `pom.xml`, workflow YAML,
    screenshots, or public issue comments.

The exact UI labels can change, so follow the current SonarQube Cloud
interface.

### 6.3 Add the token as a GitHub repository secret

In GitHub:

1.  Open the repository.

2.  Go to **Settings**.

3.  Open **Secrets and variables**.

4.  Select **Actions**.

5.  Under Repository secrets, choose **New repository secret**.

6.  Set the name to:

    ``` text
    SONAR_TOKEN
    ```

7.  Paste the Sonar token as the value and save.

The secret name must match the workflow expression:

``` yaml
${{ secrets.SONAR_TOKEN }}
```

The workflow reads the secret using:

``` yaml
env:
  SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
```

Do not print the token in a workflow command. GitHub masks registered
secrets in logs, but avoiding output is still essential.

### 6.4 Disable Automatic Analysis when using CI analysis

The project initially failed because SonarQube Cloud Automatic Analysis
and the Maven scanner running in GitHub Actions were both enabled.

The error was:

``` text
You are running CI analysis while Automatic Analysis is enabled.
Please consider disabling one or the other.
```

For this learning project, use CI-based analysis:

1.  Open the SonarQube Cloud project.
2.  Go to the project administration/settings area.
3.  Find the analysis method configuration.
4.  Disable SonarQube Cloud Automatic Analysis.
5.  Keep the GitHub Actions Maven scanner as the analysis method.

Do not run both analysis methods for the same project at the same time.

CI-based analysis is also the appropriate direction when the workflow
needs to provide build-generated information such as JaCoCo coverage.

------------------------------------------------------------------------

## 7. GitHub Actions Configuration and Permissions

### 7.1 Repository Actions settings

If a workflow does not start at all, check:

-   Is the YAML file under `.github/workflows/`?
-   Is the file committed and pushed?
-   Does the event match the configured trigger?
-   Does the branch match the branch filter?
-   Are GitHub Actions enabled for the repository or organization?
-   Is the workflow file valid YAML and accepted by GitHub?

### 7.2 Workflow-level and job-level permissions

Permissions can be declared at workflow level:

``` yaml
permissions:
  contents: read
```

Or at job level:

``` yaml
jobs:
  publish:
    permissions:
      contents: read
      packages: write
```

A useful future design is to keep build/test permissions read-only and
grant package publishing permission only to the job that pushes images
to GHCR.

### 7.3 Secrets versus variables

Use **Secrets** for sensitive values:

-   SonarQube token.
-   Deployment SSH private key.
-   Cloud credentials.
-   Other credentials.

Use **Variables** for non-sensitive configuration:

-   Environment names.
-   Non-secret feature flags.
-   Public configuration values.

Never store secrets directly in committed YAML or source files.

### 7.4 Pull requests from forks

GitHub generally does not expose repository secrets to workflows
triggered by pull requests from forks. This is a security protection.

A future hardened workflow should account for this. Do not change to
`pull_request_target` merely to make secrets available: that event has
security implications, especially if untrusted pull-request code is
checked out or executed.

For external contributions, decide whether Sonar analysis should be
skipped when the token is unavailable, or handled through a trusted
workflow design. Do not expose a privileged token to untrusted code.

------------------------------------------------------------------------

## 8. Troubleshooting: Errors Encountered

This section records the actual issues encountered while bringing up the
pipeline.

### 8.1 Workflow did not start

**Symptom:** A `ci.yml` file was pushed, but no workflow run appeared.

**Likely causes:**

1.  The file was at the repository root instead of
    `.github/workflows/ci.yml`.
2.  The commit was pushed to a branch other than `main`, while the
    workflow only had `push.branches: [main]`.
3.  The workflow was expected to run manually, but `workflow_dispatch`
    had not been used from the Actions tab.
4.  Actions were disabled or restricted in repository/organization
    settings.

**Resolution:**

-   Confirm the exact file path.
-   Confirm the pushed branch.
-   Check the `on` trigger filters.
-   Check repository Actions settings.
-   Inspect the Actions tab to distinguish "no run created" from "run
    created and failed".

Useful PowerShell commands:

``` powershell
git branch --show-current
git status
git ls-files .github/workflows
```

### 8.2 `./mvnw: Permission denied`

**Error:**

``` text
/home/runner/.../mvnw: Permission denied
Error: Process completed with exit code 126.
```

**Cause:** The Linux runner could read `mvnw`, but Git had not recorded
it as an executable file.

**Resolution on Windows:**

``` powershell
git update-index --chmod=+x mvnw
git ls-files --stage mvnw
```

Confirm that the file mode is `100755`, then commit and push:

``` powershell
git commit -m "Fix Maven wrapper executable permission"
git push
```

**Why this works:** Git records the executable bit in the repository.
When the runner checks out the repository on Linux, the wrapper is
executable.

A temporary workflow workaround is:

``` yaml
- name: Make Maven Wrapper executable
  run: chmod +x mvnw
```

However, recording the correct executable mode in Git is cleaner because
it fixes the repository metadata rather than compensating on every run.

### 8.3 `git diff --summary` showed no output

**Symptom:** After running `git update-index --chmod=+x mvnw`,
`git diff --summary` showed no output, although Git appeared to allow a
commit.

**Resolution:** Inspect the index directly:

``` powershell
git ls-files --stage mvnw
```

Expected mode:

``` text
100755
```

`git diff --summary` and `git ls-files --stage` inspect different views
of the repository/index state. Use the latter to verify the recorded
mode.

### 8.4 SonarQube: Automatic Analysis is enabled

**Error:**

``` text
You are running CI analysis while Automatic Analysis is enabled.
Please consider disabling one or the other.
```

**Cause:** SonarQube Cloud Automatic Analysis and the GitHub Actions
Maven scanner were both active.

**Resolution:**

-   Open the SonarQube Cloud project settings.
-   Disable Automatic Analysis.
-   Keep CI-based analysis in GitHub Actions.
-   Re-run the workflow.

No change to the Maven command or workflow was needed to resolve this
conflict.

### 8.5 Maven Wrapper and Java environment

The CI runner uses Linux and Java 21, while local development is on
Windows. Use the correct wrapper command for each environment:

``` powershell
# Windows PowerShell
.\mvnw.cmd clean verify
```

``` bash
# Ubuntu / GitHub Actions
./mvnw --batch-mode clean verify
```

If local and CI results differ, compare:

``` powershell
.\mvnw.cmd --version
java -version
```

with the Java setup shown in the GitHub Actions logs.

------------------------------------------------------------------------

## 9. Understanding Workflow Results

A workflow can be in different states:

  -----------------------------------------------------------------------
  Status                              Meaning
  ----------------------------------- -----------------------------------
  Success                             All required jobs and steps
                                      completed successfully

  Failure                             A step or job failed

  Cancelled                           The run was cancelled

  Skipped                             A job or step did not run because
                                      of a condition or dependency

  In progress                         The workflow is still running
  -----------------------------------------------------------------------

When debugging:

1.  Open the specific workflow run.
2.  Select the failed job.
3.  Expand the first failed step.
4.  Read the first meaningful error, not only the final `BUILD FAILURE`
    summary.
5.  Identify whether the failure is in checkout, Java setup, Maven,
    tests, Sonar authentication, analysis, or Quality Gate.
6.  Fix one cause at a time and rerun.

The final Maven error often says that a goal failed; the more useful
cause is usually earlier in the log.

------------------------------------------------------------------------

## 10. Useful Local Commands

Run these from the project root.

### Java and Maven

``` powershell
java -version
.\mvnw.cmd --version
```

### Build and test

``` powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean verify
```

### JaCoCo report

``` powershell
Test-Path .\target\site\jacoco\jacoco.xml
start .\target\site\jacoco\index.html
```

### Git workflow checks

``` powershell
git status
git branch --show-current
git ls-files .github/workflows
git ls-files --stage mvnw
```

### Commit and push

``` powershell
git add .
git commit -m "Describe the change"
git push
```

Review `git status` before committing. Do not commit generated build
output, local secrets, or machine-specific files.

------------------------------------------------------------------------

## 11. Good Practices Established So Far

1.  **Use Maven Wrapper.** It makes the Maven version reproducible
    across local development and CI.
2.  **Use Java 21 consistently.** The CI JDK should match the project's
    intended Java version.
3.  **Run `clean verify`.** This validates the Maven lifecycle beyond
    merely compiling the application.
4.  **Keep tests in CI.** A change should not be considered validated
    just because it compiles.
5.  **Generate JaCoCo reports.** Coverage data can be consumed by
    SonarQube analysis.
6.  **Use SonarQube CI analysis consistently.** Do not enable Automatic
    Analysis at the same time for this project.
7.  **Store tokens as GitHub Secrets.** Never commit credentials.
8.  **Use least-privilege permissions.** Start with read-only
    permissions and add write permissions only where needed.
9.  **Commit the Maven Wrapper executable bit.** Linux CI must be able
    to run `./mvnw`.
10. **Inspect the first meaningful error.** The final build failure line
    is often only a summary.
11. **Keep generated output out of source control.** `target/` is
    generated by Maven and should normally be ignored.
12. **Do not confuse CI with CD.** The current workflow validates code
    and performs analysis; it does not yet publish or deploy the
    application.

------------------------------------------------------------------------

## 12. Current Scope and Next Steps

### Completed or configured

-   [x] Spring Boot REST API project created.
-   [x] Maven Wrapper configured.
-   [x] JUnit tests added.
-   [x] Mockito-based service tests added.
-   [x] MockMvc controller tests added.
-   [x] JaCoCo coverage reporting configured.
-   [x] SonarQube Cloud project configured.
-   [x] Sonar token stored as a GitHub repository secret.
-   [x] GitHub Actions workflow created.
-   [x] Java 21 configured in CI.
-   [x] Maven `clean verify` runs in CI.
-   [x] SonarQube Maven analysis runs in CI.
-   [x] Automatic Analysis conflict resolved.
-   [x] Maven Wrapper executable permission issue resolved.

### Planned --- not yet implemented

-   [ ] Dockerfile for the Spring Boot application.
-   [ ] `.dockerignore`.
-   [ ] Local Docker image build and container run.
-   [ ] Multi-stage Docker build.
-   [ ] Docker image tags based on Git commit SHA and release version.
-   [ ] Docker Compose with PostgreSQL.
-   [ ] Container smoke tests and HTTP health checks.
-   [ ] Publish images to GHCR.
-   [ ] Multi-platform builds (AMD64 and ARM64).
-   [ ] Split CI into multiple jobs with `needs`.
-   [ ] Matrix builds, artifacts, and advanced caching.
-   [ ] Java dependency and container image security scanning.
-   [ ] Secret scanning.
-   [ ] SBOM, provenance, and image signing.
-   [ ] GitHub Releases and automated release notes.
-   [ ] Deployment to a Linux server.
-   [ ] Deployment environments, approvals, health checks, and rollback.

This distinction is important: the items in the second list are planned
learning steps, not features already present in the current workflow.

------------------------------------------------------------------------

## 13. Further Learning: CI/CD Concepts

The following concepts are useful as the project grows.

  -----------------------------------------------------------------------
  Concept                 What it does            Why it matters
  ----------------------- ----------------------- -----------------------
  Dockerfile              Defines how to build an Packages the
                          image                   application
                                                  consistently

  Image tag               Gives an image a        Identifies builds and
                          human-readable          releases
                          reference               

  Git tag                 Marks a source-code     Connects a release to
                          revision                source history

  Multi-stage build       Separates build tools   Reduces final image
                          from runtime image      size and contents

  Docker Compose          Defines multiple        Simplifies local
                          related containers      multi-service
                                                  environments

  Container smoke test    Starts and checks the   Verifies the packaged
                          built container         app can run

  GHCR                    Stores container images Makes images available
                                                  to deployment systems

  Buildx                  Builds images for       Supports AMD64 and
                          multiple platforms      ARM64

  `needs`                 Defines job             Controls pipeline
                          dependencies            ordering

  Matrix                  Runs jobs with multiple Tests multiple
                          configurations          versions/platforms

  Artifact                Transfers or retains    Shares reports and
                          generated files         build outputs

  Cache                   Reuses downloaded/build Speeds up repeated runs
                          data                    

  SAST                    Analyzes source code    Finds certain coding
                          for security issues     vulnerabilities

  SCA                     Checks third-party      Identifies vulnerable
                          dependencies            libraries

  Container scanning      Checks image contents   Finds vulnerable OS
                                                  packages and libraries

  SBOM                    Lists software          Improves supply-chain
                          components              visibility

  Provenance              Records how an artifact Helps verify artifact
                          was built               origin

  Image signing           Cryptographically signs Helps verify
                          an image                authenticity

  Release                 Publishes a version of  Makes releases
                          the software            traceable

  Deployment              Runs a verified version Delivers software to
                          in an environment       users

  Rollback                Returns to a previous   Helps recover from bad
                          version                 deployments
  -----------------------------------------------------------------------

------------------------------------------------------------------------

## 14. References

Use official documentation for current syntax and behavior.

### GitHub Actions

-   [Workflow
    syntax](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax)
-   [Events that trigger
    workflows](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows)
-   [Using `GITHUB_TOKEN` for
    authentication](https://docs.github.com/en/actions/security-for-github-actions/security-guides/automatic-token-authentication)
-   [Controlling permissions for
    `GITHUB_TOKEN`](https://docs.github.com/en/actions/security-for-github-actions/security-guides/automatic-token-authentication#permissions-for-the-github_token)
-   [Encrypted
    secrets](https://docs.github.com/en/actions/security-for-github-actions/security-guides/using-secrets-in-github-actions)
-   [Caching
    dependencies](https://docs.github.com/en/actions/using-workflows/caching-dependencies-to-speed-up-workflows)

### SonarQube

-   [SonarQube Cloud
    documentation](https://docs.sonarsource.com/sonarqube-cloud/)
-   [Adding analysis to GitHub
    Actions](https://docs.sonarsource.com/sonarqube-cloud/advanced-setup/ci-based-analysis/github-actions-for-sonarcloud/)
-   [Quality
    Gates](https://docs.sonarsource.com/sonarqube-cloud/standards/managing-quality-gates/)

### Maven and JaCoCo

-   [Maven Wrapper](https://maven.apache.org/wrapper/)
-   [Maven Build
    Lifecycle](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html)
-   [JaCoCo Maven
    Plugin](https://www.jacoco.org/jacoco/trunk/doc/maven.html)

### Docker --- next project stage

-   [Dockerfile
    reference](https://docs.docker.com/reference/dockerfile/)
-   [Docker build](https://docs.docker.com/build/)
-   [Multi-platform
    builds](https://docs.docker.com/build/building/multi-platform/)
-   [Docker Compose](https://docs.docker.com/compose/)

------------------------------------------------------------------------

## 15. Final CI Checklist

Before considering the current CI stage complete, verify:

-   [ ] Workflow file is at `.github/workflows/ci.yml`.
-   [ ] Workflow triggers match the intended branch and events.
-   [ ] `mvnw` is committed with Git mode `100755`.
-   [ ] CI uses Java 21.
-   [ ] `./mvnw --batch-mode clean verify` succeeds.
-   [ ] Unit and controller tests pass.
-   [ ] JaCoCo XML report is generated.
-   [ ] SonarQube project key and organization key are correct.
-   [ ] `SONAR_TOKEN` is configured as a repository secret.
-   [ ] SonarQube Cloud Automatic Analysis is disabled when CI analysis
    is used.
-   [ ] SonarQube analysis completes and the Quality Gate result is
    visible.
-   [ ] No credentials or generated build output are committed.

**Current milestone:** CI validation and SonarQube analysis for the
Spring Boot Task API. Docker image creation, image tagging, registry
publishing, and deployment are the next stages.
