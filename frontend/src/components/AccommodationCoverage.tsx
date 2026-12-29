import { useEffect, useState } from 'react';
import { hotelAPI } from '../services/api';
import type { Hotel } from '../types';

const nightFormat = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  timeZone: 'UTC',
});

type CoverageCheck = {
  hotels: Hotel[];
  missingNights: string[] | null;
};

export default function AccommodationCoverage({ tripId, hotels }: {
  tripId: number;
  hotels: Hotel[];
}) {
  const [result, setResult] = useState<CoverageCheck | null>(null);

  useEffect(() => {
    const request = new AbortController();
    hotelAPI.getAccommodationCoverage(tripId, request.signal)
      .then(response => {
        if (!request.signal.aborted) {
          setResult({ hotels, missingNights: response.data.missingNights });
        }
      })
      .catch(() => {
        if (!request.signal.aborted) {
          setResult({ hotels, missingNights: null });
        }
      });
    return () => request.abort();
  }, [tripId, hotels]);

  const coverage = result?.hotels === hotels ? result : null;
  return (
    <div className="item-card accommodation-coverage" role="status">
      <h3>Hotel night coverage</h3>
      {!coverage ? (
        <p>Checking hotel nights...</p>
      ) : coverage.missingNights === null ? (
        <p>Could not check hotel nights. Refresh the page to try again.</p>
      ) : coverage.missingNights.length === 0 ? (
        <p>No hotel nights are missing.</p>
      ) : (
        <>
          <p><strong>Nights without a confirmed stay</strong></p>
          <ul>
            {coverage.missingNights.map(night => (
              <li key={night}>{nightFormat.format(new Date(night))}</li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}
