import { useState } from 'react';
import type { ReservationStatus } from '../types';

const labels: Record<ReservationStatus, string> = {
  PENDING: 'Pending',
  CONFIRMED: 'Confirmed',
  CANCELLED: 'Cancelled',
};

export default function ReservationActions({ status, onEdit, onStatusChange }: {
  status: ReservationStatus;
  onEdit: () => void;
  onStatusChange: (status: ReservationStatus) => Promise<void>;
}) {
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const changeStatus = async (next: ReservationStatus) => {
    setSaving(true);
    setError('');
    try {
      await onStatusChange(next);
    } catch {
      setError('Could not update the status. Refresh the page and try again.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <>
      <p><strong>Reservation status:</strong> <span className={'status-badge status-' + status.toLowerCase()}>{labels[status]}</span></p>
      <div className="reservation-actions">
        <button type="button" className="btn btn-secondary" onClick={onEdit} disabled={saving}>Edit</button>
        {status === 'PENDING' && (
          <button type="button" className="btn btn-primary" disabled={saving} onClick={() => void changeStatus('CONFIRMED')}>Confirm</button>
        )}
        {status !== 'CANCELLED' && (
          <button type="button" className="btn btn-secondary" disabled={saving} onClick={() => {
            if (window.confirm('Cancel this reservation? This cannot be undone.')) {
              void changeStatus('CANCELLED');
            }
          }}>Cancel reservation</button>
        )}
      </div>
      {error && <p className="reservation-error" role="alert">{error}</p>}
    </>
  );
}
