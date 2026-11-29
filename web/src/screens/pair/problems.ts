import type { PairingProblem } from '../../beam/model';

interface ProblemText {
  title: string;
  detail: string;
  /** The label of the button that gets the user going again. */
  action: string;
}

/** What went wrong and what to do next, for each way pairing can stop. */
export const PROBLEMS: Readonly<Record<PairingProblem, ProblemText>> = {
  expired: {
    title: 'This code expired',
    detail: 'Codes last 10 minutes so an old photo of one can’t be used.',
    action: 'Show a new code',
  },
  offline: {
    title: 'Can’t reach Beam’s pairing service',
    detail: 'Check that this computer is online, then try again.',
    action: 'Try again',
  },
  unreachable: {
    title: 'Couldn’t reach your phone',
    detail: 'Check that the phone and this computer are on the same Wi-Fi, then try again.',
    action: 'Try again',
  },
  rejected: {
    title: 'Pairing was cancelled',
    detail: 'The codes didn’t match, or pairing was stopped on the phone.',
    action: 'Show a new code',
  },
  unsupported: {
    title: 'This browser can’t open a beam',
    detail: 'Beam needs WebTransport. Try the latest Chrome, Edge or Firefox.',
    action: 'Check again',
  },
  engine: {
    title: 'Beam couldn’t start',
    detail: 'Reload the page. If it keeps happening, check that this site may store data.',
    action: 'Try again',
  },
};
