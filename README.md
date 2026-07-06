# CertifyMe Sakai Tool

Sakai tool that automatically issues [CertifyMe](https://certifyme.online) certificates
when a student's course grade crosses a configured passing threshold. The tool is a thin
bridge — all certificate design, templating, and delivery logic lives in CertifyMe; this
project only talks to its REST API and keeps a local record of what was requested. Sibling
project to [openedx-certifyme](https://github.com/matin0778/openedx-certifyme) for Open
edX — same CertifyMe API contract, adapted to Sakai's architecture.

Live-tested against a real Sakai 23.3 deployment (Tomcat 9 + MySQL 8) with a real CertifyMe
account: manual issuance, automatic issuance, and the tool's full UI are all confirmed
working end-to-end through the actual Sakai portal, not just direct service calls.

## Features

- Admin-editable configuration (regional server, API token, template ID, credential
  fields, auto-issue toggle, passing score).
- Automatic issuance when a student's course grade crosses the configured passing
  threshold — recomputed via `GradingService` on every grade change, since Sakai has no
  built-in "student passed" event to subscribe to.
- Manual and bulk issuance from an instructor tools page, with retry for failed records.
- Learner-facing "My Certificates" page (links to the CertifyMe-hosted certificate) and a
  public certificate verification page.

## Architecture

- **`api`** — `CertifyMeService` interface, DTOs (`CertifyMeConfig`,
  `CertifyMeCertificateInfo`), the 4-region server registry (`CertifyMeServer`), and the
  CertifyMe API exception hierarchy.
- **`model`** — Hibernate-mapped entities (`CertifyMeConfigRecord`,
  `CertifyMeCertificateRecord`) with `.hbm.xml` mappings, following the same conventions as
  `sakaicontrib/certification`.
- **`impl`** — `CertifyMeApiClient` (HTTP calls to CertifyMe), `CertifyMeDao` (Hibernate
  persistence), `CertifyMeServiceImpl` (orchestration), and `CertifyMeGradeObserver` (hooks
  Sakai's `EventTrackingService` for `gradebook.updateItemScore`/
  `gradebook.overrideCourseGrade`).
- **`tool`** — Spring MVC controllers + JSP views: admin configuration, instructor tools
  (manual/bulk issue, retry), and the learner-facing certificates/verify pages.

### Why a pull-based grade check, not an event

Unlike Moodle (`course_completed`) or Open edX (`COURSE_PASSING_STATUS_UPDATED`), Sakai has
no built-in "student passed" event — only raw grade-change events. `CertifyMeGradeObserver`
fires on every grade edit and asks `CertifyMeService.checkAndIssueIfPassing` to recompute
the student's current course grade via `GradingService` and compare it to the configured
threshold — the same approach `sakaicontrib/certification`'s `FinalGradeScoreCriterion`
uses.

### CertifyMe API contract

- Endpoint: the regional server's `/api/v2/credential` (e.g.
  `https://apac.platform.certifyme.dev/api/v2/credential`) — not the generic
  `my.certifyme.online` host from CertifyMe's public docs, which returns `500`.
- Auth: the raw API token in the `Authorization` header, no `Bearer` prefix.
- `template_ID` is sent as a JSON number, not a string.
- The response includes `credential_UID` (stable id) and `credential_url`, captured as
  `certificateId`/`verificationUrl`.

## Building

Requires **Java 11** and Maven.

```bash
mvn install
```

Resolves Sakai's own artifacts from Maven Central (`org.sakaiproject:master:23.3`, etc.) —
no local Sakai checkout needed just to build this tool. A local Sakai instance is only
needed to actually deploy and run it.

## Deploying

```bash
mvn install sakai:deploy -Dmaven.tomcat.home=/path/to/tomcat
```

Then restart Tomcat. `certifyme-impl` deploys as a shared kernel component
(`$CATALINA_HOME/components/certifyme-impl`) and `certifyme-tool` as a webapp
(`$CATALINA_HOME/webapps/certifyme-tool.war`) — a full restart is needed after changes to
`impl` (shared components aren't hot-reloadable the way a webapp is).

Requires a MySQL JDBC driver (`mysql-connector-j-*.jar`) on Tomcat's own classpath
(`$CATALINA_HOME/lib/`) — Sakai's build does not bundle one automatically.

Once deployed, add the tool to a site via **Site Info → Manage Tools** and check
**"CertifyMe Certificates"** (registered as `sakai.certifyme`, category `course`).

## Configuration

Once the tool is added to a site, open the CertifyMe Configuration page (`config.htm`):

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
| API timeout / max retries | Real issuance calls take ~20s (CertifyMe generates/uploads the credential image before responding) — keep the timeout comfortably above that |

## Usage

- **Students**: `certificates.htm` lists their certificates, each linking to the
  CertifyMe-hosted certificate and a local verify page (`verify/<id>.htm`).
- **Instructors**: `instructor.htm` (the tool's default landing page) for manual issue,
  bulk issue, and retry.
- **Admins**: `config.htm` for the configuration above.

The tool doesn't yet have in-page navigation linking these three views together — reach
`config.htm`/`certificates.htm` by editing the URL's trailing segment while on the tool's
page.

## Testing

An 18-test JUnit suite (`impl/src/test`) covers `CertifyMeGradeObserver`'s event-resource
parsing and `CertifyMeServiceImpl`'s pass/fail decision logic:

```bash
mvn test
```

## Troubleshooting

- **Missing JDBC driver → a cascading kernel bootstrap failure**, not a clear "driver not
  found" error: copy `mysql-connector-j-*.jar` into Tomcat's `lib/`.
- **"No mapping for GET ..." on every `.htm` request**: Spring 5.3's `DispatcherServlet`
  doesn't strip the `.htm` suffix the way older Spring defaults did — every
  `@RequestMapping` needs `.htm` explicit in the path.
- **JSTL taglib resolution errors** (`cannot be resolved` for
  `http://java.sun.com/jsp/jstl/core`): `javax.servlet:jstl` alone doesn't register it —
  add `taglibs:standard`, pinned to a real version.
- **"missing dispatcher for tool" in the logs**: `ActiveToolComponent.register()` requires
  a servlet literally named after the tool id (`context.getNamedDispatcher(toolId)`) —
  register a second `<servlet>`/`<servlet-mapping>` under that name reusing the same
  `DispatcherServlet`.
- **A page 404s with "JSP file [...] not found" only when reached by clicking the tool
  inside a real site — but works via a direct URL to the webapp**: the portal's request
  wrapping (`ActiveToolComponent.WrappedRequest`) hardcodes `getServletPath()` to `""`,
  which breaks Jasper's JSP *forward* resolution (though not *include*). Fixed here by
  setting `alwaysInclude=true` on the `InternalResourceViewResolver` bean.
- **The tool's very first landing page (the bare placement URL) 404s, though every named
  `.htm` page works**: the portal's first forward into a fresh placement carries an empty
  tool path, which the container's `<welcome-file-list>` doesn't handle (welcome files only
  resolve on a fresh top-level request, not an internal forward) — map `""`/`"/"`
  explicitly.
- **The real `gradebook.updateItemScore` event's site id is never available via
  `event.getContext()`**: `GradingServiceImpl.postEvent` always builds the event via an
  overload that hardcodes a null context — parse the site id and student id from the
  resource string instead (`/gradebook/<siteId>/<assignmentName>/<studentUid>/<grade>/
  student`).
- **Background work submitted to a plain `ExecutorService` from inside a transactional
  method silently fails to save**: self/private calls bypass Spring's AOP proxy, so there's
  no active transaction — wrap writes in an explicit `TransactionTemplate`, and always log
  exceptions in background tasks (a swallowed `Future` exception looks identical to
  success).

## License

Apache License 2.0 — see [LICENSE](LICENSE).
