import './logo.css';

/** The wordmark: a laser dot with a short fading beam, then "beam". */
export function Logo() {
  return (
    <span className="logo">
      <span className="logo__mark" aria-hidden="true">
        <span className="logo__dot" />
        <span className="logo__tail" />
      </span>
      <span className="logo__word">beam</span>
    </span>
  );
}
