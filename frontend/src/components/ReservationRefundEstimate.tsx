import { useId, useState } from 'react';
import type { FormEvent } from 'react';
import { isAxiosError } from 'axios';
import { reservationAPI } from '../services/api';
import type { RefundEstimate, ReservationType } from '../types';

const amount = new Intl.NumberFormat(undefined, {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

export default function ReservationRefundEstimate({ type, id }: { type: ReservationType; id: number }) {
  const inputId = useId();
  const [feePercent, setFeePercent] = useState('');
  const [estimate, setEstimate] = useState<RefundEstimate | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const calculate = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setLoading(true);
    setEstimate(null);
    setError('');
    try {
      const { data } = await reservationAPI.estimateRefund(type, id, feePercent);
      setEstimate(data);
    } catch (error) {
      const message = isAxiosError<{ message?: string }>(error) ? error.response?.data?.message : undefined;
      setError(message || 'Could not estimate the refund. Try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <details className="reservation-refund">
      <summary>Estimate refund</summary>
      <form aria-label="Cancellation refund estimate" onSubmit={calculate}>
        <div className="form-group">
          <label htmlFor={inputId}>Cancellation fee (%)</label>
          <div className="reservation-refund-controls">
            <input id={inputId} type="number" min="0" max="100" step="0.01" required
              aria-describedby={inputId + '-hint'}
              disabled={loading} value={feePercent} onChange={event => {
                setFeePercent(event.target.value);
                setEstimate(null);
                setError('');
              }}
            />
            <button type="submit" className="btn btn-secondary" disabled={loading}>
              {loading ? 'Calculating...' : 'Calculate'}
            </button>
          </div>
        </div>
        <p id={inputId + '-hint'} className="reservation-refund-hint">Use the fee from your booking policy.</p>
        {error && <p className="reservation-error" role="alert">{error}</p>}
        {estimate && (
          <div className="reservation-refund-result" role="status">
            <p><strong>Estimated refund: {amount.format(estimate.refundAmount)}</strong></p>
            <p className="reservation-refund-breakdown">
              Booking amount {amount.format(estimate.bookingAmount)} {'\u00b7'} Fee {amount.format(estimate.feeAmount)}
            </p>
          </div>
        )}
      </form>
    </details>
  );
}
