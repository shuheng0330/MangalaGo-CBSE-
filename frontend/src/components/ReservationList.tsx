import { useId, useRef, useState, type ReactNode } from 'react';
import type { Flight, Hotel, ReservationType } from '../types';

function matchesAllowance(allowance: Flight['cabinAllowanceKg'], filter: string) {
  switch (filter) {
    case 'at-least-seven':
      return allowance != null && allowance >= 7;
    case 'under-seven':
      return allowance != null && allowance < 7;
    case 'not-entered':
      return allowance == null;
    default:
      return true;
  }
}

export default function ReservationList<T extends Flight | Hotel>({ type, reservations, renderCard }: {
  type: ReservationType;
  reservations: T[];
  renderCard: (reservation: T) => ReactNode;
}) {
  const id = useId();
  const searchInput = useRef<HTMLInputElement>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [cabin, setCabin] = useState('');
  const kind = type === 'FLIGHT' ? 'flights' : 'hotels';
  const query = search.trim().toLowerCase();
  const filtered = reservations.filter(reservation => {
    if (status && (reservation.reservationStatus ?? 'PENDING') !== status) {
      return false;
    }
    if ('flightNumber' in reservation) {
      const { airline, flightNumber, departureAirport, arrivalAirport, cabinAllowanceKg } = reservation;
      return matchesAllowance(cabinAllowanceKg, cabin)
        && [airline, flightNumber, departureAirport, arrivalAirport].join(' ').toLowerCase().includes(query);
    }
    const { name, address, city } = reservation;
    return [name, address, city].join(' ').toLowerCase().includes(query);
  });

  if (reservations.length === 0) {
    return <p className="empty-message">No {kind} added yet.</p>;
  }

  const clearFilters = () => {
    setSearch('');
    setStatus('');
    setCabin('');
    searchInput.current?.focus();
  };

  return (
    <>
      <div className="reservation-list-filters" role="search" aria-label={'Filter saved ' + kind}>
        <div className="reservation-list-controls">
          <div className="form-group reservation-list-search">
            <label htmlFor={id + '-search'}>Search {kind}</label>
            <input id={id + '-search'} ref={searchInput} type="search" value={search}
              placeholder={type === 'FLIGHT' ? 'Airline, flight number or airport' : 'Name, address or city'}
              onChange={event => setSearch(event.target.value)} />
          </div>
          <div className="form-group">
            <label htmlFor={id + '-status'}>Status</label>
            <select id={id + '-status'} value={status} onChange={event => setStatus(event.target.value)}>
              <option value="">All statuses</option>
              <option value="PENDING">Pending</option>
              <option value="CONFIRMED">Confirmed</option>
              <option value="CANCELLED">Cancelled</option>
            </select>
          </div>
          {type === 'FLIGHT' && (
            <div className="form-group">
              <label htmlFor={id + '-cabin'}>Cabin allowance</label>
              <select id={id + '-cabin'} value={cabin} onChange={event => setCabin(event.target.value)}>
                <option value="">Any allowance</option>
                <option value="at-least-seven">7 kg or more</option>
                <option value="under-seven">Under 7 kg</option>
                <option value="not-entered">Not entered</option>
              </select>
            </div>
          )}
        </div>
        <div className="reservation-list-summary">
          <p role="status">{filtered.length} of {reservations.length} {kind} shown</p>
          {(search || status || cabin) && (
            <button type="button" className="btn btn-secondary" onClick={clearFilters}>Clear filters</button>
          )}
        </div>
      </div>
      {filtered.length === 0 ? (
        <p className="empty-message">No {kind} match your search or filters.</p>
      ) : (
        <div className="items-list">{filtered.map(renderCard)}</div>
      )}
    </>
  );
}
