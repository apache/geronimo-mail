<!--
    Licensed to the Apache Software Foundation (ASF) under one
    or more contributor license agreements.  See the NOTICE file
    distributed with this work for additional information
    regarding copyright ownership.  The ASF licenses this file
    to you under the Apache License, Version 2.0 (the
    "License"); you may not use this file except in compliance
    with the License.  You may obtain a copy of the License at

     http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing,
    software distributed under the License is distributed on an
    "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
    KIND, either express or implied.  See the License for the
    specific language governing permissions and limitations
    under the License.
-->

# Apache Geronimo Mail — Release Guide

This guide describes how to release Apache Geronimo Mail: the Jakarta Mail 2.1
specification and implementation and the Jakarta Activation 2.1 specification
(`org.apache.geronimo.mail` / `org.apache.geronimo.specs`). It follows the
general ASF release process; the concrete commands are tailored to this
repository.

The source release goes through [Apache Trusted Releases](https://releases.apache.org)
(ATR): ATR checks the release candidate, sends the vote email, publishes the
source release to the Apache distribution area after a successful vote and
sends the announcement. The Maven artifacts still go through the Nexus staging
repository at https://repository.apache.org. ATR is in beta; where its pages
differ from this guide, follow ATR and update the guide.

Throughout this guide `x.y.z` stands for the version being released (e.g.
`1.2.0`) and the release tag is `geronimo-mail_2.1_parent-x.y.z` (the
maven-release-plugin default used by all previous releases).

## 1. Release preparation

- Agree on a release manager (RM) on dev@geronimo.apache.org.
- Review the open [GERONIMO JIRA issues](https://issues.apache.org/jira/browse/GERONIMO)
  for the mail component: everything targeted at `x.y.z` must be resolved;
  move what is not going to make it to the next version.
- Make sure the regular CI build on `main` is green. It includes the RAT check
  that ATR runs on the source archive (see section 6).
- Make sure the nightly *Jakarta Mail and Activation TCKs* workflow is green
  (or run it manually via the Actions tab). A release must pass both TCKs:

  ```
  mvn clean install
  mvn verify -Ptck -pl geronimo-mail_2.1_tck
  mvn verify -Ptck -pl geronimo-activation_2.1_tck -Dtck.java.home=/path/to/jdk-11
  ```

  Expected results: Jakarta Mail `321 passed / 0 failed / 0 errors`; Jakarta
  Activation `api 91 passed`, `pluggability 2 passed`. Note: Apache James 3.9
  (the embedded test server of the mail TCK) has a known response write race
  that can make exactly one fetch test fail per run with
  `Unknown server response: )` — if that exact signature appears, re-run;
  anything else is a real problem. The Activation TCK needs a Java 11 or 17
  for its test JVMs, see the README.
- Build requirements: **JDK 21** (not newer — the TCKs' JavaTest harness does
  not run on JDK 24+; the produced artifacts target Java 11) and Maven 3.9.x.

## 2. One-time setup for the release manager

### 2.1 Signing key

- Create a PGP code-signing key if you do not have one, upload it to a key
  server and add the fingerprint to your profile at https://id.apache.org/.
- Append your public key to the Geronimo `KEYS` file:

  ```
  svn co --depth files https://dist.apache.org/repos/dist/release/geronimo/ geronimo-dist
  cd geronimo-dist
  (gpg --list-sigs YOUR_KEY_ID && gpg --armor --export YOUR_KEY_ID) >> KEYS
  svn commit -m "Add release key for <apache id>"
  ```

- On a headless machine export `GPG_TTY=$(tty)` so gpg can prompt for the
  passphrase.

### 2.2 ATR

- Sign in at https://releases.apache.org with your ASF account.
- ATR checks signatures against the keys of the Geronimo committee, which it
  imports from the `KEYS` file in SVN. Check that your key is listed on the
  committee page in ATR; there is nothing to upload.
- Create a personal access token (PAT) in ATR. The `atr-maven-plugin` uses it
  to upload the source release.
- The ATR project key of Geronimo Mail is `geronimo-javamail`. The root
  `pom.xml` sets it as `atr.project`.
- Install the `atr` command line client
  (https://github.com/apache/tooling-releases-client), used in 3.3.

### 2.3 Maven credentials

Add the credentials to `~/.m2/settings.xml`: for Nexus your LDAP password, or
better a [Nexus user token](https://repository.apache.org); for ATR your ASF
ID and the PAT (server id `apache.atr`, the default of the `atr-maven-plugin`):

```xml
<settings>
  <servers>
    <server>
      <id>apache.releases.https</id>
      <username>YOUR_APACHE_ID</username>
      <password>YOUR_PASSWORD_OR_TOKEN</password>
    </server>
    <server>
      <id>apache.snapshots.https</id>
      <username>YOUR_APACHE_ID</username>
      <password>YOUR_PASSWORD_OR_TOKEN</password>
    </server>
    <server>
      <id>apache.atr</id>
      <username>YOUR_APACHE_ID</username>
      <password>YOUR_ATR_PAT</password>
    </server>
  </servers>
</settings>
```

### 2.4 ATR project settings (once per project)

A PMC member sets these on the page of the project `geronimo-javamail` in ATR:

| Section  | ATR setting                 | Value                                                  |
|----------|-----------------------------|--------------------------------------------------------|
| Metadata | Project name                | `Geronimo Mail` (ATR adds "Apache")                    |
| Metadata | Project description         | required                                               |
| Metadata | Homepage                    | `https://geronimo.apache.org/`                         |
| Metadata | Download page               | required, a reachable page on an apache.org host       |
| Metadata | Bug database                | `https://issues.apache.org/jira/browse/GERONIMO`       |
| Metadata | Repositories                | `https://github.com/apache/geronimo-mail`              |
| Compose  | Lightweight source excludes | content of `dev-tools/atr/source-excludes-lightweight` |
| Vote     | Default vote recipient      | `dev@geronimo.apache.org`                              |
| Vote     | Minimum voting period       | 72                                                     |
| Vote     | Start vote template         | content of `dev-tools/atr/start-vote-template.txt`     |
| Finish   | Default publish location    | `javamail/{{VERSION}}`                                 |
| Finish   | Announce release template   | content of `dev-tools/atr/announce-template.txt`       |
| Finish   | Default announce recipient  | `announce@apache.org`                                  |

Set the publish location before the first release: files cannot be moved once
ATR has published them. Keep the templates in sync with the repository when the
files change. ATR's RAT check reads its exclusions from `.rat-excludes` in the
source archive; nothing needs to be configured for it.

## 3. Release steps

### 3.1 Trial build

From a fresh clone of `main`:

```
git clone https://gitbox.apache.org/repos/asf/geronimo-mail.git
cd geronimo-mail
mvn clean install
mvn verify -Ptck -pl geronimo-mail_2.1_tck
mvn verify -Ptck -pl geronimo-activation_2.1_tck -Dtck.java.home=/path/to/jdk-11
mvn clean package -Papache-release
```

The `apache-release` profile (inherited from the `org.apache:apache` parent)
builds the source-release zip, javadoc and source jars, and signs everything
with your PGP key. Fix any problem before continuing.

### 3.2 Start the release in ATR

In ATR, start a new release of Geronimo Mail with version `x.y.z`. It is then
in the *compose* phase, where files can be uploaded and are checked.
Check that the publish location is `javamail/x.y.z`.

### 3.3 Prepare and perform the release

The release is prepared on a separate branch `rel/x.y.z`, so that a failed vote
leaves no release commits on `main`:

```
git switch -c rel/x.y.z main
git push -u origin rel/x.y.z
mvn release:prepare -Papache-release
```

- Release version: `x.y.z`, next development version: `x.y.(z+1)-SNAPSHOT`
  (or the next minor if agreed).
- This creates the two `[maven-release-plugin]` commits and the tag
  `geronimo-mail_2.1_parent-x.y.z`, sets `project.build.outputTimestamp` to
  the release time and pushes them to the release branch.

```
mvn release:perform -Papache-release,push-to-atr
```

Activate the profile with `-P` as shown. `-Darguments` has no effect, because
the Apache parent POM already configures `arguments` for the release plugin.

This checks out the tag under `target/checkout`, builds and signs all
artifacts and

- uploads the Maven artifacts to a new staging repository at
  https://repository.apache.org/#stagingRepositories, and
- with the `push-to-atr` profile of the Apache parent POM, uploads
  `geronimo-mail_2.1_parent-x.y.z-source-release.zip` with its `.asc` and
  `.sha512` to the release in ATR (it first checks that the release is in the
  compose phase).

If the ATR upload fails, upload the three files from `target/checkout/target/`
in the ATR web interface instead.

Then record the commit the source archive was built from. ATR needs it to
compare the archive with the repository, and version 1.0.0-beta-1 of the
`atr-maven-plugin` does not send it:

```
atr release commit geronimo-javamail x.y.z $(git rev-list -n 1 geronimo-mail_2.1_parent-x.y.z)
```

Log into repository.apache.org, find the `orgapachegeronimo-NNNN` staging
repository, inspect its content and **Close** it (do not Release yet). Note
the staging repository URL
(`https://repository.apache.org/content/repositories/orgapachegeronimo-NNNN/`)
for the vote email.

### 3.4 Check the release candidate

- In ATR, review the results of the checks on the release candidate:
  signature, checksum, license files, RAT and license headers. Fix every
  error before starting the vote.
- The build is reproducible: rebuilding the tag gives a byte-identical source
  archive. Confirm that the uploaded archive is the one built from the tag:

  ```
  git clone --branch geronimo-mail_2.1_parent-x.y.z https://gitbox.apache.org/repos/asf/geronimo-mail.git rc
  cd rc
  mvn -Papache-release -Dgpg.skip -DskipTests package
  cat target/geronimo-mail_2.1_parent-x.y.z-source-release.zip.sha512
  ```

  The checksum must equal the `.sha512` of the candidate in ATR.
- Unpack the source release and confirm it builds from source
  (`mvn clean install`, JDK 21). Ideally run both TCKs against the staged
  artifacts as well.

### 3.5 Start the vote

Start the vote from the release candidate in ATR. ATR fills the vote template
of the project (see 2.4) and sends it to dev@geronimo.apache.org, subject
`[VOTE] Release Apache Geronimo Mail x.y.z`. Before sending, replace the
bracketed placeholders: the summary of notable changes, the tag hash, the
staging repository number and the link to the JIRA release notes
(`https://issues.apache.org/jira/secure/ReleaseNote.jspa?projectId=10220&version=...`).

The vote passes with at least three binding +1 votes (Geronimo PMC) and more
binding +1 than -1, after a minimum of 72 hours. Resolve the vote in ATR,
which sends the `[RESULT][VOTE] ...` email summarizing the votes.

## 4. After a successful vote

### 4.1 Release the staging repository

At https://repository.apache.org select the closed `orgapachegeronimo-NNNN`
repository and press **Release**. The artifacts sync to Maven Central within
a few hours.

### 4.2 Publish the source release

Finish the release in ATR. ATR moves the source archive with its `.asc` and
`.sha512` to the Apache distribution area
(https://dist.apache.org/repos/dist/release/geronimo/). Check that it lands
in `javamail/x.y.z/`.

Per ASF policy, remove superseded old releases from
`dist/release/geronimo/javamail/` afterwards (they remain available from
archive.apache.org):

```
svn rm https://dist.apache.org/repos/dist/release/geronimo/javamail/OLD \
       -m "Remove superseded Apache Geronimo Mail OLD"
```

### 4.3 Announce and bookkeeping

- Merge the release branch into `main` with a normal merge (no squash, so that
  the tagged commit becomes part of `main`), push it and delete the branch.
- Send the announcement from ATR. It fills the announce template of the
  project (see 2.4); replace the summary of changes before sending.
  announce@apache.org only accepts plain-text mails from apache.org
  addresses.
- Mark the version as released in JIRA and create the next version.
- Record the release at https://reporter.apache.org/addrelease.html?geronimo
  (needed for the board report).
- Create a GitHub release for the tag with a short changelog.

## 5. After an unsuccessful vote

- Cancel the vote in ATR, which replies to the vote thread with
  `[CANCEL][VOTE] ...`, and discard the release candidate there.
- **Drop** the staging repository at https://repository.apache.org.
- Clean up git: delete the release branch and the release tag
  (`git push --delete origin rel/x.y.z` and
  `git push --delete origin geronimo-mail_2.1_parent-x.y.z`); if tag deletion
  is rejected by infra policy, leave the tag and use the next patch version for
  the new candidate.
- Fix the issues on `main`, then restart at step 3.

## 6. How the build supports ATR

- **Reproducible builds.** The root `pom.xml` declares
  `project.build.outputTimestamp`, which maven-release-plugin sets to the
  release time, and the source release is built from
  `src/assembly/source-release.xml`, a copy of the Apache parent's descriptor
  with fixed file modes. Two builds of the same commit give identical
  artifacts regardless of the machine's umask. To check:

  ```
  mvn clean install -Papache-release -Dgpg.skip -DskipTests
  mvn clean verify -Papache-release -Dgpg.skip -DskipTests artifact:compare
  ```

- **RAT.** ATR runs Apache RAT on the unpacked source archive and reads the
  exclusions from `.rat-excludes` at its top directory. Every build runs the
  same check from the root `pom.xml` with the same file, so a green build on
  `main` means the archive passes RAT in ATR. List a file in `.rat-excludes`
  (and in `dev-tools/atr/source-excludes-lightweight`) only if it cannot carry
  a license header.
