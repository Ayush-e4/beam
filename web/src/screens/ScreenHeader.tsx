import type { ReactNode } from 'react';

import './screen-header.css';

/** The title block at the top of a screen in the shell. */
export function ScreenHeader({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="screen-header">
      <h1 className="screen-header__title">{title}</h1>
      {children && <p className="screen-header__lead">{children}</p>}
    </div>
  );
}
