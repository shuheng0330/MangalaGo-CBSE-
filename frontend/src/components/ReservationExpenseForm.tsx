import { useEffect, useId, useState } from 'react';
import type { FormEvent } from 'react';
import { isAxiosError } from 'axios';
import { reservationAPI } from '../services/api';
import type { ExpenseSyncResult, ReservationType } from '../types';

const money = new Intl.NumberFormat(undefined, {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

function memberId(value: string): number | null {
  const id = Number(value.trim());
  return /^[0-9]+$/.test(value.trim()) && Number.isSafeInteger(id) && id > 0 ? id : null;
}

type ReceiptState =
  | { status: 'loading' | 'empty' }
  | { status: 'unavailable'; message: string }
  | { status: 'recorded'; receipt: ExpenseSyncResult; notice?: string };

function errorMessage(error: unknown, fallback: string) {
  return (isAxiosError<{ message?: string }>(error) && error.response?.data?.message) || fallback;
}

export default function ReservationExpenseForm({ type, id }: { type: ReservationType; id: number }) {
  const inputId = useId();
  const [state, setState] = useState<ReceiptState>({ status: 'loading' });
  const [attempt, setAttempt] = useState(0);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    const request = new AbortController();
    reservationAPI.getExpense(type, id, request.signal)
      .then(response => {
        if (request.signal.aborted) return;
        setState(response.status === 204 ? { status: 'empty' } : { status: 'recorded', receipt: response.data });
      })
      .catch(failure => {
        if (request.signal.aborted) return;
        setState({ status: 'unavailable', message: errorMessage(failure, 'Could not load the booking cost.') });
      });
    return () => request.abort();
  }, [type, id, attempt]);

  const record = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError('');
    const data = new FormData(event.currentTarget);
    const payerMemberId = memberId(String(data.get('payer') ?? ''));
    const parsed = String(data.get('split') ?? '').split(',').map(memberId);
    const splitMemberIds = parsed.filter(member => member !== null);
    if (payerMemberId === null || splitMemberIds.length !== parsed.length || splitMemberIds.length > 100) {
      setError('Enter a payer ID and up to 100 split member IDs as positive whole numbers.');
      return;
    }
    if (new Set(splitMemberIds).size !== splitMemberIds.length) {
      setError('Enter each split member once.');
      return;
    }

    setSaving(true);
    try {
      const { data: receipt } = await reservationAPI.recordExpense(type, id, { payerMemberId, splitMemberIds });
      setState({ status: 'recorded', receipt, notice: receipt.created ? undefined : 'Already recorded' });
    } catch (failure) {
      setError(errorMessage(failure, 'Could not record the booking cost. Try again.'));
    } finally {
      setSaving(false);
    }
  };

  const receipt = state.status === 'recorded' ? state.receipt : null;
  const payerInSplit = receipt?.shares.some(share => share.memberId === receipt.payerMemberId);

  return (
    <details className="reservation-expense">
      <summary>
        {receipt ? 'Cost recorded \u00b7 ' + money.format(receipt.amount) : 'Record booking cost'}
        {receipt?.demoMode && <span className="reservation-expense-demo">Demo mode</span>}
      </summary>
      {state.status === 'loading' && <p role="status">Loading booking cost...</p>}
      {state.status === 'unavailable' && (
        <>
          <p className="reservation-error" role="alert">{state.message}</p>
          <button type="button" className="btn btn-secondary" onClick={() => {
            setState({ status: 'loading' });
            setAttempt(current => current + 1);
          }}>Retry</button>
        </>
      )}
      {state.status === 'empty' && (
        <form aria-label="Record booking cost" className="reservation-expense-form" onSubmit={record}
          onChange={() => setError('')}>
          <fieldset className="reservation-fields" disabled={saving}>
            <div className="form-group">
              <label htmlFor={inputId + '-payer'}>Paid by (ID)</label>
              <input id={inputId + '-payer'} name="payer" inputMode="numeric" required />
            </div>
            <div className="form-group">
              <label htmlFor={inputId + '-split'}>Split between (IDs)</label>
              <input id={inputId + '-split'} name="split" aria-describedby={inputId + '-hint'} required />
            </div>
          </fieldset>
          <p id={inputId + '-hint'} className="reservation-expense-hint">Separate IDs with commas.</p>
          <button type="submit" className="btn btn-secondary" disabled={saving}>
            {saving ? 'Recording...' : 'Record cost'}
          </button>
          {error && <p className="reservation-error" role="alert">{error}</p>}
        </form>
      )}
      <div role="status" className="reservation-expense-notice">
        {state.status === 'recorded' && state.notice}
      </div>
      {receipt && (
        <details className="reservation-expense-split">
          <summary>Split details</summary>
          {!payerInSplit && <p>Paid by member {receipt.payerMemberId}</p>}
          <table aria-label="Expense split">
            <thead>
              <tr><th scope="col">Member</th><th scope="col">Share</th></tr>
            </thead>
            <tbody>
              {receipt.shares.map(share => (
                <tr key={share.memberId}>
                  <td>Member {share.memberId}{share.memberId === receipt.payerMemberId && ' (payer)'}</td>
                  <td>{money.format(share.amount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </details>
      )}
    </details>
  );
}
