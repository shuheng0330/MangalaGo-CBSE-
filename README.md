# MangalaGo CBSE

This travel planner is Group 8’s Alternative Assessment (AA) project for **WIF3006 Component-Based Software Engineering**. It is based on [MangalaGo by Mohamed Abdi](https://github.com/Mabdi59/MangalaGo).

The original app lets users manage trips, activities, flights, hotels, budgets, and packing lists. For the assignment, we plan to extend those features in Spring Boot and OSGi and use the same React UI for both demos.

## Planned module changes

| Module | Modify | Add |
| --- | --- | --- |
| 1. Trip and Group Planning | Enforce valid trip status changes. | Invite members, manage permissions, run group polls, and copy trip plans. |
| 2. Daily Itinerary | Check that activity dates fall within the trip. | Detect scheduling conflicts, find free time slots, reschedule delayed activities, track progress, and generate a daily schedule. |
| 3. Shared Expenses | Calculate spending from recorded expenses. | Split costs, calculate who owes whom, record repayments, and warn when spending exceeds the budget. |
| 4. Flight and Hotel Planning | Track reservations as Pending, Confirmed, or Cancelled. | Find nights without accommodation, compare saved bookings, estimate refunds, manually add confirmed costs without duplicates, and share flight baggage allowances with Module 5. |
| 5. Packing and Travel Readiness | Validate item quantities and required items. | Assign and reassign shared items, check baggage limits and departure readiness, and merge packing lists without duplicates. |

## Project folders

- `backend/` contains the existing Spring Boot REST API and PostgreSQL data access.
- `frontend/` contains the existing React and TypeScript UI.
- `docker-compose.yml` configures the local PostgreSQL database and pgAdmin.
- A separate OSGi backend is planned for the assignment.

## Run the existing app

You need a Java 17 or newer JDK, Maven, Node.js 22.12+, npm, and Docker with Compose.

1. Open Docker Desktop. Clone the assignment repo and start PostgreSQL from the project root.

   ```powershell
   git clone https://github.com/shuheng0330/MangalaGo-CBSE-.git MangalaGo-CBSE
   cd MangalaGo-CBSE
   docker compose up -d --wait postgres
   ```

2. Start Spring Boot in the same terminal. Keep it running on port `8080`.

   ```powershell
   cd backend
   mvn spring-boot:run
   ```

3. Open a second terminal in the project folder and start React.

   ```powershell
   cd frontend
   npm.cmd ci
   npm.cmd run dev
   ```

4. Open [MangalaGo](http://localhost:5173). For a quick check, create a trip to Penang for 12–15 March 2027 and open its **Flights** and **Hotels** tabs. The [trip API](http://localhost:8080/api/trips) returns the trips saved in the local database.

For group work, create your module branch from the assignment repo’s `main` branch.

## License

The original project is by Mohamed Abdi and uses the [MIT License](LICENSE).
