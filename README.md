# Formuvia

Formuvia is a platform for building business applications on PostgreSQL, from inside the application itself. You describe what you need on the screen - a menu, a table, the fields of its form - and Formuvia creates the table in the database and gives you the list, the form, the permissions and the history of every record. There is no migration to write and nothing to redeploy.

📖 **[User guide](https://www.formuvia.net/)** (English and Serbian) · 🐳 **[Install](https://www.formuvia.net/install/)** (Docker, Tomcat, Kubernetes) · 💻 **[Web client](https://github.com/natasablagojevic88/FormuviaFront)**

![The list of invoices, a table made in Formuvia: filters under the columns, totals, Excel export and import](https://raw.githubusercontent.com/natasablagojevic88/FormuviaFront/main/docs/public/screenshots/en/table.png)

## How it works

Say you want to keep invoices and have them approved:

1. **Add a table** *Invoices* in the [Model](https://www.formuvia.net/model.html), and choose the roles that may view, add, change and delete its records. The table is created in the database and appears in the menu.
2. **Lay out its form** in [Form design](https://www.formuvia.net/form-design.html): click an empty place in the grid and add a field - number, date, partner picked from another table, amount, file.
3. **Enter data.** Every [table screen](https://www.formuvia.net/tables.html) has filters, sorting, totals, editing in the list, history of changes, and Excel export and import.
4. **Draw the approval** as a [process](https://www.formuvia.net/processes.html): who accepts or rejects the invoice, what happens next, who is notified.
5. **Make a [report](https://www.formuvia.net/reports.html)** from an SQL query or a JasperReports file, and let a job send it by mail every Monday.

| | |
|---|---|
| ![The canvas of Form design](https://raw.githubusercontent.com/natasablagojevic88/FormuviaFront/main/docs/public/screenshots/en/form-design-canvas.png) **Form design** | ![The process designer](https://raw.githubusercontent.com/natasablagojevic88/FormuviaFront/main/docs/public/screenshots/en/process-designer.png) **Processes** |
| ![The model tree with its menus and tables](https://raw.githubusercontent.com/natasablagojevic88/FormuviaFront/main/docs/public/screenshots/en/model-tree.png) **Model** | ![A report with its parameters and result](https://raw.githubusercontent.com/natasablagojevic88/FormuviaFront/main/docs/public/screenshots/en/report-run.png) **Reports** |

## What you get

- **Tables and forms** made by clicking, with links between tables, lists of values, required fields and files
- **Your own logic in the database**: functions that fill in fields, procedures run over a record, triggers
- **Processes** with tasks for users or groups, procedures and notifications
- **Reports**: SQL, JSON and JasperReports (PDF), with parameters and Excel export
- **Jobs** on a timetable: send a report by mail, write it into a file, import Excel files from a folder
- **Connections with other systems**: REST API with keys, webhooks, and RabbitMQ in both directions
- **Users and roles**, and a history of who changed what and when
- **Three languages** (English, Serbian Latin, Serbian Cyrillic), light and dark theme, desktop and phone

SQL is needed only for reports and for logic of your own; tables, forms and data entry need none.

## Two repositories

- **Formuvia** (this one) - the server: a REST API built with Java 25 and Jersey (JAX-RS), packaged as a WAR and backed by PostgreSQL. The installation of the whole application, with Docker or by hand, is described here.
- **[FormuviaFront](https://github.com/natasablagojevic88/FormuviaFront)** - the web client (Angular) and the source of the user guide.

To try it out, go to [Running with Docker](#running-with-docker). The next section describes the server in detail, for developers and administrators.

## The server in detail

- Login with cookie-based sessions (HTTP-only access token, automatically refreshed)
- Sign-in code by mail: the system settings (`system_configuration`, `GET`/`POST /api/system-configuration`, administrator only) hold whether a login asks for a code, the mail server it goes through, how many times a code may be tried and the mail itself, with `#CODE#` where the code stands. The login then answers with the header `Use-Mfa: true` and a short-lived cookie, and `POST /api/login/code` with the code from the mail starts the session
- Role-based access (`admin`, `user`), with roles assigned per user
- User administration (list with paging, filtering and sorting; create, edit, delete)
- Change own password
- Start page: `/api/home` gives the signed-in user, in one call, the latest five of each - the active tasks waiting for them or one of their groups, the jobs of the scheduler they may see with the outcome of the last run, and the rows they added, changed or deleted lately (read from `track`), each with the translated name of its table and the identifiers the client opens the record with
- Export of table data to Excel (`.xlsx`)
- Excel entry template for a table defined through the model: translated column labels (required ones in red), per-type format, width and input check, drop-downs for codebooks, and the mapping of columns to fields - all on hidden sheets of the same file
- Import of a filled-in template: every row goes through the same checks as an entry on the form, in one transaction - the first row that cannot be accepted stops the import and the answer says which row it was
- Model: menus and tables defined through the application; a new table is created in the database, with separate roles for viewing, adding, editing and deleting its data
- Data in those tables: listing with paging, filtering and sorting, the form definition for one record, the history of a record, and adding, changing and deleting a record, each guarded by the role the model defines for that action
- Form designer: the fields of a table are defined through the application – data type, position in the entry dialog, default value and list of values (each given as a single `SELECT`, validated before it is saved), and a link to another table used as a codebook, which creates the foreign key in the database; deleting a field drops its column
- Values worked out by the database: a field of a form can carry the name of a database function that takes the record as `json` and returns `json`; when the client reports that the field was changed, the record is handed to that function and the record it returns is sent back, so one field can fill in or correct the others. The functions a field may be given are read from `information_schema.routines` of the current schema
- Procedures on a table: a table of the model can be given procedures of the database, each under a name of its own (`model_procedure`). The client runs one over a single record; the server checks the name against `information_schema.routines`, calls it with the identifier of that record and answers with the record as it stands afterwards. Running one asks for the role that may change the record
- Triggers on a table: a table of the model can be given triggers of the database (`model_trigger`), each one a function returning `trigger`, set to run before or after an insert, an update or a delete, with a `WHEN` condition of its own. Saving the entry creates the trigger in the database and deleting it drops it; the function is checked against `information_schema.routines` beforehand. Only an administrator sets them, and nothing in the API runs them - the database does, on every write of a row
- Reports on a table: a table of the model can be given reports of JasperReports (`model_jasper`), each one a report compiled by Jaspersoft Studio and stored as a file of its own. The uploaded file is read with `JRLoader` before it is accepted and has to be a compiled report that takes a parameter `id` of type `java.util.UUID`, the record the report is made over; deleting the entry deletes the stored file with it. Only an administrator sets them
- File upload: a file of a record is stored on the file system under `files.path`, in a folder of the date it arrived, and the record keeps the identifier it was stored under (column type `FILE`)
- Mail servers: the servers the application sends mail through are written down in the application itself (`smtp`), not in `application.properties` - a name of its own, the address mail is sent from, the server and its port, the protection of the connection (none, STARTTLS or SSL/TLS) and, when the server asks for one, the user it signs in as. The password is stored and never sent back to the client. Only an administrator sets them, and each server can be tried out with a test mail. Every mail the application sends is written down in `mail_log` - the server it went through, the recipient, the subject, the text, whether it left and, when it did not, why
- RabbitMQ servers: the RabbitMQ servers jobs send to are written down in the application itself (`rabbit_server`), not in `application.properties` - a name of its own, the host and its port, the virtual host, whether the connection uses TLS, and the user it signs in as. The password is required for a new server, kept when a change leaves it empty, and never sent back to the client. Only an administrator sets them (`/api/rabbitmq-server`), and `GET /api/rabbitmq-server/check-connection/{id}` answers 204 when the connection the application holds to that server works. The application opens one long-lived connection per server when it starts (named `formuvia@<HOSTNAME>`, so it can be told apart in the management console), recovers it by itself when the broker comes back, and closes it on shutdown; a server that cannot be reached at start is only logged, and is tried again when a job needs it
- RabbitMQ queues of a table (`model_rabbit`): a table can be tied to queues on a RabbitMQ server (`/api/model/rabbitmq`, administrator only) - one queue per link, the exchange and routing key it is bound by, and whether a message may insert, update or delete records. A queue and an exchange of one server belong to one link only, and the server, queue, exchange and routing key are fixed once the link is saved. After a link is saved, and for every link when the application starts, the application creates on the broker what is missing - a durable queue with the default type of the virtual host and a durable `direct` exchange - and binds them; deleting a link or the table, or switching a link off, deletes the queue (with its messages) and the exchange. This runs in the background and failures are only logged. The RabbitMQ user therefore needs the configure, write and read permissions on the virtual host. The application listens to the queue of every active link and handles one message at a time: `type` is `INSERT`, `UPDATE` or `DELETE`, the body is the same JSON as for the REST API of a table. The outcome goes to `reply_to`, when it is given, with the `correlation_id` (or `message_id`) of the message, and every message is kept in `rabbit_log`. A message that cannot be written is acknowledged too, not returned to the queue.
- Multilingual texts: English (`en-US`), Serbian Latin (`sr-Latn-RS`), Serbian Cyrillic (`sr-RS`). Which of them an installation serves stands in `language.list`, and the texts themselves can be changed without touching the WAR - on the screen of translations (`translation`, `/api/translation`, administrator only: a key and its text in each language, which wins over everything else and reaches every instance through the database listener), or in a folder of its own with one file per language (`resource.bundle.path`); a text found in either is used in place of the one the application brings
- Schema transfer: `POST /api/export-schema` (administrator only) returns what was built in the application - roles, tables with their columns, conditions, Jasper files, procedures and triggers, reports, jobs, mail and RabbitMQ servers and translations - as one JSON file, without records, users, processes, REST API and webhook keys and the RabbitMQ queues of the tables. The functions and procedures the model uses go along by themselves; `GET /api/export-schema/routines` lists all of them, and the others to be added are sent in the body. The passwords of the mail and RabbitMQ servers are in it as plain text, so keep it like a backup of the database. `POST /api/import-schema/{id}` builds everything from such a file, uploaded first with `POST /api/file-upload`, in a new installation whose schema has the same name; the PostgreSQL extensions the functions use must already be there
- Processes (BPM): a table of the model can be given processes (`bpm_model`, `bpm_item`, `bpm_item_previous`) through `/api/bpm-model/...`, for the admin role alone - steps that are a task a user or a process user group accepts or rejects, a procedure of the database or a notification to chosen users or to a group (a task or a notification is given to users or to a group, never both), each with an optional entry condition in SQL; a step can come after several steps and wait for at least N of them. Every process names the mail server its notifications go through. A process is started on a record (`/api/bpm-process-execute/{processId}/{dataId}`, with the update role of the table): steps that are not tasks run at once, and a task stops the run until it is decided. While a process runs on a record, the record cannot be changed or deleted nor its procedures run, the same process cannot be started on it again, and the process cannot be changed or deleted. A user lists their active tasks (`/api/bpm-process-execute/list-task`), opens one with its record (`show-task/{taskId}`), takes a task of a group or gives it back (`take-task`, `return-task`), and decides a task of their own (`answer/{taskId}`): ACCEPT or REJECT writes the change columns of the step, runs the procedure after the decision and goes on along that branch, ending the process where the branch ends; FORWARD gives the task to another active user (`all-users` lists them). With the view role of the table, the processes started on a record (`/api/model/process/list/{modelId}/{id}`) and the steps one run went through (`/api/model/process/list/{processId}`) can be read
- Process user groups: named groups of users (`bpm_group`, `bpm_group_user`) kept through `/api/bpm-group/...`, for the admin role alone; a task of a process can be given to a group and a notification sent to one (`/api/bpm-model/all-groups`)
- Notifications: a user reads their own notifications, unread or all of them as a paged table, and marks one as read or unread; the client is kept up to date over a WebSocket
- Database schema is created and updated automatically on startup – no manual migrations
- Scheduled jobs (Quartz): the jobs of the application itself - listening to the database, checking that connection and cleaning up expired sessions - and the jobs a report is given through the application (`job_item`, `job_cron`). A job of a report says what is to be done with it (send it by mail through one of the mail servers, write it into a file on the server as Excel or CSV, only run it, or send a JSON report to RabbitMQ) and when: for every unit of time - minutes, hours, day of the month, month, day of the week, year - either any value, a step (`*/n`) or a list of values, out of which the server builds the cron expression of the trigger. A job is kept in the database of the scheduler (`quartz.database.start`), so it stands there after a restart as well; a job that is switched off is unscheduled without being deleted, a deleted one is taken out of the scheduler together with its row, and the name of a job cannot be changed, because the scheduler holds the job under it. When such a job fires the server does the work itself: it sends the report by mail - in the mail itself as an HTML table, or along with it as a CSV, an Excel file or a Jasper PDF - writes that file into the folder of the job, only runs the report over the data, or publishes the JSON of a JSON report as one persistent message (`RABBITMQ_SEND`: the RabbitMQ server, exchange and routing key of the job; the message id and the correlation id are the id of the run; the job can also give the message a type and the queue the other system answers to, `reply_to`, which has to exist already) - with publisher confirms and `mandatory`, so a run fails when the exchange is missing or no queue takes that routing key. Formuvia declares nothing on the broker for sending: the receiving system owns its exchanges and queues. Every run is written down (`job_log`) with its outcome and, if it failed, the error, which is also sent to the address for errors the job carries, through the mail server of that job - so a job that carries such an address needs a mail server as well, whatever else it does. The jobs of the scheduler are read back through `/api/job/list` and `/api/job/{id}`, each with the start, outcome and end of its last run, read from `job_log` (so a run by hand counts, and it stays after a restart), and the next run from the trigger, `/api/job/logs/{id}` gives the runs of one job as a paged table, and `/api/job/execute/{id}` runs one of them at once, beside its timetable; a job is shown only to a user holding the role it is tied to, and a job without a role to the admin role alone
- Import from a folder: a table straight under a menu can be given import jobs (`job_item.model`, job type `IMPORT_FILE`) through `/api/model/job/table/{modelId}` and `/api/model/job`, for the admin role alone; a subtable is refused, because a file cannot say which record its rows belong to. When such a job fires, the server takes every `.xlsx` file in the folder of the job (`file_path`) - or only those whose name begins with `file_name`, when it is set - and imports each one as a whole, the same way as the entry template is imported by hand. A file that went in is moved into `backup` inside that folder, a file that did not into `error`, and both folders are made by the server, so the user Tomcat runs as needs to read the folder and write into it. A run that left a file in `error` is written down as failed, with the names of those files. The rows are written without checking the roles of the table, since only the admin makes such a job
- Webhook of a job: a job of a report, or an import job of a table, can also be run from outside the application (table `webhook`). A key is made for a job, as many as needed, each one 32 random bytes written down in Base64 and kept as it was made; the caller sends `POST /api/execute/webhook/{id}`, where the identifier is the one of the key, and proves itself with `Authorization: Bearer <key>`. This is the only route that is reached without a session, so it is in `apiNonAuthorized`. The server does the same work as when the schedule fires that job and writes the run down in `job_log`; the answer comes back when the job is over. A key that is taken away stops working, while the others keep going, and a key runs the job even when the job is switched off, because that only concerns the trigger. A key can carry the certificate of the calling server (`use_certificate`): it is sent as PEM or Base64, read with `CertificateFactory` as one X.509 certificate valid today - a private key, more than one certificate or an expired one is refused - and kept as Base64 of its DER bytes. Such a key is let through only when the call comes with that same certificate, proved with its private key in the TLS handshake; keys without a certificate do not look at it. Every refusal - an unknown key, a wrong key, a missing or another certificate - is the same 401 with the same message, and it leaves the session of a logged-in user alone (see [Webhook calls with a certificate](#webhook-calls-with-a-certificate)). A process gets keys the same way (`GET /api/webhook/list/processes/{processId}`, `/api/webhook/process`); its call is `POST /api/execute/webhook/processes/{id}/{dataId}`, which starts the process on the record `dataId` of its table without asking for the roles of the table - the key is the permission - while the rules of the start still hold (the same process cannot run twice on one record). The keys of a job are read (as a plain list, `GET`), made and taken away through `/api/webhook/list/jobs/{jobId}`, `/api/webhook/job` and `/api/webhook/{id}`, all three for the admin role alone
- REST API of a JSON report and of a table: from outside the application, a report of the JSON type can be read and records of a table can be added, changed and deleted (table `rest_api`; a key belongs to one report or one table). Keys are made the same way as the keys of a webhook (32 random bytes, an optional certificate), only a JSON report can have one, and they are read, made and taken away through `GET /api/rest-api/list/reports/{reportId}`, `GET /api/rest-api/list/models/{modelId}`, `/api/rest-api/report`, `/api/rest-api/model` and `/api/rest-api/{id}`, for the admin role alone. The caller sends `POST /api/execute/rest-api/{id}` with `Authorization: Bearer <key>` and a JSON object in the body, with values as text. With the key of a report the body holds its parameters (code and value) and the answer is the JSON the report makes, the same as its preview. A key of a table carries three permissions, `canInsert`, `canUpdate` and `canDelete`, and works on records the same way as the form in the application (required columns and column conditions are checked, a record with a running process cannot be changed or deleted): `POST /api/execute/rest-api/{id}` adds the record in the body (column code and value; a body with `id` is refused), `PUT /api/execute/rest-api/{id}` changes the record whose `id` is in the body (the columns not sent keep their values), and `DELETE /api/execute/rest-api/{id}/{dataId}` deletes a record. Adding and changing answer with the stored record. A file column cannot be filled this way. The roles of the report or the table are not checked - the key is the permission - and a refusal is the same 401 as for a webhook. Every path under `/execute/` is reached without a session, so each one has to check its key.
- OpenAPI / Swagger UI documentation

## Requirements

| Tool | Version |
|---|---|
| Java (JDK) | 25 |
| Maven | 3.9+ |
| PostgreSQL | 18+ (uses the built-in `uuidv7()` function) |
| Servlet container | Jakarta Servlet 6.1 (e.g. Apache Tomcat 11) |

## Running with Docker

The quickest way: the image `harbor.formuvia.net/formuvia/formuvia` holds Tomcat with the API and the web client
together, deployed as the root application, and `docker/docker-compose.yml` runs it beside PostgreSQL 18 on a
network of its own, with Docker volumes for the database and for the uploaded files:

```sh
cd docker
cp .env.example .env      # set at least DB_PASSWORD and ADMIN_PASSWORD
docker compose up -d
```

The application is then at `http://localhost:8080/` (the API at `/api/...`). The settings of the application are
given as environment variables named like the keys of `application.properties`, so the image is the same for
every installation. Every setting, the volumes, backups, updating and Portainer are described step by step in the
guide, under [Installation → Docker](https://www.formuvia.net/install/docker.html), and in short in
[`docker/README.md`](docker/README.md).

To install without Docker, download `Formuvia.war` (the API and the web client together) from the
[releases](https://github.com/natasablagojevic88/Formuvia/releases/latest) and follow
[Installation → Tomcat](https://www.formuvia.net/install/tomcat.html); for a cluster there is
[Installation → Kubernetes](https://www.formuvia.net/install/kubernetes.html). The steps below are for building and
deploying the WAR yourself.

## Installation

### 1. Create the database

```sql
CREATE USER formuvia WITH PASSWORD 'change-me';
CREATE DATABASE formuvia OWNER formuvia;
```

Tables, constraints, indexes and the default admin user are created automatically the first time the application starts.

### 2. Configure

Default settings are in `resources/application.properties`. Do not put real passwords there – override values in one of these ways:

- **External properties file** – set `custom.properties.path` to the path of a file containing only the keys you want to override.
- **Environment variables** – any key can be overridden by a variable of the same name, e.g. `files.path=/data/formuvia`. This is the way to configure the application in a container:

  ```sh
  docker run -e "database.password=secret" -e "files.path=/data/formuvia" ...
  ```

  A name with dots cannot be exported from a shell script (`export database.password=…` is not a valid identifier there), so in `setenv.sh` use a system property instead.
- **JVM system properties** – any key can be overridden with `-D<key>=<value>`, e.g. in Tomcat's `bin/setenv.sh`:

  ```sh
  CATALINA_OPTS="$CATALINA_OPTS -Ddatabase.password=secret -Dadmin.default.password=secret"
  ```

The order is: `application.properties` from the WAR, then the external file, then environment variables, then system properties – so `-D` always wins. Only a key that is already known – from `application.properties` or from the external file – can be overridden this way.

Most important settings:

| Key | Description | Default |
|---|---|---|
| `database.url` | JDBC URL | `jdbc:postgresql://localhost:5432/formuvia` |
| `database.username` / `database.password` | Database credentials | `formuvia` / – |
| `database.num.connections` | Connection pool size | `20` |
| `admin.default.password` | Password of the `admin` user created on first start | – |
| `default.language` | `en-US`, `sr-Latn-RS` or `sr-RS` | `en-US` |
| `language.list` | The languages this installation serves, separated by commas | `en-US, sr-RS, sr-Latn-RS` |
| `resource.bundle.path` | Folder outside the WAR with the texts of this installation; empty = only the texts the application brings are used | – |
| `resource.bundle.file.prefix` | Name of the files in that folder, without the language and the extension; it has to be set together with the path | – |
| `cors.url` | Origin of the web client | `http://localhost:4200` |
| `cookie.secure` | Send cookies only over HTTPS | `true` |
| `cookie.same.site` | `Strict`, `Lax` or `None` | `Strict` |
| `cookie.access.token.duration.minutes` | Access token lifetime | `10` |
| `cookie.refresh.token.duration.minutes` | Session lifetime | `10080` (7 days) |
| `cookie.temporary.token.name` | Name of the cookie that holds the login between the password and the sign-in code | `temporary_token` |
| `cookie.temporary.token.duration.minutes` | How long a sign-in code is valid | `5` |
| `cookie.temporary.token.length` | Number of digits of the sign-in code | `8` |
| `webhook.cert.header` | Header in which the proxy in front of Tomcat passes the client certificate of a webhook call; empty = no header is trusted and only a handshake done by Tomcat itself counts (see [Webhook calls with a certificate](#webhook-calls-with-a-certificate)) | `X-Forwarded-Tls-Client-Cert` |
| `forward.ip-adress.header` | Header with the client IP when behind a reverse proxy | `X-Real-IP` |
| `files.path` | Folder where uploaded files are stored; `${user.home}` is replaced with the home of the user running the server | `${user.home}/.formuvia-files` |
| `test.mail.subject.text` | Subject of the test mail sent from *Administration / Mail servers* | `Formuvia - mail working` |
| `excel.date.format` | How a date is shown in an exported Excel file | `dd.MM.yyyy` |
| `excel.date-time.format` | How a date and time together are shown in it | `dd.MM.yyyy HH:mm` |
| `csv.date.format` | How a date is written into a CSV file made by a job | `dd.MM.yyyy` |
| `csv.time.format` | How a time is written into that file | `HH:mm` |
| `csv.date-time.format` | How a date and time together are written into it | `dd.MM.yyyy HH:mm` |
| `quartz.database.start` | Start the scheduler that keeps its jobs in the database; without it the jobs of a report are written down but never scheduled | `true` |
| `database.listen.cron` | How often the changes announced by the database are read | `*/2 * * * * ?` |
| `database.listen.connection.check.cron` | How often that connection is checked | `0 */1 * * * ?` |
| `token.clear.cron` | How often expired sessions are cleaned up | `0 0 */1 * * ?` |
| `rabbit.sync.listener` | How often every instance checks its RabbitMQ listeners: it starts listening to an active link it does not listen to (the broker was down at start or the connection broke) and stops listening to a link that was switched off or deleted | `0 */2 * * * ?` |

**Texts of one installation.** Every text the API sends out – the title of a table, the label of a field, an item
of the menu, a value of a code list, the message of an error, and the names the users themselves gave to their tables
and fields – is looked up by a key, and a key that is not found is sent out as it stands. The first place looked into
is the `translation` table, which an administrator fills in on the screen *Administration / Translations*: a key
with its text in English, Serbian Latin and Serbian Cyrillic, where a language left empty falls through to the next
place. A change there is picked up at once, on every instance, without a restart. Next, `resource.bundle.path`
together with `resource.bundle.file.prefix` adds a folder outside the WAR that is looked into before the texts of the application, so any of those
texts can be changed for one installation without the WAR being rebuilt. With `resource.bundle.file.prefix=my_texts`
that folder holds `my_texts_en_US.properties`, `my_texts_sr_Latn_RS.properties` and `my_texts_sr_RS.properties` – one
file for every language of `language.list` – and each file carries only the keys it changes; everything else still
comes from the application. The files are read as UTF-8, so the letters stand in them as they are, and `\uXXXX`
escapes work as well. The folder is read once, when the application starts, so a changed file is picked up after a
restart; a folder that is not there, and a language that has no file in it, are written into the log.

Adding a language to `language.list` is not enough on its own: the web client offers the languages it was built with,
so a new one has to be added there as well.

Logs are written to the console and to `~/.logs/formuvia.log`. Change the location with `-Dlog.path=/path/to/formuvia.log`.

Settings of the report engine are read separately, from `resources/jasperreports.properties`, which the build puts at the root of the classpath (`WEB-INF/classes`). `net.sf.jasperreports.default.font.name` there decides which font a report uses when it names none of its own. The family it names has to be registered as a font extension on the classpath, otherwise filling a report fails with `JRFontNotFoundException`; `jasperreports-fonts` brings the DejaVu families. A PDF keeps the Serbian letters only with a font that is embedded in it, which is what a font extension does, so the built-in `SansSerif` is not enough.

### 3. Build

```sh
mvn clean package
```

The result is `target/Formuvia.war`, the API on its own; the web client is then served from somewhere else and let in through `cors.url`.

The build runs the unit tests first (JUnit, `src/test/java`), and a failing test stops it before the WAR is made. They need no database, no network and no running server, and take a few seconds:

- the SQL the tables are read with, the named parameters of report queries, and the timetable a job is scheduled by;
- the rules a process and a process user group have to meet before they are saved, run against a database kept in memory;
- the translations: the same keys in all three languages of every `resource_bundle_*` group, and a text for every error key thrown in the code, every table title, field label and enum value;
- `menu.xml` against `menu.xsd`, with every name translated;
- the OpenAPI description of every endpoint;
- with the `FormuviaFront` repository beside this one: that the routes it calls exist here, that the rules for the code of a table and of a column are the same on both sides, and that every page of the menu is a route of the client. Without it these checks are skipped.

`mvn test` runs only the tests; `mvn clean package -DskipTests` builds without them.

To put the client inside the same WAR, as one deployment, run Ant instead (`build.xml`, in this folder, with the `FormuviaFront` repository beside it):

```sh
ant
```

It builds the client first (`FormuviaFront/buildForWar.xml`: `npm install` and `npm run build`), then runs `mvn clean package` here, and then adds `FormuviaFront/dist/FormuviaFront/browser/` into `target/Formuvia.war` beside `WEB-INF`. The client then calls the API at the address it was itself served from, so there is no CORS and nothing to configure on either side.

### 4. Deploy

Copy `Formuvia.war` to Tomcat's `webapps/` directory and start Tomcat. The application is available at:

- API: `http://localhost:8080/Formuvia/api/...`
- Swagger UI: `http://localhost:8080/Formuvia/swagger-ui/index.html`
- OpenAPI spec: `http://localhost:8080/Formuvia/api/openapi.json`
- OpenAPI spec of one module: `http://localhost:8080/Formuvia/api/openapi-module.json?module=report`

The picker in the header of Swagger UI holds the whole application (*All*) and one definition per module; the modules are read from the packages of the controllers, so a new module appears there by itself. Each tag is therefore named after what it holds alone (`Reports`, `Columns`), without the module in front of it, while the schemas carry it (`Report.ReportDTO`) because the whole application in one document would otherwise have two schemas of the same name. The document is written out sorted, so each module stands together.

### Webhook calls with a certificate

A webhook key may carry the certificate of the server that calls it. The caller then sends its certificate and private key along (`curl --cert client.crt --key client.key ...`), which works only over **https**: on plain http curl leaves them out. The client certificate is asked for in the TLS handshake, before the path of the request is known, so whatever terminates TLS asks for it on the whole host, and the server checks it only on `/api/execute/webhook/{id}` and only for a key that carries one. Asking must therefore be **optional** - a caller without a certificate, and every user of the web client, goes on as before - and the issuer is not checked, because the server compares the exact certificate kept on the key.

The server looks for the certificate first in the header named in `webhook.cert.header`, then in the certificate Tomcat holds when it did the handshake itself (`jakarta.servlet.request.X509Certificate`). The header is taken as it is sent by the proxies: PEM or bare Base64, escaped as in a URL, a chain joined with commas (the first one is the caller's own). Anything that is not one certificate valid today counts as no certificate.

**The header can be forged by anyone who reaches Tomcat with it.** Whoever has the public certificate of a key (it is not a secret) could put it into that header without having the private key. A header is safe only when the proxy in front of Tomcat throws away the one the caller sent and writes its own, on **every** host and route that reaches the application, and Tomcat cannot be reached around the proxy (in Kubernetes: a `ClusterIP` service). Without a proxy, set `webhook.cert.header=` (empty).

| Setup | `webhook.cert.header` | The proxy |
|---|---|---|
| Traefik | not set, or `X-Forwarded-Tls-Client-Cert` | `TLSOption` with `RequestClientCert`, a `headers` middleware that removes `X-Forwarded-Tls-Client-Cert`, then `passTLSClientCert` |
| nginx | the header set with `proxy_set_header`, e.g. `X-Client-Cert` | `ssl_verify_client optional_no_ca;` and `proxy_set_header X-Client-Cert $ssl_client_escaped_cert;` (this overwrites what the caller sent) |
| ingress-nginx | `ssl-client-cert` | `auth-tls-verify-client: optional_no_ca` and `auth-tls-pass-certificate-to-upstream: "true"` |
| Tomcat on its own | empty | an HTTPS `<Connector>` with `<SSLHostConfig certificateVerification="optionalNoCA">` |

Traefik on Kubernetes (k3s), in the namespace of the application:

```yaml
apiVersion: traefik.io/v1alpha1
kind: TLSOption
metadata:
  name: client-cert
  namespace: formuvia
spec:
  minVersion: VersionTLS12
  clientAuth:
    clientAuthType: RequestClientCert   # asks, does not require, does not check the issuer
---
apiVersion: traefik.io/v1alpha1
kind: Middleware
metadata:
  name: strip-client-cert
  namespace: formuvia
spec:
  headers:
    customRequestHeaders:
      X-Forwarded-Tls-Client-Cert: ""   # an empty value removes the header the caller sent
---
apiVersion: traefik.io/v1alpha1
kind: Middleware
metadata:
  name: pass-client-cert
  namespace: formuvia
spec:
  passTLSClientCert:
    pem: true
```

and on the Ingress of the application, with the removing middleware **before** the one that writes the certificate:

```yaml
metadata:
  annotations:
    traefik.ingress.kubernetes.io/router.tls.options: formuvia-client-cert@kubernetescrd
    traefik.ingress.kubernetes.io/router.middlewares: formuvia-strip-client-cert@kubernetescrd,formuvia-pass-client-cert@kubernetescrd
```

(`<namespace>-<name>@kubernetescrd`; the removal can also go into a `headers` middleware the Ingress already has.) Traefik 2.x uses `apiVersion: traefik.containo.us/v1alpha1`.

To check, with a key that carries a certificate and a job that changes nothing: the call with `--cert`/`--key` goes through, and a call that only sends the header with the public certificate must get **401**:

```sh
curl -s -o /dev/null -w "%{http_code}\n" -X POST \
     -H "X-Forwarded-Tls-Client-Cert: $(grep -v -- ----- client.crt | tr -d '\r\n')" \
     -H "Authorization: Bearer <key>" https://app.example.com/Formuvia/api/execute/webhook/<id>
```

## First login

Log in with username **`admin`** and the password set in `admin.default.password`. Change this password immediately after the first login (in the web client: click your name in the sidebar).

## Production notes

- Serve the application over **HTTPS** (`cookie.secure=true`).
- With `cookie.same.site=Strict` the web client and the API must be on the same site (e.g. `app.example.com` and `api.example.com`, or both behind one reverse proxy). Set `cors.url` to the exact origin of the web client.
- Put secrets in an external properties file or JVM properties, never in the repository.
- Turn on **gzip** for the answers of the API. JSON goes down to roughly a tenth of its size (`openapi.json`: 149 KB -> 17 KB), and a page of a table behaves the same way. It is a setting of the deployment, not of the application, and it belongs wherever the traffic enters:
  - behind an ingress or a reverse proxy, there: `gzip on` in nginx, or a `compress` middleware in Traefik;
  - on a plain Tomcat, on the `<Connector>`: `compression="on" compressionMinSize="1024"` (`application/json` is in Tomcat's own list of compressible types).

  Nothing changes in the code, and the browser unpacks the answer by itself. Leave the Excel export and uploaded files out of the list of compressed media types - they are packed already.

## License

Copyright (c) 2026 Nataša Blagojević

Formuvia is free software: you may use it, study it, change it and pass it on under the
**GNU Affero General Public License, version 3** – see [LICENSE](LICENSE).

In short: run it for any purpose, business included, and change it as you like. If you run a
changed version and let other people use it over a network, you have to offer those people the
source of your version, under the same licence.

The client carries that offer on screen - a link to the licence and a link to the source stand at
the bottom of the menu and under the sign in card. A changed version points those at its own source
through the `sourceUrl` setting, described in the README of
[FormuviaFront](https://github.com/natasablagojevic88/FormuviaFront#building-for-production).

A commercial licence, without those obligations, is available from the author for anyone who
needs one.

The name *Formuvia* and its logo are not covered by the licence.
