import { useId, useState } from 'react';
import { reservationAPI } from '../services/api';
import type { ComparisonResult, Flight, Hotel, ReservationType } from '../types';

const dateFormat = new Intl.DateTimeFormat('en-GB', {
  dateStyle: 'medium',
  timeZone: 'UTC',
});
const dateTimeFormat = new Intl.DateTimeFormat('en-GB', {
  dateStyle: 'medium',
  timeStyle: 'short',
  timeZone: 'UTC',
});
const priceFormat = new Intl.NumberFormat(undefined, { maximumFractionDigits: 2 });

const optionLabels = ['First', 'Second', 'Third', 'Fourth'];

export default function ReservationComparison({ tripId, type, reservations }: {
  tripId: number;
  type: ReservationType;
  reservations: (Flight | Hotel)[];
}) {
  const selectId = useId();
  const [selections, setSelections] = useState(['', '']);
  const [result, setResult] = useState<{ data: ComparisonResult; reservations: (Flight | Hotel)[] } | null>(null);
  const [comparing, setComparing] = useState(false);
  const [error, setError] = useState('');
  const isFlight = type === 'FLIGHT';
  const kind = isFlight ? 'flight' : 'hotel';
  const options = reservations.flatMap(reservation => reservation.id == null ? [] : [{
    id: String(reservation.id),
    label: 'flightNumber' in reservation
      ? reservation.airline + ' ' + reservation.flightNumber
      : reservation.name + ' (' + dateFormat.format(new Date(reservation.checkInDate)) + ')',
  }]);
  const currentResult = result?.reservations === reservations ? result.data : null;
  const maxSlots = Math.min(optionLabels.length, options.length);
  const optionIds = new Set(options.map(option => option.id));
  const selected = selections.slice(0, maxSlots).map(id => optionIds.has(id) ? id : '');

  if (options.length < 2) {
    return null;
  }

  const updateSelections = (next: string[]) => {
    setSelections(next);
    setResult(null);
    setError('');
  };

  const compare = async () => {
    setComparing(true);
    setError('');
    setResult(null);
    try {
      const { data } = await reservationAPI.compare(tripId, type, selected.map(Number));
      setResult({ data, reservations });
    } catch {
      setError('Could not compare these bookings. Refresh the page and try again.');
    } finally {
      setComparing(false);
    }
  };

  const formatWhen = (value: string) => isFlight
    ? dateTimeFormat.format(new Date(value + 'Z'))
    : dateFormat.format(new Date(value));

  return (
    <section className="item-card reservation-comparison" aria-label={'Compare saved ' + kind + 's'}>
      <h3>Compare saved {kind}s</h3>
      <div className="reservation-comparison-options">
        {selected.map((value, index) => {
          const id = selectId + '-' + index;
          return (
            <div className="form-group" key={id}>
              <label htmlFor={id}>{optionLabels[index]} {kind}</label>
              <select id={id} value={value} disabled={comparing} onChange={event => {
                const next = [...selected];
                next[index] = event.target.value;
                updateSelections(next);
              }}>
                <option value="">Choose a {kind}</option>
                {options.map(option => (
                  <option key={option.id} value={option.id} disabled={option.id !== value && selected.includes(option.id)}>
                    {option.label}
                  </option>
                ))}
              </select>
            </div>
          );
        })}
      </div>
      <div className="reservation-comparison-actions">
        <button type="button" className="btn btn-primary" disabled={selected.some(id => !id) || comparing}
          onClick={() => void compare()}>
          {comparing ? 'Comparing...' : 'Compare'}
        </button>
        {selected.length < maxSlots && (
          <button type="button" className="btn btn-secondary" disabled={comparing}
            onClick={() => updateSelections([...selected, ''])}>
            Add another option
          </button>
        )}
        {selected.length > 2 && (
          <button type="button" className="btn btn-secondary" disabled={comparing}
            onClick={() => updateSelections(selected.slice(0, -1))}>
            Remove last option
          </button>
        )}
      </div>
      {error && <p className="reservation-error" role="alert">{error}</p>}
      {currentResult && (
        <div className="reservation-comparison-result">
          <table aria-label={'Saved ' + kind + ' comparison'}>
            <thead>
              <tr>
                <th scope="col">Details</th>
                {currentResult.options.map(option => <th key={option.id} scope="col">{option.name}</th>)}
              </tr>
            </thead>
            <tbody>
              <tr>
                <th scope="row">{isFlight ? 'Departure' : 'Check-in'}</th>
                {currentResult.options.map(option => <td key={option.id}>{formatWhen(option.startsAt)}</td>)}
              </tr>
              <tr>
                <th scope="row">{isFlight ? 'Arrival' : 'Checkout'}</th>
                {currentResult.options.map(option => <td key={option.id}>{formatWhen(option.endsAt)}</td>)}
              </tr>
              <tr>
                <th scope="row">{isFlight ? 'Price' : 'Price per night'}</th>
                {currentResult.options.map(option => (
                  <td key={option.id}>{option.price == null ? 'Not entered' : priceFormat.format(option.price)}</td>
                ))}
              </tr>
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
