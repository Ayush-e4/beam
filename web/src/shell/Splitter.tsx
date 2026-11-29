import { routeHref, type Route } from '../app/route';

import { FEATURES } from './features';
import './splitter.css';

interface SplitterProps {
  active: Route;
  /** Whether the beam is up: the trunk and the branches of live features light up. */
  live: boolean;
  /** Short readouts next to a feature, such as a transfer's "72%". */
  badges?: Partial<Record<Route, string>>;
}

const TRUNK_X = 52;
const FIRST_TOP = 28;
const STEP = 52;
const ITEM_HEIGHT = 44;

/** The vertical centre of the n-th item. */
function centre(index: number): number {
  return FIRST_TOP + ITEM_HEIGHT / 2 + STEP * index;
}

/** A branch leaving the trunk at `from` and turning right into the item at `index`. */
function branch(from: number, index: number): string {
  const y = centre(index);
  return `M${String(TRUNK_X)} ${String(from)}V${String(y - 12)}Q${String(TRUNK_X)} ${String(y)} 64 ${String(y)}H78`;
}

/**
 * The sidebar navigation, drawn as a beam splitter: the beam comes down from the phone and
 * branches into every feature. Live features get a lit branch; the open one carries a pulse.
 * Features that are coming later hang off a dashed line.
 */
export function Splitter({ active, live, badges = {} }: SplitterProps) {
  const height = FIRST_TOP + STEP * FEATURES.length;

  return (
    <nav className={live ? 'splitter splitter--live' : 'splitter'} aria-label="Features">
      <span className="label splitter__title">On this beam</span>
      <svg
        className="splitter__drawing"
        width="84"
        height={height}
        viewBox={`0 0 84 ${String(height)}`}
        fill="none"
        aria-hidden="true"
      >
        {FEATURES.map((feature, index) => {
          const y = centre(index);
          const isActive = feature.route === active;
          if (!feature.route) {
            return (
              <g key={feature.label} className="splitter__later">
                <path d={branch(centre(index - 1) - 12, index)} strokeDasharray="3 4" />
                <circle cx="79" cy={y} r="2.5" />
              </g>
            );
          }
          return (
            <g key={feature.label} className={isActive ? 'splitter__on is-active' : 'splitter__on'}>
              {isActive && <path className="splitter__glow" d={branch(0, index)} />}
              <path className="splitter__branch" d={branch(0, index)} />
              {isActive && live && <path className="splitter__bead motion" d={branch(0, index)} />}
              <circle cx="79" cy={y} r="3.5" />
            </g>
          );
        })}
      </svg>

      <ul className="splitter__items">
        {FEATURES.map((feature, index) => (
          <li key={feature.label} style={{ top: centre(index) - ITEM_HEIGHT / 2 }}>
            {feature.route ? (
              <a
                className="splitter__item"
                href={routeHref(feature.route)}
                aria-current={feature.route === active ? 'page' : undefined}
              >
                {feature.label}
                {badges[feature.route] && (
                  <span className="splitter__badge mono">{badges[feature.route]}</span>
                )}
              </a>
            ) : (
              <span className="splitter__item splitter__item--later">
                {feature.label}
                <span className="label" aria-hidden="true">
                  Soon
                </span>
                <span className="visually-hidden">, coming later</span>
              </span>
            )}
          </li>
        ))}
      </ul>
    </nav>
  );
}
