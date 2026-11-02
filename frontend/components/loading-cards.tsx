export function LoadingCards({
  message,
  count = 3,
}: {
  message: string;
  count?: number;
}) {
  return (
    <div className="loading-cards" role="status" aria-live="polite">
      <p>{message}</p>
      <div className="loading-card-grid" aria-hidden="true">
        {Array.from({ length: count }, (_, index) => (
          <div className="loading-stay-card" key={index}>
            <div className="loading-block loading-cover" />
            <div className="loading-card-copy">
              <div className="loading-block" />
              <div className="loading-block loading-short" />
              <div className="loading-block" />
              <div className="loading-block loading-price" />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
