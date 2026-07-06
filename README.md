# CertifyMe Sakai Tool

A standalone [Sakai](https://www.sakailms.org/) tool that automatically issues
[CertifyMe](https://certifyme.online) certificates when a student's course grade
crosses a configured passing threshold. The counterpart of
[openedx-certifyme](https://github.com/matin0778/openedx-certifyme) for Open edX —
same CertifyMe API contract, adapted to Sakai's architecture.

## Live-tested, not just built

Every part of this has been run against a real, fully-built Sakai 23.3 instance
(Tomcat 9 + MySQL 8) with a real CertifyMe account: the tool deploys cleanly, its admin
config page saves and persists, and — the real proof — **live credentials were issued
through this exact code path**, both manually (the instructor tools page) and
**automatically**: a real site, gradebook, assignment, and grade entry created entirely
through Sakai's own `SiteService`/`GradingService` APIs fired the real
`gradebook.updateItemScore` event, which `CertifyMeGradeObserver` picked up and turned
into a genuine CertifyMe credential — `credential_UID` and verification URL returned by
CertifyMe's own API, not a mock, and confirmed independently in the database.

## Architecture

- **`api`** — `CertifyMeService` interface, DTOs (`CertifyMeConfig`,
  `CertifyMeCertificateInfo`), the 4-region server registry (`CertifyMeServer`), and the
  CertifyMe API exception hierarchy.
- **`model`** — Hibernate-mapped entities (`CertifyMeConfigRecord`,
  `CertifyMeCertificateRecord`) with `.hbm.xml` mappings, following the same conventions as
  the real `sakaicontrib/certification` tool.
- **`impl`** — `CertifyMeApiClient` (the actual HTTP calls to CertifyMe), `CertifyMeDao`
  (Hibernate persistence), `CertifyMeServiceImpl` (orchestration), and
  `CertifyMeGradeObserver` (hooks Sakai's `EventTrackingService` for
  `gradebook.updateItemScore`/`gradebook.overrideCourseGrade` events).
- **`tool`** — Spring MVC controllers + JSP views: admin configuration, instructor tools
  (manual/bulk issue, retry), and the learner-facing "my certificates"/verify pages.

### Why a pull-based grade check, not an event

Unlike Moodle (`course_completed`) or Open edX (`COURSE_PASSING_STATUS_UPDATED`), Sakai has
no built-in "student passed" event — only raw grade-change events. `CertifyMeGradeObserver`
fires on every grade edit and asks `CertifyMeService.checkAndIssueIfPassing` to recompute the
student's current course grade via `GradingService` and compare it to the configured
threshold — the same approach the real `sakaicontrib/certification` tool uses
(`FinalGradeScoreCriterion`).

### CertifyMe API contract

Confirmed live, not guessed:
- Endpoint: the regional server's `/api/v2/credential` (e.g.
  `https://apac.platform.certifyme.dev/api/v2/credential`) — **not** the generic
  `my.certifyme.online` host from CertifyMe's public docs, which consistently 500's.
- Auth: the raw API token in the `Authorization` header, no `Bearer` prefix.
- `template_ID` must be sent as a JSON number, not a string.
- The response includes `credential_UID` (stable id) and `credential_url` — captured and
  stored, even though CertifyMe's own Moodle plugin never reads them.

## Building

Requires **Java 11** (not 17 — Sakai 23.x's build breaks under Java 17's stricter module
system; see "Known gotchas" below) and Maven.

```bash
mvn install
```

This resolves Sakai's own artifacts from Maven Central (`org.sakaiproject:master:23.3` etc.)
— no local Sakai checkout needed just to build this tool. A local Sakai instance is only
needed to actually deploy and run it.

## Deploying

```bash
mvn install sakai:deploy -Dmaven.tomcat.home=/path/to/tomcat
```

Then restart Tomcat. `certifyme-impl` deploys as a shared kernel component
(`$CATALINA_HOME/components/certifyme-impl`) and `certifyme-tool` as a regular webapp
(`$CATALINA_HOME/webapps/certifyme-tool.war`) — a full Tomcat restart is needed after
changes to `impl` (it's a shared component, not hot-reloadable the way a webapp is).

Requires a MySQL JDBC driver (`mysql-connector-j-*.jar`) on Tomcat's own classpath
(`$CATALINA_HOME/lib/`) — Sakai's build does not bundle one automatically, and its absence
causes a *very* confusing cascading kernel bootstrap failure, not a clear "driver not found"
error.

## Configuration

Once deployed and the site tool is added, go to the CertifyMe Configuration page:

| Field | Purpose |
|---|---|
| Enabled | Master on/off switch |
| Server | Which CertifyMe regional server this account is on |
| API Token | CertifyMe API token |
| Template ID | CertifyMe credential template ID |
| Text | Free-text label shown on the credential |
| Verify mode / code | Identity-verification options CertifyMe supports |
| License number | Optional license number to display |
| Custom fields | `FieldName=value` per line, sent as `Custom.FieldName`. Supports `{course_name}`, `{student_name}`, `{student_email}`, `{date}` tokens — the only way course data reaches the credential, since CertifyMe's API has no dedicated course field |
| Auto issue certificates | Issue automatically when a student crosses the passing score |
| Passing score | The percentage threshold that counts as "passed" |
| API timeout / max retries | Real issuance calls have been observed taking ~20s (CertifyMe generates/uploads the credential image before responding) — keep the timeout comfortably above that |

## Known gotchas (found by actually deploying, not in any doc)

- Sakai's official `docker/dev/` Swarm-based dev stack (in the Sakai source repo) is stale —
  pins Java 8, which doesn't work for Sakai 22/23. Build directly on the host instead.
- Sakai's legacy Maven repo (`source.sakaiproject.org/maven2`) is abandoned (metadata dates to
  2014). Use Maven Central and the latest real release version as the parent POM, not
  whatever `-SNAPSHOT` version the in-development master branch declares.
- Spring 5.3's `DispatcherServlet` doesn't strip the `.htm` suffix the way older Spring
  defaults did — every `@RequestMapping` needs `.htm` in the path explicitly.
- `javax.servlet:jstl` alone doesn't register the legacy `java.sun.com/jsp/jstl/core` taglib
  URI; `taglibs:standard` (pinned to a real version) is also needed.
- Background work submitted to a plain `ExecutorService` from inside a `@Transactional`
  method runs with **no active transaction** (self/private calls bypass the proxy) —
  Hibernate opens the session read-only by default, and writes fail silently unless you
  explicitly wrap them in a `TransactionTemplate` and log every exception in the background
  task (a swallowed `Future` exception is otherwise indistinguishable from success).
- `GradingServiceImpl.postEvent` always builds the `gradebook.updateItemScore` event via the
  `newEvent(event, resource, modify)` overload, which hardcodes a **null context** — on any
  real Sakai deployment, `event.getContext()` is never the site id for this event. The site id
  has to be parsed out of the resource string instead (`/gradebook/<siteId>/<assignmentName>/
  <studentUid>/<grade>/student`), anchored from the front (site id right after the fixed
  `gradebook` segment) and the back (student id three segments before the end), since the
  assignment name is free text and may itself contain slashes.

## Known limitations

- No automated test suite yet.
- Not yet submitted to `sakaicontrib` (Sakai's community tool directory — the equivalent of
  Moodle's plugin directory).

## License

Apache License 2.0 — see [LICENSE](LICENSE).
