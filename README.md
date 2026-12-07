# Deli Inventory Management System

The CSC480 capstone tracks stock, shipments, usage, waste, and daily review for one deli. Open this project folder in VS Code. Spring Boot runs on port 9020. Angular runs on port 4200 and forwards API requests to Spring Boot.

## Run locally

Use JDK 25, Node.js 24 with npm, Docker Desktop, and the [Extension Pack for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-pack). Maven is managed by the backend project. Angular and Angular Material are installed by npm.

1. Start Docker Desktop. On a new machine, copy `.env.example` to `.env` and choose a local database password. The local `.env` is ignored by Git.
2. From the project root, run `.\scripts\start-db.cmd`. It starts PostgreSQL and displays the container status. Use `docker compose ps postgres` to check it again. To inspect the database with a PostgreSQL extension, connect to `127.0.0.1:5432`, database `deli_inventory`, user `deli`, with the password from `.env`.
3. In VS Code, open **Run and Debug**, select **Deli Inventory Backend**, and press **F5**. The launcher reads the same `.env`, starts the Maven project's Spring Boot main class with the demo profile, and uses port 9020. Liquibase creates or updates the database schema.
4. In a terminal at the project root, start the frontend.

   ```powershell
   Set-Location frontend
   npm.cmd ci
   npm.cmd run watch
   ```

   Run `npm ci` on a fresh checkout or after the lockfile changes. The watch command runs `ng serve` with live reload. Restart it after modifying `proxy.conf.json`.

Browse to [http://127.0.0.1:4200](http://127.0.0.1:4200). The demo profile seeds 16 deli items and three accounts. Cheddar Cheese and Romaine Lettuce start below their minimum stock thresholds so you can try the low-stock view. All demo accounts use the password `DeliDemo-2026`.

| Sign-in | Available work |
| --- | --- |
| `employee` | Check stock and history. Record usage and waste. |
| `manager` | Receive shipments, record linked corrections, and finalize daily audits. Also has employee access. |
| `admin` | Maintain the item catalog and create staff accounts. Also has manager access. |

Stop Angular with Ctrl+C and the backend with the VS Code debugger. From the project root, `docker compose stop postgres` stops the database while keeping its data in the named volume.

## Verify the project

- In `frontend`, run `npm run check` for lint, Vitest, and the production build. Use `npm run test:watch` to rerun tests when files change.
- In `backend`, run `mvnw.cmd verify` to run the backend tests and package the JAR.
- Each Angular page has a component folder under `frontend/src/pages` with its template and any tests. Shared components follow the same layout, and the API client and tests live together in `frontend/src/api`. The Material shell owns the sidebar. Shared code manages session access, stock data, retry IDs, and the movement table.
- One sample workflow starts with 100 lb of Turkey. Receive 20 lb, use 30 lb, and log 5 lb of waste. The balance should be 85 lb before and after audit finalization.

## Recipe presets

In **Inventory**, use **Record from recipe** to preview the ingredient quantities for a batch. The three demo choices are **Turkey sandwich meal** with bottled water and potato chips, **Turkey sandwich**, and **Ham and Swiss sandwich**. Enter the number of servings and uncheck anything omitted from the batch, such as tomatoes. The demo portions are 6 oz of meat per sandwich, so three sandwiches use 1.125 lb of meat. The app saves the included ingredients together as usage movements for the daily audit.

## Inventory rules

- PostgreSQL retains current quantities, movements, authors, and finalized audits. Each submission updates stock and history in one transaction. Retrying the same request returns the original movement or shipment.
- Items have one base unit. Entries cannot drive stock below zero. An inactive item retains its history. A stale catalog edit must be reopened after refresh.
- An audit covers one calendar day in the store's time zone (`America/Denver` by default). Managers can review their own entries. Finalization closes the day and saves the reviewed figures without posting stock again. A later correction references the original entry.
- Physical counts are optional. A mismatch requires a note. Record a linked correction when stock must change.
- The Inventory screen periodically refreshes displayed stock. If a submission may have reached the server before the connection dropped, refresh and retry the same entry to reuse its ID.

## Deploying to another environment

Use a separate PostgreSQL instance or container with its own persistent volume and credentials. Supply `DELI_DB_URL`, `DELI_DB_USER`, and `DELI_DB_PASSWORD` for that environment. Supply `DELI_ADMIN_PASSWORD` for the initial administrator on an empty database and leave the demo profile off. Serve the built Angular app and the API under one HTTPS origin. Configure the web server to serve Angular's `index.html` for client-side paths such as `/inventory` and forward `/api` to Spring Boot.
