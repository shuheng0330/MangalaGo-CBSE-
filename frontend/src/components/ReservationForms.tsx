import { useId, useState } from 'react';
import type { FormEvent, ReactNode } from 'react';
import type { Flight, Hotel } from '../types';
import '../pages/CreateTrip.css';

type FieldProps = {
  name: string;
  label: string;
  value?: string | number | null;
  type?: string;
  required?: boolean;
  min?: string;
  step?: string;
};

function Field({ name, label, value, ...input }: FieldProps) {
  const id = useId();
  return (
    <div className="form-group">
      <label htmlFor={id}>{label}</label>
      <input id={id} name={name} defaultValue={value ?? ''} {...input} />
    </div>
  );
}

function ReservationForm({ title, onSave, onClose, children }: {
  title: string;
  onSave: (data: FormData) => Promise<void>;
  onClose: () => void;
  children: ReactNode;
}) {
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setSaving(true);
    setError('');
    try {
      await onSave(data);
    } catch {
      setError('Could not save the reservation. Check the details and try again.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="trip-form reservation-form" aria-label={title} onSubmit={submit}>
      <h3>{title}</h3>
      <fieldset disabled={saving} className="reservation-fields">
        {children}
      </fieldset>
      {error && <p className="reservation-error" role="alert">{error}</p>}
      <div className="form-actions">
        <button type="button" className="btn btn-secondary" disabled={saving} onClick={onClose}>Cancel</button>
        <button type="submit" className="btn btn-primary" disabled={saving}>
          {saving ? 'Saving…' : 'Save'}
        </button>
      </div>
    </form>
  );
}

function text(data: FormData, name: string) {
  return String(data.get(name) ?? '').trim();
}

function optionalNumber(data: FormData, name: string) {
  const value = text(data, name);
  return value === '' ? undefined : Number(value);
}

export function FlightForm({ flight, onSave, onClose }: {
  flight?: Flight;
  onSave: (details: Flight) => Promise<void>;
  onClose: () => void;
}) {
  return (
    <ReservationForm title={flight ? 'Edit flight' : 'Add flight'} onClose={onClose} onSave={data => onSave({
      ...flight,
      airline: text(data, 'airline'),
      flightNumber: text(data, 'flightNumber'),
      departureAirport: text(data, 'departureAirport'),
      arrivalAirport: text(data, 'arrivalAirport'),
      departureTime: text(data, 'departureTime'),
      arrivalTime: text(data, 'arrivalTime'),
      price: optionalNumber(data, 'price'),
      cabinAllowanceKg: optionalNumber(data, 'cabinAllowanceKg') ?? null,
    })}>
      <Field name="airline" label="Airline" value={flight?.airline} required />
      <Field name="flightNumber" label="Flight number" value={flight?.flightNumber} required />
      <Field name="departureAirport" label="Departure airport" value={flight?.departureAirport} required />
      <Field name="arrivalAirport" label="Arrival airport" value={flight?.arrivalAirport} required />
      <Field name="departureTime" label="Departure date and time" type="datetime-local" step="any" value={flight?.departureTime} required />
      <Field name="arrivalTime" label="Arrival date and time" type="datetime-local" step="any" value={flight?.arrivalTime} required />
      <Field name="price" label="Price" type="number" min="0" step="0.01" value={flight?.price} />
      <Field name="cabinAllowanceKg" label="Cabin allowance per traveler (kg)" type="number" min="0" step="0.01" value={flight?.cabinAllowanceKg} />
    </ReservationForm>
  );
}

export function HotelForm({ hotel, onSave, onClose }: {
  hotel?: Hotel;
  onSave: (details: Hotel) => Promise<void>;
  onClose: () => void;
}) {
  return (
    <ReservationForm title={hotel ? 'Edit hotel' : 'Add hotel'} onClose={onClose} onSave={data => onSave({
      ...hotel,
      name: text(data, 'name'),
      address: text(data, 'address'),
      checkInDate: text(data, 'checkInDate'),
      checkOutDate: text(data, 'checkOutDate'),
      pricePerNight: optionalNumber(data, 'pricePerNight'),
    })}>
      <Field name="name" label="Hotel name" value={hotel?.name} required />
      <Field name="address" label="Address" value={hotel?.address} required />
      <Field name="checkInDate" label="Check-in date" type="date" value={hotel?.checkInDate} required />
      <Field name="checkOutDate" label="Check-out date" type="date" value={hotel?.checkOutDate} required />
      <Field name="pricePerNight" label="Price per night" type="number" min="0" step="0.01" value={hotel?.pricePerNight} />
    </ReservationForm>
  );
}
