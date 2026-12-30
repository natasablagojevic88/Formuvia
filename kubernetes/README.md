# Formuvia on Kubernetes

Puts Formuvia and PostgreSQL 18 on a cluster with **Traefik** (k3s has it already), with one command.
The full description, step by step, is in the guide: [Installation → Kubernetes](https://www.formuvia.net/install/kubernetes.html).

```bash
cp .env.example .env     # set at least HOST, DB_PASSWORD and ADMIN_PASSWORD
./install.sh
```

| File | What is in it |
|---|---|
| `.env.example` | Every setting, with its default value |
| `install.sh` | Reads `.env`, makes the namespace, the passwords and the certificate, applies the rest and waits until it runs. Run it again after a change of `.env`. `./install.sh --show` only prints the result. |
| `formuvia.yaml` | Volumes, deployments and services of the database and of the application, the Traefik middlewares, and the Ingresses: port 80 only redirects to https |

Without a certificate of your own (`CERT_FILE`, `KEY_FILE`) the script makes one with openssl; the browser warns about it.

The application reaches the database over the service `formuvia-db`. Both services are `ClusterIP`, so from outside
everything goes through Traefik, where the middleware `formuvia-headers` removes a forged `X-Forwarded-Tls-Client-Cert`
(see [Webhook calls with a certificate](../README.md#webhook-calls-with-a-certificate)).
