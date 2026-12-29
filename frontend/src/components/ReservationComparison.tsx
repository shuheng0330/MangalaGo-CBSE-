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

export default function ReservationComparison({ tripId, type, reservations }: {
  tripId: number;
  type: ReservationType;
  reservations: (Flight | Hotel)[];
}) {
  const firstId = useId();
  const secondId = useId();
  const [first, setFirst] = useState('');
  const [second, setSecond] = useState('');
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

  if (options.length < 2) {
    return null;
  }

  const compare = async () => {
    setComparing(true);
    setError('');
    setResult(null);
    try {
      const { data } = await reservationAPI.compare(tripId, type, [Number(first), Number(second)]);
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
        <div className="form-group">
          <label htmlFor={firstId}>First {kind}</label>
          <select id={firstId} value={first} disabled={comparing} onChange={event => {
            setFirst(event.target.value);
            setResult(null);
            setError('');
          }}>
            <option value="">Choose a {kind}</option>
            {options.map(option => (
              <option key={option.id} value={option.id} disabled={option.id === second}>{option.label}</option>
            ))}
          </select>
        </div>
        <div className="form-group">
          <label htmlFor={secondId}>Second {kind}</label>
          <select id={secondId} value={second} disabled={comparing} onChange={event => {
            setSecond(event.target.value);
            setResult(null);
            setError('');
          }}>
            <option value="">Choose a {kind}</option>
            {options.map(option => (
              <option key={option.id} value={option.id} disabled={option.id === first}>{option.label}</option>
            ))}
          </select>
        </div>
        <button type="button" className="btn btn-secondary" disabled={!first || !second || comparing}
          onClick={() => void compare()}>
          {comparing ? 'Comparing...' : 'Compare'}
        </button>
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
