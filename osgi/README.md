# MangalaGo OSGi runtime

Use Java 17 or newer, Maven, Docker Compose, and the Node.js version required by the shared React frontend.

## Start the Penang demo

1. From the repository root, open a terminal and start the separate OSGi database and Apache Felix.

   ```powershell
   cd osgi
   docker compose -p mangalago-osgi up -d --wait postgres
   mvn package biz.aQute.bnd:bnd-run-maven-plugin:7.1.0:run
   ```

2. Leave Felix running. From the repository root in another terminal, start the existing React frontend in OSGi mode.

   ```powershell
   cd frontend
   npm.cmd ci
   npm.cmd run dev -- --mode osgi --host 127.0.0.1 --port 5174 --strictPort
   ```

3. Open [My Trips](http://127.0.0.1:5174/trips), choose **Penang trip**, and open **Flights** and **Hotels**.

In OSGi mode, the Penang trip is a sample fixture. Use the existing flight and hotel forms to add and edit bookings, set cabin allowance, and change reservation status. These changes are saved to the OSGi demo database. Vite sends `/api` requests to Felix at `127.0.0.1:8081`. The normal `npm.cmd run dev` command still selects Spring Boot.

## Verify the runtime

Open the [health endpoint](http://127.0.0.1:8081/api/health). Expect HTTP 200 and `{"status":"UP","runtime":"osgi"}`. `local.bndrun` configures the runtime. The `db/penang.sql` fixture is loaded when Docker first creates the OSGi database volume on port `5434`.

Press `Ctrl+C` in each terminal to stop Felix and Vite. Run `docker compose -p mangalago-osgi stop` from `osgi/` to stop the demo database and keep its data.
