import type { AnchorHTMLAttributes, ButtonHTMLAttributes, ReactNode } from 'react';

import './button.css';

/**
 * `primary` (ink) for the main action on this device, `laser` for the one action per screen
 * that sends something across the beam, `ghost` for everything else.
 */
export type ButtonVariant = 'primary' | 'laser' | 'ghost';

interface Look {
  variant?: ButtonVariant;
  /** An icon before the label. */
  icon?: ReactNode;
  /** Shows only the icon; the label becomes its accessible name. */
  iconOnly?: boolean;
  children: ReactNode;
}

function classes(variant: ButtonVariant, iconOnly: boolean, extra: string | undefined): string {
  return ['button', `button--${variant}`, iconOnly ? 'button--icon' : '', extra ?? '']
    .filter(Boolean)
    .join(' ');
}

function label(icon: ReactNode, iconOnly: boolean, children: ReactNode) {
  return (
    <>
      {icon}
      {iconOnly ? <span className="visually-hidden">{children}</span> : children}
    </>
  );
}

export function Button({
  variant = 'ghost',
  icon,
  iconOnly = false,
  children,
  className,
  type = 'button',
  ...rest
}: Look & ButtonHTMLAttributes<HTMLButtonElement>) {
  return (
    <button type={type} className={classes(variant, iconOnly, className)} {...rest}>
      {label(icon, iconOnly, children)}
    </button>
  );
}

export function ButtonLink({
  variant = 'ghost',
  icon,
  iconOnly = false,
  children,
  className,
  ...rest
}: Look & AnchorHTMLAttributes<HTMLAnchorElement>) {
  return (
    <a className={classes(variant, iconOnly, className)} {...rest}>
      {label(icon, iconOnly, children)}
    </a>
  );
}
