import { useState } from 'react';

import { App, type AppActions } from '../app/App';

import './preview.css';
import { SCENARIOS } from './samples';

const log: AppActions = {
  newCode: () => {
    console.warn('preview: new code');
  },
  confirmPhone: (name) => {
    console.warn('preview: confirm', name);
  },
  rejectPhone: () => {
    console.warn('preview: reject');
  },
};

/** Dev-only: the app in any state, with sample data, picked from a menu in the corner. */
export default function Preview({ thisDevice }: { thisDevice: string }) {
  const [index, setIndex] = useState(0);
  const scenario = SCENARIOS[index] ?? SCENARIOS[0];
  if (!scenario) {
    throw new Error('The preview has no scenarios');
  }

  return (
    <>
      <App link={scenario.link} pairing={scenario.pairing} thisDevice={thisDevice} actions={log} />
      <label className="preview-picker">
        <span>Preview</span>
        <select
          value={index}
          onChange={(event) => {
            setIndex(Number(event.target.value));
          }}
        >
          {SCENARIOS.map((item, itemIndex) => (
            <option key={item.name} value={itemIndex}>
              {item.name}
            </option>
          ))}
        </select>
      </label>
    </>
  );
}
