CREATE TABLE trips (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text NOT NULL,
    destination text NOT NULL,
    description text NOT NULL,
    start_date date NOT NULL,
    end_date date NOT NULL,
    status text NOT NULL
);

CREATE TABLE flights (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trip_id bigint NOT NULL REFERENCES trips(id),
    airline text NOT NULL,
    flight_number text NOT NULL,
    departure_airport text NOT NULL,
    arrival_airport text NOT NULL,
    departure_time timestamp NOT NULL,
    arrival_time timestamp NOT NULL,
    price numeric(12, 2),
    cabin_allowance_kg numeric(8, 2),
    reservation_status text NOT NULL
);

CREATE TABLE hotels (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trip_id bigint NOT NULL REFERENCES trips(id),
    name text NOT NULL,
    address text NOT NULL,
    city text NOT NULL,
    check_in_date date NOT NULL,
    check_out_date date NOT NULL,
    price_per_night numeric(12, 2),
    reservation_status text NOT NULL
);

INSERT INTO trips (name, destination, description, start_date, end_date, status)
VALUES ('Penang trip', 'Penang', 'Sample trip for the OSGi demo.', '2027-03-12', '2027-03-15', 'PLANNING');

INSERT INTO flights (trip_id, airline, flight_number, departure_airport, arrival_airport,
    departure_time, arrival_time, price, cabin_allowance_kg, reservation_status)
SELECT id, 'AirAsia', 'AS1213', 'KUL', 'PEN', '2027-03-12 10:00', '2027-03-12 11:00',
       400.00, 7.00, 'CONFIRMED'
FROM trips WHERE name = 'Penang trip';

INSERT INTO hotels (trip_id, name, address, city, check_in_date, check_out_date, price_per_night, reservation_status)
SELECT id, 'SHANGQI', 'George Town, Penang', 'George Town', '2027-03-12', '2027-03-14', 300.00, 'CONFIRMED'
FROM trips WHERE name = 'Penang trip';
