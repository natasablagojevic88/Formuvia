# Formuvia with Docker

PostgreSQL 18 and Formuvia (`harbor.formuvia.net/formuvia/formuvia`) on their own network.
The full description, step by step, is in the guide: [Installation → Docker](https://www.formuvia.net/install/docker.html).
The database starts first; Formuvia starts only once `pg_isready` answers, and on its first
start creates the tables and the user `admin` by itself.

The image holds Tomcat with Formuvia (API and web client together) as the root application,
so it is reached at `http://<host>:<APP_PORT>/` and its API at `/api/...`.

## What is set from outside

Formuvia reads an environment variable with the same name as a key of `application.properties`
and uses it instead of the value packed in the image. The stack sets:

| Key in the application | From | Meaning |
|---|---|---|
| `database.url` | `DB_NAME` | `jdbc:postgresql://db:5432/<DB_NAME>` – the database by its service name |
| `database.username` / `database.password` | `DB_USER` / `DB_PASSWORD` | the same user PostgreSQL is created with |
| `admin.default.password` | `ADMIN_PASSWORD` | password of `admin`, used only when the database is empty |
| `cors.url` | `CORS_URL` | the address the browser opens the application on |
| `cookie.secure` | `COOKIE_SECURE` | `false` by default, because the stack serves plain http; `true` once it is reached over HTTPS |
| `files.path` | – | `/opt/formuvia-files`, the volume of uploaded files |

Any other key of `application.properties` can be added under `environment:` of `app` the same way,
e.g. `default.language: sr-Latn-RS`.

## Volumes

| Docker volume | In the container |
|---|---|
| `formuvia_postgres_data` (`POSTGRES_VOLUME`) | `/var/lib/postgresql` (PostgreSQL 18 keeps its files in `18/docker` under it) |
| `formuvia_files` (`FILES_VOLUME`) | `/opt/formuvia-files` |

Docker creates both on the first start. `docker compose down` keeps them; only
`docker compose down -v` or `docker volume rm` deletes them, and with them the database and the files.

Backup:

```bash
docker compose exec db pg_dump -U formuvia -Fc formuvia > formuvia.dump
docker run --rm -v formuvia_files:/data -v "$PWD":/backup alpine tar czf /backup/formuvia-files.tgz -C /data .
```

## Network

`formuvia-net`, `172.30.0.0/24`: the database is `172.30.0.1`, the application `172.30.0.2`.
Docker would give `.1` to the gateway, so the gateway is moved to `172.30.0.254`.
The application reaches the database by the name `db`, so the addresses matter only to whoever
looks at the network from outside. Pick another subnet if `172.30.0.0/24` is already in use on the host.

## Running

### Command line

```bash
cp .env.example .env
# fill in DB_PASSWORD and ADMIN_PASSWORD, and the rest as needed
docker compose up -d
docker compose logs -f app
```

### Portainer

*Stacks → Add stack → Web editor*: paste `docker-compose.yml`, and under *Environment variables*
add at least `DB_PASSWORD` and `ADMIN_PASSWORD` (or load `.env` with *Load variables from .env file*).

## Updating

```bash
docker compose pull app
docker compose up -d app
```

The database and the files stay; Formuvia adds the tables and columns a new version needs when it starts.

## Notes

- `DB_PASSWORD` is taken by PostgreSQL only when the volume `formuvia_postgres_data` is empty. Changing it later in
  `.env` does not change the password in the database: change it there as well
  (`ALTER USER formuvia PASSWORD '...'`).
- `ADMIN_PASSWORD` is used only when there is no user `admin` yet.
- `CORS_URL` must be exactly the address in the browser (scheme, host and port), e.g.
  `https://formuvia.example.com`.
- Behind a proxy that does HTTPS, set `COOKIE_SECURE=true` and point the proxy at `APP_PORT`.
